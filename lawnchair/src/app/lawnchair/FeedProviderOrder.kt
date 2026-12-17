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

package app.lawnchair

/**
 * The packages a blank feed provider preference resolves through, in order.
 *
 * Kept free of Android and launcher types so the order can be exercised on the JVM. The official
 * Google app is last so an installed bridge keeps winning, and it is always present so a phone
 * with nothing else still gets a working feed page.
 */
object FeedProviderOrder {

    const val NEXUS = "com.google.android.apps.nexuslauncher"
    const val LAWNFEED = "app.lawnchair.lawnfeed"
    const val GOOGLE = "com.google.android.googlequicksearchbox"
    const val REVANCED_GOOGLE = "app.revanced.android.googlequicksearchbox"

    val packages: List<String> = listOf(NEXUS, LAWNFEED, GOOGLE)
}
