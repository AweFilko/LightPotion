#include "ble_service.h"

#include <NimBLEDevice.h>

#include "config.h"

namespace {

BleNotificationCallback notificationCallback = nullptr;

class ServerCallbacks : public NimBLEServerCallbacks {
  void onConnect(NimBLEServer *server, NimBLEConnInfo &connInfo) override {
    Serial.println("BLE connected");
  }

  void onDisconnect(NimBLEServer *server, NimBLEConnInfo &connInfo,
                    int reason) override {
    Serial.println("BLE disconnected");
    NimBLEDevice::startAdvertising();
  }
};

class NotifyCharCallbacks : public NimBLECharacteristicCallbacks {
  void onWrite(NimBLECharacteristic *characteristic,
               NimBLEConnInfo &connInfo) override {
    NimBLEAttValue value = characteristic->getValue();
    if (value.size() != PAYLOAD_LENGTH) {
      Serial.printf("WARN bad payload length %u\n", (unsigned)value.size());
      return;
    }
    const uint8_t category = value[0];
    const uint8_t urgency = value[1];
    if (category >= CATEGORY_COUNT || urgency > URGENCY_MAX) {
      Serial.printf("WARN bad payload values %u %u\n", category, urgency);
      return;
    }
    Serial.printf("RX category=%u urgency=%u\n", category, urgency);
    if (notificationCallback != nullptr) {
      notificationCallback(category, urgency);
    }
  }
};

}  // namespace

void ble_service_begin(BleNotificationCallback callback) {
  notificationCallback = callback;

  NimBLEDevice::init(BLE_DEVICE_NAME);
  // TODO: later versions add bonding and encryption here
  // (NimBLEDevice::setSecurityAuth) and make the characteristic require
  // an encrypted link. The prototype runs open by design.

  NimBLEServer *server = NimBLEDevice::createServer();
  server->setCallbacks(new ServerCallbacks());

  NimBLEService *service = server->createService(BLE_SERVICE_UUID);
  NimBLECharacteristic *characteristic = service->createCharacteristic(
      BLE_NOTIFY_CHAR_UUID, NIMBLE_PROPERTY::WRITE | NIMBLE_PROPERTY::WRITE_NR);
  characteristic->setCallbacks(new NotifyCharCallbacks());
  service->start();

  // The 128-bit service UUID fills the advertising packet, so the name
  // goes into the scan response. The app scans by service UUID.
  NimBLEAdvertising *advertising = NimBLEDevice::getAdvertising();
  advertising->addServiceUUID(BLE_SERVICE_UUID);
  advertising->setName(BLE_DEVICE_NAME);
  advertising->enableScanResponse(true);
  advertising->start();
  Serial.println("BLE advertising");
}
