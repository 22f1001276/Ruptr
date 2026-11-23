package com.ruptr.app.services

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.ruptr.app.ui.theme.RuptrThemeMode
import com.ruptr.app.ui.theme.RuptrThemePreferences

/**
 * An instant full-screen cover shown the moment RUPTR's uninstall prompt is detected.
 *
 * Starting the reflection screen takes Android half a second or more; an accessibility overlay
 * is drawn within a frame or two. It covers the prompt so its OK button cannot be tapped in that
 * gap, lets Back through so the prompt underneath closes, and lifts once the reflection is on
 * screen, or after [MAX_SHOWN_MS] at most, so it can never get stuck.
 */
internal class UninstallShield(private val service: AccessibilityService) {
    private val handler = Handler(Looper.getMainLooper())
    private var view: View? = null
    private val hideRunnable = Runnable { hide() }

    val isShowing: Boolean get() = view != null

    fun show(): Boolean {
        if (view != null) return true
        val windowManager = service.getSystemService(WindowManager::class.java) ?: return false
        val dark = isDark()
        val background = if (dark) 0xFF0E1F22.toInt() else 0xFFEDF2EE.toInt()
        val primary = if (dark) 0xFFE9F1EC.toInt() else 0xFF12332D.toInt()
        val muted = if (dark) 0xFFA3B8B1.toInt() else 0xFF55706A.toInt()
        val cover = buildCover(background, primary, muted)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            // Not focusable, so Back still reaches and closes the prompt underneath.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE,
        ).apply {
            title = "RUPTR uninstall cover"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val added = runCatching { windowManager.addView(cover, params) }.isSuccess
        if (!added) return false
        view = cover
        handler.postDelayed(hideRunnable, MAX_SHOWN_MS)
        return true
    }

    fun hide() {
        handler.removeCallbacks(hideRunnable)
        val shown = view ?: return
        view = null
        runCatching { service.getSystemService(WindowManager::class.java)?.removeView(shown) }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildCover(background: Int, primary: Int, muted: Int): View {
        val context = service
        val title = TextView(context).apply {
            text = "Pause before removing RUPTR"
            setTextColor(primary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        val detail = TextView(context).apply {
            text = "A few quick checks first."
            setTextColor(muted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        }
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(32), 0, dp(32), 0)
            addView(title)
            addView(detail)
        }
        return FrameLayout(context).apply {
            setBackgroundColor(background)
            addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            // Swallow every touch: nothing under the cover, such as the prompt's OK, can be tapped.
            setOnTouchListener { _, _ -> true }
        }
    }

    private fun isDark(): Boolean = when (RuptrThemePreferences.current(service)) {
        RuptrThemeMode.DARK -> true
        RuptrThemeMode.LIGHT -> false
        RuptrThemeMode.SYSTEM -> (service.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    }

    private fun dp(value: Int): Int = (value * service.resources.displayMetrics.density).toInt()

    private companion object {
        const val MAX_SHOWN_MS = 4_000L
    }
}
