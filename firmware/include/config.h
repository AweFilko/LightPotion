// Light Potion - prototype firmware configuration.
// Every tunable value lives here. The rest of the code only uses these names.

#pragma once

#include <FastLED.h>

// ---------------------------------------------------------------------------
// Firmware identity
// ---------------------------------------------------------------------------

#define FW_VERSION "0.1.0"

// ---------------------------------------------------------------------------
// LED hardware
// ---------------------------------------------------------------------------

// WS2812 data pin. Do not use GPIO2, GPIO8 or GPIO9: they affect booting,
// and GPIO8 drives the on-board LED.
#define LED_PIN 4

// Number of chained WS2812 modules. Raise to 2 or 3 for more LEDs.
#define NUM_LEDS 1

// Brightness cap for a normal notification (0-255). Kept at about 80 to
// protect the USB port and the eyes.
#define LED_BRIGHTNESS_NORMAL 80

// Brightness for an urgent notification (urgency byte 1): full scale.
#define LED_BRIGHTNESS_URGENT 255

// ---------------------------------------------------------------------------
// BLE contract (must match the Android app exactly)
// ---------------------------------------------------------------------------

#define BLE_DEVICE_NAME "LightPotion"
#define BLE_SERVICE_UUID "4c50ff00-7a31-4e2b-9c5d-8f1a2b3c4d5e"
#define BLE_NOTIFY_CHAR_UUID "4c50ff01-7a31-4e2b-9c5d-8f1a2b3c4d5e"

// Payload is exactly [category, urgency].
#define PAYLOAD_LENGTH 2

// Valid category bytes are 0..CATEGORY_COUNT-1, valid urgency is 0..URGENCY_MAX.
#define CATEGORY_COUNT 4
#define URGENCY_MAX 1

// Colour per category. Index = category byte.
// 0 other = white, 1 call = green, 2 message = blue, 3 email = yellow.
static const CRGB CATEGORY_COLORS[CATEGORY_COUNT] = {
    CRGB::White,
    CRGB::Green,
    CRGB::Blue,
    CRGB::Yellow,
};

// ---------------------------------------------------------------------------
// Animation timings (all in milliseconds)
// ---------------------------------------------------------------------------

// Normal notification: ~1800 ms flicker + ~700 ms fade = ~2.5 s total.
#define FLICKER_DURATION_MS 1800
#define FADE_DURATION_MS 700

// Urgent notification: ~2300 ms flicker + ~700 ms fade = ~3 s total.
#define FLICKER_DURATION_URGENT_MS 2300
#define FADE_DURATION_URGENT_MS 700

// During the flicker phase a new random brightness is picked every
// FLICKER_STEP_MIN_MS..FLICKER_STEP_MAX_MS.
#define FLICKER_STEP_MIN_MS 40
#define FLICKER_STEP_MAX_MS 90

// Random flicker brightness range, as percent of the brightness cap.
#define FLICKER_LEVEL_MIN_PCT 30
#define FLICKER_LEVEL_MAX_PCT 100
