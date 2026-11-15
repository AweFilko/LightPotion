// Light Potion prototype firmware.
// ESP32-C3 Super Mini + WS2812 LED on GPIO4. Receives [category, urgency]
// over BLE and plays a flicker-and-fade animation in the matching colour.

#include <Arduino.h>

#include "ble_service.h"
#include "config.h"
#include "led_effect.h"

void setup() {
  Serial.begin(115200);
  Serial.printf("%s fw %s\n", BLE_DEVICE_NAME, FW_VERSION);

  randomSeed(esp_random());

  led_effect::begin();  // LED stays off until a notification arrives
  ble_service_begin(led_effect::start);
}

void loop() {
  led_effect::loop();
}
