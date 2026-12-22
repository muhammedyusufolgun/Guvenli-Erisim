package tr.olgun.guvenlierisim

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.*

class MainActivity : Activity() {
    private lateinit var store: Store
    private lateinit var policy: Policy
    private lateinit var content: LinearLayout
    private val handler = Handler(Looper.getMainLooper())
    private var authenticated = false
    private var stopped = false
    private var holdReady = false
    private var holding = false
    private var dialog: AlertDialog? = null
    // Plaintext recovery code is held only in memory while this explicit export flow is active.
    private var pendingRecoveryCode: String? = null
    private var recoveryExternal = false
    private val shareRequest = 701
    private val pdfRequest = 702
    private val blue = Color.rgb(2,132,199)
    private val ink = Color.rgb(30,41,59)
    private val muted = Color.rgb(100,116,139)
    private val background = Color.rgb(248,250,252)
    private val line = Color.rgb(226,232,240)
    @Suppress("DEPRECATION")
    private fun pulse() {
        val vibrator = if (android.os.Build.VERSION.SDK_INT >= 31)
            getSystemService(android.os.VibratorManager::class.java)?.defaultVibrator
        else getSystemService(android.os.Vibrator::class.java)
        vibrator?.vibrate(android.os.VibrationEffect.createOneShot(90, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
    }
    private val longHold = Runnable {
        if (holding && store.ready && !isFinishing && dialog?.isShowing != true) {
            holdReady = true
            pulse()
        }
    }
    private fun cancelHold() {
        handler.removeCallbacks(longHold)
        holding = false; holdReady = false
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        store = Store(this)
        policy = Policy(this)
        if(policy.owner) policy.protectRemoval()
        render()
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingRecoveryCode = null
        recoveryExternal = false
        authenticated = false
        dialog?.dismiss()
        render()
    }
    override fun onStop() {
        cancelHold()
        dialog?.dismiss()
        if (!recoveryExternal) pendingRecoveryCode = null
        authenticated = false
        stopped = true
        super.onStop()
    }
    override fun onResume() {
        super.onResume()
        if (stopped) {
            stopped = false
            if (policy.owner) policy.protectRemoval()
            render()
        }
        if (!recoveryExternal && pendingRecoveryCode != null && dialog?.isShowing != true)
            pendingRecoveryCode?.let { showRecoveryCode(it) }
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
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
    }
    private fun toast(s: String) = Toast.makeText(this,s,Toast.LENGTH_LONG).show()
    private fun base(title: String) {
        val root = vertical().apply { setBackgroundColor(this@MainActivity.background) }
        root.setOnApplyWindowInsetsListener { v, insets ->
            if(android.os.Build.VERSION.SDK_INT>=30) {
                val bars=insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom)
            }
            insets
        }
        // Android 15 enforces edge-to-edge for target 35.
        if (android.os.Build.VERSION.SDK_INT < 35) root.setOnApplyWindowInsetsListener(null)
        val header = vertical().apply {
            gravity = Gravity.CENTER
            setPadding(dp(12),dp(4),dp(12),dp(4))
            background = GradientDrawable().apply {
                setColor(Color.rgb(15,15,15)); cornerRadius = dp(16).toFloat()
            }
            addView(text("Güvenli Erişim",17,Color.WHITE,true).apply { gravity=Gravity.CENTER; includeFontPadding=false })
            addView(text("Ebeveyn Kontrol Sistemi",10,Color.rgb(203,213,225)).apply { gravity=Gravity.CENTER; includeFontPadding=false })
            contentDescription = "Güvenli Erişim başlığı"
            isClickable = true
            setOnTouchListener { v, e ->
                when(e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        if(store.ready && dialog?.isShowing != true) {
                            cancelHold(); holding=true; pulse(); handler.postDelayed(longHold,20_000)
                        }
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if(e.x<0 || e.y<0 || e.x>v.width || e.y>v.height) cancelHold()
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        val open=holding && holdReady
                        cancelHold()
                        if(open) adminAuth()
                        true
                    }
                    MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> { cancelHold(); true }
                    else -> true
                }
            }
        }
        root.addView(header,LinearLayout.LayoutParams(-1,-2).apply { setMargins(dp(12),dp(3),dp(12),dp(3)) })
        if(authenticated && title=="Uygulama yönetimi") {
            val lock=button("Paneli Kilitle") { authenticated=false; login() }.apply {
                background=bg(Color.rgb(22,163,74)); setTextColor(Color.WHITE)
            }
            root.addView(lock,LinearLayout.LayoutParams(-1,dp(42)).apply { setMargins(dp(12),dp(2),dp(12),dp(3)) })
        }
        val scroll=ScrollView(this).apply { isFillViewport=true }
        content=vertical().apply { setPadding(dp(14),dp(15),dp(14),dp(15)) }
        scroll.addView(content)
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        root.addView(text("Muhammed Yusuf OLGUN",12,Color.rgb(156,163,175)).apply { gravity=Gravity.CENTER; setPadding(0,dp(8),0,dp(8)) })
        setContentView(root)
        add(text(title,22,ink,true))
    }
    private fun render() {
        if (!store.ready) { setup(); return }
        if (authenticated) panel() else login()
    }
    private fun setup() {
        base("İlk kurulum")
        add(text("İki farklı, en az 6 karakterli şifre belirleyin. Şifreler yalnızca bu cihazda saklanır. Kurulum sonunda kişisel kurtarma kodu oluşturulur.",14,muted))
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
                store.newRecoveryCode()?.let { showRecoveryCode(it) }
            }
        })
        if(!policy.owner) add(button("Cihaz yönetimi kurulumu",false) { enrollmentHelp() })
    }
    private fun login() {
        base("Ebeveyn girişi")
        val box=card()
        box.addView(text("Uygulama şifresini girin",16,ink,true))
        val pin=field("Şifre"); box.addView(pin); add(box)
        add(button("Yönetim panelini aç") {
            if (store.verify("app",pin.text.toString())) {
                authenticated=true; panel()
            } else { pin.text.clear(); failure("app") }
        })
        add(button("Ana ekrana dön",false) { finish() })
    }
    private fun failure(role: String) {
        val sec=store.waitSeconds(role)
        toast(if (sec>0) "Çok fazla deneme. ${sec} saniye bekleyin." else "Şifre hatalı.")
    }
    private fun panel() {
        base("Uygulama yönetimi")
        val owner=policy.owner
        val failed=if(owner) store.locked.filterNot { policy.suspendPackage(it,true) } else emptyList()
        if(!owner) {
            val status = card()
            status.addView(text("Cihaz yönetimi: Yetki yok",15,Color.rgb(185,28,28),true))
            status.addView(text("Android, yetki verilene kadar uygulamaları engellemeye ve kaldırmayı önlemeye izin vermez.",13,muted))
            status.addView(button("Cihaz yönetimi kurulumu",false) { enrollmentHelp() })
            status.addView(button("Yetkiyi yeniden kontrol et",false) { panel() })
            add(status)
        } else if(!policy.protectRemoval()) add(text("Kaldırma koruması doğrulanamadı.",13,Color.RED))
        else add(text("Cihaz yönetimi ve kaldırma koruması etkin",13,Color.rgb(21,128,61),true))
        if(failed.isNotEmpty()) add(text("Kısıtlanamayan: "+failed.joinToString(", "),12,Color.RED))
        add(text("Yüklü uygulamalar",17,ink,true),4)
        val excluded=policy.excluded()
        val launchable=packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
            .map { it.activityInfo.packageName }.toSet()
        // Keep suspended selections visible even if a launcher stops returning them.
        val apps=(launchable+store.locked).filterNot { it in excluded }.mapNotNull { pkg ->
            runCatching { packageManager.getApplicationInfo(pkg,0) }.getOrNull()
        }.sortedBy { it.loadLabel(packageManager).toString().lowercase() }
        if(apps.isEmpty()) add(text("Listelenecek uygulama bulunamadı.",14,muted))
        for(info in apps) {
            val pkg=info.packageName
            val row=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL; background=bg(Color.WHITE,line); setPadding(dp(10),dp(8),dp(10),dp(8)) }
            val icon=ImageView(this).apply { setImageDrawable(info.loadIcon(packageManager)) }
            row.addView(icon,LinearLayout.LayoutParams(dp(38),dp(38)))
            val name=vertical().apply { setPadding(dp(10),0,dp(4),0); addView(text(info.loadLabel(packageManager).toString(),15,ink,true)); addView(text(pkg,10,muted)) }
            row.addView(name,LinearLayout.LayoutParams(0,-2,1f))
            val actual=policy.suspended(pkg)
            val toggle=Switch(this).apply {
                isChecked=actual==true
                isEnabled=owner && actual!=null
                text=if(actual==true) "Kısıtlı" else "Açık"
                contentDescription=info.loadLabel(packageManager).toString()+" erişim kısıtlaması"
            }
            row.addView(toggle)
            var changing=false
            toggle.setOnCheckedChangeListener { _, block ->
                if(changing) return@setOnCheckedChangeListener
                val confirmed=policy.suspendPackage(pkg,block)
                val current=policy.suspended(pkg)
                if(confirmed && current==block) store.locked=if(block) store.locked+pkg else store.locked-pkg
                else toast("Android kısıtlamayı doğrulamadı. Cihaz yönetimi durumunu kontrol edin.")
                changing=true
                toggle.isChecked=current==true
                toggle.text=if(current==true) "Kısıtlı" else "Açık"
                changing=false
            }
            add(row,5)
        }
    }
    private fun enrollmentHelp() {
        val message = "Bu uygulama tam cihaz yönetimi (Device Owner) gerektirir. Normal cihaz yöneticisi izni yeterli değildir.\n\n" +
            "Yalnızca yönetmeye yetkili olduğunuz, çocuk kullanımına ayrılmış uygun cihazda kurulum yapın. Android'in geliştirme kurulumu için cihazda hesap, iş profili veya başka kullanıcı olmamalıdır. Mevcut verileri yedeklemeden cihazı sıfırlamayın.\n\n" +
            "Bilgisayarda Android SDK Platform-Tools ve cihazda USB hata ayıklama ile bağlantı kurun. Terminalde:\n\n" +
            "adb devices\nadb shell dpm set-device-owner tr.olgun.guvenlierisim/.ParentAdmin\nadb shell dpm list-owners\n\n" +
            "Android yetkiyi reddederse kısıtlamalar etkinleşmez. Play Protect'i kapatmayın. İşlem tamamlanınca panele dönüp yetkiyi yeniden kontrol edin."
        dialog = AlertDialog.Builder(this).setTitle("Android cihaz yönetimi").setMessage(message)
            .setPositiveButton("Tamam",null).show()
    }
    private fun showRecoveryCode(code:String) {
        pendingRecoveryCode = code
        val box = card()
        box.addView(text(code,18,ink,true).apply { gravity = Gravity.CENTER; setPadding(0,dp(12),0,dp(12)) })
        box.addView(text("Bu kod iki şifreyi de sıfırlayabilir. Yalnızca kendinize ait güvenli bir yerde saklayın. Paylaşılan metin ve PDF şifrelenmez.",14,muted))
        box.addView(button("Paylaş (WhatsApp vb.)",false) {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "Güvenli Erişim – Kişisel kurtarma kodu: " + code + "\nGizli tutun.")
            }
            launchRecoveryExport(Intent.createChooser(send,"Kurtarma kodunu paylaş"),shareRequest)
        })
        box.addView(button("PDF olarak kaydet (Telefon / Drive)",false) {
            val create = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/pdf"
                putExtra(Intent.EXTRA_TITLE,"Guvenli-Erisim-Kurtarma.pdf")
            }
            launchRecoveryExport(create,pdfRequest)
        })
        val d = AlertDialog.Builder(this).setTitle("Kişisel kurtarma kodu").setView(box)
            .setCancelable(false).setPositiveButton("Kaydettim") { _,_ -> pendingRecoveryCode = null }.create()
        dialog = d
        d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        d.show()
        d.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
    @Suppress("DEPRECATION")
    private fun launchRecoveryExport(intent: Intent, request: Int) {
        recoveryExternal = true
        try {
            startActivityForResult(intent,request)
        } catch (_: Exception) {
            recoveryExternal = false
            toast("Bu işlem için uygun bir uygulama bulunamadı.")
        }
    }
    @Deprecated("Activity result API for platform Activity")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode != shareRequest && requestCode != pdfRequest) return
        recoveryExternal = false
        if (requestCode == pdfRequest && resultCode == RESULT_OK) {
            val uri = data?.data
            val code = pendingRecoveryCode
            if (uri != null && code != null) {
                toast(if (writeRecoveryPdf(uri,code)) "Kurtarma kodu PDF olarak kaydedildi." else "PDF kaydedilemedi. Tekrar deneyin.")
            } else toast("Kurtarma kodu oturumu sona erdi. Yönetici doğrulamasıyla yeni kod oluşturabilirsiniz.")
        }
    }
    private fun writeRecoveryPdf(uri: Uri, code: String): Boolean = runCatching {
        val doc = PdfDocument()
        try {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(595,842,1).create())
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 20f; typeface = Typeface.DEFAULT_BOLD }
            page.canvas.drawText("Güvenli Erişim",40f,65f,paint)
            paint.textSize = 15f
            page.canvas.drawText("Kişisel kurtarma kodu",40f,110f,paint)
            paint.textSize = 19f
            paint.typeface = Typeface.MONOSPACE
            page.canvas.drawText(code,40f,155f,paint)
            paint.typeface = Typeface.DEFAULT
            paint.textSize = 12f
            page.canvas.drawText("Bu kod iki şifreyi de sıfırlayabilir. Gizli saklayın.",40f,205f,paint)
            page.canvas.drawText("Kullanıldığında veya yeniden oluşturulduğunda geçersiz olur.",40f,225f,paint)
            doc.finishPage(page)
            requireNotNull(contentResolver.openOutputStream(uri,"w")).use { doc.writeTo(it) }
        } finally { doc.close() }
    }.isSuccess
    private fun recoverPasswords() {
        val code=field("Kurtarma kodu")
        val app=field("Yeni uygulama şifresi"); val app2=field("Uygulama şifresi (tekrar)")
        val admin=field("Yeni yönetici şifresi"); val admin2=field("Yönetici şifresi (tekrar)")
        val box=card().apply { listOf(code,app,app2,admin,admin2).forEach { addView(it) } }
        val d=AlertDialog.Builder(this).setTitle("Şifre kurtarma").setView(box)
            .setNegativeButton("Vazgeç",null).setPositiveButton("Sıfırla",null).create()
        dialog=d
        d.setOnShowListener { d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val a=app.text.toString(); val b=admin.text.toString()
            if(a!=app2.text.toString() || b!=admin2.text.toString() || !store.valid(a) || !store.valid(b) || a==b) {
                toast("Farklı ve eşleşen en az 6 karakterli şifreler girin."); return@setOnClickListener
            }
            val next=store.recover(code.text.toString(),a,b)
            if(next==null) { code.text.clear(); failure("recovery") }
            else { d.dismiss(); authenticated=false; login(); showRecoveryCode(next) }
        } }
        d.show()
    }
    private fun adminAuth() {
        val pin=field("Yönetici şifresi")
        val box=card().apply { addView(pin) }
        val a=AlertDialog.Builder(this).setTitle("Yönetici doğrulaması").setView(box)
            .setNegativeButton("Vazgeç",null).setNeutralButton("Kurtarma kodu") { _,_ ->
                if(store.hasRecovery) recoverPasswords() else toast("Daha önce kurtarma kodu oluşturulmamış.")
            }.setPositiveButton("Doğrula",null).create()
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
        val actions=arrayOf("Uygulama şifresini değiştir","Yönetici / kaldırma şifresini değiştir","Güvenli kaldırma / yönetimi bırak","Yeni kurtarma kodu oluştur")
        dialog=AlertDialog.Builder(this).setTitle("Gelişmiş yönetici ayarları")
            .setItems(actions) { _,which ->
                when(which) { 0->change("app"); 1->change("admin"); 2->release(); 3->store.newRecoveryCode()?.let { showRecoveryCode(it) } }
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
                    store.locked=emptySet()
                    authenticated=false; login()
                    toast("Koruma kaldırıldı. Android ayarlarından uygulamayı kaldırabilirsiniz.")
                } else toast("Yönetim kaldırılamadı. Cihaz politikası durumunu kontrol edin.")
            }.show()
    }
}
