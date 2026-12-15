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

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.graphics.ColorUtils
import com.android.launcher3.R
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.util.ComponentKey
import org.json.JSONArray
import org.json.JSONObject

/**
 * Material You category editor for Caddy.
 *
 * The editor is built from Android views instead of a plain [android.app.AlertDialog] so the
 * category name, app search and app list all use the same wallpaper-derived palette as the Caddy
 * cards. It persists the same JSON shape as the drawer loader (`title` plus component keys), so
 * existing categories and this editor stay compatible.
 */
object CaddyCategoryEditor {

    private const val PREFS_NAME = "caddy_custom_categories"
    private const val PREFS_KEY = "categories"

    @JvmStatic
    fun show(context: Context, apps: List<AppInfo>, onCreated: () -> Unit) {
        if (apps.isEmpty()) return

        val palette = Palette(context)
        val available = LinkedHashMap<String, AppInfo>()
        apps.forEach { app ->
            val component = app.componentName ?: return@forEach
            available[ComponentKey(component, app.user).toString()] = app
        }
        if (available.isEmpty()) return

        val selectedKeys = LinkedHashSet<String>()
        val rows = ArrayList<AppRow>()

        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val root = FrameLayout(context).apply {
            setPadding(dp(context, 16f), dp(context, 16f), dp(context, 16f), dp(context, 16f))
        }
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 22f), dp(context, 22f), dp(context, 22f), dp(context, 16f))
            background = rounded(palette.surface, dp(context, 28f), dp(context, 1f), palette.outline)
            elevation = dp(context, 12f).toFloat()
            clipToOutline = false
        }
        root.addView(
            card,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        card.addView(
            text(context, R.string.caddy_create_category, 22f, palette.foreground).apply {
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        card.addView(
            text(context, R.string.caddy_create_category_subtitle, 14f, palette.variant).apply {
                setPadding(0, dp(context, 4f), 0, dp(context, 18f))
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        val nameInput = field(context, palette, R.string.caddy_category_name_hint).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_NEXT
        }
        card.addView(nameInput, fieldParams(context))

        val searchInput = field(context, palette, R.string.caddy_search_apps_hint).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        }
        card.addView(searchInput, fieldParams(context))

        val selectedCount = text(context, 0, 13f, palette.accent).apply {
            setPadding(dp(context, 2f), dp(context, 10f), dp(context, 2f), dp(context, 8f))
        }
        card.addView(
            selectedCount,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(context, 2f), 0, dp(context, 2f))
        }
        available.forEach { (key, app) ->
            val row = createAppRow(context, palette, app) { checked ->
                if (checked) selectedKeys.add(key) else selectedKeys.remove(key)
                selectedCount.text = selectedLabel(context, selectedKeys.size)
            }
            rows.add(AppRow(app.title?.toString().orEmpty(), row))
            list.addView(
                row,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        card.addView(
            ScrollView(context).apply {
                isFillViewport = false
                addView(
                    list,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    ),
                )
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(context, 300f),
            ),
        )

        searchInput.addTextChangedListener(
            object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    val query = s?.toString()?.trim()?.lowercase().orEmpty()
                    rows.forEach { row ->
                        row.view.visibility = if (query.isEmpty() || row.title.lowercase().contains(query)) {
                            View.VISIBLE
                        } else {
                            View.GONE
                        }
                    }
                }

                override fun afterTextChanged(s: android.text.Editable?) = Unit
            },
        )

        val actions = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, dp(context, 14f), 0, 0)
        }
        val cancel = text(context, R.string.caddy_cancel, 15f, palette.accent).apply {
            setPadding(dp(context, 18f), dp(context, 12f), dp(context, 18f), dp(context, 12f))
            isClickable = true
            isFocusable = true
            setOnClickListener { dialog.dismiss() }
        }
        val create = text(context, R.string.caddy_create, 15f, palette.onAccent).apply {
            setPadding(dp(context, 24f), dp(context, 12f), dp(context, 24f), dp(context, 12f))
            background = rounded(palette.accent, dp(context, 24f), 0, Color.TRANSPARENT)
            isClickable = true
            isFocusable = true
        }
        val cancelParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply { marginEnd = dp(context, 6f) }
        actions.addView(cancel, cancelParams)
        actions.addView(
            create,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        card.addView(
            actions,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        create.setOnClickListener {
            val title = nameInput.text.toString().trim()
            if (title.isEmpty() || selectedKeys.isEmpty()) {
                toast(context, R.string.caddy_category_needs_name_and_app)
                return@setOnClickListener
            }
            val existingTitles = existingTitles(context)
            if (CaddyCardIdentity.duplicateOf(existingTitles, title) != null) {
                toast(context, R.string.caddy_category_exists)
                return@setOnClickListener
            }
            if (!save(context, title, selectedKeys)) {
                toast(context, R.string.caddy_category_save_failed)
                return@setOnClickListener
            }
            dialog.dismiss()
            toast(context, R.string.caddy_category_created)
            onCreated()
        }

        selectedCount.text = selectedLabel(context, 0)
        dialog.setContentView(root)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.55f)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        dialog.show()
        dialog.window?.setLayout(
            minOf(
                (context.resources.displayMetrics.widthPixels * 0.94f).toInt(),
                dp(context, 560f),
            ),
            ViewGroup.LayoutParams.WRAP_CONTENT,
        )
        nameInput.requestFocus()
    }

    private fun createAppRow(
        context: Context,
        palette: Palette,
        app: AppInfo,
        onChecked: (Boolean) -> Unit,
    ): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 10f), dp(context, 6f), dp(context, 10f), dp(context, 6f))
            isClickable = true
            isFocusable = true
            background = RippleDrawable(
                ColorStateList.valueOf(ColorUtils.setAlphaComponent(palette.accent, 0x33)),
                null,
                null,
            )
        }
        val icon = ImageView(context).apply {
            setImageDrawable(runCatching { app.bitmap.newIcon(context) }.getOrNull())
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = app.title
        }
        row.addView(
            icon,
            LinearLayout.LayoutParams(dp(context, 42f), dp(context, 42f)).apply {
                marginEnd = dp(context, 12f)
            },
        )
        row.addView(
            text(context, 0, 15f, palette.foreground).apply {
                text = app.title
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        val check = CheckBox(context).apply {
            buttonTintList = ColorStateList.valueOf(palette.accent)
            isClickable = false
            isFocusable = false
        }
        row.addView(
            check,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        row.setOnClickListener { check.isChecked = !check.isChecked }
        check.setOnCheckedChangeListener { _, checked -> onChecked(checked) }
        return row
    }

    private fun field(context: Context, palette: Palette, hintRes: Int): EditText = EditText(context).apply {
        hint = context.getString(hintRes)
        setSingleLine(true)
        textSize = 16f
        setTextColor(palette.foreground)
        setHintTextColor(palette.variant)
        setPadding(dp(context, 16f), dp(context, 12f), dp(context, 16f), dp(context, 12f))
        background = rounded(palette.field, dp(context, 16f), dp(context, 1f), palette.outline)
        isFocusableInTouchMode = true
    }

    private fun fieldParams(context: Context): LinearLayout.LayoutParams = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT,
    ).apply { bottomMargin = dp(context, 10f) }

    private fun text(context: Context, res: Int, size: Float, color: Int): TextView = TextView(context).apply {
        if (res != 0) setText(res)
        textSize = size
        setTextColor(color)
        includeFontPadding = false
    }

    private fun rounded(fill: Int, radius: Int, strokeWidth: Int, stroke: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radius.toFloat()
        setColor(fill)
        if (strokeWidth > 0) setStroke(strokeWidth, stroke)
    }

    private fun selectedLabel(context: Context, count: Int): String = context.resources.getQuantityString(R.plurals.caddy_selected_apps, count, count)

    private fun existingTitles(context: Context): List<String> = runCatching {
        val categories = JSONArray(
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(PREFS_KEY, "[]"),
        )
        (0 until categories.length()).mapNotNull { index ->
            categories.optJSONObject(index)?.optString("title")?.takeIf { it.isNotBlank() }
        }
    }.getOrDefault(emptyList())

    private fun save(context: Context, title: String, selectedKeys: Set<String>): Boolean = runCatching {
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val categories = JSONArray(preferences.getString(PREFS_KEY, "[]"))
        val apps = JSONArray()
        selectedKeys.forEach { apps.put(it) }
        categories.put(JSONObject().put("title", title).put("apps", apps))
        preferences.edit().putString(PREFS_KEY, categories.toString()).commit()
    }.getOrDefault(false)

    private fun toast(context: Context, res: Int) {
        Toast.makeText(context, res, Toast.LENGTH_SHORT).show()
    }

    private fun dp(context: Context, value: Float): Int = Math.round(value * context.resources.displayMetrics.density)

    private data class AppRow(val title: String, val view: View)

    private class Palette(context: Context) {
        val surface = CaddyMaterialYou.surfaceContainer(context)
        val field = CaddyMaterialYou.surface(context)
        val foreground = CaddyMaterialYou.onSurface(context)
        val variant = CaddyMaterialYou.onSurfaceVariant(context)
        val outline = CaddyMaterialYou.outlineVariant(context)
        val accent = CaddyMaterialYou.accent(context)
        val onAccent = if (ColorUtils.calculateLuminance(accent) > 0.5) Color.BLACK else Color.WHITE
    }
}
