package com.hesham.pos.core.settings

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** A candidate printer the user can pick in Settings — either a paired Bluetooth device or an attached USB device. */
data class PrinterCandidate(val type: PrinterType, val address: String, val label: String)

/**
 * Lists paired Bluetooth devices and currently-attached USB devices as printer candidates — this
 * app has no way to tell which bonded/attached device is actually a printer (no printer-specific
 * Bluetooth class is reliable across cheap thermal printers), so it lists everything and lets the
 * user pick the right one, matching the designer note "اختيار الطابعة سلكي او بلوتوث".
 */
object PrinterDiscovery {

    /**
     * `Context.getSystemService(Class<T>)` only resolves [BluetoothManager] for `BLUETOOTH_SERVICE`
     * — [BluetoothAdapter] itself has no registered service-class mapping, so the once-used
     * `context.getSystemService<BluetoothAdapter>()` silently returned null on every device, every
     * time (client: "البرنامج لا عم يتعرف على طابعة ولا بلوتوص" — not just unpaired printers missing,
     * Bluetooth support appeared entirely absent). Always go through [BluetoothManager.getAdapter].
     */
    private fun bluetoothAdapter(context: Context): BluetoothAdapter? =
        context.getSystemService<BluetoothManager>()?.adapter

    /** Caller must already hold BLUETOOTH_CONNECT (API 31+) before calling this. */
    fun listCandidates(context: Context): List<PrinterCandidate> {
        val bluetooth = bluetoothCandidates(context)
        val usb = usbCandidates(context)
        return bluetooth + usb
    }

    private fun bluetoothCandidates(context: Context): List<PrinterCandidate> {
        val adapter = bluetoothAdapter(context) ?: return emptyList()
        return try {
            adapter.bondedDevices.orEmpty().map {
                PrinterCandidate(PrinterType.BLUETOOTH, it.address, it.name ?: it.address)
            }
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    private fun usbCandidates(context: Context): List<PrinterCandidate> {
        val usbManager = context.getSystemService<UsbManager>() ?: return emptyList()
        return usbManager.deviceList.values.map {
            PrinterCandidate(PrinterType.USB, it.deviceName, it.productName ?: it.deviceName)
        }
    }

    /**
     * Actively scans for nearby Bluetooth devices, emitting each as it's found. Client: "البرنامج ما
     * عم يشوف الطابة، لازم يبحث عن اجهزة الطابعة بالبلوتوث" — cheap thermal printers are often not
     * pre-paired via system Bluetooth settings, so [listCandidates]'s bonded-devices-only list isn't
     * enough; Settings must trigger a real discovery scan too. Caller must already hold
     * BLUETOOTH_SCAN+BLUETOOTH_CONNECT (API 31+) or BLUETOOTH_ADMIN+ACCESS_FINE_LOCATION (API <31).
     * Completes when the OS reports discovery finished (~12s), or earlier if the collector cancels.
     */
    fun scanBluetooth(context: Context): Flow<PrinterCandidate> = callbackFlow {
        val adapter = bluetoothAdapter(context)
        if (adapter == null) {
            close()
            return@callbackFlow
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receivedContext: Context, intent: Intent) {
                when (intent.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                            ?: return
                        try {
                            trySend(PrinterCandidate(PrinterType.BLUETOOTH, device.address, device.name ?: device.address))
                        } catch (e: SecurityException) {
                            // Missing BLUETOOTH_CONNECT to read device.name — skip this device.
                        }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> close()
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        }
        try {
            if (adapter.isDiscovering) adapter.cancelDiscovery()
            adapter.startDiscovery()
        } catch (e: SecurityException) {
            context.unregisterReceiver(receiver)
            close(e)
        }
        awaitClose {
            context.unregisterReceiver(receiver)
            try {
                adapter.cancelDiscovery()
            } catch (e: SecurityException) {
                // Permission revoked mid-scan — nothing left to clean up.
            }
        }
    }
}
