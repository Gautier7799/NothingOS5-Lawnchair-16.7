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

import android.app.AlertDialog
import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.util.ComponentKey

/**
 * "Create category" dialog: name field, search field, a selected count, one row per app
 * (icon, label, checkbox on the right) and Cancel/Create buttons. The category is persisted
 * in the same `caddy_custom_categories` store that
 * [app.lawnchair.allapps.LawnchairAlphabeticalAppsList] reads.
 */
object CaddyCategoryCreateDialog {

    private const val PREFS = "caddy_custom_categories"
    private const val KEY = "categories"

    private class Row(val app: AppInfo, val view: View, val checkBox: CheckBox)

    fun show(context: Context, apps: List<AppInfo>, onCreated: () -> Unit) {
        val density = context.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }

        val nameField = EditText(context).apply {
            hint = "Category name"
            setSingleLine()
        }
        root.addView(nameField, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val searchField = EditText(context).apply {
            hint = "Search apps"
            setSingleLine()
        }
        root.addView(searchField, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val selectedCount = TextView(context).apply {
            setPadding(dp(4), dp(8), 0, dp(4))
        }
        root.addView(selectedCount)

        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(context).apply { addView(list) }
        root.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, dp(380)))

        val rows = mutableListOf<Row>()

        fun updateCount() {
            val count = rows.count { it.checkBox.isChecked }
            selectedCount.text = "$count apps selected"
        }

        apps.sortedBy { it.title.toString().lowercase() }.forEach { app ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(4), 0, dp(4))
            }
            val icon = ImageView(context).apply {
                setImageDrawable(app.newIcon(context))
            }
            row.addView(icon, LinearLayout.LayoutParams(dp(40), dp(40)))
            val label = TextView(context).apply {
                text = app.title
                setPadding(dp(12), 0, 0, 0)
            }
            row.addView(label, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            val checkBox = CheckBox(context).apply {
                isClickable = false
                isFocusable = false
            }
            row.addView(checkBox)
            row.setOnClickListener { checkBox.isChecked = !checkBox.isChecked }
            checkBox.setOnCheckedChangeListener { _, _ -> updateCount() }
            list.addView(row)
            rows.add(Row(app, row, checkBox))
        }
        updateCount()

        searchField.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    val query = s?.toString()?.trim()?.lowercase().orEmpty()
                    rows.forEach { row ->
                        val title = row.app.title.toString().lowercase()
                        row.view.visibility = if (title.contains(query)) View.VISIBLE else View.GONE
                    }
                }
            },
        )

        val dialog = AlertDialog.Builder(context)
            .setTitle("Create category")
            .setView(root)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Create", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val title = nameField.text.toString().trim()
                val selected = rows.filter { it.checkBox.isChecked }.map { it.app }
                when {
                    title.isEmpty() -> {
                        Toast.makeText(context, "Enter a category name", Toast.LENGTH_SHORT).show()
                    }

                    selected.isEmpty() -> {
                        Toast.makeText(context, "Select at least one app", Toast.LENGTH_SHORT).show()
                    }

                    else -> {
                        save(context, title, selected)
                        onCreated()
                        dialog.dismiss()
                    }
                }
            }
        }
        dialog.show()
    }

    private fun save(context: Context, title: String, apps: List<AppInfo>) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val existing = runCatching {
            org.json.JSONArray(prefs.getString(KEY, "[]") ?: "[]")
        }.getOrElse { org.json.JSONArray() }
        val category = org.json.JSONObject().apply {
            put("title", title)
            put(
                "apps",
                org.json.JSONArray().apply {
                    apps.forEach { app ->
                        app.componentName?.let { put(ComponentKey(it, app.user).toString()) }
                    }
                },
            )
        }
        existing.put(category)
        prefs.edit().putString(KEY, existing.toString()).apply()
    }
}
