package com.ikimiz.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.location.Location;

/** Yarım saatte bir (telefon uyanıkken) eşin durumunu çeker ve widget'ları yeniler. Açılışta yeniden kurulur. */
public class SyncReceiver extends BroadcastReceiver {
    static final String ACTION = "com.ikimiz.app.SYNC";

    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        Intent i = new Intent(c, SyncReceiver.class).setAction(ACTION);
        PendingIntent pi = PendingIntent.getBroadcast(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long iv = AlarmManager.INTERVAL_HALF_HOUR;
        am.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + iv, iv, pi);
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        final Context app = c.getApplicationContext();
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()) || "android.intent.action.MY_PACKAGE_REPLACED".equals(intent.getAction()))
            schedule(app);
        final PendingResult r = goAsync();
        new Thread(new Runnable() {
            public void run() {
                try {
                    Location l = Loc.lastKnown(app);
                    if (l != null) {
                        double[] mine = Store.of(app).myLoc();
                        if (mine == null || l.getTime() > (long) mine[2])
                            Store.of(app).setMyLoc(l.getLatitude(), l.getLongitude(), l.getTime());
                    }
                    Sync.run(app, false);
                } catch (Exception ignored) {
                } finally {
                    r.finish();
                }
            }
        }).start();
    }
}
