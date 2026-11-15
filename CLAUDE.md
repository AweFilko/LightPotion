# Light Potion – Prototype Firmware and Android App

Instructions for Claude Code. Read this whole file before writing any code.

## 1. Goal

Build the first working prototype of **Light Potion**: a small device that lights an RGB LED when an Android phone receives a notification.

- **Firmware** runs on an ESP32-C3 board and receives a short message over Bluetooth LE, then plays a light animation.
- **Android app** reads incoming notifications, works out their category, and sends only that category to the board.

Privacy rule: the notification text, title and sender must never leave the phone or appear in logs. Only a category and an urgency value are sent.

## 2. Prototype hardware

| Part | Detail |
|---|---|
| Board | ESP32-C3 "Super Mini" (USB-C, no battery, powered from USB) |
| LED | 1 to 2 WS2812 RGB LED modules (red breakout board, chainable) |
| Wiring | LED GND to board G, LED 5V pin to board 3V3, LED DI to board **GPIO4** |
| Extra | Solderless breadboard, Dupont jumper wires, USB-C data cable |

Hardware notes for the code:

- LED data pin is **GPIO4**. Keep it in one constant so it can be changed.
- Do not use GPIO2, GPIO8 or GPIO9 for the LED. They affect booting, and GPIO8 drives the on-board LED.
- If the LED flickers or shows wrong colours at 3.3 V, the owner will move the LED supply to the 5V pin and add a 330 ohm resistor in the data line. No code change is needed.
- There is no battery, no MOSFET switch and no button in this prototype. Do not write code for them.

## 3. Repository layout

Create this structure:

```
light-potion/
  README.md
  firmware/
    platformio.ini
    include/config.h
    src/main.cpp
    src/led_effect.cpp
    src/led_effect.h
    src/ble_service.cpp
    src/ble_service.h
  android/
    (Gradle project, Kotlin, Jetpack Compose)
```

## 4. BLE protocol (shared contract)

Both sides must use exactly this contract.

| Item | Value |
|---|---|
| Device name | `LightPotion` |
| Service UUID | `4c50ff00-7a31-4e2b-9c5d-8f1a2b3c4d5e` |
| Notify characteristic UUID | `4c50ff01-7a31-4e2b-9c5d-8f1a2b3c4d5e` |
| Characteristic properties | Write and Write Without Response |
| Payload | exactly **2 bytes**: `[category, urgency]` |

Category byte:

| Value | Meaning | LED colour |
|---|---|---|
| 0 | other | white |
| 1 | call | green |
| 2 | message | blue |
| 3 | email | yellow |

Urgency byte: `0` = normal, `1` = high.

Rules:

- Ignore any write that is not exactly 2 bytes, or has an unknown category or urgency. Log a short warning on serial. Never crash.
- The device advertises the service UUID, so the app can scan by UUID.
- No pairing or bonding in the prototype. Leave a clear `TODO` comment where encryption would be added later.

## 5. Firmware

### 5.1 Toolchain

- PlatformIO with the Arduino framework.
- Libraries: `h2zero/NimBLE-Arduino` for Bluetooth and `fastled/FastLED` for the LED. Pin library versions in `platformio.ini`.
- Suggested `platformio.ini` base:

```ini
[env:supermini]
platform = espressif32
board = esp32-c3-devkitm-1
framework = arduino
monitor_speed = 115200
build_flags =
  -DARDUINO_USB_MODE=1
  -DARDUINO_USB_CDC_ON_BOOT=1
lib_deps =
  h2zero/NimBLE-Arduino
  fastled/FastLED
```

If the build or upload fails, find the cause and fix it. Do not guess library versions. Check what installs.

### 5.2 `config.h`

Put every tunable value here, with comments:

- `LED_PIN` (4), `NUM_LEDS` (1, easy to raise to 2 or 3)
- `LED_MAX_BRIGHTNESS` (limit to about 80 of 255, to protect the USB port and the eyes)
- animation durations, colour table, device name, UUIDs

### 5.3 Behaviour

- On boot the LED stays off. Print the firmware version and device name on serial.
- Start advertising. Re-start advertising automatically after a disconnect.
- On a valid write, start the **notification animation**. If an animation is already running, restart it with the new colour.

**Animation (non-blocking, based on `millis()`, never `delay()`):**

1. Flicker phase for about 1800 ms. Every 40 to 90 ms (random) set a random brightness between 30 percent and 100 percent of the colour.
2. Fade phase for about 700 ms. Brightness falls smoothly from the last level to zero.
3. LED off, back to idle.

Total is about 2.5 s. For urgency `1`, run about 3 s and use full brightness. All timings are constants in `config.h`.

Keep the animation code separate (`led_effect.*`) from the Bluetooth code (`ble_service.*`) so it can be reused with other LED shapes later.

### 5.4 Serial log

Print one short line per event, for example `BLE connected`, `RX category=2 urgency=0`, `animation start`. No other chatter.

