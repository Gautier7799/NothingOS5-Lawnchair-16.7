package app.lawnchair.allapps

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import app.lawnchair.allapps.caddy.CaddyCategoryEditor
import app.lawnchair.allapps.categories.AppCategories
import app.lawnchair.allapps.categories.CategoryRepositoryProvider
import app.lawnchair.allapps.categories.RecentlyAdded
import app.lawnchair.data.folder.FolderEntry
import app.lawnchair.data.folder.model.FolderViewModel
import app.lawnchair.flowerpot.Flowerpot
import app.lawnchair.launcher
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.util.categorizeAppsById
import com.android.launcher3.InvariantDeviceProfile.OnIDPChangeListener
import com.android.launcher3.allapps.AllAppsStore
import com.android.launcher3.allapps.AlphabeticalAppsList
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem
import com.android.launcher3.allapps.PrivateProfileManager
import com.android.launcher3.allapps.WorkProfileManager
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.util.ComponentKey
import com.android.launcher3.views.ActivityContext
import com.patrykmichalik.opto.core.onEach
import java.util.concurrent.Executors
import java.util.function.Predicate
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

@Suppress("SYNTHETIC_PROPERTY_WITHOUT_JAVA_ORIGIN")
class LawnchairAlphabeticalAppsList<T>(
    private val context: T,
    private val appsStore: AllAppsStore<T>,
    workProfileManager: WorkProfileManager?,
    privateProfileManager: PrivateProfileManager?,
) : AlphabeticalAppsList<T>(context, appsStore, workProfileManager, privateProfileManager),
    OnIDPChangeListener,
    DefaultLifecycleObserver
    where T : Context, T : ActivityContext {

    private var hiddenApps: Set<String> = setOf()
    private val prefs2 = PreferenceManager2.getInstance(context)
    private val prefs = PreferenceManager.getInstance(context)

    private val viewModel = FolderViewModel(
        (context as? ComponentActivity)?.application ?: context.launcher.application,
    )
    private val folderList = mutableListOf<FolderEntry>()
    private val filteredList = mutableListOf<AppInfo>()
    private val sessionCategoryUse = linkedMapOf<String, Long>()
    private var sessionUseSequence = 0L

    init {
        context.launcher.deviceProfile.inv.addOnChangeListener(this)
        (context as? LifecycleOwner)?.lifecycle?.addObserver(this)
        try {
            prefs2.hiddenApps.onEach(launchIn = context.launcher.lifecycleScope) {
                hiddenApps = it
                onAppsUpdated()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to initialize hidden apps", t)
        }
        observeFolders()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        context.launcher.deviceProfile.inv.removeOnChangeListener(this)
    }

    /** A category card as the drawer draws it: which apps, in which order, under which id. */
    private class CaddyGroup(val id: String, val title: String?, val appKeys: List<String>)

    /**
     * The grouping of the current app list, keyed by [inputKey].
     *
     * Grouping runs Flowerpot's package rules over every app, which is too much work to repeat
     * on the main thread every time the drawer opens. The plan is built once per app-list change
     * and reused until the list or the stored categories change.
     */
    private class CaddyPlan(
        val inputKey: Int,
        val custom: List<CaddyGroup>,
        val automatic: List<CaddyGroup>,
    )

    private val caddyExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "caddy-plan").apply { isDaemon = true }
    }
    private val caddyMainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var caddyPlanCache: CaddyPlan? = null

    @Volatile
    private var caddyRequestedKey: Int? = null

    /**
     * The plan for [apps], computing it inline only on the first call.
     *
     * Once a plan exists, a changed app list is regrouped on [caddyExecutor] and the drawer keeps
     * drawing the previous plan until the new one is ready. That keeps the first frame of a
     * drawer open free of rule matching; the swap is invisible because it only adds or removes
     * cards, it never reorders the app list itself.
     */
    private fun caddyPlan(apps: List<AppInfo>): CaddyPlan {
        val key = caddyPlanKey(apps)
        val cached = caddyPlanCache
        if (cached != null) {
            if (cached.inputKey != key) requestCaddyPlan(apps, key)
            return cached
        }
        return computeCaddyPlan(apps, key).also { caddyPlanCache = it }
    }

    private fun requestCaddyPlan(apps: List<AppInfo>, key: Int) {
        if (caddyRequestedKey == key) return
        caddyRequestedKey = key
        // Flowerpot creates its pots on the main thread; make sure they exist before the
        // matching work moves to the background.
        Flowerpot.Manager.getInstance(context.launcher)
        caddyExecutor.execute {
            val plan = runCatching { computeCaddyPlan(apps, key) }
                .onFailure { Log.w(TAG, "Unable to group App Library categories", it) }
                .getOrNull() ?: return@execute
            caddyMainHandler.post {
                if (caddyRequestedKey != plan.inputKey) return@post
                if ((context.launcher as? Activity)?.isDestroyed == true) return@post
                caddyPlanCache = plan
                updateAdapterItems()
            }
        }
    }

    private fun computeCaddyPlan(apps: List<AppInfo>, inputKey: Int): CaddyPlan {
        val installed = apps.associateBy { it.toComponentKey().toString() }
        // Version 1 stored component names rather than component keys for some builds; keep
        // those apps in their category instead of dropping them on upgrade.
        val legacyKeys = HashMap<String, String>(apps.size)
        apps.forEach { app ->
            app.componentName?.flattenToString()?.let { legacyKeys[it] = app.toComponentKey().toString() }
        }

        val custom = ArrayList<CaddyGroup>()
        val assigned = HashSet<String>()
        CategoryRepositoryProvider.get(context.launcher).categories().forEach { record ->
            val keys = record.appKeys.mapNotNull { stored ->
                if (stored in installed) stored else legacyKeys[stored]
            }.distinct()
            if (keys.isNotEmpty()) {
                custom += CaddyGroup(record.id, record.title, keys)
                assigned += keys
            }
        }

        val remaining = apps.filterNot { it.toComponentKey().toString() in assigned }
        val automatic = ArrayList<CaddyGroup>()

        // Apps installed in the last two weeks get their own card, so a new app is visible
        // without the user having to know which category the rules would put it in.
        val recent = RecentlyAdded.select(recentInstalls(remaining), System.currentTimeMillis())
        if (recent.size > 1) {
            automatic += CaddyGroup(RecentlyAdded.ID, null, recent)
        }
        val recentKeys = recent.toHashSet()

        val grouped = linkedMapOf<String, MutableList<String>>()
        val rest = remaining.filterNot { it.toComponentKey().toString() in recentKeys }
        categorizeAppsById(rest, context).forEach { (id, categoryApps) ->
            val keys = categoryApps.map { it.toComponentKey().toString() }
            // A single-app card is not worth a slot; keep it reachable through Other, the same
            // way the launcher collapses a folder that holds one app.
            grouped.getOrPut(if (keys.size > 1) id else AppCategories.OTHER) { mutableListOf() }
                .addAll(keys)
        }

        automatic += grouped.map { (id, keys) -> CaddyGroup(id, null, keys) }
        return CaddyPlan(inputKey = inputKey, custom = custom, automatic = automatic)
    }

    /**
     * First-install time per package, cached because a plan is rebuilt whenever the app list
     * changes but install times almost never do.
     */
    @Volatile
    private var installTimes: Map<String, Long> = emptyMap()

    @Suppress("DEPRECATION")
    private fun recentInstalls(apps: List<AppInfo>): List<Pair<String, Long>> {
        val packageManager = context.launcher.packageManager
        val missing = apps.mapNotNull { it.targetPackage }.distinct().filterNot { it in installTimes }
        if (missing.isNotEmpty()) {
            val fresh = HashMap(installTimes)
            missing.forEach { packageName ->
                runCatching { packageManager.getPackageInfo(packageName, 0).firstInstallTime }
                    .getOrNull()
                    ?.let { fresh[packageName] = it }
            }
            installTimes = fresh
        }
        val times = installTimes
        return apps.mapNotNull { app ->
            val packageName = app.targetPackage ?: return@mapNotNull null
            times[packageName]?.let { app.toComponentKey().toString() to it }
        }
    }

    private fun caddyPlanKey(apps: List<AppInfo>): Int {
        var hash = apps.size
        apps.forEach { hash = 31 * hash + it.toComponentKey().hashCode() }
        CategoryRepositoryProvider.get(context.launcher).categories().forEach { record ->
            hash = 31 * hash + record.id.hashCode()
            hash = 31 * hash + record.title.hashCode()
            hash = 31 * hash + record.appKeys.hashCode()
        }
        return hash
    }

    private fun observeFolders() {
        val lifecycleOwner = context as? LifecycleOwner ?: return
        lifecycleOwner.lifecycleScope.launch {
            viewModel.folders.collect { folders ->
                if (folders != null) {
                    folderList.clear()
                    folderList.addAll(folders)
                    updateAdapterItems()
                }
            }
        }
    }

    override fun updateItemFilter(itemFilter: Predicate<ItemInfo>?) {
        mItemFilter = Predicate { info ->
            require(info is AppInfo) { "`info` must be an instance of `AppInfo`." }
            val componentKey = info.toComponentKey().toString()
            (itemFilter?.test(info) != false) && !hiddenApps.contains(componentKey)
        }
        onAppsUpdated()
    }

    override fun addAppsWithSections(appList: List<AppInfo?>?, startPosition: Int): Int {
        if (appList.isNullOrEmpty()) return startPosition
        val drawerListDefault = prefs.drawerList.get()
        filteredList.clear()
        var position = startPosition

        // Show app drawer folders only on main profile, to prevent state complexity
        if (isWorkOrPrivateSpace(appList)) return super.addAppsWithSections(appList, position)

        if (!drawerListDefault) {
            val validApps = appList.mapNotNull { it }

            // User-created categories take priority over automatic grouping; the plan keeps
            // each app in the category the user put it in.
            val plan = caddyPlan(validApps)
            val installed = validApps.associateBy { it.toComponentKey().toString() }

            plan.custom.forEach { group ->
                val apps = group.appKeys.mapNotNull { installed[it] }
                if (apps.isEmpty()) return@forEach
                val item = AdapterItem.asCaddyCategory(group.id, group.title, apps) {
                    sessionCategoryUse[group.id] = ++sessionUseSequence
                    updateAdapterItems()
                }
                // Long-pressing a user category edits it: the card is not draggable, so the
                // gesture is free and the panel does not need a second toolbar.
                item.caddyEditAction = Runnable {
                    val record = CategoryRepositoryProvider.get(context.launcher).categories()
                        .firstOrNull { it.id == group.id }
                    CaddyCategoryEditor.show(
                        context.launcher,
                        validApps,
                        record,
                        plan.automatic.map { AppCategories.title(context.launcher, it.id) },
                    ) { updateAdapterItems() }
                }
                mAdapterItems.add(item)
                position++
            }

            // Category order is session-aware: opening an automatic category moves it
            // to the front for the remainder of this launcher session.
            val orderedCategories = plan.automatic.sortedByDescending { group ->
                sessionCategoryUse[group.id] ?: Long.MIN_VALUE
            }
            orderedCategories.forEach { group ->
                val apps = group.appKeys.mapNotNull { installed[it] }
                if (apps.isEmpty()) return@forEach
                mAdapterItems.add(
                    AdapterItem.asCaddyCategory(group.id, AppCategories.title(context, group.id), apps) {
                        sessionCategoryUse[group.id] = ++sessionUseSequence
                        updateAdapterItems()
                    },
                )
                position++
            }

            // Always provide a direct way to create another user-defined category.
            mAdapterItems.add(AdapterItem.asCaddyAddCategory { updateAdapterItems() })
            position++

            // Keep Search in the final right-hand card slot in the two-column layout.
            val categoryCardCount = plan.custom.size + plan.automatic.size + 1
            if (categoryCardCount % 2 == 0) {
                mAdapterItems.add(AdapterItem.asCaddySpacer())
                position++
            }
            mAdapterItems.add(AdapterItem.asCaddySearchActions())
            position++
        } else {
            folderList.forEach { folderEntry ->
                val resolvedApps = folderEntry.itemComponentKeys.mapNotNull { keyString ->
                    val componentKey = ComponentKey.fromString(keyString) ?: return@mapNotNull null
                    appsStore.getApp(componentKey) as? AppInfo
                }

                if (resolvedApps.size > 1) {
                    val folderInfo = FolderInfo().apply {
                        id = folderEntry.id
                        title = folderEntry.title
                        resolvedApps.forEach { add(it) }
                    }
                    mAdapterItems.add(AdapterItem.asFolder(folderInfo))
                    position++

                    if (prefs.folderApps.get()) {
                        filteredList.addAll(resolvedApps)
                    }
                }
            }
            val remainingApps = appList.filterNot { app -> filteredList.contains(app) && prefs.folderApps.get() }
            position = super.addAppsWithSections(remainingApps, position)
        }

        return position
    }

    override fun onIdpChanged(modelPropertiesChanged: Boolean) {
        onAppsUpdated()
    }
}
