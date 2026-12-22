# Güvenli Erişim v1.1
Kotlin, yerel ebeveyn denetimi. Android 10 ve üzeri hedeflenir. Harici uygulama sunucusu, analiz veya Firebase yoktur. Web filtresi yalnızca DNS sorgularını mevcut ağın DNS sunucularına iletmek için internet iznini kullanır.

## Kurulum
APK'yı yalnızca kendi veya yönetmeye yetkili olduğunuz çocuk cihazına kurun. İlk açılışta iki ayrı şifreyi (en az 6 karakter) belirleyin; yönetici şifresini güvenli bir yerde saklayın. Şifreler farklı rastgele tuzlarla PBKDF2-HMAC-SHA256 kullanılarak saklanır. Beş yanlış denemeden sonra 60 saniye beklenir.

### Standart mod
Panelde erişilebilirlik iznini kullanıcı açıkça etkinleştirir. Seçili uygulama ön plana gelirse sistem ana ekrana döner ve Güvenli Erişim şifre panelini açmayı dener. Ekran içeriği okunmaz. Bazı üretici/Android sürümleri arka planda ekran açılmasını engelleyebilir; çoklu pencere ve kısa görüntü sızıntıları mümkündür. İzin devre dışı bırakılabilir veya normal uygulama kaldırılabilir; bu mod kesin güvenlik sınırı değildir.

### Yönetilen cihaz (Device Owner)
Yalnızca ebeveynin yönetimine ayrılmış, uygun şekilde hazırlanmış bir cihazda kullanın. Android Device Owner kurulumu için cihazda mevcut sahip/iş profili/hesap bulunmaması gibi önkoşullar olabilir; yedek almadan cihazı sıfırlamayın. USB hata ayıklama etkin, ADB yetkilendirilmiş test cihazında APK yüklüyken:
```sh
adb shell dpm set-device-owner tr.olgun.guvenlierisim/.ParentAdmin
```
Başarıdan sonra uygulamayı açıp paneli doğrulayın. Kısıtlı paketler resmi Android askıya alma politikasıyla engellenir; Android kendi sistem uyarısını gösterir, uyarı özel şifre ekranı değildir. Kilidi açmak için Güvenli Erişim'i açın. Koruma arka plan sürecine ihtiyaç duymaz.
Cihaz yöneticisi kendiliğinden kaldırılamaz; uygulama ayrıca kendi paketine kaldırma engeli uygular. Başlığa en az 20 saniye basın; ilk ve 20. saniyedeki titreşimden ikincisi hissedilince parmağınızı kaldırın ve ayrı yönetici şifresini girin; **Güvenli kaldırma / yönetimi bırak** seçeneği, askıya alma ve kaldırma politikalarını kaldırmayı dener, ardından Android ayarlarından kaldırabilirsiniz. Android'in kaldırma ekranına özel şifre enjekte edilmez. Cihaz sahibi bırakma API'si eski/deprecated olduğundan üreticiye göre başarısız olabilir; bu durumda cihazın resmi yönetimden çıkarma prosedürü gerekir.
Sistem ayarları, ana ekranlar, varsayılan telefon ve bilinen acil durum paketleri seçilebilir listeden hariç tutulur. Zaman kotası ve fabrika sıfırlamaya karşı koruma bu sürümde yoktur.

## Derleme
JDK 17, Android SDK 35, Gradle 8.9 ile `gradle :app:assembleDebug :app:lintDebug`. Actions test APK üretir. Debug imzası çalıştırmalar arasında farklı olabilir; kalıcı dağıtım için ayrı, güvenli bir sürüm imzalama anahtarı oluşturulmalıdır.
Fiziksel cihazda standart ve yönetilen mod, yeniden başlatma, acil arama, ekran döndürme ve kaldırma akışı test edilmelidir.

## Web koruması
Panelden Web filtresini açın ve Android VPN izin ekranını onaylayın. Bilinen sosyal uygulamalara ilişkin kök alanlar otomatik atanır; her uygulamanın Web alanları düğmesiyle ek kök alanlar girilir. Kilit açık ve genel koruma aktifken kök ve alt alanlar DNS düzeyinde engellenir. URL yolunun tamamı kapsanır (örn. youtube.com/shorts). Başka VPN ile aynı anda çalışmaz; cihazın mevcut DNS sunucularına izinli sorgular iletilir, geçmiş tutulmaz, HTTPS çözülmez. Android özel DNS, tarayıcı içi DoH, doğrudan IP, DNS önbelleği, alternatif alan adları ve proxy erişimi engeli aşabilir. Bu sürüm DNS temellidir, tüm tarayıcılarda koşulsuz engel veya VPN kilitlemesi garantisi vermez. Güçlü koruma için yönetilen cihazda onaylı tarayıcı, DNS ayarları ve alternatif tarayıcı/proxy kısıtları ayrı planlanmalıdır. Standart modda VPN kullanıcı tarafından kapatılabilir. Fiziksel cihazda web erişimi ve bağlantı değişimleri test edilmelidir.