## 6. Android app

### 6.1 Stack

- Kotlin, Jetpack Compose, Material 3.
- `minSdk` 26, latest stable `targetSdk` and Android Gradle Plugin that you can verify builds.
- Package name: `com.lightpotion.app`.
- Use the Android BLE APIs (`BluetoothLeScanner`, `BluetoothGatt`) with Kotlin coroutines. No third-party BLE library unless the plain API proves unworkable. If you add one, explain why.

### 6.2 Features

1. **Permissions screen** that shows a checklist and opens the right system screen for each item:
   - Bluetooth scan and connect (`BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`, Android 12 and later), or location for older versions
   - Post notifications (`POST_NOTIFICATIONS`, Android 13 and later)
   - Notification access (the listener, enabled by the user in system settings)
   - Battery optimisation exemption (optional, recommended)
2. **Connection**: scan for the service UUID, connect to the first matching device, remember its address, and reconnect automatically when it comes back in range. Use a backoff when a connection fails. Serialise GATT operations, and retry once on GATT error 133.
3. **Foreground service** (type `connectedDevice`) that keeps the connection alive, with a low-importance persistent notification. The app must ignore this notification in the listener.
4. **Notification listener** (`NotificationListenerService`) that maps each new notification to a category and writes `[category, urgency]` to the device.
5. **Home screen** that shows connection state (disconnected, scanning, connected), the last category sent, and four test buttons: Call, Message, Email, Other. The test buttons send the bytes without any real notification.

### 6.3 Category mapping

Map `Notification.category` as follows:

| Android category | Byte |
|---|---|
| `CATEGORY_CALL` | 1 |
| `CATEGORY_MESSAGE`, `CATEGORY_SOCIAL` | 2 |
| `CATEGORY_EMAIL` | 3 |
| anything else | 0 |

Urgency is `1` for `CATEGORY_CALL`, or when the notification priority is high or max. Otherwise it is `0`.

Skip these notifications completely, with no write:

- ongoing notifications (`FLAG_ONGOING_EVENT`)
- group summaries (`FLAG_GROUP_SUMMARY`)
- notifications from the app's own package

Throttle writes to at most one per 500 ms.

### 6.4 Privacy rules (hard requirements)

- Read only `category`, `flags` and priority from a notification. Never read, store, send or log the title, text, sender or extras.
- Do not request internet permission. The app needs none.
- Do not add analytics or crash-reporting libraries.

### 6.5 Structure

Keep the code simple and split by responsibility:

- `ble/` – scanning, connection, write queue
- `notify/` – listener service and category mapping (pure function, unit tested)
- `service/` – foreground service
- `ui/` – Compose screens

## 7. Working order for Claude Code

1. Make a short plan and show it before coding.
2. Build the **firmware** first. Confirm it compiles with `pio run`.
3. Test the firmware **without the app** using the free nRF Connect app on Android:
   - connect to `LightPotion`
   - open the service, write the bytes `02 00` to the characteristic
   - the LED should flicker blue and fade out
   The owner will do this test. Write the exact steps into `firmware/TESTING.md`.
4. Build the **Android app**. Confirm it compiles with `./gradlew assembleDebug`.
5. Write unit tests for the category mapping (every row of the table in 6.3, plus the skip rules).
6. Write `android/TESTING.md` with a manual checklist.
7. Commit after each step with a clear message.

Do not claim something works unless you ran it. You cannot test with real hardware, so say clearly what was compiled and tested and what still needs the owner to test on the device.

## 8. Acceptance criteria

- Firmware compiles and, on the real board, advertises as `LightPotion`.
- Writing `01 00`, `02 00`, `03 00` and `00 00` shows green, blue, yellow and white, each with flicker and fade, in about 2.5 s.
- Writing `02 01` runs about 3 s at full brightness.
- Writing a wrong payload (for example 1 byte, 3 bytes, or category 9) does nothing and does not crash the board.
- Animation never blocks Bluetooth.
- The app connects to the board, and the four test buttons trigger the LED.
- A real notification from a messaging app lights the LED blue. An email notification lights it yellow.
- The app reconnects after the board is unplugged and plugged back in.
- No notification text appears anywhere in the code paths, logs or the UI.

## 9. Out of scope for the prototype

- Battery, charging, power switch, MOSFET LED switching and low-power tuning
- Lid button or any physical button
- Bonding and encryption
- iPhone support
- Per-app filters, settings screens and colour customisation
- Enclosure and the potion-bottle design

## 10. Notes for later versions (do not implement now)

- The final board is the Seeed XIAO ESP32-C3 with a 250 mAh battery. Keep pin numbers and LED count in `config.h` so the port is easy.
- LED data pin on the final board is also GPIO4. Before cutting LED power in that version, the firmware must set the data pin low.
- Later versions add: battery-aware behaviour, longer BLE connection intervals for low power, bonding, per-app filters, and iPhone support through ANCS.
