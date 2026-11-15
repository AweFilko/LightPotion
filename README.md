<h1 align="center">𝕷𝖎𝖌𝖍𝖙 𝕻𝖔𝖙𝖎𝖔𝖓</h1>

<p align="center"><em>Light Potion</em></p>

<p align="center">
A keychain flask that glows when your phone gets a notification.<br>
It flickers for a moment, then fades away.
</p>

---

## About

Light Potion is a small Bluetooth keychain gadget. An Android app reads the category of each incoming notification (call, message, email) and sends only that category to the device. The device answers with a short light show in a matching colour. The text of your notifications never leaves the phone.

The first design is a frosted-glass potion bottle with a cork lid, but the shape is not final. The electronics do not depend on it, so later versions may look different.

## Current phase

**Prototype, on the breadboard.**

| Phase | Status |
|---|---|
| Concept and requirements | Done |
| Technical documentation, schematic and 3D model | Done |
| Breadboard prototype (ESP32-C3 and WS2812 LED) | **In progress** |
| Android companion app | Next |
| Potion-bottle enclosure and battery version | Planned |
| iPhone support and new shapes | Later |

Light Potion is a concept in development and is not for sale.

## Built with

- ESP32-C3, Bluetooth Low Energy, WS2812 LEDs
- Kotlin for the Android app
- PlatformIO for the firmware

## Repository layout

```
firmware/   ESP32-C3 firmware (PlatformIO, Arduino framework)
android/    Companion app (Kotlin, Jetpack Compose)
```

## Building

**Firmware** - needs [PlatformIO](https://platformio.org):

```sh
cd firmware
pio run              # build
pio run -t upload    # flash the board
pio device monitor   # serial log at 115200 baud
```

**Android app** - needs an Android SDK (set `sdk.dir` in
`android/local.properties`) and JDK 17+:

```sh
cd android
./gradlew assembleDebug            # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest        # category mapping unit tests
```

Manual test checklists live in `firmware/TESTING.md` and `android/TESTING.md`.
