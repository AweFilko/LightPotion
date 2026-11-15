# Android app manual test checklist

Needs: the flashed board on USB power, a phone with the debug APK installed
(`./gradlew assembleDebug`, then `adb install app/build/outputs/apk/debug/app-debug.apk`).

## 1. First run and permissions

- [ ] Fresh install: the app opens on the **setup checklist**.
- [ ] **Bluetooth** row: tapping Allow shows the system dialog
      (Android 12+: Nearby devices; Android 11 and older: Location).
      After granting, the row shows a check mark.
- [ ] **App notifications** row (Android 13+): system dialog appears,
      row checks off after granting.
- [ ] **Notification access** row: opens the system listener settings.
      Enable Light Potion there, return with Back - row checks off.
- [ ] **Battery optimisation** row is marked optional; tapping Allow shows
      the exemption dialog.
- [ ] **Continue** stays disabled until the three required rows are granted.

## 2. Connection

- [ ] With the board powered, the home screen goes
      Scanning -> Connecting -> Connected, and the potion orb brightens.
- [ ] The persistent "Light Potion" notification is visible and silent
      (low importance).
- [ ] Unplug the board: state returns to Disconnected, then Scanning.
- [ ] Plug the board back in: the app reconnects by itself within
      roughly 30 s (backoff), without touching the app.

## 3. Test buttons

- [ ] The four buttons are enabled only while connected.
- [ ] **Call** - LED flickers green, longer and brighter (urgent).
- [ ] **Message** - LED flickers blue, ~2.5 s.
- [ ] **Email** - LED flickers yellow, ~2.5 s.
- [ ] **Other** - LED flickers white, ~2.5 s.
- [ ] "Last sent" on the home screen updates after each press.
- [ ] Mashing a button quickly does not flood the board
      (at most one write per 500 ms).

## 4. Real notifications

- [ ] A message from a messaging app (WhatsApp, Signal, SMS) lights the
      LED **blue**.
- [ ] An email notification lights the LED **yellow**.
- [ ] An incoming call lights the LED **green**, bright and long.
- [ ] A group summary alone (e.g. "5 new messages" stack header) does not
      trigger an extra flash.
- [ ] An ongoing notification (music player, navigation) does not trigger
      the LED.
- [ ] The app's own persistent notification does not trigger the LED.

## 5. Background behaviour

- [ ] Swipe the app away from recents: the service notification stays and
      a new message still lights the LED.
- [ ] After the phone was idle a while, notifications still reach the board
      (best with the battery exemption granted).

## 6. Privacy spot checks

- [ ] `adb logcat | grep -i lightpotion` while receiving messages: no
      notification title, text or sender appears - only states and
      category/urgency numbers.
- [ ] App info -> Permissions: no Internet-related entries;
      the APK requests no `INTERNET` permission.
