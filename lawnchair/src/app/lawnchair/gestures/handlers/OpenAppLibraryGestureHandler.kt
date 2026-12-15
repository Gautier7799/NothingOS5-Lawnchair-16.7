package app.lawnchair.gestures.handlers

import android.content.Context
import android.content.Intent
import app.lawnchair.LawnchairLauncher
import app.lawnchair.library.AppLibraryActivity

class OpenAppLibraryGestureHandler(context: Context) : GestureHandler(context) {
    override suspend fun onTrigger(launcher: LawnchairLauncher) {
        launcher.startActivity(
            Intent(launcher, AppLibraryActivity::class.java),
        )
    }
}
