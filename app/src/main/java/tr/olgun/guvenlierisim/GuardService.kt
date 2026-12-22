package tr.olgun.guvenlierisim

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent

class GuardService : AccessibilityService() {
    private var lastBlock = 0L
    private lateinit var store: Store
    private lateinit var policy: Policy
    override fun onServiceConnected() {
        store = Store(this)
        policy = Policy(this)
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!::store.isInitialized || event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (!store.ready || !store.enabled || policy.owner || pkg !in store.locked || pkg in policy.excluded()) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastBlock < 700) return
        lastBlock = now
        performGlobalAction(GLOBAL_ACTION_HOME)
        // Explicitly visible parental lock screen; never inspect UI content.
        runCatching {
            startActivity(Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("blocked", true))
        }
    }
    override fun onInterrupt() {}
}
