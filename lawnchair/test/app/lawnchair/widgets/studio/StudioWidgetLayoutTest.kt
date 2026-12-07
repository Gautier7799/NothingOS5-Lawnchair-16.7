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

package app.lawnchair.widgets.studio

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

/**
 * `RemoteViews` inflates a layout through a `LayoutInflater` that only accepts classes annotated
 * with `@RemoteView`. A plain `<View>` used as a spacer passes the layout editor and the build,
 * then crashes on the device with "Class not allowed to be inflated android.view.View".
 *
 * These tests pin the rules for the four Studio layouts. They cannot be inflated on the JVM
 * (`RemoteViews` needs a real `Context` and the launcher's `ColorResources`), so they read the
 * XML instead.
 */
class StudioWidgetLayoutTest {

    private val layouts = listOf("compact", "bar", "square", "wide")

    private fun layout(name: String): String {
        val candidates = listOf(
            File("lawnchair/res/layout/widget_studio_$name.xml"),
            File("res/layout/widget_studio_$name.xml"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("widget_studio_$name.xml not found from ${File(".").absolutePath}")
        return file.readText()
    }

    @Test
    fun layouts_onlyUseClassesRemoteViewsCanInflate() {
        for (name in layouts) {
            val source = layout(name)
            // View and Space are not @RemoteView; FrameLayout is the safe spacer.
            assertThat(source).doesNotContain("<View")
            assertThat(source).doesNotContain("<Space")
            assertThat(source).doesNotContain("<include")
        }
    }

    @Test
    fun layouts_exposeEveryIdTheRendererBinds() {
        val ids = listOf(
            "studio_time",
            "studio_date",
            "studio_temp",
            "studio_condition",
            "studio_battery_bar",
            "studio_battery_text",
        )
        for (name in layouts) {
            val source = layout(name)
            for (id in ids) {
                assertThat(source).contains("@+id/$id")
            }
        }
    }

    @Test
    fun layouts_onlyUseThemeableColors() {
        for (name in layouts) {
            val source = layout(name)
            // A hardcoded platform color would escape the dynamic color remap.
            assertThat(source).doesNotContain("@android:color/")
        }
    }
}
