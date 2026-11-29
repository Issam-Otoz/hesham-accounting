package com.hesham.pos.core.settings

import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.hardware.usb.UsbManager
import androidx.core.content.getSystemService

/** A candidate printer the user can pick in Settings — either a paired Bluetooth device or an attached USB device. */
data class PrinterCandidate(val type: PrinterType, val address: String, val label: String)

/**
 * Lists paired Bluetooth devices and currently-attached USB devices as printer candidates — this
 * app has no way to tell which bonded/attached device is actually a printer (no printer-specific
 * Bluetooth class is reliable across cheap thermal printers), so it lists everything and lets the
 * user pick the right one, matching the designer note "اختيار الطابعة سلكي او بلوتوث".
 */
object PrinterDiscovery {

    /** Caller must already hold BLUETOOTH_CONNECT (API 31+) before calling this. */
    fun listCandidates(context: Context): List<PrinterCandidate> {
        val bluetooth = bluetoothCandidates(context)
        val usb = usbCandidates(context)
        return bluetooth + usb
    }

    private fun bluetoothCandidates(context: Context): List<PrinterCandidate> {
        val adapter = context.getSystemService<BluetoothAdapter>() ?: return emptyList()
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
}
