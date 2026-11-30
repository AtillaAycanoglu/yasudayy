package com.ikimiz.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/** Cihazdaki tüm veri: eşleşme anahtarı, isimler, tarihler, konumlar, cevaplar. */
public final class Store {
    public static final String CODE_PREFIX = "IKZ-";
    private static final int KEEP_DAYS_IN_MESSAGE = 3;
    private static final int MAX_ANSWER = 500;

    private final SharedPreferences p;

    private Store(Context c) {
        p = c.getApplicationContext().getSharedPreferences("ikimiz", Context.MODE_PRIVATE);
    }

    public static Store of(Context c) { return new Store(c); }

    // ------------------------------------------------------------ basic getters
    public boolean paired() { return key() != null; }
    public String code() { return p.getString("code", null); }
    public String me() {
        String id = p.getString("me", null);
        if (id == null) {
            id = randomToken(9);
            p.edit().putString("me", id).apply();
        }
        return id;
    }
    public String myName() { return p.getString("myName", ""); }
    public String partnerName() {
        String n = p.getString("pName", "");
        return n.isEmpty() ? "Sevgilin" : n;
    }
    public boolean partnerKnown() { return !p.getString("pName", "").isEmpty(); }
    public String start() { return p.getString("start", ""); }
    public String meet() { return p.getString("meet", ""); }
    public long partnerSeen() { return p.getLong("pSeen", 0); }
    public long lastSync() { return p.getLong("lastSync", 0); }
    public long lastPublish() { return p.getLong("lastPub", 0); }
    public boolean dirty() { return p.getBoolean("dirty", false); }

    public double[] myLoc() { return loc("my"); }
    public double[] partnerLoc() { return loc("p"); }

    private double[] loc(String k) {
        long t = p.getLong(k + "LocT", 0);
        if (t == 0) return null;
        return new double[]{Double.longBitsToDouble(p.getLong(k + "Lat", 0)), Double.longBitsToDouble(p.getLong(k + "Lon", 0)), t};
    }

    private void putLoc(SharedPreferences.Editor e, String k, double lat, double lon, long t) {
        e.putLong(k + "Lat", Double.doubleToRawLongBits(lat)).putLong(k + "Lon", Double.doubleToRawLongBits(lon)).putLong(k + "LocT", t);
    }

    /** Aradaki mesafe (km), ikisinin de konumu yoksa -1. */
    public double distanceKm() {
        double[] a = myLoc(), b = partnerLoc();
        if (a == null || b == null) return -1;
        double r = 6371.0088;
        double la1 = Math.toRadians(a[0]), la2 = Math.toRadians(b[0]);
        double dLa = la2 - la1, dLo = Math.toRadians(b[1] - a[1]);
        double h = Math.sin(dLa / 2) * Math.sin(dLa / 2) + Math.cos(la1) * Math.cos(la2) * Math.sin(dLo / 2) * Math.sin(dLo / 2);
        return 2 * r * Math.asin(Math.min(1, Math.sqrt(h)));
    }

    // ------------------------------------------------------------ pairing
    public byte[] key() {
        String c = code();
        if (c == null) return null;
        return decodeCode(c);
    }

