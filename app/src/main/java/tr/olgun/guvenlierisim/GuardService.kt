package tr.olgun.guvenlierisim

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.SharedPreferences
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent

class GuardService : AccessibilityService() {
    private var lastBlock = 0L
    private lateinit var store: Store
    private lateinit var policy: Policy
    private val changed = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if(key == null || key in setOf("locked","enabled","app_hash","admin_hash")) refreshFilter()
    }
    private fun refreshFilter() {
        val enabledPackages = if(store.ready && store.enabled && !policy.owner) store.locked - policy.excluded() else emptySet()
        // Never listen to unrelated packages; own package is harmless when there is no target.
        val spec=serviceInfo ?: return
        spec.packageNames=enabledPackages.ifEmpty { setOf(packageName) }.toTypedArray()
        serviceInfo=spec
    }
    override fun onServiceConnected() {
        if(::store.isInitialized) store.unobserve(changed)
        store = Store(this)
        policy = Policy(this)
        store.observe(changed)
        refreshFilter()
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
    override fun onDestroy() {
        if(::store.isInitialized) store.unobserve(changed)
        super.onDestroy()
    }
}
