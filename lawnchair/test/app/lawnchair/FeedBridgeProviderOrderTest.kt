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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The order a blank feed provider preference resolves in.
 *
 * The reported bug: with neither the Pixel bridge nor lawnfeed installed, no bridge resolved at
 * all, so the feed flag stayed off and swiping to the minus one page did nothing even though the
 * Google app was installed and bound.
 */
class FeedBridgeProviderOrderTest {

    @Test
    fun theOfficialAppIsAlwaysTheLastResort() {
        val order = FeedProviderOrder.packages

        assertEquals(
            "the official Google app must close the list",
            FeedProviderOrder.GOOGLE,
            order.last(),
        )
        assertTrue(
            "the official Google app must be present at all",
            FeedProviderOrder.GOOGLE in order,
        )
    }

    @Test
    fun bridgesKeepWinningOverTheOfficialApp() {
        val order = FeedProviderOrder.packages

        assertTrue(
            "the Pixel bridge must be tried before the official app",
            order.indexOf("com.google.android.apps.nexuslauncher") < order.indexOf(FeedProviderOrder.GOOGLE),
        )
        assertTrue(
            "lawnfeed must be tried before the official app",
            order.indexOf("app.lawnchair.lawnfeed") < order.indexOf(FeedProviderOrder.GOOGLE),
        )
    }

    @Test
    fun everyEntryIsDistinct() {
        val order = FeedProviderOrder.packages

        assertEquals("a duplicated entry would resolve twice", order.size, order.distinct().size)
    }
}
