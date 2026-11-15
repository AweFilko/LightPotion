package com.lightpotion.app.ble

import java.util.UUID

/**
 * The BLE contract shared with the firmware. Must match
 * `firmware/include/config.h` exactly.
 */
object BleContract {
    const val DEVICE_NAME = "LightPotion"

    val SERVICE_UUID: UUID = UUID.fromString("4c50ff00-7a31-4e2b-9c5d-8f1a2b3c4d5e")
    val NOTIFY_CHAR_UUID: UUID = UUID.fromString("4c50ff01-7a31-4e2b-9c5d-8f1a2b3c4d5e")

    /** Payload is exactly [category, urgency]. */
    const val PAYLOAD_LENGTH = 2
}
