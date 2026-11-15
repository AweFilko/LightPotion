# Firmware test without the app (nRF Connect)

Tests the board end to end before the Light Potion app exists on the phone.
You need: the flashed board on USB power, an Android phone with the free
**nRF Connect for Mobile** app (Nordic Semiconductor, Play Store).

## 1. Flash and check the serial log

1. Connect the board over USB-C (data cable, not charge-only).
2. In `firmware/`, run `pio run -t upload`.
3. Run `pio device monitor`. After reset you should see:
   ```
   LightPotion fw 0.1.0
   BLE advertising
   ```
4. The LED must stay **off** after boot.

## 2. Connect with nRF Connect

1. Open nRF Connect, tab **Scanner**, pull down to refresh.
2. Find the device named **LightPotion**. (If the name is missing, look for a
   device advertising service `4c50ff00-7a31-4e2b-9c5d-8f1a2b3c4d5e`.)
3. Tap **Connect**. The serial monitor prints `BLE connected`.

## 3. Write a test payload

1. In the connected view, expand the service
   `4c50ff00-7a31-4e2b-9c5d-8f1a2b3c4d5e`.
2. Find the characteristic `4c50ff01-7a31-4e2b-9c5d-8f1a2b3c4d5e`
   (properties: Write, Write Without Response).
3. Tap the **up arrow** (send) icon on the characteristic.
4. Choose value type **BYTE ARRAY**, enter `0200`, press **Send**.
5. Expected: the LED flickers **blue** for about 1.8 s, then fades out over
   about 0.7 s. Serial prints `RX category=2 urgency=0` and `animation start`.

## 4. Full payload matrix

| Bytes  | Expected LED                              |
|--------|-------------------------------------------|
| `0000` | white flicker + fade, ~2.5 s               |
| `0100` | green flicker + fade, ~2.5 s               |
| `0200` | blue flicker + fade, ~2.5 s                |
| `0300` | yellow flicker + fade, ~2.5 s              |
| `0201` | blue, ~3 s, noticeably brighter (full)     |

## 5. Invalid payloads (board must not crash)

| Bytes    | Expected                                        |
|----------|--------------------------------------------------|
| `02`     | nothing; serial `WARN bad payload length 1`      |
| `020000` | nothing; serial `WARN bad payload length 3`      |
| `0900`   | nothing; serial `WARN bad payload values 9 0`    |
| `0205`   | nothing; serial `WARN bad payload values 2 5`    |

After each invalid write the board must still accept a valid one.

## 6. Reconnect behaviour

1. In nRF Connect press **Disconnect**. Serial prints `BLE disconnected`.
2. Pull down in the Scanner tab: LightPotion must be advertising again.
3. Connect and write `0100` - the LED must flicker green as before.

## 7. Animation never blocks Bluetooth

While an animation is running (send `0201` for the long one), immediately
write `0300`. The animation must restart in yellow without a disconnect.
