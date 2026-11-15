package com.lightpotion.app.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout

/**
 * Owns the single BLE link to the Light Potion board.
 *
 * One supervising coroutine runs scan -> connect -> write-pump and starts
 * over with backoff whenever anything fails. Because every GATT call is
 * made from that one coroutine and each call suspends until its callback
 * fires, GATT operations are serialised by construction.
 *
 * Privacy: this layer only ever sees two bytes, [category, urgency].
 * Notification content does not exist here and is never logged.
 */
object BleConnectionManager {

    private const val TAG = "LightPotionBle"
    private const val PREFS_NAME = "light_potion"
    private const val PREF_DEVICE_ADDRESS = "device_address"

    private const val CONNECT_TIMEOUT_MS = 10_000L
    private const val GATT_OP_TIMEOUT_MS = 5_000L
    private const val GATT_ERROR_133 = 133
    private const val RETRY_133_DELAY_MS = 300L
    private const val BACKOFF_START_MS = 1_000L
    private const val BACKOFF_MAX_MS = 30_000L
    private const val WAIT_FOR_PERMISSION_MS = 3_000L

    /** At most one write per 500 ms; newer payloads replace queued ones. */
    private const val WRITE_MIN_INTERVAL_MS = 500L

    enum class ConnectionState { DISCONNECTED, SCANNING, CONNECTING, CONNECTED }

    data class SentPayload(val category: Int, val urgency: Int)

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _lastSent = MutableStateFlow<SentPayload?>(null)
    val lastSent: StateFlow<SentPayload?> = _lastSent.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sendChannel = Channel<ByteArray>(Channel.CONFLATED)

    private var appContext: Context? = null
    private var loopJob: Job? = null

    /** Starts the connection loop. Safe to call repeatedly. */
    @Synchronized
    fun start(context: Context) {
        appContext = context.applicationContext
        if (loopJob?.isActive == true) return
        loopJob = scope.launch { connectionLoop() }
    }

    /** Stops the loop and drops the connection. */
    @Synchronized
    fun stop() {
        loopJob?.cancel()
        loopJob = null
        _connectionState.value = ConnectionState.DISCONNECTED
    }

    /**
     * Queues a [category, urgency] payload. If the board is not connected,
     * or writes come faster than one per 500 ms, only the newest payload
     * is kept.
     */
    fun send(category: Int, urgency: Int) {
        sendChannel.trySend(byteArrayOf(category.toByte(), urgency.toByte()))
    }

    // ------------------------------------------------------------------
    // Connection loop
    // ------------------------------------------------------------------

    private class BleException(message: String) : Exception(message)
    private class GattStatusException(val status: Int) :
        Exception("GATT status $status")

    private class Session(
        val gatt: BluetoothGatt,
        val characteristic: BluetoothGattCharacteristic,
        val bridge: GattCallbackBridge,
    )

    @SuppressLint("MissingPermission") // the loop only runs with permissions granted
    private suspend fun connectionLoop() {
        var backoffMs = BACKOFF_START_MS
        while (true) {
            val context = appContext ?: return
            val adapter = adapter(context)
            if (adapter == null || !adapter.isEnabled || !hasBlePermissions(context)) {
                _connectionState.value = ConnectionState.DISCONNECTED
                delay(WAIT_FOR_PERMISSION_MS)
                continue
            }

            var session: Session? = null
            try {
                _connectionState.value = ConnectionState.SCANNING
                val device = scanForDevice(context, adapter)

                _connectionState.value = ConnectionState.CONNECTING
                session = connectWithRetry(context, device)
                rememberAddress(context, device.address)
                Log.i(TAG, "connected")
                _connectionState.value = ConnectionState.CONNECTED
                backoffMs = BACKOFF_START_MS

                // Drop anything queued while we were offline.
                sendChannel.tryReceive()
                pumpWrites(session)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                Log.w(TAG, "connection lost: ${e.message}")
            } finally {
                session?.let { closeQuietly(it.gatt) }
            }

            _connectionState.value = ConnectionState.DISCONNECTED
            delay(backoffMs)
            backoffMs = (backoffMs * 2).coerceAtMost(BACKOFF_MAX_MS)
        }
    }

    /** Writes queued payloads until the link drops, then throws. */
    @SuppressLint("MissingPermission")
    private suspend fun pumpWrites(session: Session): Unit = coroutineScope {
        val writer = launch {
            for (payload in sendChannel) {
                writePayload(session, payload)
                _lastSent.value =
                    SentPayload(payload[0].toInt(), payload[1].toInt())
                Log.i(TAG, "TX category=${payload[0]} urgency=${payload[1]}")
                delay(WRITE_MIN_INTERVAL_MS)
            }
        }
        val status = session.bridge.disconnected.await()
        writer.cancel()
        throw GattStatusException(status)
    }

    // ------------------------------------------------------------------
    // Scanning
    // ------------------------------------------------------------------

    @SuppressLint("MissingPermission")
    private suspend fun scanForDevice(
        context: Context,
        adapter: BluetoothAdapter,
    ): BluetoothDevice = suspendCancellableCoroutine { continuation ->
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            continuation.resumeWithException(BleException("scanner unavailable"))
            return@suspendCancellableCoroutine
        }

