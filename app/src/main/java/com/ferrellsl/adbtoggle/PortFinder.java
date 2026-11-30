package com.ferrellsl.adbtoggle;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;

import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;

/**
 * Finds this box's Wireless debugging port the way adb does: adbd announces itself on the
 * network as _adb-tls-connect._tcp (apps aren't allowed to read the port's system property).
 */
final class PortFinder {
    private static final String TYPE = "_adb-tls-connect._tcp";

    private final NsdManager mNsd;
    private volatile int mPort;
    // A listener can be used for one search only, so each restart makes a new one.
    private NsdManager.DiscoveryListener mListener;

    PortFinder(Context c) {
        mNsd = c.getSystemService(NsdManager.class);
    }

    /** True if the address belongs to one of this box's own network interfaces. */
    private static boolean isThisBox(InetAddress a) {
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces()))
                for (InetAddress mine : Collections.list(ni.getInetAddresses()))
                    if (mine.equals(a)) return true;
        } catch (Exception ignored) {
        }
        return false;
    }

    /** The port last announced from this box, or 0. */
    int port() {
        return mPort;
    }

    /** Forgets the port and searches again (the port changes each time adb wifi turns on). */
    void restart() {
        stop();
        mPort = 0;
        start();
    }

    void start() {
        if (mListener != null) return;
        mListener = new NsdManager.DiscoveryListener() {
            @Override public void onDiscoveryStarted(String type) {}
            @Override public void onDiscoveryStopped(String type) {}
            @Override public void onStartDiscoveryFailed(String type, int code) {}
            @Override public void onStopDiscoveryFailed(String type, int code) {}
            @Override public void onServiceLost(NsdServiceInfo info) {}

            @Override
            public void onServiceFound(NsdServiceInfo info) {
                mNsd.resolveService(info, new NsdManager.ResolveListener() {
                    @Override public void onResolveFailed(NsdServiceInfo i, int code) {}

                    @Override
                    public void onServiceResolved(NsdServiceInfo i) {
                        // Other phones and boxes announce too: keep only this box's own.
                        if (i.getHost() != null && isThisBox(i.getHost()))
                            mPort = i.getPort();
                    }
                });
            }
        };
        try {
            mNsd.discoverServices(TYPE, NsdManager.PROTOCOL_DNS_SD, mListener);
        } catch (RuntimeException e) {
            mListener = null;
        }
    }

    void stop() {
        if (mListener == null) return;
        try {
            mNsd.stopServiceDiscovery(mListener);
        } catch (RuntimeException ignored) {
        }
        mListener = null;
    }
}
