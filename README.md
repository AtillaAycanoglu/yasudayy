# Glowbird — Neon Wings

Mobil için tek dokunuşlu, neon/synthwave temalı bir uçma oyunu. Bol parçacık efekti, ekran sallanması,
zoom vuruşları ve yavaş çekim ölüm anı var.

**İçerik**
- 4 dünya, her 25 puanda değişir:
  - Neon Şehir
  - Buz Zirveleri: kar yağar, daha çok testere çıkar
  - Yanardağ: yerden ateş topları fırlar
  - Derin Uzay: yerçekimi daha düşük
- Boss: belli puanlarda gelir, lazer ve testere atar. 15 saniye dayanırsan büyük ödül verir.
- Engeller:
  - hareketli sütunlar
  - dönen testereler
  - açılıp kapanan kapılar
  - kapanan sütunlar
  - yanıp sönen lazerler
  - karşıdan gelen kuş sürüsü
- Güçlendirmeler:
  - kalkan
  - mıknatıs
  - ağır çekim
  - küçülme
  - x2 kristal
- Kombo: üst üste kıl payı geçtikçe puan çarpanı x5'e kadar çıkar.
- Görevler: aynı anda 3 görev açık olur, tamamlanınca kristal verir.
- Günlük ödül: 7 günlük seri.
- Synthwave müzik: oyunun içinde üretilir, hız arttıkça temposu artar.
- 10 karakter (bazılarının özel iz efekti var) ve 7 şapka.
- İstatistik ekranı, son anları tekrar izleme, skor kartı paylaşma.
- 20 dil, varsayılan İngilizce.

**Dosyalar**
- `game/index.html`: oyunun tamamı (tarayıcıda da açılıp oynanabilir)
- `game/i18n.js`: çeviriler. Yeni dil eklemek için bir blok eklemek yeterli.
- `android/`: oyunu tam ekran WebView içinde açan Android aktivitesi
- `tools/build_apk.sh`: Android SDK olmadan `dist/glowbird.apk` üretir (JDK, Node/Playwright ve Python 3 yeterli)
- `dist/glowbird.apk`: hazır APK (Android 7.0+)

---

# Realm Rush

Telefon için toprak fethetme oyunu (territorial.io / openfront.io tarzı). Harita piksel piksel bölünmüş;
sen ve 10–40 bot, haritanın en büyük kısmını almak için yarışıyorsunuz.

**Nasıl oynanır**
- Oyun başında 10 saniye içinde karaya dokunarak başlangıç yerini seç.
- Sınırındaki tarafsız toprağa ya da bir düşmana dokun: alttaki kaydırıcıda seçtiğin oranda askerle saldırırsın.
- Ordun yarı doluyken en hızlı büyür; sınırda bekleyip durma.
- Az toprakta çok askeri olan rakibe saldırmak pahalıdır. Dağ ve tepelerde ilerlemek daha yavaş ve pahalıdır.
- İki ordu karşı karşıya saldırırsa birbirini yok eder.
- Denizin karşısındaki karaya dokunursan gemi gönderirsin (aynı anda en fazla 3 gemi).
- Saldırı etiketine dokunursan geri çekilirsin (askerlerin %75'i geri döner).
- İki parmakla yakınlaştır, tek parmakla sürükle. Hız 1×/2×/3× ayarlanabilir.
- Karaların %80'ini alan kazanır.

**İçerik**
- 3 harita tipi (Kıta, Adalar, Pangea), her oyunda yeniden üretilir.
- 3 zorluk seviyesi, 10/20/30/40 rakip.
- Menü arkasında botların kendi aralarında oynadığı canlı harita.
- Türkçe ve İngilizce.

**Dosyalar**
- `realm/index.html`: oyunun tamamı (tarayıcıda da açılıp oynanabilir)
- `android-realm/`: oyunu tam ekran WebView içinde açan Android aktivitesi
- `tools/build_realm_apk.sh`: `dist/realm-rush.apk` üretir (Glowbird ile aynı araçlar)
- `dist/realm-rush.apk`: hazır APK (Android 7.0+)
