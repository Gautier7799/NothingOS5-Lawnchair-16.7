package app.lawnchair.gestures

import android.graphics.PointF
import android.view.MotionEvent
import android.view.ViewConfiguration
import app.lawnchair.LawnchairLauncher
import app.lawnchair.allapps.caddy.CaddyAppLibraryPage
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.LauncherState
import com.android.launcher3.Utilities
import com.android.launcher3.touch.BothAxesSwipeDetector
import com.android.launcher3.util.TouchController
import kotlin.math.absoluteValue

/**
 * Opens the App Library with a deliberate inward swipe that starts at the right screen edge.
 * The narrow edge zone avoids stealing ordinary horizontal workspace and dock gestures.
 */
class RightEdgeAppLibraryTouchController(
    private val launcher: LawnchairLauncher,
) : TouchController,
    BothAxesSwipeDetector.Listener {

    private val detector = BothAxesSwipeDetector(launcher, this)
    private val edgeWidth = (28f * launcher.resources.displayMetrics.density).toInt()
    private val touchSlop = ViewConfiguration.get(launcher).scaledTouchSlop
    private var noIntercept = false
    private var triggered = false
    private var downX = 0f
    private var downY = 0f
    private var previousTime = 0L
    private var velocityX = 0f

    override fun onControllerInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            noIntercept = !canStart(ev)
            triggered = false
            downX = ev.x
            downY = ev.y
            previousTime = ev.eventTime
            velocityX = 0f
            if (!noIntercept) {
                detector.setDetectableScrollConditions(BothAxesSwipeDetector.DIRECTION_LEFT, false)
            }
        }
        if (noIntercept) return false
        onControllerTouchEvent(ev)
        return detector.isDraggingOrSettling
    }

    override fun onControllerTouchEvent(ev: MotionEvent): Boolean {
        if (!noIntercept) detector.onTouchEvent(ev)
        return !noIntercept
    }

    private fun canStart(ev: MotionEvent): Boolean {
        val width = launcher.resources.displayMetrics.widthPixels
        return (ev.edgeFlags and Utilities.EDGE_NAV_BAR) == 0 &&
            ev.x >= width - edgeWidth &&
            AbstractFloatingView.getTopOpenView(launcher) == null &&
            launcher.isInState(LauncherState.NORMAL)
    }

    override fun onDragStart(start: Boolean) {
        triggered = false
    }

    override fun onDrag(displacement: PointF, motionEvent: MotionEvent): Boolean {
        if (triggered) return true
        val deltaTime = (motionEvent.eventTime - previousTime).coerceAtLeast(1L)
        val instantaneous = (motionEvent.x - downX) / deltaTime
        velocityX = if (velocityX == 0f) instantaneous else velocityX * 0.65f + instantaneous * 0.35f
        previousTime = motionEvent.eventTime
        downX = motionEvent.x
        downY = motionEvent.y

        val horizontalTravel = -displacement.x
        val verticalTravel = displacement.y.absoluteValue
        if (horizontalTravel > touchSlop * 2 && horizontalTravel > verticalTravel * 1.25f &&
            (velocityX < -1.0f || horizontalTravel > touchSlop * 5)
        ) {
            triggered = true
            CaddyAppLibraryPage.show(launcher)
        }
        return true
    }

    override fun onDragEnd(velocity: PointF) {
        detector.finishedScrolling()
    }
}
