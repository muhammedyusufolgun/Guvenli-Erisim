package tr.olgun.guvenlierisim

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.*

class MainActivity : Activity() {
    private lateinit var store: Store
    private lateinit var policy: Policy
    private lateinit var content: LinearLayout
    private val handler = Handler(Looper.getMainLooper())
    private var authenticated = false
    private var blocked = false
    private var stopped = false
    private var downX = 0f
    private var downY = 0f
    private var longFired = false
    private var dialog: AlertDialog? = null
    private val blue = Color.rgb(2,132,199)
    private val ink = Color.rgb(30,41,59)
    private val muted = Color.rgb(100,116,139)
    private val background = Color.rgb(248,250,252)
    private val line = Color.rgb(226,232,240)
    private val longHold = Runnable {
        if (store.ready && !isFinishing && dialog?.isShowing != true) {
            longFired = true
            adminAuth()
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        store = Store(this)
        policy = Policy(this)
        blocked = intent.getBooleanExtra("blocked", false)
        render()
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        blocked = intent.getBooleanExtra("blocked", false)
        authenticated = false
        dialog?.dismiss()
        render()
    }
    override fun onStop() {
        handler.removeCallbacks(longHold)
        dialog?.dismiss()
        authenticated = false
        stopped = true
        super.onStop()
    }
    override fun onResume() {
        super.onResume()
        if (stopped) { stopped = false; render() }
    }
    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                longFired = false; downX = e.x; downY = e.y
                if (store.ready && dialog?.isShowing != true) handler.postDelayed(longHold, 15_000)
            }
            MotionEvent.ACTION_MOVE -> {
                val slop = ViewConfiguration.get(this).scaledTouchSlop
                if (kotlin.math.abs(e.x-downX) > slop || kotlin.math.abs(e.y-downY) > slop) handler.removeCallbacks(longHold)
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_UP -> handler.removeCallbacks(longHold)
        }
        if (longFired && e.actionMasked != MotionEvent.ACTION_DOWN) return true
        return super.dispatchTouchEvent(e)
    }
    private fun dp(n: Int) = (n * resources.displayMetrics.density + .5f).toInt()
    private fun bg(color: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(6).toFloat()
        stroke?.let { setStroke(dp(1), it) }
    }
    private fun vertical() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun text(s: String, size: Int = 14, color: Int = ink, bold: Boolean = false) = TextView(this).apply {
        text = s; textSize = size.toFloat(); setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }
    private fun button(label: String, primary: Boolean = true, action: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; setTextColor(if(primary) Color.WHITE else blue)
        background = bg(if(primary) blue else Color.WHITE, if(primary) null else line)
        minHeight = dp(48); setPadding(dp(9),0,dp(9),0)
        setOnClickListener { action() }
    }
    private fun add(v: View, gap: Int = 10) {
        content.addView(v, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(gap) })
    }
    private fun card() = vertical().apply { background = bg(Color.WHITE,line); setPadding(dp(14),dp(14),dp(14),dp(14)) }
    private fun field(hint: String) = EditText(this).apply {
        this.hint = hint
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        isSingleLine = true
        filters = arrayOf(android.text.InputFilter.LengthFilter(64))
        setTextColor(ink); setHintTextColor(muted)
        setSaveEnabled(false)
    }
    private fun toast(s: String) = Toast.makeText(this,s,Toast.LENGTH_LONG).show()
    private fun base(title: String) {
        val root = vertical().apply { setBackgroundColor(this@MainActivity.background) }
        root.setOnApplyWindowInsetsListener { v, insets ->
            @Suppress("DEPRECATION")
            v.setPadding(insets.systemWindowInsetLeft,insets.systemWindowInsetTop,insets.systemWindowInsetRight,insets.systemWindowInsetBottom)
            insets
        }
        // Android 15 enforces edge-to-edge for target 35.
        if (android.os.Build.VERSION.SDK_INT < 35) root.setOnApplyWindowInsetsListener(null)
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14),dp(12),dp(14),dp(12)); background=bg(Color.WHITE,line)
        }
        header.addView(ImageView(this).apply { setImageResource(tr.olgun.guvenlierisim.R.drawable.ic_shield); contentDescription="Kalkan" }, LinearLayout.LayoutParams(dp(40),dp(40)))
        val titles=vertical().apply { setPadding(dp(8),0,dp(8),0); addView(text("Güvenli Erişim",18,ink,true)); addView(text("Ebeveyn Kontrol Sistemi",11,muted)) }
        header.addView(titles,LinearLayout.LayoutParams(0,-2,1f))
        header.addView(text("OLGUN\nBAŞKANLIĞI",11,blue,true).apply { gravity=Gravity.END })
        root.addView(header)
        val scroll=ScrollView(this).apply { isFillViewport=true }
        content=vertical().apply { setPadding(dp(14),dp(15),dp(14),dp(15)) }
        scroll.addView(content)
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        root.addView(text("Muhammed Yusuf OLGUN",12,muted).apply { gravity=Gravity.CENTER; setPadding(0,dp(8),0,dp(8)) })
        setContentView(root)
        add(text(title,22,ink,true))
    }
    private fun render() {
        if (!store.ready) { setup(); return }
        if (authenticated) panel() else login()
    }
    private fun setup() {
        base("İlk kurulum")
        add(text("İki farklı, en az 6 karakterli şifre belirleyin. Şifreler yalnızca bu cihazda saklanır. Yönetici şifresini güvenli bir yerde saklayın; otomatik kurtarma yoktur.",14,muted))
        val a=field("Uygulama şifresi"); val b=field("Uygulama şifresi (tekrar)")
        val c=field("Kaldırma / yönetici şifresi"); val d=field("Yönetici şifresi (tekrar)")
        val box=card(); listOf(a,b,c,d).forEach { box.addView(it) }; add(box)
        add(button("Kurulumu tamamla") {
            val x=a.text.toString(); val y=c.text.toString()
            if (x!=b.text.toString() || y!=d.text.toString() || !store.setup(x,y)) {
                toast("Şifreler farklı olmalı, en az 6 karakter içermeli ve tekrarları eşleşmeli.")
            } else {
                authenticated=true
                if(policy.owner) policy.protectRemoval()
                panel()
            }
        })
        add(text("Standart mod kaldırmayı engelleyemez. Yönetilen cihaz modunda Android politikaları kullanılır.",13,muted))
    }
    private fun login() {
        base(if(blocked) "Erişim engellendi" else "Ebeveyn girişi")
        val box=card()
        box.addView(text("Uygulama şifresini girin",16,ink,true))
        val pin=field("Şifre"); box.addView(pin); add(box)
        add(button("Yönetim panelini aç") {
            if (store.verify("app",pin.text.toString())) {
                authenticated=true; blocked=false; panel()
            } else { pin.text.clear(); failure("app") }
        })
        add(button("Ana ekrana dön",false) { finish() })
        add(text("Şifre değişiklikleri ve kaldırma ayarları için ekrana kesintisiz 15 saniye basın.",13,muted))
    }
    private fun failure(role: String) {
        val sec=store.waitSeconds(role)
        toast(if (sec>0) "Çok fazla deneme. ${sec} saniye bekleyin." else "Şifre hatalı.")
    }
    private fun serviceEnabled(): Boolean {
        val name=ComponentName(this,GuardService::class.java)
        val value=Settings.Secure.getString(contentResolver,Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        return value.split(':').any { ComponentName.unflattenFromString(it)==name }
    }
    private fun panel() {
        base("Uygulama yönetimi")
        val owner=policy.owner
        val ready=owner || serviceEnabled()
        val status=card()
        status.addView(text(if(owner) "Yönetilen cihaz modu" else "Standart mod",16,blue,true))
        status.addView(text(if(!store.enabled) "Koruma pasif" else if(ready) "Koruma etkin" else "Koruma izni bekleniyor",14,if(ready&&store.enabled) Color.rgb(22,101,52) else muted))
        status.addView(text(if(owner) "Android cihaz politikasıyla uygulamalar askıya alınır." else "Standart modda erişilebilirlik izni gerekir ve kaldırma korunmaz.",13,muted))
        val sw=Switch(this).apply { text="Arka plan koruması"; isChecked=store.enabled }
        status.addView(sw)
        sw.setOnCheckedChangeListener { _, checked ->
            if (checked == store.enabled) return@setOnCheckedChangeListener
            val packages=store.locked
            val changed=mutableListOf<String>()
            var ok=true
            for(pkg in packages) {
                if(policy.suspendPackage(pkg,checked)) changed.add(pkg) else { ok=false; break }
            }
            if(ok) store.enabled=checked
            else { changed.forEach { policy.suspendPackage(it,!checked) }; toast("Bazı uygulamalara politika uygulanamadı.") }
            panel()
        }
        add(status)
        if(!owner && !ready) add(button("Standart koruma iznini aç",false) {
            AlertDialog.Builder(this).setTitle("Erişilebilirlik izni")
                .setMessage("Güvenli Erişim yalnızca ön plandaki uygulamanın paket adını işler; ekran içeriğini veya mesajları okumaz. İzin isteğe bağlıdır ve Android ayarlarından kapatılabilir.")
                .setNegativeButton("Vazgeç",null).setPositiveButton("Ayarlara git") { _,_ -> startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }.show()
        })
        if(owner && !policy.protectRemoval()) add(text("Kaldırma politikası doğrulanamadı.",13,Color.RED))
        add(text("Yüklü uygulamalar",17,ink,true),4)
        add(text("Kilitli = erişim engellenir. Açık = erişime izin verilir.",12,muted))
        val excluded=policy.excluded()
        val apps=packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
            .distinctBy { it.activityInfo.packageName }.filter { it.activityInfo.packageName !in excluded }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase() }
        if(apps.isEmpty()) add(text("Listelenecek uygulama bulunamadı.",14,muted))
        for(info in apps) {
            val pkg=info.activityInfo.packageName
            val row=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL; background=bg(Color.WHITE,line); setPadding(dp(10),dp(8),dp(10),dp(8)) }
            val icon=ImageView(this).apply { setImageDrawable(info.loadIcon(packageManager)) }
            row.addView(icon,LinearLayout.LayoutParams(dp(38),dp(38)))
            val name=vertical().apply { setPadding(dp(10),0,dp(4),0); addView(text(info.loadLabel(packageManager).toString(),15,ink,true)); addView(text(pkg,10,muted)) }
            row.addView(name,LinearLayout.LayoutParams(0,-2,1f))
            val enabled=Switch(this).apply { isChecked=pkg in store.locked; text=if(isChecked) "Kilitli" else "Açık"; contentDescription=info.loadLabel(packageManager).toString()+" erişim kilidi" }
            row.addView(enabled)
            enabled.setOnCheckedChangeListener { _, block ->
                if (block == (pkg in store.locked)) return@setOnCheckedChangeListener
                if (policy.suspendPackage(pkg,block&&store.enabled)) {
                    store.locked=if(block) store.locked+pkg else store.locked-pkg
                    enabled.text=if(block) "Kilitli" else "Açık"
                } else { toast("Android bu uygulamanın kısıtlanmasına izin vermedi."); enabled.isChecked=!block }
            }
            add(row,5)
        }
        add(button("Paneli kilitle",false) { authenticated=false; login() })
    }
    private fun adminAuth() {
        val pin=field("Yönetici şifresi")
        val box=card().apply { addView(pin) }
        val a=AlertDialog.Builder(this).setTitle("Yönetici doğrulaması").setView(box)
            .setNegativeButton("Vazgeç",null).setPositiveButton("Doğrula",null).create()
        dialog=a
        a.setOnShowListener {
            a.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if(store.verify("admin",pin.text.toString())) { a.dismiss(); adminPanel() }
                else { pin.text.clear(); failure("admin") }
            }
        }
        a.show()
    }
    private fun adminPanel() {
        val actions=arrayOf("Uygulama şifresini değiştir","Yönetici / kaldırma şifresini değiştir","Güvenli kaldırma / yönetimi bırak")
        dialog=AlertDialog.Builder(this).setTitle("Gelişmiş yönetici ayarları")
            .setItems(actions) { _,which ->
                when(which) { 0->change("app"); 1->change("admin"); 2->release() }
            }.setNegativeButton("Kapat",null).show()
    }
    private fun change(role: String) {
        val a=field("Yeni şifre"); val b=field("Yeni şifre (tekrar)")
        val box=card().apply { addView(a); addView(b) }
        val d=AlertDialog.Builder(this).setTitle("Şifre değiştir").setView(box)
            .setNegativeButton("Vazgeç",null).setPositiveButton("Kaydet",null).create()
        dialog=d
        d.setOnShowListener { d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if(a.text.toString()==b.text.toString() && store.change(role,a.text.toString())) {
                d.dismiss(); toast("Şifre güncellendi."); authenticated=false; login()
            } else toast("Şifreler eşleşmeli, en az 6 karakter olmalı ve diğer şifreden farklı olmalıdır.")
        } }
        d.show()
    }
    private fun release() {
        dialog=AlertDialog.Builder(this).setTitle("Korumayı kaldır")
            .setMessage("Tüm uygulama kilitleri kaldırılacak. Yönetilen cihazsa cihaz sahipliği sonlandırılacak. Ardından Android ayarlarından uygulamayı kaldırabilirsiniz.")
            .setNegativeButton("Vazgeç",null).setPositiveButton("Yönetimi bırak") { _,_ ->
                if(policy.release(store.locked)) {
                    store.enabled=false; store.locked=emptySet()
                    authenticated=false; login()
                    toast("Koruma kaldırıldı. Android ayarlarından uygulamayı kaldırabilirsiniz.")
                } else toast("Yönetim kaldırılamadı. Cihaz politikası durumunu kontrol edin.")
            }.show()
    }
}
