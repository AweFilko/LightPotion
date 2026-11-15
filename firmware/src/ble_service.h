// BLE server for the Light Potion prototype.
// Advertises as LightPotion, exposes one writable characteristic and
// validates the 2-byte [category, urgency] payload. Valid payloads are
// handed to the callback; everything else is dropped with a warning.

#pragma once

#include <Arduino.h>

// Called with a validated category (0..CATEGORY_COUNT-1) and urgency (0..1).
typedef void (*BleNotificationCallback)(uint8_t category, uint8_t urgency);

// Initialise BLE, start the GATT server and begin advertising.
// Advertising restarts automatically after a disconnect.
void ble_service_begin(BleNotificationCallback callback);