        // Always match the service UUID; additionally match the remembered
        // address so the board is found even if a scan record is truncated.
        val filters = buildList {
            add(
                ScanFilter.Builder()
                    .setServiceUuid(ParcelUuid(BleContract.SERVICE_UUID))
                    .build()
            )
            rememberedAddress(context)?.let { address ->
                add(ScanFilter.Builder().setDeviceAddress(address).build())
            }
        }
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        val resumed = AtomicBoolean(false)
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if (resumed.compareAndSet(false, true)) {
                    runCatching { scanner.stopScan(this) }
                    continuation.resume(result.device)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                if (resumed.compareAndSet(false, true)) {
                    continuation.resumeWithException(
                        BleException("scan failed, code $errorCode")
                    )
                }
            }
        }

        scanner.startScan(filters, settings, callback)
        continuation.invokeOnCancellation {
            runCatching { scanner.stopScan(callback) }
        }
    }

    // ------------------------------------------------------------------
    // Connecting
    // ------------------------------------------------------------------

    /** Connects and discovers services, retrying once on GATT error 133. */
    private suspend fun connectWithRetry(
        context: Context,
        device: BluetoothDevice,
    ): Session {
        return try {
            connectOnce(context, device)
        } catch (e: GattStatusException) {
            if (e.status != GATT_ERROR_133) throw e
            Log.w(TAG, "GATT 133, retrying once")
            delay(RETRY_133_DELAY_MS)
            connectOnce(context, device)
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun connectOnce(
        context: Context,
        device: BluetoothDevice,
    ): Session {
        val bridge = GattCallbackBridge()
        val gatt = device.connectGatt(
            context, false, bridge, BluetoothDevice.TRANSPORT_LE
        ) ?: throw BleException("connectGatt returned null")

        try {
            withTimeout(CONNECT_TIMEOUT_MS) { bridge.connected.await() }
            withTimeout(GATT_OP_TIMEOUT_MS) {
                if (!gatt.discoverServices()) {
                    throw BleException("discoverServices rejected")
                }
                bridge.servicesDiscovered.await()
            }
            val service = gatt.getService(BleContract.SERVICE_UUID)
                ?: throw BleException("service not found")
            val characteristic = service.getCharacteristic(BleContract.NOTIFY_CHAR_UUID)
                ?: throw BleException("characteristic not found")
            return Session(gatt, characteristic, bridge)
        } catch (e: Exception) {
            closeQuietly(gatt)
            throw e
        }
    }

    // ------------------------------------------------------------------
    // Writing
    // ------------------------------------------------------------------

    @SuppressLint("MissingPermission")
    private suspend fun writePayload(session: Session, payload: ByteArray) {
        val result = CompletableDeferred<Int>()
        session.bridge.writeResult = result

        val accepted = if (Build.VERSION.SDK_INT >= 33) {
            session.gatt.writeCharacteristic(
                session.characteristic,
                payload,
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,
            ) == BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            session.characteristic.writeType =
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            @Suppress("DEPRECATION")
            session.characteristic.value = payload
            @Suppress("DEPRECATION")
            session.gatt.writeCharacteristic(session.characteristic)
        }
        if (!accepted) {
            session.bridge.writeResult = null
            throw BleException("write not accepted")
        }

        val status = try {
            withTimeout(GATT_OP_TIMEOUT_MS) { result.await() }
        } finally {
            session.bridge.writeResult = null
        }
        if (status != BluetoothGatt.GATT_SUCCESS) {
            throw GattStatusException(status)
        }
    }

    // ------------------------------------------------------------------
    // GATT callback bridge
    // ------------------------------------------------------------------

    private class GattCallbackBridge : BluetoothGattCallback() {
        val connected = CompletableDeferred<Unit>()
        val servicesDiscovered = CompletableDeferred<Unit>()
        val disconnected = CompletableDeferred<Int>()

        @Volatile
        var writeResult: CompletableDeferred<Int>? = null

        override fun onConnectionStateChange(
            gatt: BluetoothGatt,
            status: Int,
            newState: Int,
        ) {
            if (newState == BluetoothProfile.STATE_CONNECTED &&
                status == BluetoothGatt.GATT_SUCCESS
            ) {
                connected.complete(Unit)
                return
            }
            val error = GattStatusException(status)
            connected.completeExceptionally(error)
            servicesDiscovered.completeExceptionally(error)
            writeResult?.completeExceptionally(error)
            disconnected.complete(status)
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                servicesDiscovered.complete(Unit)
            } else {
                servicesDiscovered.completeExceptionally(GattStatusException(status))
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            writeResult?.complete(status)
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private fun adapter(context: Context): BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    @SuppressLint("MissingPermission")
    private fun closeQuietly(gatt: BluetoothGatt) {
        runCatching { gatt.disconnect() }
        runCatching { gatt.close() }
    }

    private fun rememberedAddress(context: Context): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(PREF_DEVICE_ADDRESS, null)

    private fun rememberAddress(context: Context, address: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(PREF_DEVICE_ADDRESS, address).apply()
    }

    /** Scan + connect permissions for the running Android version. */
    fun hasBlePermissions(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= 31) {
            granted(context, Manifest.permission.BLUETOOTH_SCAN) &&
                granted(context, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            granted(context, Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    private fun granted(context: Context, permission: String): Boolean =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
}
