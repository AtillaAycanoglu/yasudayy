package com.ikimiz.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.widget.RemoteViews;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Widget'ların hepsi tek bir resim olarak çizilir; böylece tasarım her telefonda aynı görünür. */
public final class Widgets {
    public static final int ALL = 0, DAYS = 1, QUESTION = 2, DISTANCE = 3;
    static final Class<?>[] PROVIDERS = {WidgetAll.class, WidgetDays.class, WidgetQuestion.class, WidgetDistance.class};
    static final String[] TABS = {"home", "home", "question", "distance"};
    private static final int[][] DEFAULT_DP = {{320, 170}, {160, 160}, {320, 170}, {160, 160}};

    static final int BG1 = 0xFF2A0E2E, BG2 = 0xFF6B1D48, ACCENT = 0xFFFF9EBB, LABEL = 0xD9FFC2D6, MUTED = 0xB3FFFFFF;

    private Widgets() {}

    public static void updateAll(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            Snapshot s = new Snapshot(Store.of(c));
            for (int k = 0; k < PROVIDERS.length; k++) {
                for (int id : m.getAppWidgetIds(new ComponentName(c, PROVIDERS[k]))) update(c, m, id, k, s);
            }
        } catch (Exception ignored) {}
    }

    static void update(Context c, AppWidgetManager m, int id, int kind) {
        update(c, m, id, kind, new Snapshot(Store.of(c)));
    }

    private static void update(Context c, AppWidgetManager m, int id, int kind, Snapshot s) {
        Bundle o = m.getAppWidgetOptions(id);
        int wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        if (wDp <= 0 || hDp <= 0) { wDp = DEFAULT_DP[kind][0]; hDp = DEFAULT_DP[kind][1]; }
        float density = c.getResources().getDisplayMetrics().density;
        float sc = density;
        double maxPx = 900_000;
        if (wDp * hDp * sc * sc > maxPx) sc = (float) Math.sqrt(maxPx / (wDp * hDp));

        Bitmap b = render(s, kind, Math.round(wDp * sc), Math.round(hDp * sc), sc);
        RemoteViews v = new RemoteViews(c.getPackageName(), Res.LAYOUT_WIDGET);
        v.setImageViewBitmap(Res.ID_IMG, b);
        v.setContentDescription(Res.ID_IMG, describe(s, kind));
        Intent i = new Intent(c, MainActivity.class).putExtra("tab", TABS[kind])
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        v.setOnClickPendingIntent(Res.ID_IMG, PendingIntent.getActivity(c, 100 + kind, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(id, v);
    }

    // ------------------------------------------------------------ data snapshot
    static final class Snapshot {
        final boolean paired;
        final String pName, question, mine, theirs, start, meet;
        final double km;
        final long pLocT, myLocT, now;

        Snapshot(Store st) {
            paired = st.paired();
            pName = st.partnerName();
            long t = Store.today();
            question = Questions.forDay(t, st.seed());
            mine = st.myAnswer(t);
            theirs = st.partnerAnswer(t);
            start = st.start();
            meet = st.meet();
            km = st.distanceKm();
            double[] pl = st.partnerLoc(), ml = st.myLoc();
            pLocT = pl == null ? 0 : (long) pl[2];
            myLocT = ml == null ? 0 : (long) ml[2];
            now = System.currentTimeMillis();
        }
    }

    // ------------------------------------------------------------ texts (UI ile ortak mantık)
    static long daysTogether(String start) {
        if (start.isEmpty()) return -1;
        try { return ChronoUnit.DAYS.between(LocalDate.parse(start), LocalDate.now()); } catch (Exception e) { return -1; }
    }

    static String counterFooter(Snapshot s) {
        LocalDate today = LocalDate.now();
        if (!s.meet.isEmpty()) {
            try {
                long d = ChronoUnit.DAYS.between(today, LocalDate.parse(s.meet));
                if (d == 0) return "Bugün buluşuyoruz 💞";
                if (d == 1) return "Yarın buluşuyoruz 💞";
                if (d > 1) return "Buluşmaya " + d + " gün ✈";
            } catch (Exception ignored) {}
        }
        long days = daysTogether(s.start);
        if (days < 0) return "Tarihinizi seçin";
        if (days == 0) return "Bugün başladı 💞";
        LocalDate st = LocalDate.parse(s.start);
        int years = (int) ChronoUnit.YEARS.between(st, today);
        if (years > 0 && st.plusYears(years).equals(today)) return "Bugün " + years + ". yıl dönümümüz 🎉";
        if (days % 100 == 0) return "Bugün " + fmt(days) + ". gün 🎉";
        long toHundred = 100 - days % 100;
        long toAnniv = ChronoUnit.DAYS.between(today, st.plusYears(years + 1));
        if (toAnniv <= toHundred) return (years + 1) + ". yıl dönümüne " + toAnniv + " gün";
        return fmt(days + toHundred) + ". güne " + toHundred + " gün";
    }

    static String ago(long t, long now) {
        if (t <= 0) return "";
        long m = Math.max(0, (now - t) / 60000);
        if (m < 2) return "az önce";
        if (m < 60) return m + " dk önce";
        long h = m / 60;
        if (h < 24) return h + " sa önce";
        return (h / 24) + " gün önce";
    }

    static String[] distanceParts(double km) {
        if (km < 0) return null;
        if (km < 0.25) return new String[]{"💞", "yan yanasınız"};
        if (km < 1) return new String[]{String.valueOf(Math.round(km * 100) * 10), "m"};
        if (km < 10) return new String[]{String.format("%.1f", km).replace('.', ','), "km"};
        return new String[]{fmt(Math.round(km)), "km"};
    }

    static String fmt(long n) {
        String s = String.valueOf(Math.abs(n));
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            if (i > 0 && (s.length() - i) % 3 == 0) b.append('.');
            b.append(s.charAt(i));
        }
        return (n < 0 ? "-" : "") + b;
    }

    private static String describe(Snapshot s, int kind) {
        if (!s.paired) return "İkimiz: kurulum için dokun";
        long d = daysTogether(s.start);
        String days = d >= 0 ? fmt(d) + " gündür birlikte" : "";
        String[] dp = distanceParts(s.km);
        String dist = dp == null ? "" : "Aramızda " + dp[0] + " " + dp[1];
        switch (kind) {
            case DAYS: return days;
            case DISTANCE: return dist;
            case QUESTION: return "Günün sorusu: " + s.question;
            default: return days + ". " + dist + ". Günün sorusu: " + s.question;
        }
    }

    // ------------------------------------------------------------ drawing
    static Bitmap render(Snapshot s, int kind, int w, int h, float sc) {
        Bitmap b = Bitmap.createBitmap(Math.max(w, 1), Math.max(h, 1), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        float r = Math.min(Math.min(w, h) * 0.12f, 26 * sc);
        background(c, w, h, r);
        float pad = Math.min(w, h) * 0.07f;
        RectF in = new RectF(pad, pad, w - pad, h - pad);

        if (!s.paired) { drawSetup(c, in); return b; }
        switch (kind) {
            case DAYS: drawDays(c, s, in); break;
            case DISTANCE: drawDistance(c, s, in); break;
            case QUESTION: drawQuestion(c, s, in, 4); break;
            default: {
                float gap = pad * 0.6f;
                float topH = (in.height() - gap) * 0.54f;
                RectF l = new RectF(in.left, in.top, in.centerX() - gap / 2, in.top + topH);
                RectF rr = new RectF(in.centerX() + gap / 2, in.top, in.right, in.top + topH);
                RectF q = new RectF(in.left, l.bottom + gap, in.right, in.bottom);
                tile(c, l, r * 0.7f);
                tile(c, rr, r * 0.7f);
                drawDays(c, s, inset(l, Math.min(l.width(), l.height()) * 0.06f));
                drawDistance(c, s, inset(rr, Math.min(rr.width(), rr.height()) * 0.06f));
                drawQuestion(c, s, inset(q, q.height() * 0.04f), 2);
            }
        }
        return b;
    }

    private static RectF inset(RectF r, float d) { return new RectF(r.left + d, r.top + d, r.right - d, r.bottom - d); }

    private static void background(Canvas c, int w, int h, float r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, w, h, BG1, BG2, Shader.TileMode.CLAMP));
        RectF all = new RectF(0, 0, w, h);
        c.drawRoundRect(all, r, r, p);
        Paint g = new Paint(Paint.ANTI_ALIAS_FLAG);
        float gr = Math.max(w, h) * 0.75f;
        g.setShader(new RadialGradient(w * 0.95f, h * 0.05f, gr, 0x55FF6F9F, 0x00FF6F9F, Shader.TileMode.CLAMP));
        c.drawRoundRect(all, r, r, g);
    }

    private static void tile(Canvas c, RectF r, float radius) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0x1AFFFFFF);
        c.drawRoundRect(r, radius, radius, p);
    }

    private static TextPaint paint(int color, Typeface tf, float size) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setTypeface(tf);
        p.setTextSize(size);
        return p;
    }

    private static final Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);
    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final Typeface REGULAR = Typeface.create("sans-serif", Typeface.NORMAL);
    private static final Typeface ITALIC = Typeface.create("sans-serif", Typeface.ITALIC);

    private static void fit(Paint p, String t, float maxW) {
        float w = p.measureText(t);
        if (w > maxW && w > 0) p.setTextSize(p.getTextSize() * maxW / w);
    }

    private static void label(Canvas c, String t, float x, float y, float size, float maxW, Paint.Align a) {
        TextPaint p = paint(LABEL, MEDIUM, size);
        p.setLetterSpacing(0.14f);
        p.setTextAlign(a);
        fit(p, t, maxW);
        c.drawText(t, x, y, p);
    }

    /** Büyük sayı + küçük birim, yatayda ortalı. */
    private static void bigValue(Canvas c, String num, String unit, RectF r, float baseline, float size) {
        TextPaint np = paint(Color.WHITE, BOLD, size);
        TextPaint up = paint(ACCENT, MEDIUM, size * 0.34f);
        String u = unit.isEmpty() ? "" : " " + unit;
        float total = np.measureText(num) + up.measureText(u);
        float maxW = r.width() * 0.94f;
        if (total > maxW) {
            float k = maxW / total;
            np.setTextSize(np.getTextSize() * k);
            up.setTextSize(up.getTextSize() * k);
            total = maxW;
        }
        float x = r.centerX() - total / 2;
        c.drawText(num, x, baseline, np);
        c.drawText(u, x + np.measureText(num), baseline, up);
    }

    private static void footer(Canvas c, String t, RectF r, float y, float size, int color) {
        TextPaint p = paint(color, REGULAR, size);
        p.setTextAlign(Paint.Align.CENTER);
        String e = TextUtils.ellipsize(t, p, r.width() * 0.98f, TextUtils.TruncateAt.END).toString();
        c.drawText(e, r.centerX(), y, p);
    }

    private static void drawSetup(Canvas c, RectF r) {
        float H = r.height();
        TextPaint p = paint(Color.WHITE, BOLD, H * 0.22f);
        p.setTextAlign(Paint.Align.CENTER);
        fit(p, "İkimiz 💞", r.width() * 0.9f);
        c.drawText("İkimiz 💞", r.centerX(), r.top + H * 0.52f, p);
        footer(c, "Kurmak için dokun", r, r.top + H * 0.80f, H * 0.11f, MUTED);
    }

    private static void drawDays(Canvas c, Snapshot s, RectF r) {
        float H = r.height(), W = r.width();
        float base = Math.min(H, W * 1.1f);
        label(c, "BİRLİKTE", r.centerX(), r.top + base * 0.15f, base * 0.095f, W * 0.9f, Paint.Align.CENTER);
        long d = daysTogether(s.start);
        if (d < 0) bigValue(c, "♥", "", r, r.top + H * 0.64f, base * 0.40f);
        else bigValue(c, fmt(d), "gün", r, r.top + H * 0.64f, base * 0.40f);
        footer(c, counterFooter(s), r, r.bottom - H * 0.06f, base * 0.085f, MUTED);
    }

    private static void drawDistance(Canvas c, Snapshot s, RectF r) {
        float H = r.height(), W = r.width();
        float base = Math.min(H, W * 1.1f);
        label(c, "ARAMIZDA", r.centerX(), r.top + base * 0.15f, base * 0.095f, W * 0.9f, Paint.Align.CENTER);
        String[] parts = distanceParts(s.km);
        String foot;
        if (parts == null) {
            bigValue(c, "📍", "", r, r.top + H * 0.62f, base * 0.30f);
            foot = s.myLocT == 0 ? "Konumunu paylaş" : s.pName + " bekleniyor";
        } else if (parts[0].equals("💞")) {
            bigValue(c, "💞", "", r, r.top + H * 0.62f, base * 0.34f);
            foot = "Yan yanasınız";
        } else {
            bigValue(c, parts[0], parts[1], r, r.top + H * 0.64f, base * 0.40f);
            foot = s.pName + " · " + ago(s.pLocT, s.now);
        }
        footer(c, foot, r, r.bottom - H * 0.06f, base * 0.085f, MUTED);
    }

    private static void drawQuestion(Canvas c, Snapshot s, RectF r, int maxLinesWanted) {
        float H = r.height(), W = r.width();
        float labelSize = Math.min(H * (maxLinesWanted > 2 ? 0.095f : 0.15f), W * 0.045f);
        label(c, "GÜNÜN SORUSU", r.left, r.top + labelSize, labelSize, W, Paint.Align.LEFT);

        // durum satırı
        boolean both = !s.mine.isEmpty() && !s.theirs.isEmpty();
        String status;
        if (both) status = s.pName + ": “" + s.theirs.replace('\n', ' ') + "”";
        else status = (s.mine.isEmpty() ? "✎ Cevabını bekliyor" : "✓ Cevapladın") + "    "
                + (s.theirs.isEmpty() ? "⏳ " + s.pName + " bekleniyor" : "✓ " + s.pName + " cevapladı");
        float statusSize = labelSize * 1.05f;
        TextPaint sp = paint(both ? ACCENT : MUTED, both ? ITALIC : REGULAR, statusSize);
        String st = TextUtils.ellipsize(status, sp, W, TextUtils.TruncateAt.END).toString();
        c.drawText(st, r.left, r.bottom - statusSize * 0.25f, sp);

        // soru metni
        float top = r.top + labelSize * 1.7f;
        float bottom = r.bottom - statusSize * 1.6f;
        float avail = bottom - top;
        float size = Math.min(avail / (maxLinesWanted > 2 ? 2.6f : 1.6f), W * 0.075f);
        TextPaint qp = paint(Color.WHITE, MEDIUM, size);
        StaticLayout l = null;
        for (int i = 0; i < 8; i++) {
            int maxLines = Math.max(1, (int) (avail / (qp.getTextSize() * 1.22f)));
            l = StaticLayout.Builder.obtain(s.question, 0, s.question.length(), qp, (int) W)
                    .setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END)
                    .setLineSpacing(0, 1.05f).setAlignment(Layout.Alignment.ALIGN_NORMAL).build();
            boolean truncated = l.getLineCount() > 0 && l.getEllipsisCount(l.getLineCount() - 1) > 0;
            if (!truncated || i == 7) break;
            qp.setTextSize(qp.getTextSize() * 0.9f);
        }
        float th = l.getHeight();
        c.save();
        c.translate(r.left, top + Math.max(0, (avail - th) / 2));
        l.draw(c);
        c.restore();
    }
}
