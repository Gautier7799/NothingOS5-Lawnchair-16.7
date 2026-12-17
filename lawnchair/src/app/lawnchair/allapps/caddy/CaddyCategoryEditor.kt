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
import android.text.TextUtils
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
import app.lawnchair.allapps.categories.CategoryRecord
import app.lawnchair.allapps.categories.CategoryRepositoryProvider
import com.android.launcher3.R
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.util.ComponentKey

/**
 * Material You editor for one user category: create, rename, re-fill or delete.
 *
 * Built from plain views rather than an [android.app.AlertDialog] so the name field, the search
 * field and the app rows share the wallpaper-derived palette the Caddy cards already use. Every
 * write goes through [CategoryRepositoryProvider], which is also what the drawer reads, so a
 * rejected or failed save can never leave the two disagreeing.
 */
object CaddyCategoryEditor {

    /**
     * @param apps every app the user can put in a category.
     * @param category the category being edited, or null to create a new one.
     * @param takenTitles names already shown by automatic categories, which are not stored.
     * @param onChanged run after a successful create, update or delete.
     */
    @JvmStatic
    fun show(
        context: Context,
        apps: List<AppInfo>,
        category: CategoryRecord?,
        takenTitles: List<String>,
        onChanged: () -> Unit,
    ) {
        val available = LinkedHashMap<String, AppInfo>()
        apps.forEach { app ->
            val component = app.componentName ?: return@forEach
            available[ComponentKey(component, app.user).toString()] = app
        }
        if (available.isEmpty()) return

        val repository = CategoryRepositoryProvider.get(context)
        val editing = category != null
        val palette = Palette(context)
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
            text(
                context,
                if (editing) R.string.caddy_editor_edit_title else R.string.caddy_editor_title,
                22f,
                palette.foreground,
            ).apply {
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        card.addView(
            text(
                context,
                if (editing) R.string.caddy_editor_edit_subtitle else R.string.caddy_editor_create_subtitle,
                14f,
                palette.variant,
            ).apply {
                setPadding(0, dp(context, 4f), 0, dp(context, 18f))
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )

        val nameInput = field(context, palette, R.string.caddy_editor_name_hint).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_NEXT
            category?.let { setText(it.title) }
        }
        card.addView(nameInput, fieldParams(context))

        val searchInput = field(context, palette, R.string.caddy_editor_search_hint).apply {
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
            val initiallyChecked = category?.appKeys?.contains(key) == true
            if (initiallyChecked) selectedKeys.add(key)
            val row = createAppRow(context, palette, app, initiallyChecked) { checked ->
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
                        val matches = query.isEmpty() || row.title.lowercase().contains(query)
                        row.view.visibility = if (matches) View.VISIBLE else View.GONE
                    }
                }

                override fun afterTextChanged(s: android.text.Editable?) = Unit
            },
        )

        fun action(labelRes: Int, onClick: () -> Unit): TextView = text(context, labelRes, 15f, palette.accent).apply {
            setPadding(dp(context, 14f), dp(context, 12f), dp(context, 14f), dp(context, 12f))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }

        val actions = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, dp(context, 14f), 0, 0)
        }
        val cancel = text(context, R.string.caddy_editor_cancel, 15f, palette.accent).apply {
            setPadding(dp(context, 18f), dp(context, 12f), dp(context, 18f), dp(context, 12f))
            isClickable = true
            isFocusable = true
            setOnClickListener { dialog.dismiss() }
        }
        actions.addView(
            cancel,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { marginEnd = dp(context, 6f) },
        )
        if (category != null) {
            actions.addView(
                action(R.string.caddy_editor_move_up) {
                    repository.move(category.id, -1)
                    onChanged()
                    dialog.dismiss()
                },
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply { marginEnd = dp(context, 6f) },
            )
            actions.addView(
                action(R.string.caddy_editor_move_down) {
                    repository.move(category.id, 1)
                    onChanged()
                    dialog.dismiss()
                },
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply { marginEnd = dp(context, 6f) },
            )
            actions.addView(
                action(R.string.caddy_editor_delete) {
                    if (repository.remove(category.id)) {
                        dialog.dismiss()
                        toast(context, R.string.caddy_editor_deleted)
                        onChanged()
                    } else {
                        toast(context, R.string.caddy_editor_error_delete)
                    }
                },
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ).apply { marginEnd = dp(context, 6f) },
            )
        }
        val confirm = text(
            context,
            if (editing) R.string.caddy_editor_save else R.string.caddy_editor_create,
            15f,
            palette.onAccent,
        ).apply {
            setPadding(dp(context, 24f), dp(context, 12f), dp(context, 24f), dp(context, 12f))
            background = rounded(palette.accent, dp(context, 24f), 0, Color.TRANSPARENT)
            isClickable = true
            isFocusable = true
        }
        actions.addView(
            confirm,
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

        confirm.setOnClickListener {
            val title = nameInput.text.toString().trim()
            if (title.isEmpty() || selectedKeys.isEmpty()) {
                toast(context, R.string.caddy_editor_error_empty)
                return@setOnClickListener
            }
            // Renaming a category to the name it already has is not a clash, so the category
            // being edited is allowed to keep its own title.
            val clash = repository.duplicateOf(title, takenTitles)
            val ownTitle = category != null && clash != null &&
                clash.equals(category.title, ignoreCase = true)
            if (clash != null && !ownTitle) {
                toast(context, R.string.caddy_editor_error_duplicate)
                return@setOnClickListener
            }
            val saved = if (category == null) {
                repository.add(title, selectedKeys) != null
            } else {
                repository.update(category.id, title, selectedKeys)
            }
            if (!saved) {
                toast(
                    context,
                    if (editing) R.string.caddy_editor_error_update else R.string.caddy_editor_error_save,
                )
                return@setOnClickListener
            }
            dialog.dismiss()
            toast(context, if (editing) R.string.caddy_editor_updated else R.string.caddy_editor_created)
            onChanged()
        }

        selectedCount.text = selectedLabel(context, selectedKeys.size)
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
        CaddyMotion.grow(card)
        nameInput.requestFocus()
    }

    private fun createAppRow(
        context: Context,
        palette: Palette,
        app: AppInfo,
        initiallyChecked: Boolean,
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
                ellipsize = TextUtils.TruncateAt.END
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        val check = CheckBox(context).apply {
            buttonTintList = ColorStateList.valueOf(palette.accent)
            isClickable = false
            isFocusable = false
            isChecked = initiallyChecked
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

    private fun rounded(
        fill: Int,
        radius: Int,
        strokeWidth: Int,
        stroke: Int,
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radius.toFloat()
        setColor(fill)
        if (strokeWidth > 0) setStroke(strokeWidth, stroke)
    }

    private fun selectedLabel(context: Context, count: Int): String = context.getString(R.string.caddy_editor_selected_count, count)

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
