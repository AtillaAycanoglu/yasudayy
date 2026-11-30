package com.ikimiz.app;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

/** Konumu Google servislerine ihtiyaç duymadan, telefonun kendi konum yöneticisinden alır. */
final class Loc {
    interface Cb { void done(Location l); }

    private Loc() {}

    static boolean hasPerm(Context c) {
        return c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    /** Telefonun hafızadaki en yeni konumu (başka uygulamaların aldığı dahil). İzin yoksa null. */
    static Location lastKnown(Context c) {
        if (!hasPerm(c)) return null;
        LocationManager lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
        Location best = null;
        try {
            for (String p : lm.getProviders(true)) {
                try {
                    Location l = lm.getLastKnownLocation(p);
                    if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
                } catch (SecurityException ignored) {}
            }
        } catch (Exception ignored) {}
        return best;
    }

    /** Taze bir konum ister; 25 sn içinde gelmezse eldeki en iyi konumla döner. Ana thread'den çağrılmalı. */
    static void fetch(Context c, final Cb cb) {
        final Location last = lastKnown(c);
        if (last != null && System.currentTimeMillis() - last.getTime() < 3 * 60_000L) { cb.done(last); return; }
        final LocationManager lm = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
        final Handler h = new Handler(Looper.getMainLooper());
        final boolean[] finished = {false};
        final LocationListener[] holder = new LocationListener[1];
        final Runnable timeout = new Runnable() {
            public void run() {
                if (finished[0]) return;
                finished[0] = true;
                try { lm.removeUpdates(holder[0]); } catch (Exception ignored) {}
                cb.done(last);
            }
        };
        holder[0] = new LocationListener() {
            public void onLocationChanged(Location l) {
                if (finished[0]) return;
                finished[0] = true;
                h.removeCallbacks(timeout);
                try { lm.removeUpdates(this); } catch (Exception ignored) {}
                cb.done(l);
            }
            public void onStatusChanged(String p, int s, Bundle b) {}
            public void onProviderEnabled(String p) {}
            public void onProviderDisabled(String p) {}
        };
        boolean any = false;
        for (String p : new String[]{"fused", LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER}) {
            try {
                if (lm.isProviderEnabled(p)) {
                    lm.requestLocationUpdates(p, 0, 0, holder[0], Looper.getMainLooper());
                    any = true;
                }
            } catch (Exception ignored) {}
        }
        if (!any) { finished[0] = true; cb.done(last); return; }
        h.postDelayed(timeout, 25_000);
    }
}
