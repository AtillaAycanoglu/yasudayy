package com.ikimiz.app;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

/** Dört widget türünün ortak davranışı: çiz, sonra arka planda eşitle. */
public abstract class WidgetBase extends AppWidgetProvider {
    abstract int kind();

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) Widgets.update(c, m, id, kind());
        SyncReceiver.schedule(c);
        if (System.currentTimeMillis() - Store.of(c).lastSync() > 5 * 60_000L) {
            final PendingResult r = goAsync();
            final Context app = c.getApplicationContext();
            new Thread(new Runnable() {
                public void run() {
                    try { Sync.run(app, false); } finally { r.finish(); }
                }
            }).start();
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
        Widgets.update(c, m, id, kind());
    }

    @Override
    public void onEnabled(Context c) { SyncReceiver.schedule(c); }
}
