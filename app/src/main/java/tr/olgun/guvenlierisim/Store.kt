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
    var locked: Set<String>
        get() = p.getStringSet("locked", emptySet())?.toSet() ?: emptySet()
        set(value) { p.edit().putStringSet("locked", value.toSet()).commit() }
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
    val hasRecovery get() = p.contains("recovery_hash")
    fun newRecoveryCode(): String? {
        val bytes=ByteArray(16).also { SecureRandom().nextBytes(it) }
        val code=bytes.joinToString("") { "%02X".format(it.toInt() and 255) }
        val e=p.edit()
        save(e,"recovery",code)
        return if(e.commit()) code.chunked(4).joinToString("-") else null
    }
    fun recover(code:String, app:String, admin:String):String? {
        if(!valid(app) || !valid(admin) || app==admin) return null
        val normalized=code.replace("-","").replace(" ","").uppercase(java.util.Locale.ROOT)
        if(!verify("recovery",normalized)) return null
        val bytes=ByteArray(16).also { SecureRandom().nextBytes(it) }
        val next=bytes.joinToString("") { "%02X".format(it.toInt() and 255) }
        val e=p.edit()
        save(e,"app",app); save(e,"admin",admin); save(e,"recovery",next)
        return if(e.commit()) next.chunked(4).joinToString("-") else null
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