    public static byte[] decodeCode(String code) {
        if (code == null) return null;
        String s = code.trim().replace(" ", "").replace("\n", "");
        if (s.toUpperCase().startsWith(CODE_PREFIX)) s = s.substring(CODE_PREFIX.length());
        try {
            byte[] k = Base64.decode(s, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
            return k.length == 32 ? k : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public void create(String name) {
        byte[] k = new byte[32];
        new SecureRandom().nextBytes(k);
        String code = CODE_PREFIX + Base64.encodeToString(k, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
        pair(code, name);
    }

    public boolean join(String code, String name) {
        byte[] k = decodeCode(code);
        if (k == null) return false;
        pair(CODE_PREFIX + Base64.encodeToString(k, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING), name);
        return true;
    }

    private void pair(String code, String name) {
        me();
        p.edit().putString("code", code).putString("myName", name.trim()).putBoolean("dirty", true).apply();
    }

    public void unpair() {
        String id = me();
        p.edit().clear().putString("me", id).apply();
    }

    /** Soru sırasını çifte özel yapmak için anahtardan türetilen sayı. */
    public int seed() {
        byte[] k = key();
        if (k == null) return 0;
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(k);
            return ((h[0] & 0xFF) << 24) | ((h[1] & 0xFF) << 16) | ((h[2] & 0xFF) << 8) | (h[3] & 0xFF);
        } catch (Exception e) {
            return 0;
        }
    }

    // ------------------------------------------------------------ edits
    public void setName(String n) { p.edit().putString("myName", n.trim()).putBoolean("dirty", true).apply(); }

    public void setDates(String start, String meet) {
        p.edit().putString("start", clean(start)).putString("meet", clean(meet))
                .putLong("setTs", System.currentTimeMillis()).putBoolean("dirty", true).apply();
    }

    private static String clean(String d) {
        if (d == null) return "";
        d = d.trim();
        try { LocalDate.parse(d); return d; } catch (Exception e) { return ""; }
    }

    public void setMyLoc(double lat, double lon, long t) {
        double[] old = myLoc();
        SharedPreferences.Editor e = p.edit();
        putLoc(e, "my", lat, lon, t);
        // Sadece belirgin bir değişiklikte ya da eski konum bayatladıysa yayınla.
        boolean changed = old == null || t - (long) old[2] > 20 * 60_000L || haversine(old[0], old[1], lat, lon) > 0.3;
        if (changed) e.putBoolean("dirty", true);
        e.apply();
    }

    private static double haversine(double a1, double o1, double a2, double o2) {
        double la1 = Math.toRadians(a1), la2 = Math.toRadians(a2);
        double dLa = la2 - la1, dLo = Math.toRadians(o2 - o1);
        double h = Math.sin(dLa / 2) * Math.sin(dLa / 2) + Math.cos(la1) * Math.cos(la2) * Math.sin(dLo / 2) * Math.sin(dLo / 2);
        return 2 * 6371.0088 * Math.asin(Math.min(1, Math.sqrt(h)));
    }

    public static long today() { return LocalDate.now().toEpochDay(); }

    public JSONObject answers() {
        try { return new JSONObject(p.getString("answers", "{}")); } catch (Exception e) { return new JSONObject(); }
    }

    private void saveAnswers(JSONObject a, SharedPreferences.Editor e) { e.putString("answers", a.toString()); }

    public void answer(String text) {
        text = text.trim();
        if (text.length() > MAX_ANSWER) text = text.substring(0, MAX_ANSWER);
        if (text.isEmpty()) return;
        try {
            JSONObject a = answers();
            String d = String.valueOf(today());
            JSONObject o = a.optJSONObject(d);
            if (o == null) o = new JSONObject();
            o.put("m", text).put("mt", System.currentTimeMillis());
            a.put(d, o);
            SharedPreferences.Editor e = p.edit();
            saveAnswers(a, e);
            e.putBoolean("dirty", true).apply();
        } catch (Exception ignored) {}
    }

    public String myAnswer(long day) {
        JSONObject o = answers().optJSONObject(String.valueOf(day));
        return o == null ? "" : o.optString("m", "");
    }

    public String partnerAnswer(long day) {
        JSONObject o = answers().optJSONObject(String.valueOf(day));
        return o == null ? "" : o.optString("p", "");
    }

    // ------------------------------------------------------------ sync messages
    public JSONObject outgoing() throws Exception {
        return outgoing(KEEP_DAYS_IN_MESSAGE);
    }

    public JSONObject outgoing(int days) throws Exception {
        JSONObject m = new JSONObject();
        m.put("v", 1).put("id", me()).put("n", myName()).put("ts", System.currentTimeMillis());
        m.put("s", new JSONObject().put("a", start()).put("m", meet()).put("t", p.getLong("setTs", 0)));
        double[] l = myLoc();
        if (l != null) m.put("l", new JSONObject().put("a", round(l[0])).put("o", round(l[1])).put("t", (long) l[2]));
        JSONObject q = new JSONObject();
        JSONObject a = answers();
        long t = today();
        for (long d = t - days + 1; d <= t; d++) {
            JSONObject o = a.optJSONObject(String.valueOf(d));
            if (o != null && !o.optString("m", "").isEmpty())
                q.put(String.valueOf(d), new JSONObject().put("x", o.optString("m")).put("t", o.optLong("mt")));
        }
        m.put("q", q);
        return m;
    }

    private static double round(double v) { return Math.round(v * 1e5) / 1e5; }

    /** Eşten gelen mesajı birleştirir. Değişiklik olduysa true. */
    public boolean merge(JSONObject m) {
        if (m == null || me().equals(m.optString("id"))) return false;
        boolean changed = false;
        SharedPreferences.Editor e = p.edit();
        String n = m.optString("n", "").trim();
        boolean firstContact = !partnerKnown();
        if (!n.isEmpty() && !n.equals(p.getString("pName", ""))) { e.putString("pName", n); changed = true; }
        long ts = m.optLong("ts");
        if (ts > p.getLong("pSeen", 0)) e.putLong("pSeen", ts);

        JSONObject s = m.optJSONObject("s");
        if (s != null && s.optLong("t") > p.getLong("setTs", 0)) {
            e.putString("start", clean(s.optString("a"))).putString("meet", clean(s.optString("m"))).putLong("setTs", s.optLong("t"));
            changed = true;
        }
        JSONObject l = m.optJSONObject("l");
        if (l != null && l.optLong("t") > p.getLong("pLocT", 0)) {
            putLoc(e, "p", l.optDouble("a"), l.optDouble("o"), l.optLong("t"));
            changed = true;
        }
        JSONObject q = m.optJSONObject("q");
        if (q != null) {
            JSONObject a = answers();
            boolean aChanged = false;
            Iterator<String> it = q.keys();
            while (it.hasNext()) {
                String d = it.next();
                JSONObject in = q.optJSONObject(d);
                if (in == null) continue;
                try {
                    JSONObject o = a.optJSONObject(d);
                    if (o == null) o = new JSONObject();
                    if (in.optLong("t") > o.optLong("pt", 0)) {
                        String x = in.optString("x");
                        if (x.length() > MAX_ANSWER) x = x.substring(0, MAX_ANSWER);
                        o.put("p", x).put("pt", in.optLong("t"));
                        a.put(d, o);
                        aChanged = true;
                    }
                } catch (Exception ignored) {}
            }
            if (aChanged) { saveAnswers(a, e); changed = true; }
        }
        // Eşi ilk kez gördüysek kendi bilgilerimizi hemen gönderelim.
        if (firstContact) e.putBoolean("dirty", true);
        e.apply();
        return changed;
    }

    public void markPublished() {
        p.edit().putBoolean("dirty", false).putLong("lastPub", System.currentTimeMillis()).apply();
    }

    public void markSynced() { p.edit().putLong("lastSync", System.currentTimeMillis()).apply(); }

    // ------------------------------------------------------------ state for the UI
    public String uiState(boolean locPerm) {
        try {
            JSONObject s = new JSONObject();
            s.put("paired", paired());
            s.put("myName", myName());
            s.put("pName", partnerName());
            s.put("pKnown", partnerKnown());
            s.put("code", paired() ? code() : "");
            s.put("start", start());
            s.put("meet", meet());
            s.put("now", System.currentTimeMillis());
            s.put("lastSync", lastSync());
            s.put("pSeen", partnerSeen());
            long t = today();
            int seed = seed();
            String mine = myAnswer(t), theirs = partnerAnswer(t);
            s.put("today", new JSONObject()
                    .put("day", t)
                    .put("q", Questions.forDay(t, seed))
                    .put("mine", mine)
                    .put("pAnswered", !theirs.isEmpty())
                    .put("partner", mine.isEmpty() ? "" : theirs));
            JSONArray hist = new JSONArray();
            JSONObject a = answers();
            List<Long> days = new ArrayList<>();
            Iterator<String> it = a.keys();
            while (it.hasNext()) {
                try { long d = Long.parseLong(it.next()); if (d < t) days.add(d); } catch (Exception ignored) {}
            }
            Collections.sort(days, Collections.reverseOrder());
            for (int i = 0; i < Math.min(days.size(), 90); i++) {
                long d = days.get(i);
                JSONObject o = a.optJSONObject(String.valueOf(d));
                String m = o.optString("m", ""), pp = o.optString("p", "");
                hist.put(new JSONObject().put("day", d).put("date", LocalDate.ofEpochDay(d).toString())
                        .put("q", Questions.forDay(d, seed)).put("m", m)
                        .put("p", m.isEmpty() ? "" : pp).put("pAnswered", !pp.isEmpty()));
            }
            s.put("history", hist);
            JSONObject loc = new JSONObject();
            double[] ml = myLoc(), pl = partnerLoc();
            loc.put("perm", locPerm);
            loc.put("myT", ml == null ? 0 : (long) ml[2]);
            loc.put("pT", pl == null ? 0 : (long) pl[2]);
            loc.put("km", distanceKm());
            s.put("loc", loc);
            return s.toString();
        } catch (Exception e) {
            return "{\"paired\":false}";
        }
    }

    static String randomToken(int bytes) {
        byte[] b = new byte[bytes];
        new SecureRandom().nextBytes(b);
        return Base64.encodeToString(b, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
    }
}
