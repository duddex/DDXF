package com.duddex.ddxf

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid

/** Looks for Bluetooth LE MIDI devices. One search at a time, on the main thread. */
@SuppressLint("MissingPermission") // nothing happens unless isReady
class BluetoothSearch(private val context: Context) {
    private val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
    private var running: ScanCallback? = null

    val isSupported
        get() = adapter != null &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)
    val isAllowed
        get() = PERMISSIONS.all {
            context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
        }
    val isReady get() = isSupported && isAllowed && adapter?.isEnabled == true

    /** Any MIDI device in range. */
    fun findAll(onFound: (device: BluetoothDevice, name: String) -> Unit) = start(
        listOf(ScanFilter.Builder().setServiceUuid(MIDI_SERVICE).build()),
        ScanSettings.SCAN_MODE_LOW_LATENCY, onFound
    )

    /** Waits for these devices to come into range, without using much power. */
    fun waitFor(addresses: Collection<String>, onFound: (device: BluetoothDevice, name: String) -> Unit) = start(
        addresses.map { ScanFilter.Builder().setDeviceAddress(it).build() },
        ScanSettings.SCAN_MODE_LOW_POWER, onFound
    )

    fun stop() {
        val callback = running ?: return
        running = null
        if (isReady) adapter?.bluetoothLeScanner?.stopScan(callback)
    }

    private fun start(filters: List<ScanFilter>, mode: Int, onFound: (BluetoothDevice, String) -> Unit) {
        stop()
        // no filters would mean every device around
        if (!isReady || filters.isEmpty()) return
        val callback = object : ScanCallback() {
            override fun onScanResult(type: Int, result: ScanResult) {
                if (running !== this) return
                val name = result.scanRecord?.deviceName ?: result.device.name
                onFound(result.device, name ?: result.device.address)
            }
        }
        running = callback
        adapter?.bluetoothLeScanner
            ?.startScan(filters, ScanSettings.Builder().setScanMode(mode).build(), callback)
    }

    companion object {
        private val MIDI_SERVICE = ParcelUuid.fromString("03B80E5A-EDE8-4B33-A751-6CE34EC4C700")

        /** Before Android 12, finding Bluetooth devices counted as finding the location. */
        val PERMISSIONS =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
            }
    }
}
