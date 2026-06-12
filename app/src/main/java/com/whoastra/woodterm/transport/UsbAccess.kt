package com.whoastra.woodterm.transport

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.hoho.android.usbserial.driver.UsbSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialProber

/** Enumerates USB serial adapters and handles the runtime permission dance. */
object UsbAccess {

    private const val ACTION_USB_PERMISSION = "com.whoastra.woodterm.USB_PERMISSION"

    data class PortEntry(
        val driver: UsbSerialDriver,
        val portIndex: Int,
        val key: String,        // stable id: deviceName#portIndex
        val label: String,      // long label for the dropdown
        val shortName: String,  // short name for the tab title / summary
    )

    fun usbManager(context: Context): UsbManager =
        context.getSystemService(Context.USB_SERVICE) as UsbManager

    fun listPorts(context: Context): List<PortEntry> {
        val mgr = usbManager(context)
        val drivers = try {
            UsbSerialProber.getDefaultProber().findAllDrivers(mgr)
        } catch (e: Exception) {
            emptyList()
        }
        val entries = mutableListOf<PortEntry>()
        for (driver in drivers) {
            val dev = driver.device
            val chip = driver.javaClass.simpleName.removeSuffix("SerialDriver")
            val name = dev.productName?.takeIf { it.isNotBlank() } ?: chip
            val n = driver.ports.size
            for (i in 0 until n) {
                val suffix = if (n > 1) " p${i + 1}" else ""
                val vidPid = String.format("%04X:%04X", dev.vendorId, dev.productId)
                entries.add(
                    PortEntry(
                        driver = driver,
                        portIndex = i,
                        key = "${dev.deviceName}#$i",
                        label = "$name$suffix — $chip [$vidPid]",
                        shortName = "$name$suffix",
                    )
                )
            }
        }
        return entries
    }

    /**
     * Ensure we hold permission for [device]; asks the user via the system
     * dialog when needed. [onResult] is invoked on the main thread.
     */
    fun ensurePermission(context: Context, device: UsbDevice, onResult: (Boolean) -> Unit) {
        val app = context.applicationContext
        val mgr = usbManager(app)
        if (mgr.hasPermission(device)) {
            onResult(true)
            return
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                try { app.unregisterReceiver(this) } catch (_: Exception) {}
                val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                onResult(granted)
            }
        }
        ContextCompat.registerReceiver(
            app, receiver, IntentFilter(ACTION_USB_PERMISSION),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        val flags = if (Build.VERSION.SDK_INT >= 31) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pi = PendingIntent.getBroadcast(
            app, 0,
            Intent(ACTION_USB_PERMISSION).setPackage(app.packageName),
            flags,
        )
        mgr.requestPermission(device, pi)
    }
}
