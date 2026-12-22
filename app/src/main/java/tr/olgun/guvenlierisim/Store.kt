package tr.olgun.guvenlierisim

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal class Store(context: Context) {
    private val p = context.getSharedPreferences("parent_control", Context.MODE_PRIVATE)
    val ready get() = p.contains("app_hash") && p.contains("admin_hash")
    var enabled: Boolean
        get() = p.getBoolean("enabled", true)
        set(value) { p.edit().putBoolean("enabled", value).commit() }
    var webWanted:Boolean
        get() = p.getBoolean("web_wanted",false)
        set(value) { p.edit().putBoolean("web_wanted",value).apply() }
    fun observe(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) = p.registerOnSharedPreferenceChangeListener(listener)
    fun unobserve(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) = p.unregisterOnSharedPreferenceChangeListener(listener)
    var locked: Set<String>
        get() = p.getStringSet("locked", emptySet())?.toSet() ?: emptySet()
        set(value) { p.edit().putStringSet("locked", value.toSet()).commit() }
    fun customDomains(pkg:String):Set<String> = p.getStringSet("domains:$pkg",emptySet())?.toSet() ?: emptySet()
    fun setCustomDomains(pkg:String,domains:Set<String>) { p.edit().putStringSet("domains:$pkg",domains).apply() }
    private fun derive(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, 150_000, 256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }
    private fun enc(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun dec(value: String) = Base64.decode(value, Base64.NO_WRAP)
    fun valid(password: String) = password.length in 6..64 && password.isNotBlank()
    private fun save(editor: android.content.SharedPreferences.Editor, role: String, password: String) {
        val salt = ByteArray(32).also { SecureRandom().nextBytes(it) }
        editor.putString("${role}_salt", enc(salt)).putString("${role}_hash", enc(derive(password, salt)))
        editor.remove("${role}_fail").remove("${role}_until")
    }
    fun setup(app: String, admin: String): Boolean {
        if (ready || !valid(app) || !valid(admin) || app == admin) return false
        val e = p.edit()
        save(e, "app", app); save(e, "admin", admin)
        return e.commit()
    }
    private fun matches(role: String, password: String): Boolean {
        val salt = p.getString("${role}_salt", null) ?: return false
        val hash = p.getString("${role}_hash", null) ?: return false
        return valid(password) && MessageDigest.isEqual(derive(password, dec(salt)), dec(hash))
    }
    fun change(role: String, password: String): Boolean {
        if (!valid(password) || matches(if (role == "app") "admin" else "app", password)) return false
        val e = p.edit(); save(e, role, password); return e.commit()
    }
    fun waitSeconds(role: String): Long =
        ((p.getLong("${role}_until", 0) - System.currentTimeMillis() + 999) / 1000).coerceIn(0, 60)
    fun verify(role: String, password: String): Boolean {
        if (waitSeconds(role) > 0) return false
        val e = p.edit()
        if (matches(role, password)) {
            e.remove("${role}_fail").remove("${role}_until").commit()
            return true
        }
        val failures = p.getInt("${role}_fail", 0) + 1
        if (failures >= 5) e.putInt("${role}_fail", 0).putLong("${role}_until", System.currentTimeMillis() + 60_000)
        else e.putInt("${role}_fail", failures)
        e.commit(); return false
    }
}
