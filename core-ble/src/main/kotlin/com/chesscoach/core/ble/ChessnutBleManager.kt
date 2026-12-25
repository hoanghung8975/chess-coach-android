package com.chesscoach.core.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.chesscoach.core.chess.Square
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Experimental Android Bluetooth LE client for Chessnut Air / Air+ / Go / Pro electronic boards.
 * Uses Chessnut's published GATT UUIDs (MTU 500, FEN stream, LED control, battery status).
 */
class ChessnutBleManager(private val context: Context) : ElectronicBoardController {

    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        manager?.adapter
    }

    private val _connectionState = MutableStateFlow(BleConnectionState.DISCONNECTED)
    override val connectionState: StateFlow<BleConnectionState> = _connectionState.asStateFlow()

    private val _discoveredBoards = MutableStateFlow<List<DiscoveredBoard>>(emptyList())
    override val discoveredBoards: StateFlow<List<DiscoveredBoard>> = _discoveredBoards.asStateFlow()

    private val _connectedBoardName = MutableStateFlow<String?>(null)
    override val connectedBoardName: StateFlow<String?> = _connectedBoardName.asStateFlow()

    private val _batteryStatus = MutableStateFlow<BatteryStatus?>(null)
    override val batteryStatus: StateFlow<BatteryStatus?> = _batteryStatus.asStateFlow()

    private val _boardFenEvents = MutableSharedFlow<String>(extraBufferCapacity = 32)
    override val boardFenEvents: SharedFlow<String> = _boardFenEvents.asSharedFlow()

    private var activeGatt: BluetoothGatt? = null
    private var cmdWriteChar: BluetoothGattCharacteristic? = null

    private fun hasPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val name = device.name ?: return
            if (!name.contains("Chessnut", ignoreCase = true)) return
            val entry = DiscoveredBoard(name = name, address = device.address)
            val current = _discoveredBoards.value
            if (current.none { it.address == entry.address }) {
                _discoveredBoards.value = current + entry
            }
        }
    }

    @SuppressLint("MissingPermission")
    override fun startScan() {
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            _connectionState.value = BleConnectionState.BLUETOOTH_UNAVAILABLE
            return
        }
        if (!hasPermissions()) {
            _connectionState.value = BleConnectionState.PERMISSION_REQUIRED
            return
        }
        _discoveredBoards.value = emptyList()
        _connectionState.value = BleConnectionState.SCANNING
        runCatching { adapter.bluetoothLeScanner?.startScan(scanCallback) }
    }

    @SuppressLint("MissingPermission")
    override fun stopScan() {
        if (!hasPermissions()) return
        runCatching { bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback) }
        if (_connectionState.value == BleConnectionState.SCANNING) {
            _connectionState.value = BleConnectionState.DISCONNECTED
        }
    }

    @SuppressLint("MissingPermission")
    override fun connect(address: String, name: String) {
        val adapter = bluetoothAdapter ?: run {
            _connectionState.value = BleConnectionState.BLUETOOTH_UNAVAILABLE
            return
        }
        if (!hasPermissions()) {
            _connectionState.value = BleConnectionState.PERMISSION_REQUIRED
            return
        }
        stopScan()
        disconnect()
        _connectionState.value = BleConnectionState.CONNECTING
        _connectedBoardName.value = name
        val device = adapter.getRemoteDevice(address)
        activeGatt = device.connectGatt(context, false, gattCallback)
    }

    @SuppressLint("MissingPermission")
    override fun disconnect() {
        cmdWriteChar = null
        activeGatt?.let {
            runCatching { it.disconnect() }
            runCatching { it.close() }
        }
        activeGatt = null
        _connectedBoardName.value = null
        _batteryStatus.value = null
        if (_connectionState.value != BleConnectionState.BLUETOOTH_UNAVAILABLE) {
            _connectionState.value = BleConnectionState.DISCONNECTED
        }
    }

    override fun highlightSquares(squares: Set<Square>) {
        writeCommand(ChessnutProtocolCodec.encodeLedCommand(squares))
    }

    @SuppressLint("MissingPermission")
    private fun writeCommand(bytes: ByteArray) {
        val gatt = activeGatt ?: return
        val ch = cmdWriteChar ?: return
        if (!hasPermissions()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeCharacteristic(ch, bytes, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
        } else {
            @Suppress("DEPRECATION")
            ch.value = bytes
            @Suppress("DEPRECATION")
            gatt.writeCharacteristic(ch)
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                gatt.requestMtu(ChessnutProtocolCodec.RECOMMENDED_MTU)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                _connectionState.value = BleConnectionState.DISCONNECTED
                _connectedBoardName.value = null
                _batteryStatus.value = null
            }
        }

        @SuppressLint("MissingPermission")
        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            gatt.discoverServices()
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _connectionState.value = BleConnectionState.DISCONNECTED
                return
            }
            val fenService = gatt.getService(ChessnutProtocolCodec.SERVICE_FEN_UUID)
            val cmdService = gatt.getService(ChessnutProtocolCodec.SERVICE_CMD_UUID)
            val fenNotify = fenService?.getCharacteristic(ChessnutProtocolCodec.CHAR_FEN_NOTIFY_UUID)
            val cmdNotify = cmdService?.getCharacteristic(ChessnutProtocolCodec.CHAR_CMD_NOTIFY_UUID)
            cmdWriteChar = cmdService?.getCharacteristic(ChessnutProtocolCodec.CHAR_CMD_WRITE_UUID)

            fenNotify?.let { enableNotify(gatt, it) }
            cmdNotify?.let { enableNotify(gatt, it) }
            writeCommand(ChessnutProtocolCodec.ENABLE_REALTIME_FEN)
            writeCommand(ChessnutProtocolCodec.BATTERY_REQUEST)
            _connectionState.value = BleConnectionState.CONNECTED
        }

        @Deprecated("Deprecated on API 33")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            @Suppress("DEPRECATION")
            handleCharacteristicBytes(characteristic.uuid, characteristic.value ?: return)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleCharacteristicBytes(characteristic.uuid, value)
        }
    }

    private fun handleCharacteristicBytes(uuid: java.util.UUID, value: ByteArray) {
        when (uuid) {
            ChessnutProtocolCodec.CHAR_FEN_NOTIFY_UUID -> {
                ChessnutProtocolCodec.decodeFenPacket(value)?.let { placement ->
                    _boardFenEvents.tryEmit(placement)
                }
            }
            ChessnutProtocolCodec.CHAR_CMD_NOTIFY_UUID -> {
                ChessnutProtocolCodec.decodeBattery(value)?.let { status ->
                    _batteryStatus.value = status
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun enableNotify(gatt: BluetoothGatt, ch: BluetoothGattCharacteristic) {
        gatt.setCharacteristicNotification(ch, true)
        val desc = ch.getDescriptor(ChessnutProtocolCodec.CCCD_UUID) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(desc, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
        } else {
            @Suppress("DEPRECATION")
            desc.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(desc)
        }
    }
}
