package com.ikimiz.app;

import android.content.Context;
import android.util.Base64;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * İki telefon arasındaki senkronizasyon.
 *
 * Veriler ntfy.sh üzerinden, eşleşme kodundan türetilen gizli bir kanala gönderilir. Her mesaj
 * eşleşme kodu ile uçtan uca şifrelenir (AES-256-CBC + HMAC-SHA256), yani sunucu yalnızca
 * anlamsız bir metin görür. Kod sadece iki telefonda bulunur.
 */
public final class Sync {
    private static final String SERVER = "https://ntfy.sh/";
    /** Hiçbir şey değişmese de bu sıklıkta tekrar yayınla (ntfy mesajları ~12 saat saklar). */
    private static final long REPUBLISH_MS = 3 * 60 * 60_000L;

    private Sync() {}

    /** Gelenleri alır, gerekiyorsa kendi durumunu gönderir ve widget'ları yeniler. Ağ yoksa sessizce geçer. */
    public static synchronized boolean run(Context ctx, boolean forcePublish) {
        Store s = Store.of(ctx);
        if (!s.paired()) { Widgets.updateAll(ctx); return false; }
        boolean ok = true;
        byte[] key = s.key();
        String topic = topic(key);
        try {
            pull(s, key, topic);
        } catch (Exception e) {
            ok = false;
        }
        Widgets.updateAll(ctx);
        try {
            if (forcePublish || s.dirty() || System.currentTimeMillis() - s.lastPublish() > REPUBLISH_MS) {
                push(s, key, topic);
                s.markPublished();
            }
        } catch (Exception e) {
            ok = false;
        }
        if (ok) s.markSynced();
        return ok;
    }

    private static void pull(Store s, byte[] key, String topic) throws Exception {
        HttpURLConnection c = open(SERVER + topic + "/json?poll=1&since=all");
        try {
            if (c.getResponseCode() != 200) throw new Exception("http " + c.getResponseCode());
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isEmpty()) continue;
                JSONObject ev = new JSONObject(line);
                if (!"message".equals(ev.optString("event"))) continue;
                // Her alan kendi zaman damgasıyla birleştiği için mesajların sırası önemli değil.
                JSONObject m = decrypt(key, ev.optString("message"));
                if (m != null) s.merge(m);
            }
        } finally {
            c.disconnect();
        }
    }

    private static void push(Store s, byte[] key, String topic) throws Exception {
        String body = null;
        for (int days = 3; days >= 1; days--) {
            body = encrypt(key, s.outgoing(days).toString());
            if (body.length() <= 3900) break;   // ntfy mesaj sınırı 4096 bayt
        }
        HttpURLConnection c = open(SERVER + topic);
        try {
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "text/plain; charset=utf-8");
            byte[] b = body.getBytes(StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(b.length);
            try (OutputStream o = c.getOutputStream()) { o.write(b); }
            int code = c.getResponseCode();
            drain(code < 400 ? c.getInputStream() : c.getErrorStream());
            if (code != 200) throw new Exception("http " + code);
        } finally {
            c.disconnect();
        }
    }

    private static HttpURLConnection open(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "ikimiz-android");
        return c;
    }

    private static void drain(InputStream in) {
        if (in == null) return;
        try { byte[] b = new byte[4096]; while (in.read(b) > 0) { } in.close(); } catch (Exception ignored) {}
    }

    // ------------------------------------------------------------ crypto
    static String topic(byte[] key) {
        byte[] h = sha256(concat("ikimiz/topic".getBytes(StandardCharsets.UTF_8), key));
        StringBuilder sb = new StringBuilder("ikimiz_");
        for (int i = 0; i < 14; i++) sb.append(String.format("%02x", h[i] & 0xFF));
        return sb.toString();
    }

    static String encrypt(byte[] key, String json) throws Exception {
        byte[] plain = deflate(json.getBytes(StandardCharsets.UTF_8));
        byte[] iv = new byte[16];
        new SecureRandom().nextBytes(iv);
        Cipher ci = Cipher.getInstance("AES/CBC/PKCS5Padding");
        ci.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(encKey(key), "AES"), new IvParameterSpec(iv));
        byte[] ct = ci.doFinal(plain);
        byte[] ivct = concat(iv, ct);
        byte[] mac = Arrays.copyOf(hmac(key, ivct), 16);
        return "1." + Base64.encodeToString(concat(ivct, mac), Base64.NO_WRAP);
    }

    static JSONObject decrypt(byte[] key, String msg) {
        try {
            if (msg == null || !msg.startsWith("1.")) return null;
            byte[] all = Base64.decode(msg.substring(2), Base64.DEFAULT);
            if (all.length < 16 + 16 + 16) return null;
            byte[] ivct = Arrays.copyOf(all, all.length - 16);
            byte[] mac = Arrays.copyOfRange(all, all.length - 16, all.length);
            if (!MessageDigest.isEqual(mac, Arrays.copyOf(hmac(key, ivct), 16))) return null;
            Cipher ci = Cipher.getInstance("AES/CBC/PKCS5Padding");
            ci.init(Cipher.DECRYPT_MODE, new SecretKeySpec(encKey(key), "AES"), new IvParameterSpec(Arrays.copyOf(ivct, 16)));
            byte[] plain = ci.doFinal(ivct, 16, ivct.length - 16);
            return new JSONObject(new String(inflate(plain), StandardCharsets.UTF_8));
        } catch (Exception e) {
            return null;
        }
    }

    private static byte[] encKey(byte[] key) { return sha256(concat("ikimiz/enc".getBytes(StandardCharsets.UTF_8), key)); }

    private static byte[] hmac(byte[] key, byte[] data) throws Exception {
        Mac m = Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec(sha256(concat("ikimiz/mac".getBytes(StandardCharsets.UTF_8), key)), "HmacSHA256"));
        return m.doFinal(data);
    }

    private static byte[] sha256(byte[] b) {
        try { return MessageDigest.getInstance("SHA-256").digest(b); } catch (Exception e) { throw new RuntimeException(e); }
    }

    private static byte[] concat(byte[] a, byte[] b) {
        byte[] r = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, r, a.length, b.length);
        return r;
    }

    private static byte[] deflate(byte[] in) {
        Deflater d = new Deflater(9);
        d.setInput(in);
        d.finish();
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] buf = new byte[1024];
        while (!d.finished()) o.write(buf, 0, d.deflate(buf));
        d.end();
        return o.toByteArray();
    }

    private static byte[] inflate(byte[] in) throws Exception {
        Inflater i = new Inflater();
        i.setInput(in);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] buf = new byte[1024];
        while (!i.finished()) {
            int n = i.inflate(buf);
            if (n == 0 && (i.needsInput() || i.needsDictionary())) break;
            o.write(buf, 0, n);
            if (o.size() > 64 * 1024) throw new Exception("too big");
        }
        i.end();
        return o.toByteArray();
    }
}
