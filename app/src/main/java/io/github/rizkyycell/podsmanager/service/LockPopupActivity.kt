package io.github.rizkyycell.podsmanager.service

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.PopupPosition
import io.github.rizkyycell.podsmanager.data.Prefs

class LockPopupActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
        val settings = Prefs.settings.value
        val card = PopupCard(this, PodsRepository.state.value, settings) { finish() }
        val side = (14 * resources.displayMetrics.density).toInt()
        val place = when (settings.popupPosition) {
            PopupPosition.TOP -> Gravity.TOP
            PopupPosition.CENTER -> Gravity.CENTER
            PopupPosition.BOTTOM -> Gravity.BOTTOM
        }
        val root = FrameLayout(this).apply {
            setPadding(side, side * 5, side, side * 5)
            addView(
                card,
                FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, place),
            )
            setOnClickListener { finish() }
        }
        setContentView(root)
        card.start()
        val seconds = settings.popupSeconds.takeIf { it > 0 } ?: 10
        handler.postDelayed({ finish() }, seconds * 1_000L)
    }

    override fun onStop() {
        super.onStop()
        finish()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
