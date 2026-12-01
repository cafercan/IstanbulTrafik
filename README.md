# İstanbul Trafik

Android Auto app that shows the İBB traffic density index for the Anatolian side,
the European side and the whole city, with a forecast for the next three hours
and a comparison with the typical day. The phone app shows the same on one page.

Car screens (Car App Library, PaneTemplate, 4 rows max each):

- **İstanbul Trafik**: both sides and the city now, 15-minute trend, difference
  from normal, departure advice; chart of the past 2 h + next 2 h.
- **Tahmin**: city and per-side forecast for 30 min, 1 h, 2 h; advice.
- **İstatistik**: normal for this weekday and time, yesterday, last week,
  today's peak; chart of today against the typical day.

## Data

İBB open API, no key needed:

- `https://api.ibb.gov.tr/tkmservices/api/TrafficData/v1/TrafficIndex_Sc1_Cont`:
  `{"TI":58,"TI_An":62,"TI_Av":54}` (city, Anadolu, Avrupa; 0–100).
- `.../TrafficIndexHistory/{days}/{5M|15M}`: city total history, **no per-side
  history**. Works up to 90 days; 365 fails. The app uses `1/5M` for the charts
  and `56/15M` (cached in `files/long.csv`, refetched every 6 h) for the profile.

The request must send `Accept: application/json`, or the server answers in XML.

İBB publishes no per-side history, so the app keeps its own samples in
`files/samples.csv`: every minute while a screen is open, every 15 minutes in
the background (WorkManager, `SampleWorker`). Samples older than 14 days are
dropped.

## Forecast

`Insights.kt`. "Normal" is the median of the same weekday and 15-minute slot
over the last 8 weeks. Forecast = normal for the coming slot + today's current
difference from normal, fading with a 90-minute e-folding time. Each side keeps
its current share of the city index (clamped to 0.5–1.5×).

Levels: under 30 Akıcı, under 50 Orta, under 70 Yoğun, 70 and over Çok yoğun.

## Build and install

```
bash build.sh            # debug APK, installs on the connected phone
bash build.sh release    # release APK (debug-signed), installs on the phone
```

Build output goes to `~/.cache/istanbultrafik` (the project is on a vfat drive).

## Showing it in the car

Sideloaded apps only appear in Android Auto with developer mode on: Android
Auto settings → tap "Sürüm" 10 times → ⋮ → Geliştirici ayarları → check
"Bilinmeyen kaynaklar". This is already done on the phone.

## Testing without the car

Desktop Head Unit (`sdkmanager "extras;google;auto"`). It needs `libc++.so.1`
and `libc++abi.so.1`; the NDK host libraries work:

```
# phone: Android Auto ⋮ → "Ana birim sunucusunu başlat"
adb forward tcp:5277 tcp:5277
cd ~/Android/Sdk/extras/google/auto
LD_LIBRARY_PATH=~/Android/Sdk/ndk/30.0.16248370/toolchains/llvm/prebuilt/linux-x86_64/lib/x86_64-unknown-linux-gnu \
  ./desktop-head-unit -c config/default_720p.ini
```

The DHU console takes `tap X Y` and `screenshot FILE` (it needs a pty:
run it under `script -qfc`).
