package com.ferrellsl.adbtoggle;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.net.wifi.WifiManager;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Finds this box's Wireless debugging port the way adb does: adbd announces itself on the
 * network as _adb-tls-connect._tcp (apps aren't allowed to read the port's system property).
 */
final class PortFinder {
    private static final String TYPE = "_adb-tls-connect._tcp";
    private static final int FIXED_PORT = 5555;

    private final NsdManager mNsd;
    private final WifiManager.MulticastLock mMulticast;
    private volatile int mPort;
    // A listener can be used for one search only, so each restart makes a new one.
    private volatile NsdManager.DiscoveryListener mListener;

    PortFinder(Context c) {
        mNsd = c.getSystemService(NsdManager.class);
        mMulticast = c.getApplicationContext().getSystemService(WifiManager.class)
                .createMulticastLock("adbtoggle-mdns");
        mMulticast.setReferenceCounted(false);
    }

    /** True if something on this box accepts connections on the port (adbd listens on all addresses). */
    private static boolean listensHere(int port) {
        if (port <= 0) return false;
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 500);
            return true;
        } catch (Exception e) {
            return false;
        }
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
        LinkedBlockingQueue<NsdServiceInfo> found = new LinkedBlockingQueue<>();
        NsdManager.DiscoveryListener listener = new NsdManager.DiscoveryListener() {
            @Override public void onDiscoveryStarted(String type) {}
            @Override public void onDiscoveryStopped(String type) {}
            @Override public void onStartDiscoveryFailed(String type, int code) {}
            @Override public void onStopDiscoveryFailed(String type, int code) {}
            @Override public void onServiceLost(NsdServiceInfo info) {}

            @Override
            public void onServiceFound(NsdServiceInfo info) {
                found.add(info);
            }
        };
        mListener = listener;
        mMulticast.acquire();
        // Android 11 resolves one service at a time (a second resolve fails "already active"),
        // and other phones and boxes announce too, so resolve them one by one.
        Thread worker = new Thread(() -> {
            while (mListener == listener) {
                try {
                    NsdServiceInfo info = found.poll(1, TimeUnit.SECONDS);
                    if (info != null) check(info);
                    // Boxes set up with a fixed port (setprop persist.adb.tcp.port 5555, which
                    // needs root adb) always answer there; it's the simplest address to show.
                    else if (mPort == 0 && listensHere(FIXED_PORT)) mPort = FIXED_PORT;
                } catch (InterruptedException e) {
                    return;
                }
            }
        }, "PortFinder");
        worker.setDaemon(true);
        worker.start();
        try {
            mNsd.discoverServices(TYPE, NsdManager.PROTOCOL_DNS_SD, listener);
        } catch (RuntimeException e) {
            mListener = null;
        }
    }

    /** Resolves one announcement and keeps its port if it's this box's own. */
    private void check(NsdServiceInfo info) throws InterruptedException {
        for (int attempt = 0; attempt < 10; attempt++) {
            CountDownLatch done = new CountDownLatch(1);
            int[] result = {0, 0};      // port, failure code
            mNsd.resolveService(info, new NsdManager.ResolveListener() {
                @Override
                public void onResolveFailed(NsdServiceInfo i, int code) {
                    result[1] = code;
                    done.countDown();
                }

                @Override
                public void onServiceResolved(NsdServiceInfo i) {
                    result[0] = i.getPort();
                    done.countDown();
                }
            });
            boolean ok = done.await(5, TimeUnit.SECONDS);
            if (!ok) return;
            if (result[1] == NsdManager.FAILURE_ALREADY_ACTIVE) {
                Thread.sleep(300);
                continue;
            }
            // Every Android device calls itself Android.local, so another one's announcement
            // can resolve to this box's address. Only a port adbd answers on here is ours.
            if (listensHere(result[0])) mPort = result[0];
            return;
        }
    }

    void stop() {
        if (mListener == null) return;
        mMulticast.release();
        try {
            mNsd.stopServiceDiscovery(mListener);
        } catch (RuntimeException ignored) {
        }
        mListener = null;
    }
}
