# İkimiz 💞

İki kişilik, widget odaklı bir Android uygulaması. Samsung dahil Android 8.0 ve üstünde çalışır.

## Özellikler
- **Gün sayacı:** birlikte kaç gündür olduğunuz, yaklaşan önemli günler (100'lük günler, yıl dönümleri)
  ve isteğe bağlı olarak bir sonraki buluşmaya geri sayım.
- **Günün sorusu:** her gün ikinize aynı soru gelir (132 soru). Kendi cevabını yazmadan onunkini göremezsin.
  Geçmiş sorular saklanır.
- **Aramızdaki mesafe:** iki telefon arasındaki km. Harita yok, sadece mesafe görünür.
- **4 widget:** hepsi bir arada (4×2), gün sayacı (2×2), günün sorusu (4×2) ve mesafe (2×2).
  Hepsi yeniden boyutlandırılabilir.

## Kurulum
1. `dist/ikimiz.apk` dosyasını iki telefona da indirin ve açın
   (gerekirse "bilinmeyen kaynaklardan yüklemeye" izin verin).
2. Biriniz adını yazıp **Yeni bağ oluştur**'a dokunsun, sonra **Gönder** ile kodu diğerine yollasın.
3. Diğeri adını yazıp **Koda katıl**'a dokunsun ve kodu yapıştırsın.
4. Ana ekranda boş bir yere basılı tutun → **Widget'lar** → **İkimiz**.
5. Samsung'da widget'ların güncel kalması için: **Ayarlar → Pil → Arka plan kullanım sınırları →
   Hiç uyumayan uygulamalar**'a İkimiz'i ekleyin.

## Nasıl çalışır
- Sunucu kurulumu ya da hesap gerekmez. Telefonlar, eşleşme kodundan türetilen gizli bir ntfy.sh kanalı
  üzerinden haberleşir.
- Her mesaj eşleşme kodu ile **uçtan uca şifrelenir** (AES-256 + HMAC-SHA256). Sunucu yalnızca anlamsız
  bir metin görür ve mesajları en fazla ~12 saat tutar. Asıl veriler telefonlarda saklanır.
- Uygulama açıldığında, bir widget'a dokunulduğunda ve telefon uyanıkken yaklaşık yarım saatte bir eşitleme yapılır.
  Anlık bildirim yoktur.
- Konum, uygulama açıkken güncellenir. Arka planda yalnızca telefonun hafızadaki son konumu kullanılır.

## Geliştirme
- `src/`: Java kodu (widget çizimi `Widgets.java`, eşitleme `Sync.java`, veri `Store.java`)
- `web/index.html`: uygulama arayüzü. Tarayıcıda açınca örnek verilerle çalışır.
- `tools/build.sh`: Android SDK olmadan `dist/ikimiz.apk` üretir (JDK, Node+Playwright, Python 3).
- İmza anahtarı `ikimiz/release.p12` git'e girmez. Güncellemelerin üstüne kurulabilmesi için aynı anahtar
  saklanmalıdır (bkz. `KEYSTORE` / `KEYSTORE_PASS`).
