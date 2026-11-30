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

Telefon için toprak fethetme ve strateji oyunu (openfront.io türünde). Haritayı piksel piksel ele geçir, altın
kazan, yapı kur, ittifak kur ya da boz, nükleer bomba at. Kurallar ve sayılar türün bilinen modeline göre ayarlandı;
grafikler, isimler ve kod bu projeye ait.

**Ekonomi**
- Askerler: başlangıç 25K; sınır toprakla büyür, her şehir +250K ekler. Askerler sınırın yarısı civarındayken en hızlı artar.
- Altın her saniye gelir. Limanlar diğer limanlara ticaret gemisi yollar: varınca iki taraf da altın kazanır
  (uzak rota daha kârlı).
- Yok ettiğin krallığın altını senin olur.

**Savaş**
- Sınırındaki tarafsız toprağa ya da düşmana dokun: kaydırıcıdaki oranda askerle saldırırsın.
- Kayıplar araziye (ova, tepe, dağ), iki ordunun oranına ve savunanın yoğunluğuna bağlıdır.
- Karşılıklı saldıran ordular birbirini yok eder. Saldırı etiketine dokunursan geri çekilirsin.
- Denizin karşısına dokunursan çıkarma gemisi gider (en fazla 3).
- Tek bir düşmanla çevrilmiş kopuk toprakları o düşman ilhak eder.
- Başlangıçtan sonraki 5 saniye boyunca oyunculara saldırılamaz.

**Yapılar ve birimler** (aynı türden her yenisi daha pahalı)

| Yapı | Fiyat | Etkisi |
|---|---|---|
| Şehir | 125K, her yenisinde 2 kat (en fazla 1M) | Asker sınırına +250K |
| Liman | 125K, her yenisinde 2 kat (en fazla 1M) | Ticaret gemileri yollar, savaş gemisi üretir |
| Savunma kulesi | 50K, 100K … en fazla 250K | Çevresindeki toprağı almak 5 kat kayıplı, 3 kat yavaş |
| Füze silosu | 1M | Bomba fırlatır, 9 sn'de bir dolar |
| SAM | 1.5M, 3M | Menzilindeki bombaları düşürür, 9 sn'de bir dolar |
| Savaş gemisi | 250K, 500K … en fazla 1M | Çıkarma gemilerini batırır, düşmanın ticaret gemilerine el koyar, gemilerle çatışır |
| Atom bombası | 750K | Küçük alanı yakar, askerleri öldürür, yapıları yıkar, radyasyon bırakır |
| Hidrojen bombası | 5M | Çok geniş alanı yok eder |

**Diplomasi**
- Bir krallığa uzun bas ya da sıralamada adına dokun. Panelden ittifak teklif edebilir, ittifakı bozabilir,
  asker, altın ya da emoji gönderebilirsin.
- İttifak 5 dakika sürer. Müttefike saldırılamaz.
- İttifakı bozan ya da müttefikini bombalayan 30 saniye hain sayılır: savunması yarıya düşer.
- Botlar da birbirleriyle ve seninle ittifak kurar, teklif yollar, emojiyle tepki verir, bazen ihanet eder.

**Rakipler**
- Uluslar: yapay zekâ. Genişler, yapı kurar, ittifak kurar, bomba atar.
  Zorluk Kolay, Orta, Zor ya da İmkânsız olabilir.
- Kabileler: zayıf, kalabalık rakipler.
- Karaların %80'ini alan kazanır.

**Dosyalar**
- `realm/index.html`: oyunun tamamı (tarayıcıda da oynanabilir)
- `android-realm/`: oyunu tam ekran açan Android aktivitesi
- `tools/build_realm_apk.sh`: `dist/realm-rush.apk` üretir
- `dist/realm-rush.apk`: hazır APK (Android 7.0+)
