// Non-blocking notification light effect for the WS2812 LED(s).
// Kept separate from the Bluetooth code so it can be reused with other
// LED shapes later.

#pragma once

#include <Arduino.h>

namespace led_effect {

// Set up FastLED and switch the LED off.
void begin();

// Start the notification animation for a category/urgency pair.
// If an animation is already running it restarts with the new colour.
// category must be < CATEGORY_COUNT, urgency 0 or 1 (validated by the caller).
void start(uint8_t category, uint8_t urgency);

// Drive the animation. Call on every pass of the main loop; never blocks.
void loop();

}  // namespace led_effect
