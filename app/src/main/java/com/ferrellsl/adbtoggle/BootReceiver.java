package com.ferrellsl.adbtoggle;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;

/**
 * With "Keep on" set: after a restart, and whenever Wi-Fi connects, turn Wireless debugging on.
 * Android delays jobs of rarely opened apps for hours, so the job alone isn't enough; a network
 * callback with a PendingIntent reaches the app as soon as Wi-Fi is up, even when it isn't running.
 */
public class BootReceiver extends BroadcastReceiver {
    static final String ACTION_WIFI_UP = "com.ferrellsl.adbtoggle.WIFI_UP";

    @Override
    public void onReceive(Context c, Intent i) {
        if (!Adb.keepOn(c)) return;
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) {
            watchWifi(c);
            Adb.checkSoon(c);
        }
        Adb.keepOnCheck(c);
    }

    /** Asks Android to send ACTION_WIFI_UP here each time a Wi-Fi network becomes available. */
    static void watchWifi(Context c) {
        ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
        cm.registerNetworkCallback(
                new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(),
                wifiIntent(c));
    }

    static void unwatchWifi(Context c) {
        try {
            c.getSystemService(ConnectivityManager.class).unregisterNetworkCallback(wifiIntent(c));
        } catch (RuntimeException ignored) {
        }
    }

    private static PendingIntent wifiIntent(Context c) {
        return PendingIntent.getBroadcast(c, 0,
                new Intent(ACTION_WIFI_UP).setClass(c, BootReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
