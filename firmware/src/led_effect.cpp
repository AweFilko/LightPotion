#include "led_effect.h"

#include <FastLED.h>

#include "config.h"

namespace led_effect {

namespace {

enum class Phase { IDLE, FLICKER, FADE };

CRGB leds[NUM_LEDS];

Phase phase = Phase::IDLE;
CRGB color = CRGB::Black;
uint8_t brightnessCap = LED_BRIGHTNESS_NORMAL;
uint32_t flickerDurationMs = FLICKER_DURATION_MS;
uint32_t fadeDurationMs = FADE_DURATION_MS;

uint32_t phaseStartMs = 0;
uint32_t nextFlickerStepMs = 0;
uint8_t currentLevel = 0;   // brightness currently shown, 0..255
uint8_t fadeStartLevel = 0; // level at the moment the fade began

void show(uint8_t level) {
  currentLevel = level;
  CRGB scaled = color;
  scaled.nscale8_video(level);
  fill_solid(leds, NUM_LEDS, scaled);
  FastLED.show();
}

void off() {
  currentLevel = 0;
  fill_solid(leds, NUM_LEDS, CRGB::Black);
  FastLED.show();
}

}  // namespace

void begin() {
  FastLED.addLeds<WS2812B, LED_PIN, GRB>(leds, NUM_LEDS);
  FastLED.setBrightness(255);  // levels are scaled per-frame in show()
  off();
}

void start(uint8_t category, uint8_t urgency) {
  color = CATEGORY_COLORS[category];
  if (urgency == 1) {
    brightnessCap = LED_BRIGHTNESS_URGENT;
    flickerDurationMs = FLICKER_DURATION_URGENT_MS;
    fadeDurationMs = FADE_DURATION_URGENT_MS;
  } else {
    brightnessCap = LED_BRIGHTNESS_NORMAL;
    flickerDurationMs = FLICKER_DURATION_MS;
    fadeDurationMs = FADE_DURATION_MS;
  }
  phase = Phase::FLICKER;
  phaseStartMs = millis();
  nextFlickerStepMs = phaseStartMs;  // first flicker step runs immediately
  Serial.println("animation start");
}

void loop() {
  if (phase == Phase::IDLE) {
    return;
  }

  const uint32_t now = millis();

  if (phase == Phase::FLICKER) {
    if (now - phaseStartMs >= flickerDurationMs) {
      phase = Phase::FADE;
      phaseStartMs = now;
      fadeStartLevel = currentLevel;
      return;
    }
    if ((int32_t)(now - nextFlickerStepMs) >= 0) {
      const uint8_t pct =
          random(FLICKER_LEVEL_MIN_PCT, FLICKER_LEVEL_MAX_PCT + 1);
      show((uint16_t)brightnessCap * pct / 100);
      nextFlickerStepMs = now + random(FLICKER_STEP_MIN_MS, FLICKER_STEP_MAX_MS + 1);
    }
    return;
  }

  // Phase::FADE - brightness falls smoothly from the last level to zero.
  const uint32_t elapsed = now - phaseStartMs;
  if (elapsed >= fadeDurationMs) {
    off();
    phase = Phase::IDLE;
    return;
  }
  show((uint32_t)fadeStartLevel * (fadeDurationMs - elapsed) / fadeDurationMs);
}

}  // namespace led_effect
