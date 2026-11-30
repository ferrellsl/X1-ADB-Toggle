package com.ferrellsl.adbtoggle;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** One screen for the TV remote: on/off, keep on, and the address to connect to. */
public class MainActivity extends Activity {
    private static final String GRANT =
            "adb shell pm grant com.ferrellsl.adbtoggle android.permission.WRITE_SECURE_SETTINGS";

    private TextView mState, mAddress, mHelp;
    private Button mToggle, mKeep;
    private PortFinder mPorts;
    private boolean mWasOn;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mTick = new Runnable() {
        @Override
        public void run() {
            refresh();
            mHandler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        mPorts = new PortFinder(this);
        mWasOn = Adb.isOn(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(48), dp(32), dp(48), dp(32));
        root.setBackgroundColor(Color.rgb(0x14, 0x24, 0x14));

        TextView title = text(34, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setText(R.string.app_name);
        root.addView(title);
        TextView sub = text(16, Color.rgb(0xb8, 0xf0, 0xb8));
        sub.setText("Turns on Wireless debugging, so adb can reach this box over the network.");
        root.addView(sub);

        mState = text(26, Color.WHITE);
        mState.setPadding(0, dp(24), 0, dp(4));
        root.addView(mState);
        mAddress = text(22, Color.WHITE);
        root.addView(mAddress);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setPadding(0, dp(20), 0, dp(20));
        mToggle = button(v -> {
            boolean on = !Adb.isOn(this);
            Adb.set(this, on);
            // Turning it off by hand means "off": stop the keep-on job from turning it back on.
            if (!on && Adb.keepOn(this)) Adb.setKeepOn(this, false);
            refresh();
        });
        mKeep = button(v -> {
            boolean keep = !Adb.keepOn(this);
            Adb.setKeepOn(this, keep);
            if (keep && !Adb.isOn(this)) Adb.set(this, true);
            refresh();
        });
        buttons.addView(mToggle);
        buttons.addView(mKeep);
        root.addView(buttons);

        mHelp = text(16, Color.rgb(0xc8, 0xc8, 0xc8));
        root.addView(mHelp);
        setContentView(root);
        mToggle.requestFocus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // A force-stop (or an update over adb) cancels the app's jobs and skips the next boot
        // broadcast; opening the app schedules "Keep on" again and applies it now.
        if (Adb.keepOn(this) && Adb.granted(this)) {
            Adb.setKeepOn(this, true);
            Adb.keepOnCheck(this);
        }
        mPorts.start();
        mHandler.post(mTick);
    }

    @Override
    protected void onPause() {
        mHandler.removeCallbacks(mTick);
        mPorts.stop();
        super.onPause();
    }

    private void refresh() {
        boolean granted = Adb.granted(this);
        boolean on = Adb.isOn(this);
        boolean wifi = Adb.onWifi(this);
        // A new port each time it turns on: drop the old one and search again.
        if (on != mWasOn) {
            mWasOn = on;
            mPorts.restart();
        }
        // Apps can't read adbd's port property (SELinux), so it comes from adbd's announcement.
        int port = on ? mPorts.port() : 0;
        String ip = Adb.address(this);

        mToggle.setEnabled(granted);
        mKeep.setEnabled(granted);
        mToggle.setText(on ? "Turn off" : "Turn on");
        mKeep.setText(Adb.keepOn(this) ? "Keep on: Yes" : "Keep on: No");

        if (!granted) {
            mState.setText("Not set up yet");
            mState.setTextColor(Color.rgb(0xff, 0xc0, 0x60));
            mAddress.setText(ip.isEmpty() ? "" : "This box: " + ip);
            mHelp.setText("Android lets only adb give an app this switch. Once, from a computer "
                    + "connected to this box with adb, run:\n\n" + GRANT
                    + "\n\nthen open this app again.");
            return;
        }
        if (on) {
            mState.setText("Wireless debugging is ON");
            mState.setTextColor(Color.rgb(0x80, 0xff, 0x80));
            mAddress.setText(port > 0 ? "adb connect " + ip + ":" + port
                    : (ip.isEmpty() ? "Starting..." : ip + "  (port: starting...)"));
        } else {
            mState.setText("Wireless debugging is off");
            mState.setTextColor(Color.WHITE);
            mAddress.setText(ip.isEmpty() ? "" : "This box: " + ip);
        }
        StringBuilder help = new StringBuilder();
        if (!wifi)
            help.append("This box isn't on Wi-Fi. Android 11 runs Wireless debugging only over "
                    + "Wi-Fi, so it turns itself off on Ethernet.\n\n");
        help.append("The port changes each time it turns on; computers that were allowed before "
                + "find it by themselves (adb devices), or use the address above.\n\n"
                + "The first time on a network, a message asks to allow wireless debugging on it: "
                + "choose Always allow.\n\n"
                + "Keep on: turns it on after every restart, and back on if it drops.");
        mHelp.setText(help);
    }

    private Button button(View.OnClickListener click) {
        Button b = new Button(this);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        b.setAllCaps(false);
        b.setMinWidth(dp(220));
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(16);
        b.setLayoutParams(lp);
        return b;
    }

    private TextView text(int sp, int color) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
