# İstanbul Trafik

**İstanbul'un Anadolu ve Avrupa yakası trafik yoğunluğunu Android Auto ekranında gösteren, önümüzdeki 3 saati tahmin eden uygulama.**

*An Android Auto app that shows live traffic density for Istanbul's Asian and European sides, with a three-hour forecast and comparisons against a typical day. Data: Istanbul Metropolitan Municipality (İBB) open traffic index.*

![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![Android Auto](https://img.shields.io/badge/Android%20Auto-Car%20App%20Library%201.7-3DDC84?logo=android&logoColor=white)
![minSdk](https://img.shields.io/badge/minSdk-29-blue)
![License](https://img.shields.io/badge/license-MIT-lightgrey)

<p align="center">
  <img src="docs/screenshots/car-now.png" width="70%" alt="Araç ekranı: anlık durum, saat ve grafik">
</p>

<p align="center">
  <a href="https://github.com/cafercan/IstanbulTrafik/releases/latest"><b>⬇ APK (telefon ve emülatör için)</b></a> · <a href="#araçta-kullanmak-google-play-dahili-test"><b>Araçta kullanmak için kurulum</b></a>
</p>

## Özellikler

**Araç ekranı (Android Auto)**

Yazı paneli yok: ekranın tamamı mobil uygulamadaki gibi grafik ve renkli kartlardan oluşur. **Saat ve tarih** her görünümde büyük yazılır. Yola çıkmadan önce ve ışıklarda tek bakışta okunacak şekilde tasarlandı. Sağ üstteki düğmelerle (gizlendiyse ekrana dokununca gelir) üç görünüm arasında geçilir:

- **Şimdi:** Anadolu ve Avrupa yakası yüzdeleri seviye renginde, son 15 dakikanın eğilimi, son 3 saat + 3 saatlik tahmin grafiği.
- **Tahmin:** mobil uygulamadaki renkli tahmin tablosu (30 dk / 1 saat / 2 saat × Genel / Anadolu / Avrupa), çıkış önerisi şeridi ("22:00 sonrası Orta" gibi) ve tahmin grafiği.
- **İstatistik:** "Bu saatte" karşılaştırma çubukları (Bugün / Normal / Dün / Geçen hafta, bugünle farkları), bugünün zirvesi ve bugünü normal günle karşılaştıran 24 saatlik grafik.
- Görünüm her dakika başında kendiliğinden yenilenir.

**Telefon**

Aynı bilgiler tek kaydırılabilir sayfada, yazı yerine görsel kartlarla:

- Büyük yaka göstergeleri ve son 4 saat + tahmin grafiği.
- **Tahmin tablosu:** 30 dk / 1 saat / 2 saat × Genel / Anadolu / Avrupa, her hücre seviye renginde. Altında renkli çıkış önerisi.
- **Bu saatte karşılaştırma:** Bugün, Normal, Dün ve Geçen hafta aynı ölçekte çubuklarla, bugünle farklarıyla. Bugünün zirvesi kartı.
- 24 saatlik günlük grafik. Saat çizgileri saatte bir.
- **Son 15 gün:** ana sayfanın altındaki düğmeyle açılan ekranda her gün için ayrı bir 24 saatlik grafik, en yeni gün üstte. Her grafikte o günün zirvesi ve o haftanın gününe ait normal çizgisi görünür. Genel endeks İBB'nin 8 haftalık geçmişinden geldiği için kurulumdan önceki günler de dolu olur. Bir güne dokununca yakınlaştırılabilir tam ekran grafik açılır.
- **Yakınlaştırılabilir grafik:** grafiğe dokununca tam ekran, yatay açılır; sağ üstteki ✕ ile kapanır. İki parmakla zaman ekseni yakınlaşır (15 dakikalık etiketlere kadar), tek parmakla kaydırılır, çift dokunuşla başa döner. Grafik her harekette yeniden çizildiği için yazılar keskin kalır.

## Ekran görüntüleri

### Araç ekranı (Android Auto)

Görüntüler Android Auto masaüstü emülatöründen (1280×720) alındı.

| Şimdi | Tahmin | İstatistik |
|:---:|:---:|:---:|
| <img src="docs/screenshots/car-now.png" alt="Şimdi görünümü"> | <img src="docs/screenshots/car-forecast.png" alt="Tahmin görünümü"> | <img src="docs/screenshots/car-stats.png" alt="İstatistik görünümü"> |
| Saat, iki yakanın yüzdesi ve eğilimi, son 3 saat + 3 saatlik tahmin | Tahmin tablosu, çıkış önerisi, tahmin grafiği | Bu saatte karşılaştırma, zirve, 24 saatlik grafik |

### Telefon

| Anlık durum ve tahmin tablosu | Karşılaştırma ve günlük grafik |
|:---:|:---:|
| <img src="docs/screenshots/phone-now.png" width="360" alt="Telefon: anlık durum ve tahmin tablosu"> | <img src="docs/screenshots/phone-day.png" width="360" alt="Telefon: karşılaştırma çubukları ve günlük grafik"> |

**Son 15 gün** (her gün ayrı grafik, en yeni üstte):

<img src="docs/screenshots/phone-days.png" width="360" alt="Telefon: son 15 günün günlük grafikleri">

**Yakınlaştırılmış grafik** (iki parmakla, yatay ekran; sağ üstteki ✕ ya da geri tuşu ile kapanır):

<img src="docs/screenshots/phone-zoom.png" alt="Telefon: yakınlaştırılmış tam ekran grafik">

Grafikte düz çizgiler ölçülen değerler, kesikli çizgiler tahmin, noktalı çizgi normal gündür. Arka plandaki renk bantları seviyeleri gösterir.

## Nasıl çalışır

### Veri

İBB Ulaşım Yönetim Merkezi'nin trafik yoğunluk endeksi (0–100) kullanılır. API anahtarı gerekmez.

| Uç nokta | İçerik | Kullanım |
|---|---|---|
| `TrafficIndex_Sc1_Cont` | `{"TI":58,"TI_An":62,"TI_Av":54}`: genel, Anadolu, Avrupa | her dakika (ekran açıkken) |
| `TrafficIndexHistory/1/5M` | son 24 saat, 5 dakikalık adım, yalnızca genel | 4 dakikada bir |
| `TrafficIndexHistory/56/15M` | son 8 hafta, 15 dakikalık adım, yalnızca genel | 6 saatte bir, cihazda önbelleklenir |

İBB yaka bazında geçmiş yayınlamıyor. Bu yüzden uygulama yaka değerlerini kendisi kaydeder: ekran açıkken dakikada bir, kapalıyken WorkManager ile 15 dakikada bir. Kayıtlar 15 gün tutulur, sonra silinir. Yaka çizgileri ve eğilimleri bu kayıtlardan gelir, kurulumdan sonraki günlerde dolar.

> İstek `Accept: application/json` başlığı içermeli, yoksa sunucu XML döndürür.

### Tahmin

`Insights.kt`

1. **Normal profil:** son 8 haftada aynı gün ve aynı 15 dakikalık dilimin **ortancası**. Ortanca kullanıldığı için tatil ya da tek seferlik bir kaza profili bozmaz.
2. **Bugünkü sapma:** şu anki değer ile normal arasındaki fark.
3. **Tahmin** = gelecek dilimin normali + bugünkü sapma × e<sup>−dakika/90</sup>. Sapma yaklaşık 1,5 saatte sönümlenir ve tahmin zamanla normale yaklaşır.
4. **Yakalar:** her yaka, genel endeksteki şu anki payını korur (0,5–1,5 kat arasında sınırlanır).

Seviyeler: 30 altı Akıcı, 30–49 Orta, 50–69 Yoğun, 70 ve üstü Çok yoğun.

Bu basit, açıklanabilir bir modeldir. Kaza, yol çalışması ve hava durumu gibi olayları önceden bilemez, yalnızca etkileri ölçüme yansıdıktan sonra hesaba katar.

## Kaynak kullanımı

Xiaomi (HyperOS, Android 16) üzerinde ölçülmüştür:

| | Değer |
|---|---|
| CPU | ekran açıkken ≈ %0,15 tek çekirdek (120 sn'de 0,18 sn CPU) |
| RAM | telefon ekranı açıkken ≈ 100 MB PSS; Android Auto'da daha az |
| Depolama | ≈ 200 KB (8 haftalık profil ≈ 90 KB + 15 günlük yaka kayıtları ≈ 110 KB) |
| Flash yazma | kayıt başına tek satır ekleme; dosyanın tamamı günde en fazla bir kez yeniden yazılır |
| Ağ | ekran açıkken ≈ 0,3 MB/saat; arka planda ≈ 0,1 MB/gün; 8 haftalık geçmiş 6 saatte bir ≈ 330 KB |
| Pil | ekran kapalıyken yalnızca 15 dakikada bir kısa bir ağ isteği (WorkManager, ağ varsa) |

## Kurulum

> **Önemli:** Android Auto, Car App Library ile yazılmış uygulamaları gerçek araçta **yalnızca Google Play'den kurulmuşlarsa** gösterir. Android Auto geliştirici ayarlarındaki "Bilinmeyen kaynaklar" bu tür uygulamaları kapsamaz ([Google'ın belgesi](https://developer.android.com/training/cars/testing)). APK'yı elle (dosyadan ya da `adb` ile) kurarsanız uygulama telefonda ve masaüstü emülatöründe çalışır, ama **araç ekranında simgesi çıkmaz**.

### Araçta kullanmak: Google Play dahili test

Uygulama Play Store'da herkese açık değildir. Kendi aracınızda kullanmak için uygulamayı kendi Play geliştirici hesabınıza yükleyin:

1. [Play Console](https://play.google.com/console)'da yeni uygulama oluşturun (paket adı `com.cafercan.istanbultrafik` ya da `app/build.gradle`'da değiştirdiğiniz ad).
2. Bir yükleme anahtarı oluşturun ve `~/.config/istanbultrafik/keystore.properties` dosyasını yazın (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Dosya varsa release derlemesi onunla imzalanır. Anahtarı yedekleyin, repoya koymayın.
3. App Bundle'ı derleyin: `gradle bundleRelease`. Çıktı: `~/.cache/istanbultrafik/app/outputs/bundle/release/app-release.aab`.
4. **Test et ve yayınla → Dahili test**: test kullanıcıları listesine kendi Gmail adresinizi ekleyin, yeni sürüm oluşturup `.aab`'yi yükleyin, kaydedip yayınlayın. Dahili test inceleme beklemez.
5. Test kullanıcıları sekmesindeki katılım bağlantısını açıp daveti kabul edin, uygulamayı telefonda Play Store'dan kurun. Yeni uygulamalarda Play sayfasının görünmesi bir saat kadar sürebilir.

Güncellemeler için `versionCode`'u artırın, yeni `.aab`'yi aynı kanala yükleyin. Play'den kurulan sürümün üzerine `adb` ile kurulum yapmayın: imza farklı olduğu için kurulmaz, kaldırıp elle kurarsanız araçta yine görünmez.

### Hazır APK (yalnızca telefon ve emülatör)

[Releases](https://github.com/cafercan/IstanbulTrafik/releases/latest) sayfasındaki APK, telefon uygulamasını denemek ve Android Auto masaüstü emülatöründe (DHU) test etmek içindir. Android SDK'nın hata ayıklama anahtarıyla imzalıdır. Yukarıdaki nedenle araç ekranında görünmez.

### Kaynaktan derleme

#### Gereksinimler

- Android 10+ (minSdk 29) telefon ve Android Auto
- Derlemek için: JDK 17+, Android SDK (compileSdk 36), Gradle 9.7

#### Derleme

```bash
git clone https://github.com/cafercan/IstanbulTrafik.git
cd IstanbulTrafik
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
bash build.sh release      # APK'yı derler ve USB ile bağlı telefona yükler (emülatör testi için)
```

`build.sh`, Gradle'ı `~/.gradle/wrapper/dists` altındaki 9.7.1 dağıtımından çalıştırır ve derleme çıktısını `~/.cache/istanbultrafik` altına yazar. Kendi Gradle kurulumunuzla `gradle assembleRelease` / `gradle bundleRelease` de olur.

### Emülatörde (DHU) görünür yapmak

Elle kurulan sürümün masaüstü emülatöründe görünmesi için Android Auto'da geliştirici modu ve "Bilinmeyen kaynaklar" gerekir:

1. Telefonda **Ayarlar → Android Auto**'yu açın.
2. En alttaki **Sürüm** satırına 10 kez dokunun ve onay penceresini kabul edin.
3. Sağ üstteki **⋮** menüsünden **Geliştirici ayarları**'nı açın.
4. **Bilinmeyen kaynaklar** kutusunu işaretleyin.

### Xiaomi / HyperOS notu

Bazı üreticiler arka plan işlerini kısıtlar. Yaka kayıtları uygulama kapalıyken birikmiyorsa uygulama ayarlarında **Pil tasarrufu → Kısıtlama yok** ve **Otomatik başlatma** seçeneklerini açın.

## Geliştirme

```
app/src/main/kotlin/com/cafercan/istanbultrafik/
├── TrafficRepository.kt     veri çekme, önbellek, yaka kayıtları (tek iş parçacığı)
├── Insights.kt              normal profil, tahmin, istatistik, çıkış önerisi
├── Dashboard.kt             telefon, araç yüzeyi ve bölme resmi çizimleri (Canvas)
├── TrafficCarAppService.kt  Android Auto ekranı: NavigationTemplate + yüzeye çizim (SurfaceRenderer)
├── SampleWorker.kt          15 dakikalık arka plan kaydı (WorkManager)
├── MainActivity.kt           telefon ekranı
├── Cards.kt                 tahmin tablosu ve karşılaştırma çubukları (telefon ve araç)
└── ChartActivity.kt         yakınlaştırılabilir tam ekran grafik
```

### Dokunma testi

`ChartGestureTest` (UiAutomator) tam ekran grafikte gerçek iki parmak hareketleri yapar ve her adımın ekran görüntüsünü uygulamanın harici dosya klasörüne kaydeder:

```bash
gradle installDebug installDebugAndroidTest
adb shell am instrument -w -e class com.cafercan.istanbultrafik.ChartGestureTest \
  com.cafercan.istanbultrafik.test/androidx.test.runner.AndroidJUnitRunner
adb pull /sdcard/Android/data/com.cafercan.istanbultrafik/files/
```

### Araba olmadan test: Desktop Head Unit

```bash
sdkmanager "extras;google;auto"
# Telefonda: Android Auto ⋮ → "Ana birim sunucusunu başlat"
adb forward tcp:5277 tcp:5277
cd ~/Android/Sdk/extras/google/auto
./desktop-head-unit -c config/default_720p.ini
```

DHU `libc++.so.1` / `libc++abi.so.1` ister. Sistemde yoksa NDK'nın host kütüphaneleri iş görür:
`LD_LIBRARY_PATH=$ANDROID_HOME/ndk/<sürüm>/toolchains/llvm/prebuilt/linux-x86_64/lib/x86_64-unknown-linux-gnu`.
DHU konsolu `tap X Y` ve `screenshot dosya.png` komutlarını kabul eder.

### Android Auto kısıtları ve tam ekran çizim

- Şablon uygulamaları (liste, bölme) kendi çizimlerini yalnızca ~200 piksellik küçük bir resim olarak gösterebilir. Hava durumu kategorisi harita yüzeyine çizebilir ama yanında bir yazı panelini zorunlu tutar.
- Bu yüzden uygulama **navigasyon** kategorisindedir (`NAVIGATION`, `NAVIGATION_TEMPLATES` ve `ACCESS_SURFACE` izinleri). `NavigationTemplate` köşedeki düğme şeridi dışında bütün alanı uygulamaya bırakır. Uygulama hiçbir zaman rota başlatmaz.
- Android Auto onu bir navigasyon uygulaması olarak listeler. Başka bir navigasyon uygulamasında (ör. Yandex) rota açıkken bu uygulamaya geçmek rotayı durdurmaz. Emülatörde test edildi: geri dönünce rota devam ediyor. Bu uygulama öndeyken o uygulamanın dönüş talimatları ekranda görünmez.
- Çizim `SurfaceRenderer` ve `Dashboard.drawSurface` içindedir. Düğme şeridi gizlenip açılırken düzen zıplamasın diye "sabit alan" (`onStableAreaChanged`) esas alınır. Dar alanda (bölünmüş ekran) düzen dikeye geçer.
- Android Auto oturumu açıkken uygulama yeniden yüklenirse yeni süreç eski yüzeye çizemez. Bağlantıyı kesip yeniden bağlamak gerekir. Bu yalnızca geliştirme sırasında görülür.

## Sınırlamalar

- Yaka bazında geçmiş ve tahmin, uygulamanın kendi kayıtlarına ve genel endeksteki paya dayanır. İBB'nin resmi yaka geçmişi değildir.
- Endeks şehir geneli bir göstergedir. Tek bir köprü ya da yol hakkında bilgi vermez.

## Feragatname

Bu proje bağımsız, kişisel bir çalışmadır. İstanbul Büyükşehir Belediyesi ile bağlantılı değildir, İBB tarafından onaylanmamıştır. Veriler İBB'nin herkese açık servisinden olduğu gibi alınır. Doğruluk ve süreklilik garanti edilmez. Sürüş sırasında trafik kurallarına ve yol durumuna öncelik verin. Uygulama yalnızca bilgilendirme amaçlıdır.

## Lisans

[MIT](LICENSE)
