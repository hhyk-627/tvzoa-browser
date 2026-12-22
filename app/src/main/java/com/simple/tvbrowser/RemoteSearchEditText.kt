package com.simple.tvbrowser

import android.content.Context
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.View
import androidx.appcompat.widget.AppCompatEditText

/** Lock only the app's native focus search during an explicit TV keyboard session. */
class RemoteSearchEditText(context: Context, attrs: AttributeSet?) : AppCompatEditText(context, attrs) {
    internal var remoteInputLocked = false
    internal var onRemoteBack: (() -> Unit)? = null

    override fun focusSearch(direction: Int): View? {
        if (remoteInputLocked && direction in listOf(
                View.FOCUS_UP, View.FOCUS_DOWN, View.FOCUS_LEFT, View.FOCUS_RIGHT)) return this
        return super.focusSearch(direction)
    }

    override fun onKeyPreIme(keyCode: Int, event: KeyEvent): Boolean {
        // Older TV IMEs may not publish visibility insets. Handle only Back, never
        // directional/character keys before the IME has the opportunity to consume them.
        if (remoteInputLocked && keyCode == KeyEvent.KEYCODE_BACK && onRemoteBack != null) {
            if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onRemoteBack?.invoke()
            return true
        }
        return super.onKeyPreIme(keyCode, event)
    }
}
