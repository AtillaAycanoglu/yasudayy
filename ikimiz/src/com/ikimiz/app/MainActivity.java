package com.ikimiz.app;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/** Uygulama ekranı: arayüz assets/app/index.html içinde, veri ve ağ işleri Java tarafında. */
public class MainActivity extends Activity {
    private static final int REQ_LOC = 7;
    private WebView web;
    private Store store;
    private volatile String pendingTab = "";
    private boolean locating;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = Store.of(this);
        Window w = getWindow();
        w.setStatusBarColor(Widgets.BG1);
        w.setNavigationBarColor(0xFF1E0A21);

        web = new WebView(this);
        web.setBackgroundColor(Widgets.BG1);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setTextZoom(100);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String url) { return true; }
        });
        web.addJavascriptInterface(new Bridge(), "Native");
        readTab(getIntent());
        web.loadUrl("file:///android_asset/app/index.html");
        setContentView(web);
        SyncReceiver.schedule(this);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        readTab(i);
        js("window.openTab && openTab(" + quote(pendingTab) + ")");
        pendingTab = "";
    }

    private void readTab(Intent i) {
        String t = i == null ? null : i.getStringExtra("tab");
        if (t != null) pendingTab = t;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (store.paired()) {
            syncAsync(false);
            if (Loc.hasPerm(this)) locate(false);
        }
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("window.onBack ? onBack() : false", new ValueCallback<String>() {
            public void onReceiveValue(String v) {
                if (!"true".equals(v)) MainActivity.super.onBackPressed();
            }
        });
    }

    // ------------------------------------------------------------ helpers
    private void js(final String code) {
        runOnUiThread(new Runnable() {
            public void run() { if (web != null) web.evaluateJavascript(code, null); }
        });
    }

    private void notifyUi() { js("window.onNative && onNative()"); }

    private static String quote(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }

    private void syncAsync(final boolean force) {
        final Context app = getApplicationContext();
        js("window.setSyncing && setSyncing(true)");
        new Thread(new Runnable() {
            public void run() {
                boolean ok = Sync.run(app, force);
                notifyUi();
                js("window.setSyncing && setSyncing(false, " + ok + ")");
            }
        }).start();
    }

    private void changed() {
        Widgets.updateAll(this);
        notifyUi();
        syncAsync(true);
    }

    private void locate(boolean ask) {
        if (!Loc.hasPerm(this)) {
            if (ask) requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOC);
            return;
        }
        if (locating) return;
        locating = true;
        js("window.setLocating && setLocating(true)");
        Loc.fetch(this, new Loc.Cb() {
            public void done(Location l) {
                locating = false;
                js("window.setLocating && setLocating(false)");
                if (l != null) {
                    store.setMyLoc(l.getLatitude(), l.getLongitude(), Math.min(l.getTime(), System.currentTimeMillis()));
                    if (store.dirty()) changed(); else notifyUi();
                } else {
                    js("window.toast && toast('Konum alınamadı. Konum servisinin açık olduğundan emin ol.')");
                }
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        if (code != REQ_LOC) return;
        if (Loc.hasPerm(this)) locate(false);
        else notifyUi();
    }

    // ------------------------------------------------------------ JS köprüsü
    final class Bridge {
        @JavascriptInterface public String state() { return store.uiState(Loc.hasPerm(MainActivity.this)); }

        @JavascriptInterface public String tab() { String t = pendingTab; pendingTab = ""; return t; }

        @JavascriptInterface public String create(String name) {
            if (name == null || name.trim().isEmpty()) return "İsmini yazar mısın?";
            store.create(name);
            changed();
            return "";
        }

        @JavascriptInterface public String join(String name, String code) {
            if (name == null || name.trim().isEmpty()) return "İsmini yazar mısın?";
            if (!store.join(code, name)) return "Bu kod geçersiz görünüyor. Tamamını kopyaladığından emin ol.";
            changed();
            return "";
        }

        @JavascriptInterface public void setName(String n) { if (n != null && !n.trim().isEmpty()) { store.setName(n); changed(); } }

        @JavascriptInterface public void setDates(String start, String meet) { store.setDates(start, meet); changed(); }

        @JavascriptInterface public void answer(String text) { if (text != null) { store.answer(text); changed(); } }

        @JavascriptInterface public void sync() { syncAsync(false); }

        @JavascriptInterface public void locate() {
            runOnUiThread(new Runnable() { public void run() { MainActivity.this.locate(true); } });
        }

        @JavascriptInterface public void share() {
            String code = store.code();
            if (code == null) return;
            Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,
                    "İkimiz eşleşme kodum 💞\n\n" + code + "\n\nUygulamada \"Koda katıl\"a dokunup bu kodu yapıştır. Bu kodu başka kimseyle paylaşma.");
            startActivity(Intent.createChooser(i, "Kodu gönder"));
        }

        @JavascriptInterface public void copy(String text) {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("İkimiz", text));
        }

        @JavascriptInterface public String paste() {
            try {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                ClipData d = cm.getPrimaryClip();
                if (d == null || d.getItemCount() == 0) return "";
                CharSequence t = d.getItemAt(0).coerceToText(MainActivity.this);
                return t == null ? "" : t.toString();
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface public void appSettings() {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        }

        @JavascriptInterface public void unpair() { store.unpair(); Widgets.updateAll(MainActivity.this); notifyUi(); }
    }
}
