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
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.util.ComponentKey

/**
 * "Create Caddy category" dialog: name field, a checkbox per app, and Cancel/Create buttons.
 * The category is persisted in the same `caddy_custom_categories` store that
 * [app.lawnchair.allapps.LawnchairAlphabeticalAppsList] reads.
 */
object CaddyCategoryCreateDialog {

    private const val PREFS = "caddy_custom_categories"
    private const val KEY = "categories"

    fun show(context: Context, apps: List<AppInfo>, onCreated: () -> Unit) {
        val density = context.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }

        val nameField = EditText(context).apply {
            hint = "Category name"
            setSingleLine()
        }
        root.addView(nameField, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val rows = mutableListOf<Pair<AppInfo, CheckBox>>()
        val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        apps.sortedBy { it.title.toString().lowercase() }.forEach { app ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(6), 0, dp(6))
            }
            val checkBox = CheckBox(context).apply {
                isClickable = false
                isFocusable = false
            }
            row.addView(checkBox)
            val label = TextView(context).apply {
                text = app.title
                setPadding(dp(12), 0, 0, 0)
            }
            row.addView(label, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            row.setOnClickListener { checkBox.isChecked = !checkBox.isChecked }
            list.addView(row)
            rows.add(app to checkBox)
        }

        val scroll = ScrollView(context).apply { addView(list) }
        root.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, dp(360)))

        val dialog = AlertDialog.Builder(context)
            .setTitle("Create Caddy category")
            .setView(root)
            .setNegativeButton("ANNULER", null)
            .setPositiveButton("CREATE", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val title = nameField.text.toString().trim()
                val selected = rows.filter { it.second.isChecked }.map { it.first }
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
