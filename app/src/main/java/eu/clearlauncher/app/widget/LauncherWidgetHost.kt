package eu.clearlauncher.app.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.ui.geometry.Offset
import kotlin.math.hypot

class LauncherWidgetHost(context: Context) : AppWidgetHost(context, HOST_ID) {
    private val gate = ListeningGate(
        start = { runCatching { startListening() } },
        stop = { runCatching { stopListening() } },
    )

    /**
     * Call from onStart and onStop of every screen showing widgets. The host is shared by
     * all of them, so it keeps listening until the last one stops: there can be two launcher
     * screens (home and a normal app task), and Android starts the new one before it stops
     * the old one. Without this the old one switched updates off for the visible one, and
     * list widgets such as Google Calendar stayed at "Loading…".
     *
     * [screenStarted] returns true if the screen has to make its widget views again, because
     * updates only reach the views made last and another screen made its own since.
     */
    fun screenStarted(screen: Any): Boolean = gate.started(screen)
    fun screenStopped(screen: Any) = gate.stopped(screen)
    fun screenDestroyed(screen: Any) = gate.destroyed(screen)

    override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView =
        LauncherWidgetHostView(context)

    companion object {
        const val HOST_ID = 1024
    }
}

/** Gesture callbacks of a widget, positions in window coordinates. */
interface WidgetGestureListener {
    fun onLongPress(view: LauncherWidgetHostView, window: Offset)
    fun onDragMove(window: Offset)
    fun onDragEnd(window: Offset)
    fun onDragCancel()
}

/**
 * Widget view that detects a long press itself: the widget's own views keep their clicks
 * and scrolling, and after a long press the gesture is taken over for moving the widget.
 */
class LauncherWidgetHostView(context: Context) : AppWidgetHostView(context) {
    var gestureListener: WidgetGestureListener? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var lastWindow = Offset.Zero
    private var takenOver = false
    private val location = IntArray(2)

    private val longPress = Runnable {
        takenOver = true
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        parent?.requestDisallowInterceptTouchEvent(true)
        val now = SystemClock.uptimeMillis()
        val cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0f, 0f, 0)
        super.dispatchTouchEvent(cancel)
        cancel.recycle()
        gestureListener?.onLongPress(this, lastWindow)
    }

    private fun windowPos(ev: MotionEvent): Offset {
        getLocationInWindow(location)
        return Offset(location[0] + ev.x, location[1] + ev.y)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        lastWindow = windowPos(ev)
        if (takenOver) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_MOVE -> gestureListener?.onDragMove(lastWindow)
                MotionEvent.ACTION_UP -> { takenOver = false; gestureListener?.onDragEnd(lastWindow) }
                MotionEvent.ACTION_CANCEL -> { takenOver = false; gestureListener?.onDragCancel() }
            }
            return true
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                if (gestureListener != null) postDelayed(longPress, ViewConfiguration.getLongPressTimeout().toLong())
            }
            MotionEvent.ACTION_MOVE ->
                if (hypot(ev.x - downX, ev.y - downY) > touchSlop) removeCallbacks(longPress)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> removeCallbacks(longPress)
        }
        super.dispatchTouchEvent(ev)
        return true
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(longPress)
        if (takenOver) {
            takenOver = false
            gestureListener?.onDragCancel()
        }
        super.onDetachedFromWindow()
    }
}
