# Güvenli Erişim v1.5

Android 10+ için tamamen yerel Kotlin ebeveyn kontrol uygulaması. İnternet izni, VPN, erişilebilirlik servisi, kullanım istatistiği, ekran üstü gösterim, reklam, analiz ve harici sunucu yoktur.

## Kurulum ve yetki
Yalnızca ebeveynin yönetimine ayrılmış bir çocuk cihazında, yetkili kurulum yapın. Normal Android uygulaması başka uygulamaları askıya alamaz veya sistem kaldırma işlemini engelleyemez. Android Device Owner kurulumu gerekir. Android Enterprise resmi cihaz hazırlama koşulları geçerlidir; kişisel cihazı yedek almadan sıfırlamayın. Geliştirme emülatöründe cihaz sahibi kurulumunu doğrulamak için:
```
adb shell dpm set-device-owner tr.olgun.guvenlierisim/.ParentAdmin
```
Kurulumdan sonra `adb shell dpm list-owners` ile doğrulayın. Panelde yönetim durumu, kurulum yardımı ve yeniden kontrol düğmesi görünür. Normal cihaz yöneticisi izni yeterli değildir.

Bu komut yalnız uygun hazırlanmış, yetkili geliştirme cihazında kullanılabilir. Google Play Protect açık tutulmalıdır.

## Panel
İki ayrı şifre; en az 6 karakter, birbirinden farklı. Yeşil Paneli Kilitle düğmesi başlığın altında sabittir. Her uygulama için anahtar açıldığında Android DevicePolicyManager.setPackagesSuspended çağrılır ve isPackageSuspended ile doğrulanır. Anahtar yanlış başarı göstermez. Yetki yoksa kapalıdır. Ana ekran, telefon, acil durum ve temel sistem uygulamaları hariçtir. Android'in askıya alınmasına izin vermediği sistem paketleri engellenmez. Askıya alma uygulamanın açılmasını engeller; bütün süreçlerinin hiç çalışmaması garantisi değildir.

Yönetici ayarları, başlığa 20 saniye kesintisiz basılıp ikinci titreşimden sonra parmak kaldırılarak ayrı şifreyle açılır. Bu bilgi normal ekranda gösterilmez. Yönetici koruması yalnız Device Owner modunda Android tarafından uygulanır. Sistem kaldırma ekranına özel şifre enjekte edilmez. Yönetici, uygulama içinden korumayı sonlandırdıktan sonra Android ayarlarından kaldırabilir. Yönetilen cihaz yönetimden çıkarma API'si cihaz/Android sürümüne göre farklı davranabilir.

## Şifre kurtarma
İlk kurulumda tek kullanımlık rastgele 128 bit kurtarma kodu gösterilir; güvenli bir yerde saklanmalıdır. Mevcut kurulumlar yönetici ayarlarından kod oluşturabilir. Kurtarma kodu penceresinde Android paylaşım seçicisi ile WhatsApp gibi bir uygulamaya kullanıcı isteğiyle paylaşılabilir veya PDF olarak telefon ya da Drive gibi seçilen sağlayıcıya kaydedilebilir. PDF ve paylaşılan metin şifrelenmez; yalnız ebeveyne ait güvenli konum seçilmelidir. Ekran görüntüsü koruması devam eder. Kod kullanıldığında her iki şifre değişir ve yeni kod üretilir; uygulama kilitleri ve kaldırma koruması korunur. Şifre ve kod birlikte kaybolursa otomatik şifre sıfırlama yoktur. Her güncellemede şifre sıfırlamak korumayı zayıflatacağından normal güncelleme şifreleri korur. Kalıcı yayın imzası da güncelleme için gereklidir.

## Derleme
JDK 17, SDK 35, Gradle 8.9. Actions yayın tipi APK üretir, v3 imzasını ve izin listesini doğrular. Kalıcı yayın imzası için repo sahibinin `GUVENLI_KEYSTORE_BASE64` (PKCS12, alias guvenli) ve `GUVENLI_KEYSTORE_PASSWORD` GitHub Actions secret'larını güvenli biçimde yapılandırması gerekir. Secret yoksa tek kullanımlık imzalı APK üretilir; farklı sertifikalı sürümün üzerine yüklenemez. Anahtar halka açık paylaşılmaz.
Fiziksel Samsung cihazları ve pil tüketimi ayrıca test edilmelidir.
