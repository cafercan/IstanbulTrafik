# İstanbul Trafik

**İstanbul'un Anadolu ve Avrupa yakası trafik yoğunluğunu Android Auto ekranında gösteren, önümüzdeki 3 saati tahmin eden uygulama.**

*An Android Auto app that shows live traffic density for Istanbul's Asian and European sides, with a three-hour forecast and comparisons against a typical day. Data: Istanbul Metropolitan Municipality (İBB) open traffic index.*

![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![Android Auto](https://img.shields.io/badge/Android%20Auto-Car%20App%20Library%201.7-3DDC84?logo=android&logoColor=white)
![Car API](https://img.shields.io/badge/car%20API-7%2B%20(büyük%20grafik)-3DDC84)
![minSdk](https://img.shields.io/badge/minSdk-29-blue)
![License](https://img.shields.io/badge/license-MIT-lightgrey)

<p align="center">
  <img src="docs/screenshots/car-now.png" width="70%" alt="Araç ekranı: anlık durum, saat ve grafik">
</p>

<p align="center">
  <a href="https://github.com/cafercan/IstanbulTrafik/releases/latest"><b>⬇ APK'yı indir (son sürüm)</b></a>
</p>

## Özellikler

**Araç ekranı (Android Auto)**

Ekranın sağında, Android Auto'nun bilgi panelinin yanında, büyük bir gösterge alanı var: **saat ve tarih**, renkli yaka yüzdeleri ve ekrana sığan en büyük grafik. Yola çıkmadan önce ve ışıklarda tek bakışta okunacak şekilde tasarlandı. Bölünmüş ekranda navigasyon kartı yerinde kalır.

- **Anlık durum:** Anadolu Yakası, Avrupa Yakası ve İstanbul geneli için yüzde yoğunluk, renkli seviye (Akıcı / Orta / Yoğun / Çok yoğun), son 15 dakikanın eğilimi ve bugünün normalden farkı.
- **Çıkış önerisi:** "21:00 sonrası Orta" gibi, trafiğin ne zaman bir seviye düşeceği ya da yükseleceği.
- **Tahmin ekranı:** 30 dakika, 1 saat ve 2 saat sonrası için genel ve yaka bazında değerler.
- **İstatistik ekranı:** bu gün ve saatin normali, dün ve geçen hafta aynı saat, bugünün zirvesi; bugünü normal günle karşılaştıran 24 saatlik grafik.
- Uygulama açıkken her dakika başında kendiliğinden yenilenir.

**Telefon**

Aynı bilgiler tek kaydırılabilir sayfada, yazı yerine görsel kartlarla:

- Büyük yaka göstergeleri ve son 4 saat + tahmin grafiği.
- **Tahmin tablosu:** 30 dk / 1 saat / 2 saat × Genel / Anadolu / Avrupa, her hücre seviye renginde. Altında renkli çıkış önerisi.
- **Bu saatte karşılaştırma:** Bugün, Normal, Dün ve Geçen hafta aynı ölçekte çubuklarla, bugünle farklarıyla. Bugünün zirvesi kartı.
- 24 saatlik günlük grafik. Saat çizgileri saatte bir.
- **Yakınlaştırılabilir grafik:** grafiğe dokununca tam ekran, yatay açılır. İki parmakla zaman ekseni yakınlaşır (15 dakikalık etiketlere kadar), tek parmakla kaydırılır, çift dokunuşla başa döner. Grafik her harekette yeniden çizildiği için yazılar keskin kalır.

## Ekran görüntüleri

### Araç ekranı (Android Auto)

Solda Android Auto'nun bilgi paneli, sağda uygulamanın büyük gösterge alanı. Görüntüler Android Auto masaüstü emülatöründen (1280×720) alındı. Navigasyon kartı gizlilik için kırpıldı.

| Ana ekran | Tahmin | İstatistik |
|:---:|:---:|:---:|
| <img src="docs/screenshots/car-now.png" alt="Ana ekran"> | <img src="docs/screenshots/car-forecast.png" alt="Tahmin ekranı"> | <img src="docs/screenshots/car-stats.png" alt="İstatistik ekranı"> |
| Saat, iki yakanın yüzdesi ve eğilimi, son 3 saat + 3 saatlik tahmin | 30 dk / 1 saat / 2 saat sonrası, tahmin grafiği | Bugün, normal, dün, zirve; 24 saatlik grafik |

### Telefon

| Anlık durum ve tahmin tablosu | Karşılaştırma ve günlük grafik |
|:---:|:---:|
| <img src="docs/screenshots/phone-now.png" width="360" alt="Telefon: anlık durum ve tahmin tablosu"> | <img src="docs/screenshots/phone-day.png" width="360" alt="Telefon: karşılaştırma çubukları ve günlük grafik"> |

**Yakınlaştırılmış grafik** (iki parmakla, yatay ekran):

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

İBB yaka bazında geçmiş yayınlamıyor. Bu yüzden uygulama yaka değerlerini kendisi kaydeder: ekran açıkken dakikada bir, kapalıyken WorkManager ile 15 dakikada bir. Kayıtlar 14 gün tutulur, sonra silinir. Yaka çizgileri ve eğilimleri bu kayıtlardan gelir, kurulumdan sonraki günlerde dolar.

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
| Depolama | ≈ 200 KB (8 haftalık profil ≈ 90 KB + 14 günlük yaka kayıtları ≈ 100 KB) |
| Flash yazma | kayıt başına tek satır ekleme; dosyanın tamamı günde en fazla bir kez yeniden yazılır |
| Ağ | ekran açıkken ≈ 0,3 MB/saat; arka planda ≈ 0,1 MB/gün; 8 haftalık geçmiş 6 saatte bir ≈ 330 KB |
| Pil | ekran kapalıyken yalnızca 15 dakikada bir kısa bir ağ isteği (WorkManager, ağ varsa) |

## Kurulum

### Hazır APK

[Releases](https://github.com/cafercan/IstanbulTrafik/releases/latest) sayfasından `IstanbulTrafik-vX.Y.Z.apk` dosyasını indirip telefona kurun. Telefon, bilinmeyen kaynaklardan yükleme için bir kez izin isteyebilir. Ardından aşağıdaki [Android Auto'da görünür yapmak](#android-autoda-görünür-yapmak) adımlarını uygulayın.

APK, Android SDK'nın hata ayıklama anahtarıyla imzalıdır. Kişisel kullanım için uygundur, Play Store'da yayınlanmamıştır. Kaynaktan derlediğiniz sürümle üzerine kurulabilir.

### Kaynaktan derleme

#### Gereksinimler

- Android 10+ (minSdk 29) telefon ve Android Auto
- Derlemek için: JDK 17+, Android SDK (compileSdk 36), Gradle 9.7

#### Derleme ve yükleme

```bash
git clone https://github.com/cafercan/IstanbulTrafik.git
cd IstanbulTrafik
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
bash build.sh release      # APK'yı derler ve USB ile bağlı telefona yükler
```

`build.sh`, Gradle'ı `~/.gradle/wrapper/dists` altındaki 9.7.1 dağıtımından çalıştırır ve derleme çıktısını `~/.cache/istanbultrafik` altına yazar. Kendi Gradle kurulumunuzla `gradle assembleRelease` de olur.

### Android Auto'da görünür yapmak

Play Store dışından yüklenen uygulamalar Android Auto'da ancak geliştirici modunda görünür. Bu ayarı bir kez yapmak yeterli:

1. Telefonda **Ayarlar → Android Auto**'yu açın.
2. En alttaki **Sürüm** satırına 10 kez dokunun ve onay penceresini kabul edin.
3. Sağ üstteki **⋮** menüsünden **Geliştirici ayarları**'nı açın.
4. **Bilinmeyen kaynaklar** kutusunu işaretleyin.

Uygulama, araç ekranındaki uygulama listesinde **İstanbul Trafik** adıyla görünür.

### Xiaomi / HyperOS notu

Bazı üreticiler arka plan işlerini kısıtlar. Yaka kayıtları uygulama kapalıyken birikmiyorsa uygulama ayarlarında **Pil tasarrufu → Kısıtlama yok** ve **Otomatik başlatma** seçeneklerini açın.

## Geliştirme

```
app/src/main/kotlin/com/cafercan/istanbultrafik/
├── TrafficRepository.kt     veri çekme, önbellek, yaka kayıtları (tek iş parçacığı)
├── Insights.kt              normal profil, tahmin, istatistik, çıkış önerisi
├── Dashboard.kt             telefon, araç yüzeyi ve bölme resmi çizimleri (Canvas)
├── TrafficCarAppService.kt  Android Auto ekranları, harita yüzeyine çizim (SurfaceRenderer)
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

### Android Auto kısıtları ve büyük grafik

- Şablon uygulamaları (liste, bölme) kendi çizimlerini yalnızca ~200 piksellik küçük bir resim olarak gösterebilir. Bu uygulama Car App Library 1.7'nin **hava durumu** (`WEATHER`) kategorisini kullanır. Bu kategori, araç API düzeyi 7 ve üstünde `MapWithContentTemplate` ile harita yüzeyine (`ACCESS_SURFACE`, `MAP_TEMPLATES` izinleri) tam boyut çizim yapabilir. Çizim `SurfaceRenderer` ve `Dashboard.drawSurface` içindedir. Bilgi panelinin kapatmadığı alana yerleşir, dar ve uzun alanda dikey düzene geçer.
- Araç API düzeyi 7'nin altındaysa uygulama aynı bilgileri bölme şablonu ve küçük grafikle gösterir.
- Bölünmüş ekrandaki küçük kart yalnızca navigasyon ve medya uygulamalarına açıktır. Bu uygulama orada gösterilemez.
- Başlık ve satır sayısı sabit kaldığı sürece dakikalık güncellemeler Android Auto'nun ekran adımı sınırına sayılmaz.

## Sınırlamalar

- Yaka bazında geçmiş ve tahmin, uygulamanın kendi kayıtlarına ve genel endeksteki paya dayanır. İBB'nin resmi yaka geçmişi değildir.
- Endeks şehir geneli bir göstergedir. Tek bir köprü ya da yol hakkında bilgi vermez.

## Feragatname

Bu proje bağımsız, kişisel bir çalışmadır. İstanbul Büyükşehir Belediyesi ile bağlantılı değildir, İBB tarafından onaylanmamıştır. Veriler İBB'nin herkese açık servisinden olduğu gibi alınır. Doğruluk ve süreklilik garanti edilmez. Sürüş sırasında trafik kurallarına ve yol durumuna öncelik verin. Uygulama yalnızca bilgilendirme amaçlıdır.

## Lisans

[MIT](LICENSE)
