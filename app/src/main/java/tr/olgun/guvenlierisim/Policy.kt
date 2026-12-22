package tr.olgun.guvenlierisim

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telecom.TelecomManager

class ParentAdmin : DeviceAdminReceiver() {
    override fun onEnabled(context:Context,intent:Intent) {
        super.onEnabled(context,intent)
        val policy=Policy(context)
        if(policy.owner) policy.protectRemoval()
    }
}

internal class Policy(private val ctx: Context) {
    private val dpm = requireNotNull(ctx.getSystemService(DevicePolicyManager::class.java))
    private val admin = ComponentName(ctx, ParentAdmin::class.java)
    val owner get() = dpm.isDeviceOwnerApp(ctx.packageName)
    fun excluded(): Set<String> {
        val pm = ctx.packageManager
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return buildSet {
            add(ctx.packageName)
            add("android")
            add("com.android.settings")
            add("com.android.systemui")
            add("com.android.phone")
            add("com.android.server.telecom")
            add("com.android.emergency")
            add("com.android.dialer")
            add("com.samsung.android.dialer")
            add("com.samsung.android.emergency")
            addAll(pm.queryIntentActivities(home, 0).map { it.activityInfo.packageName })
            ctx.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let { add(it) }
        }
    }
    fun suspended(pkg:String):Boolean? = if(!owner) null else runCatching {
        dpm.isPackageSuspended(admin,pkg)
    }.getOrNull()
    fun suspendPackage(pkg: String, block: Boolean): Boolean {
        if (!owner) return false
        if (block && pkg in excluded()) return false
        return runCatching {
            val failed=dpm.setPackagesSuspended(admin, arrayOf(pkg), block)
            failed.isEmpty() && dpm.isPackageSuspended(admin,pkg)==block
        }.getOrDefault(false)
    }
    fun removalProtected():Boolean = owner && runCatching {
        dpm.isUninstallBlocked(admin,ctx.packageName)
    }.getOrDefault(false)
    fun protectRemoval(): Boolean = owner && runCatching {
        dpm.setUninstallBlocked(admin, ctx.packageName, true)
        removalProtected()
    }.getOrDefault(false)
    @Suppress("DEPRECATION")
    fun release(packages: Set<String>): Boolean {
        if (!owner) return true
        // Removed packages no longer have a suspension to clear.
        val present = packages.filter { pkg ->
            try { ctx.packageManager.getPackageInfo(pkg, 0); true }
            catch (_: PackageManager.NameNotFoundException) { false }
        }
        if (present.any { !suspendPackage(it, false) }) return false
        return runCatching {
            dpm.setUninstallBlocked(admin, ctx.packageName, false)
            dpm.clearDeviceOwnerApp(ctx.packageName)
            !owner
        }.getOrDefault(false).also { ok -> if(!ok && owner) protectRemoval() }
    }
}
