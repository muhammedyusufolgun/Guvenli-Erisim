# Güvenli Erişim v1.0
Kotlin, yerel ebeveyn denetimi. Android 10 ve üzeri hedeflenir. İnternet izni, sunucu, analiz veya Firebase yoktur.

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
Cihaz yöneticisi kendiliğinden kaldırılamaz; uygulama ayrıca kendi paketine kaldırma engeli uygular. 15 saniye kesintisiz ekrana basın ve ayrı yönetici şifresini girin; **Güvenli kaldırma / yönetimi bırak** seçeneği, askıya alma ve kaldırma politikalarını kaldırmayı dener, ardından Android ayarlarından kaldırabilirsiniz. Android'in kaldırma ekranına özel şifre enjekte edilmez. Cihaz sahibi bırakma API'si eski/deprecated olduğundan üreticiye göre başarısız olabilir; bu durumda cihazın resmi yönetimden çıkarma prosedürü gerekir.
Sistem ayarları, ana ekranlar, varsayılan telefon ve bilinen acil durum paketleri seçilebilir listeden hariç tutulur. Tarayıcı alan adı filtreleme, zaman kotası, web engelleme ve fabrika sıfırlamaya karşı koruma bu sürümde yoktur.

## Derleme
JDK 17, Android SDK 35, Gradle 8.9 ile `gradle :app:assembleDebug :app:lintDebug`. Actions test APK üretir. Debug imzası çalıştırmalar arasında farklı olabilir; kalıcı dağıtım için ayrı, güvenli bir sürüm imzalama anahtarı oluşturulmalıdır.
Fiziksel cihazda standart ve yönetilen mod, yeniden başlatma, acil arama, ekran döndürme ve kaldırma akışı test edilmelidir.
