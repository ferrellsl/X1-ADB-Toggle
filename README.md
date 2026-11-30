# ADB Wi-Fi

A home-screen button that turns on Android's **Wireless debugging** on TV boxes and other
devices whose Settings hide it. No more carrying a laptop and a USB cable to a box behind
the TV every time it restarts.

- **Turn on / Turn off**: switches Wireless debugging, and shows the address to connect to
  (`adb connect 192.168.x.x:port`).
- **Keep on**: turns it on after every restart and whenever Wi-Fi reconnects. Turning it off
  by hand also turns Keep on off.

Works with the TV remote (Android TV launcher banner) and on phones and tablets.

## Will it work on my box?

- **Android 11 or newer.** Wireless debugging first appeared in Android 11. On Android 9 or 10
  there's nothing for the app to switch on; use `adb tcpip 5555` over USB instead.
- **Any processor.** 32-bit or 64-bit ARM, or x86: the app has no native code.
- **One adb session to set it up** (see below). Android lets only adb hand an app this
  switch, so the box must be reachable by adb once, usually over USB.
- **Wi-Fi.** Android runs Wireless debugging only over Wi-Fi; on Ethernet it switches off.
- The firmware must include Android's "Allow wireless debugging on this network?" prompt.
  Stock Android does; a heavily stripped firmware might not, and then nothing can turn
  Wireless debugging on.

Tested on the GTMEDIA HDTV Converter X1 (Android 11, 32-bit ARM) and the Android emulator
(Android 16). Reports from other boxes are welcome: please open an issue with the model and
Android version.

## One-time setup per box

Android lets only adb give an app the switch (`WRITE_SECURE_SETTINGS`), so each box needs
adb once, over USB or the network:

```
adb install ADB-WiFi-1.4.apk
adb shell pm grant com.ferrellsl.adbtoggle android.permission.WRITE_SECURE_SETTINGS
```

(The APK is on the [Releases](../../releases) page.) Then open **ADB Wi-Fi** on the box and
press **Turn on**. The first time on a network, Android asks whether to allow wireless
debugging on it: tick **Always allow on this network** and press **Allow**. After that it
turns on with no questions. (Android remembers the access point, so a different access point,
such as another mesh node, asks once more.)

## GTMEDIA X1: a fixed port instead

The X1's adb runs as root (`adb shell id` shows uid 0), and its firmware has a hidden
"Internet adb" switch (`/vendor/etc/init/hw/init.oranth.rc`): with
`persist.vendor.adb.enable=1` it starts adb on port 5555 at every boot, over Wi-Fi **and**
Ethernet, with no app needed. Turn it on once:

```
adb shell setprop persist.vendor.adb.enable 1
```

adb restarts on port 5555 straight away (the current connection drops; reconnect with
`adb connect <its address>:5555`). **Never set it to 0**: that stops adb altogether.
(`persist.adb.tcp.port` doesn't work on the X1: the firmware sets service.adb.tcp.port to 0
at boot, which wins.) This app shows the 5555 address when it's there. Only computers
already allowed can connect (`ro.adb.secure=1`).

## Things to know

- **Wi-Fi only.** Android 11 runs Wireless debugging only over Wi-Fi; on Ethernet it turns
  itself off. (`adb tcpip 5555` over USB still works on Ethernet, until the next restart.)
- **The port changes** each time it turns on. Computers allowed before (USB "Always allow",
  or an earlier connection) find the box by themselves: `adb devices` after a few seconds, or
  `adb mdns services`. A computer that has never been allowed can't connect; these boxes
  have no pairing-code screen, so allow it once over USB.
- Android won't let an app read the port directly, so the app finds it the way adb does,
  from the box's own network announcement (`_adb-tls-connect._tcp`).



Android Studio's JDK and the Android SDK; `gradlew assembleRelease`. Release builds are
signed with the key named in `keystore.properties` beside `settings.gradle.kts` (not in git).
Minimum Android 11 (API 30).

## License

MIT; see [LICENSE](LICENSE).
