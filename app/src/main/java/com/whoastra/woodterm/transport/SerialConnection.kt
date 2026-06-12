package com.whoastra.woodterm.transport

import android.hardware.usb.UsbManager
import com.hoho.android.usbserial.driver.UsbSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialPort
import java.io.IOException

/**
 * USB-OTG serial transport backed by usb-serial-for-android
 * (FTDI, CP210x, CH340/CH341, PL2303, CDC-ACM).
 */
class SerialConnection(
    private val usbManager: UsbManager,
    private val driver: UsbSerialDriver,
    private val portIndex: Int,
    private val portLabel: String,
    private val baudRate: Int,
    private val dataBits: Int,      // 5..8
    private val parity: String,     // "N","E","O","M","S"
    private val stopBits: String,   // "1","1.5","2"
    private val flow: String,       // "none","xonxoff","rtscts","dsrdtr"
) : Connection() {

    private var port: UsbSerialPort? = null
    private var reader: Thread? = null
    @Volatile private var stopping = false

    override fun open() {
        if (openFlag) return
        val usbConnection = usbManager.openDevice(driver.device)
            ?: throw IOException("could not open USB device (permission denied?)")
        val p = driver.ports.getOrNull(portIndex)
            ?: throw IOException("port index $portIndex not available on device")
        p.open(usbConnection)

        val stop = when (stopBits) {
            "1.5" -> UsbSerialPort.STOPBITS_1_5
            "2" -> UsbSerialPort.STOPBITS_2
            else -> UsbSerialPort.STOPBITS_1
        }
        val par = when (parity) {
            "E" -> UsbSerialPort.PARITY_EVEN
            "O" -> UsbSerialPort.PARITY_ODD
            "M" -> UsbSerialPort.PARITY_MARK
            "S" -> UsbSerialPort.PARITY_SPACE
            else -> UsbSerialPort.PARITY_NONE
        }
        p.setParameters(baudRate, dataBits, stop, par)
        applyFlowControl(p)

        port = p
        openFlag = true
        stopping = false
        reader = Thread({ readLoop(p) }, "wt-serial-reader").apply {
            isDaemon = true
            start()
        }
    }

    private fun applyFlowControl(p: UsbSerialPort) {
        if (flow == "none") return
        try {
            val mode = when (flow) {
                "xonxoff" -> UsbSerialPort.FlowControl.XON_XOFF
                "rtscts" -> UsbSerialPort.FlowControl.RTS_CTS
                "dsrdtr" -> UsbSerialPort.FlowControl.DTR_DSR
                else -> UsbSerialPort.FlowControl.NONE
            }
            p.setFlowControl(mode)
        } catch (e: Exception) {
            // Not every adapter/driver supports every mode; keep going without.
            emitError("flow control '$flow' not supported by this adapter; continuing without")
        }
    }

    private fun readLoop(p: UsbSerialPort) {
        emitStatus("connected")
        val buf = ByteArray(4096)
        while (!stopping) {
            val n = try {
                p.read(buf, 200) // blocks up to 200 ms, 0 on timeout
            } catch (e: Exception) {
                if (!stopping) emitError("read error: ${e.message}")
                break
            }
            if (n > 0) emitData(buf.copyOf(n), System.nanoTime())
        }
        emitStatus("disconnected")
    }

    override fun close() {
        if (!openFlag) return
        openFlag = false
        stopping = true
        try { reader?.join(2000) } catch (_: InterruptedException) {}
        reader = null
        try { port?.close() } catch (_: Exception) {}
        port = null
    }

    override fun send(data: ByteArray) {
        val p = port
        if (p == null || !openFlag) throw IOException("serial port is not open")
        p.write(data, 2000)
    }

    override fun configSummary(): String {
        val framing = "$dataBits$parity$stopBits"
        return "$portLabel @ $baudRate $framing"
    }
}
