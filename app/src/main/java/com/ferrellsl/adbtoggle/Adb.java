/*
 * ADB Wi-Fi: turns on Android 11's Wireless debugging where Settings hides it.
 */
package com.ferrellsl.adbtoggle;

import android.Manifest;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.provider.Settings;

import java.net.Inet4Address;

/** Reads and changes the adb settings, and schedules the job that keeps it on. */
final class Adb {
    // Settings.Global names; adb_wifi_enabled is hidden in the SDK but has been the same since Android 11.
    private static final String ADB_ENABLED = "adb_enabled";
    private static final String ADB_WIFI_ENABLED = "adb_wifi_enabled";
    private static final String KEEP_ON = "keep_on";
    private static final String LAST_TRY = "last_try";
    private static final int JOB_PERIODIC = 1;
    private static final int JOB_NOW = 2;

    private Adb() {}

    /** True once "adb shell pm grant ... WRITE_SECURE_SETTINGS" has been run for this app. */
    static boolean granted(Context c) {
        return c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    static boolean isOn(Context c) {
        ContentResolver cr = c.getContentResolver();
        return Settings.Global.getInt(cr, ADB_WIFI_ENABLED, 0) == 1;
    }

    /** Turns Wireless debugging on or off. Returns false if the permission is missing. */
    static boolean set(Context c, boolean on) {
        if (!granted(c)) return false;
        ContentResolver cr = c.getContentResolver();
        try {
            if (on) {
                // Wireless debugging only runs while USB debugging (adb itself) is on.
                if (Settings.Global.getInt(cr, ADB_ENABLED, 0) != 1)
                    Settings.Global.putInt(cr, ADB_ENABLED, 1);
                Settings.Global.putInt(cr, ADB_WIFI_ENABLED, 1);
            } else {
                Settings.Global.putInt(cr, ADB_WIFI_ENABLED, 0);
            }
            return true;
        } catch (SecurityException e) {
            return false;
        }
    }

    /** True when the box is on Wi-Fi; Android 11 runs Wireless debugging only over Wi-Fi. */
    static boolean onWifi(Context c) {
        ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
        Network n = cm.getActiveNetwork();
        NetworkCapabilities caps = n == null ? null : cm.getNetworkCapabilities(n);
        return caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
    }

    /** The box's IPv4 address on its current network, or "" if it has none. */
    static String address(Context c) {
        ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
        Network n = cm.getActiveNetwork();
        LinkProperties lp = n == null ? null : cm.getLinkProperties(n);
        if (lp == null) return "";
        for (LinkAddress la : lp.getLinkAddresses())
            if (la.getAddress() instanceof Inet4Address)
                return la.getAddress().getHostAddress();
        return "";
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("adbtoggle", Context.MODE_PRIVATE);
    }

    static boolean keepOn(Context c) {
        return prefs(c).getBoolean(KEEP_ON, false);
    }

    /** "Keep on": turn it on after every restart, and back on whenever it drops. */
    static void setKeepOn(Context c, boolean keep) {
        prefs(c).edit().putBoolean(KEEP_ON, keep).apply();
        JobScheduler js = c.getSystemService(JobScheduler.class);
        if (!keep) {
            js.cancel(JOB_PERIODIC);
            js.cancel(JOB_NOW);
            BootReceiver.unwatchWifi(c);
            return;
        }
        BootReceiver.watchWifi(c);
        ComponentName job = new ComponentName(c, KeepOnJob.class);
        // Every 15 minutes (the shortest Android allows) while there's a network; survives restarts.
        js.schedule(new JobInfo.Builder(JOB_PERIODIC, job)
                .setPeriodic(15 * 60 * 1000L)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPersisted(true)
                .build());
        checkSoon(c);
    }

    /** Runs the keep-on check as soon as there's a network (after a restart, Wi-Fi takes a while). */
    static void checkSoon(Context c) {
        c.getSystemService(JobScheduler.class).schedule(
                new JobInfo.Builder(JOB_NOW, new ComponentName(c, KeepOnJob.class))
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                        .setOverrideDeadline(10 * 60 * 1000L)
                        .build());
    }

    /** What the keep-on job does: turn it back on if it's off and the box is on Wi-Fi. */
    static void keepOnCheck(Context c) {
        if (!(keepOn(c) && granted(c) && onWifi(c) && !isOn(c))) return;
        // On a network not yet "always allowed", each attempt puts up Android's
        // "Allow wireless debugging on this network?" prompt; don't stack them.
        long now = System.currentTimeMillis();
        SharedPreferences p = prefs(c);
        if (now - p.getLong(LAST_TRY, 0) < 2 * 60 * 1000L) return;
        p.edit().putLong(LAST_TRY, now).apply();
        set(c, true);
    }
}
