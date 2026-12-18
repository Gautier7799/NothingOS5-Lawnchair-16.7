/*
 * Copyright 2026, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.allapps.caddy

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Process
import android.text.Editable
import android.text.TextWatcher
import android.util.AttributeSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import app.lawnchair.util.categorizeAppsWithSystemAndGoogle
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.BubbleTextView
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.touch.ItemClickHandler
import com.android.launcher3.views.BaseDragLayer
import java.util.Locale
import org.json.JSONArray

/**
 * Full-screen App Library, using Lawnchair's live app model and Caddy category rules.
 *
 * The visual language borrows iDroid's iOS-like glass surfaces and compact category previews,
 * while all app identity, launch, search, and category data remain native Android/Lawnchair.
 */
class CaddyAppLibraryPage @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractFloatingView(context, attrs, defStyleAttr) {

    private val content = LinearLayout(context)
    private val header = LinearLayout(context)
    private val categoryGrid = GridLayout(context)
    private val scroll = ScrollView(context)
    private val searchInput = EditText(context)
    private var launcher: Launcher? = null
    private var categories: List<CaddyCategoryGroup<AppInfo>> = emptyList()

    init {
        orientation = VERTICAL
        isClickable = true
        isFocusable = true
        clipChildren = false
        clipToPadding = false
        // A subtle wallpaper-derived tint keeps the glass surface dynamic without washing out
        // the wallpaper or the category cards.
        val pageSurface = CaddyMaterialYou.surface(context)
        val pageAccent = CaddyMaterialYou.accent(context)
        setBackground(
            GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    blend(pageSurface, pageAccent, 0.10f),
                    CaddyMaterialYou.backdropTint(context, BACKDROP_TINT_ALPHA),
                    blend(pageSurface, pageAccent, 0.06f),
                ),
            ),
        )

        content.orientation = VERTICAL
        content.setPadding(dp(18f), dp(10f), dp(18f), 0)
        content.clipChildren = false
        content.clipToPadding = false
        setOnApplyWindowInsetsListener { _, insets ->
            val topInset = insets.systemWindowInsetTop
            val bottomInset = insets.systemWindowInsetBottom
            content.setPadding(dp(18f), topInset + dp(8f), dp(18f), bottomInset + dp(10f))
            insets
        }
        fitsSystemWindows = true
        content.isClickable = true
        addView(
            content,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        buildHeader()
        scroll.isFillViewport = true
        scroll.clipToPadding = false
        scroll.clipChildren = false
        categoryGrid.columnCount = COLUMN_COUNT
        categoryGrid.useDefaultMargins = false
        categoryGrid.clipChildren = false
        categoryGrid.clipToPadding = false
        categoryGrid.setPadding(0, dp(8f), 0, dp(12f))
        categoryGrid.clipChildren = false
        categoryGrid.clipToPadding = false
        scroll.addView(
            categoryGrid,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        content.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f,
            ),
        )
    }

    private fun buildHeader() {
        header.orientation = LinearLayout.VERTICAL
        header.setPadding(dp(4f), dp(10f), dp(4f), dp(14f))

        val titleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(context).apply {
            text = context.getString(R.string.caddy_app_library_title)
            setTextColor(CaddyMaterialYou.onSurface(context))
            textSize = 31f
            letterSpacing = -0.025f
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        }
        titleRow.addView(
            title,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )

        val close = TextView(context).apply {
            text = "×"
            textSize = 29f
            gravity = Gravity.CENTER
            setTextColor(CaddyMaterialYou.onSurfaceVariant(context))
            contentDescription = context.getString(R.string.caddy_app_library_close)
            setOnClickListener { close(true) }
        }
        titleRow.addView(close, LinearLayout.LayoutParams(dp(44f), dp(44f)))
        header.addView(titleRow)

        val subtitle = TextView(context).apply {
            text = "Your apps, beautifully organized"
            setTextColor(CaddyMaterialYou.onSurfaceVariant(context))
            textSize = 13f
            setPadding(0, dp(1f), 0, 0)
        }
        header.addView(subtitle)

        val searchSurface = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14f), 0, dp(14f), 0)
            background = roundedSurface(
                fill = blend(
                    CaddyMaterialYou.surfaceContainer(context),
                    CaddyMaterialYou.accent(context),
                    0.07f,
                ),
                stroke = CaddyMaterialYou.outlineVariant(context),
                radius = 25f,
            )
            elevation = dp(2f).toFloat()
            minimumHeight = dp(54f)
        }
        val searchIcon = ImageView(context).apply {
            setImageResource(android.R.drawable.ic_menu_search)
            setColorFilter(CaddyMaterialYou.onSurfaceVariant(context))
            contentDescription = null
        }
        searchSurface.addView(searchIcon, LinearLayout.LayoutParams(dp(20f), dp(20f)))
        searchInput.apply {
            hint = context.getString(R.string.caddy_app_library_search_hint)
            setHintTextColor(CaddyMaterialYou.onSurfaceVariant(context))
            setTextColor(CaddyMaterialYou.onSurface(context))
            textSize = 16f
            setSingleLine(true)
            background = null
            setPadding(dp(10f), 0, 0, 0)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    renderCategories(s?.toString().orEmpty())
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        searchSurface.addView(
            searchInput,
            LinearLayout.LayoutParams(0, dp(50f), 1f),
        )
        header.addView(
            searchSurface,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(54f),
            ).apply { topMargin = dp(12f) },
        )
        content.addView(header)
    }

    fun bind(launcher: Launcher) {
        this.launcher = launcher
        val hiddenApps = PreferenceManager2.getInstance(launcher).hiddenApps.firstCached()
        val apps = launcher.appsView?.appsStore?.apps?.toList().orEmpty().filter { app ->
            app.user == Process.myUserHandle() && CaddyCategoryEngine.appKey(app) !in hiddenApps
        }
        categories = buildCategories(apps)
        renderCategories(searchInput.text?.toString().orEmpty())
    }

    private fun buildCategories(apps: List<AppInfo>): List<CaddyCategoryGroup<AppInfo>> {
        if (apps.isEmpty()) return emptyList()

        val result = mutableListOf<CaddyCategoryGroup<AppInfo>>()
        val assigned = linkedSetOf<String>()
        val customCategories = mutableListOf<Pair<String, List<AppInfo>>>()

        runCatching {
            val stored = context.getSharedPreferences(CUSTOM_CATEGORY_PREFS, Context.MODE_PRIVATE)
                .getString(CUSTOM_CATEGORY_KEY, "[]") ?: "[]"
            val json = JSONArray(stored)
            for (index in 0 until json.length()) {
                val category = json.optJSONObject(index) ?: continue
                val title = category.optString("title").trim()
                val keys = category.optJSONArray("apps") ?: continue
                if (title.isEmpty()) continue
                val selectedKeys = (0 until keys.length()).mapNotNull { keys.optString(it) }
                val selectedApps = apps.filter { app ->
                    val key = CaddyCategoryEngine.appKey(app)
                    key in selectedKeys ||
                        app.componentName?.flattenToString()?.let { it in selectedKeys } == true
                }
                if (selectedApps.isNotEmpty()) {
                    customCategories.add(title to selectedApps)
                    assigned.addAll(selectedApps.map(CaddyCategoryEngine::appKey))
                }
            }
        }

        customCategories.forEachIndexed { index, (title, categoryApps) ->
            result.add(
                CaddyCategoryGroup(
                    id = "custom:$index:$title",
                    title = title,
                    apps = categoryApps,
                ),
            )
        }

        val remainingApps = apps.filterNot { CaddyCategoryEngine.appKey(it) in assigned }
        val classified = categorizeAppsWithSystemAndGoogle(remainingApps, context)
        val normalized = linkedMapOf<String, MutableList<AppInfo>>()
        val singletons = mutableListOf<AppInfo>()
        classified.forEach { (title, categoryApps) ->
            if (categoryApps.size > 1) {
                normalized.getOrPut(title) { mutableListOf() }.addAll(categoryApps)
            } else {
                singletons.addAll(categoryApps)
            }
        }
        if (singletons.isNotEmpty()) {
            normalized.getOrPut(OTHER_CATEGORY) { mutableListOf() }.addAll(singletons)
        }

        result.addAll(
            CaddyCategoryEngine.buildGroups(
                allApps = remainingApps,
                categorizedApps = normalized,
                keyOf = CaddyCategoryEngine::appKey,
                otherTitle = OTHER_CATEGORY,
            ),
        )
        return result
    }

    private fun renderCategories(query: String) {
        categoryGrid.removeAllViews()
        val normalizedQuery = query.trim().lowercase(Locale.ROOT)
        var visibleCount = 0

        categories.forEach { category ->
            val matchingApps = if (normalizedQuery.isEmpty() ||
                category.title.lowercase(Locale.ROOT).contains(normalizedQuery)
            ) {
                category.apps
            } else {
                category.apps.filter { it.title.toString().lowercase(Locale.ROOT).contains(normalizedQuery) }
            }
            if (matchingApps.isEmpty()) return@forEach

            val card = FrameLayout(context)
            CaddyCardRenderer.renderCategoryCard(
                host = card,
                title = category.title,
                apps = matchingApps,
                cardClick = {
                    searchInput.clearFocus()
                    (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                        ?.hideSoftInputFromWindow(searchInput.windowToken, 0)
                    launcher?.let { CaddyCategoryPanel.show(it, category.title, matchingApps) }
                },
                iconBinder = { icon: BubbleTextView, _: AppInfo ->
                    icon.setOnClickListener { view -> ItemClickHandler.INSTANCE.onClick(view) }
                    icon.setOnLongClickListener(null)
                },
                columns = COLUMN_COUNT,
                maxIcons = PREVIEW_ICON_COUNT,
                showTitle = true,
                titleAtBottom = true,
            )
            val params = GridLayout.LayoutParams(
                GridLayout.spec(visibleCount / COLUMN_COUNT, 1f),
                GridLayout.spec(visibleCount % COLUMN_COUNT, 1f),
            ).apply {
                width = 0
                height = dp(CARD_HEIGHT_DP.toFloat())
                setMargins(dp(5f), dp(5f), dp(5f), dp(7f))
            }
            categoryGrid.addView(card, params)
            visibleCount++
        }

        if (visibleCount == 0) {
            val empty = TextView(context).apply {
                text = context.getString(R.string.caddy_app_library_empty)
                setTextColor(CaddyMaterialYou.onSurfaceVariant(context))
                textSize = 15f
                gravity = Gravity.CENTER
                setPadding(dp(24f), dp(36f), dp(24f), dp(36f))
            }
            categoryGrid.addView(
                empty,
                GridLayout.LayoutParams(
                    GridLayout.spec(0, 1f),
                    GridLayout.spec(0, COLUMN_COUNT, 1f),
                ).apply { width = ViewGroup.LayoutParams.MATCH_PARENT },
            )
        }
    }

    private fun blend(base: Int, tint: Int, amount: Float): Int {
        val inverse = 1f - amount.coerceIn(0f, 1f)
        val red = (Color.red(base) * inverse + Color.red(tint) * (1f - inverse)).toInt()
        val green = (Color.green(base) * inverse + Color.green(tint) * (1f - inverse)).toInt()
        val blue = (Color.blue(base) * inverse + Color.blue(tint) * (1f - inverse)).toInt()
        return Color.rgb(red, green, blue)
    }

    private fun roundedSurface(fill: Int, stroke: Int, radius: Float) = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(radius).toFloat()
        setColor(fill)
        setStroke(dp(1f), stroke)
    }

    fun markOpen() {
        mIsOpen = true
    }

    override fun handleClose(animate: Boolean) {
        animate().cancel()
        if (!animate) {
            removeSelf()
            return
        }
        animate().alpha(0f).setDuration(CLOSE_DURATION_MS)
            .withEndAction(::removeSelf)
            .start()
    }

    private fun removeSelf() {
        (parent as? ViewGroup)?.removeView(this)
    }

    override fun onControllerInterceptTouchEvent(ev: MotionEvent): Boolean = false

    override fun isOfType(type: Int): Boolean = type and TYPE_APP_LIBRARY != 0

    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val COLUMN_COUNT = 2
        private const val PREVIEW_ICON_COUNT = 4
        private const val CARD_HEIGHT_DP = 188
        private const val BACKDROP_TINT_ALPHA = 76
        private const val CLOSE_DURATION_MS = 160L
        private const val OPEN_DURATION_MS = 190L
        private const val CUSTOM_CATEGORY_PREFS = "caddy_custom_categories"
        private const val CUSTOM_CATEGORY_KEY = "categories"
        private const val OTHER_CATEGORY = "Other"

        @JvmStatic
        fun show(launcher: Launcher) {
            val existing = AbstractFloatingView.getOpenView<CaddyAppLibraryPage>(
                launcher,
                TYPE_APP_LIBRARY,
            )
            if (existing != null) {
                existing.bind(launcher)
                return
            }

            val page = CaddyAppLibraryPage(launcher)
            page.bind(launcher)
            page.alpha = 0f
            page.markOpen()
            val dragLayer: BaseDragLayer<Launcher> = launcher.dragLayer
            dragLayer.addView(
                page,
                BaseDragLayer.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            page.requestApplyInsets()
            page.animate().alpha(1f).setDuration(OPEN_DURATION_MS).start()
        }
    }
}
