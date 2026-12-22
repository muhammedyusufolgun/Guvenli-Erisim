# Güvenli Erişim v1.3
Kotlin, yerel ebeveyn denetimi. Android 10 ve üzeri hedeflenir. Harici uygulama sunucusu, analiz veya Firebase yoktur. Web filtresi yalnızca DNS sorgularını mevcut ağın DNS sunucularına iletmek için internet iznini kullanır.

## Kurulum
APK'yı yalnızca kendi veya yönetmeye yetkili olduğunuz çocuk cihazına kurun. İlk açılışta iki ayrı şifreyi (en az 6 karakter) belirleyin; yönetici şifresini güvenli bir yerde saklayın. Şifreler farklı rastgele tuzlarla PBKDF2-HMAC-SHA256 kullanılarak saklanır. Beş yanlış denemeden sonra 60 saniye beklenir.

### Standart mod
Sadece isteğe bağlı yerel DNS alan adı filtresi bulunur. Uygulama erişim kilidi veya kaldırma engeli bu modda yoktur. Erişilebilirlik servisi, ekran izleme, üstte gösterim ve kullanım istatistikleri izni bulunmaz.
### Yönetilen cihaz (Device Owner)
Yalnızca ebeveynin yönetimine ayrılmış, uygun şekilde hazırlanmış bir cihazda kullanın. Android Device Owner kurulumu için cihazda mevcut sahip/iş profili/hesap bulunmaması gibi önkoşullar olabilir; yedek almadan cihazı sıfırlamayın. USB hata ayıklama etkin, ADB yetkilendirilmiş test cihazında APK yüklüyken:
```sh
adb shell dpm set-device-owner tr.olgun.guvenlierisim/.ParentAdmin
```
Başarıdan sonra uygulamayı açıp paneli doğrulayın. Kısıtlı paketler resmi Android askıya alma politikasıyla engellenir; Android kendi sistem uyarısını gösterir, uyarı özel şifre ekranı değildir. Kilidi açmak için Güvenli Erişim'i açın. Koruma arka plan sürecine ihtiyaç duymaz.
Cihaz yöneticisi kendiliğinden kaldırılamaz; uygulama ayrıca kendi paketine kaldırma engeli uygular. Başlığa en az 20 saniye basın; ilk ve 20. saniyedeki titreşimden ikincisi hissedilince parmağınızı kaldırın ve ayrı yönetici şifresini girin; **Güvenli kaldırma / yönetimi bırak** seçeneği, askıya alma ve kaldırma politikalarını kaldırmayı dener, ardından Android ayarlarından kaldırabilirsiniz. Android'in kaldırma ekranına özel şifre enjekte edilmez. Cihaz sahibi bırakma API'si eski/deprecated olduğundan üreticiye göre başarısız olabilir; bu durumda cihazın resmi yönetimden çıkarma prosedürü gerekir.
Sistem ayarları, ana ekranlar, varsayılan telefon ve bilinen acil durum paketleri seçilebilir listeden hariç tutulur. Zaman kotası ve fabrika sıfırlamaya karşı koruma bu sürümde yoktur.

## Derleme
JDK 17, Android SDK 35, Gradle 8.9 ile `gradle :app:assembleRelease :app:lintRelease`. Actions yayın tipi APK üretir, hizalar, imzalar ve doğrular; ayrıca emülatörde temiz kurulum dener.
Fiziksel cihazda web filtresi, yönetilen mod, yeniden başlatma, acil arama, ekran döndürme ve kaldırma akışı test edilmelidir.

## Web koruması
Panelden Web filtresini açın ve Android VPN izin ekranını onaylayın. Bilinen sosyal uygulamalara ilişkin kök alanlar otomatik atanır; her uygulamanın Web alanları düğmesiyle ek kök alanlar girilir. Kilit açık ve genel koruma aktifken kök ve alt alanlar DNS düzeyinde engellenir. URL yolunun tamamı kapsanır (örn. youtube.com/shorts). Başka VPN ile aynı anda çalışmaz; cihazın mevcut DNS sunucularına izinli sorgular iletilir, geçmiş tutulmaz, HTTPS çözülmez. Android özel DNS, tarayıcı içi DoH, doğrudan IP, DNS önbelleği, alternatif alan adları ve proxy erişimi engeli aşabilir. Bu sürüm DNS temellidir, tüm tarayıcılarda koşulsuz engel veya VPN kilitlemesi garantisi vermez. Güçlü koruma için yönetilen cihazda onaylı tarayıcı, DNS ayarları ve alternatif tarayıcı/proxy kısıtları ayrı planlanmalıdır. Standart modda VPN kullanıcı tarafından kapatılabilir. Fiziksel cihazda web erişimi ve bağlantı değişimleri test edilmelidir.

## v1.3 kurulum ve güvenlik
Yayın tipi (debuggable olmayan) APK, Android Android 10+ için v3 imzası ve zipalignment kontrolüyle üretilir. Daha önce farklı anahtarla imzalanmış sürüm varsa Android güncellemeyi reddeder. Eski cihaz yönetimi varsa önce uygulamanın yönetici şifresiyle güvenli kaldırma yolunu izleyin, sonra eski uygulamayı kaldırın; ayarlar silinir. Bu işlem yapılmadan farklı imzalı yeni APK yüklenemez. Kurulum Android güvenlik politikaları ve üretici ayarlarına tabidir.
Kalıcı yayın imzası için repo sahibi güvenli biçimde `GUVENLI_KEYSTORE_BASE64` (PKCS12, alias guvenli) ve `GUVENLI_KEYSTORE_PASSWORD` GitHub Actions secret'larını yapılandırmalıdır. Anahtar hiçbir zaman kaynak kod veya herkese açık artifact olarak paylaşılmaz. Secret yoksa iş akışı tek kullanımlık RSA yayın anahtarıyla imzalar; sonraki APK için yeniden temiz kurulum gerekebilir.
Erişilebilirlik servisi ve ilgili izin tamamen kaldırılmıştır. Uygulama askıya alma işlevi sadece Android Device Owner yetkisiyle çalışır. DNS filtresi genel koruma pasifken durdurulur; tekrar etkinleştirme sırasında istenmişse yeniden başlatılır. İzinli DNS sorgularının isteğe bağlı EDNS verileri kaldırılır; engelli sorgular iletilmez. Engelleme yerelde yapılır, geçmiş kaydı veya analiz SDK'sı yoktur. Normal DNS çözümlemesi mevcut ağın DNS sunucusuna sorgu gönderir; mutlak ağ izolasyonu değildir. Bulut yedeği ve cihaz aktarımı kapalıdır. Ekran görüntüsü ve şifre alanlarında otomatik doldurma devre dışıdır.

## Google Play Protect
v1.3 hassas erişilebilirlik servisini kullanmaz. Google Play Protect ve üretici güvenlik kontrollerini açık tutun. Bu değişiklik Google incelemesini veya kurulum onayını garanti etmez. Hatalı sınıflandırma için resmi itiraz: https://support.google.com/work/android/answer/15162069
