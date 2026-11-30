package com.ferrellsl.adbtoggle;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** After a restart: with "Keep on" set, turn Wireless debugging on once Wi-Fi is up. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) && Adb.keepOn(c))
            Adb.checkSoon(c);
    }
}
