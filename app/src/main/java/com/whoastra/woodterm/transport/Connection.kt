package com.whoastra.woodterm.transport

/**
 * Abstract transport interface — the UI only ever talks to this.
 *
 * Concurrency model (mirrors the desktop app):
 * - Every connection runs its blocking read loop on its own daemon thread.
 * - Each received chunk is timestamped with System.nanoTime() the instant it
 *   arrives on the reader thread; the Session marshals callbacks to the main
 *   thread for rendering.
 * - open()/close()/send() are called off the main thread by the Session.
 */
interface ConnectionListener {
    fun onData(data: ByteArray, tsNanos: Long)
    fun onStatus(status: String)
    fun onError(message: String)
}

abstract class Connection {
    @Volatile var listener: ConnectionListener? = null

    @Volatile protected var openFlag = false
    fun isOpen(): Boolean = openFlag

    /** Open the underlying resource and start the reader thread. May throw. */
    abstract fun open()

    /** Stop the reader thread and close the underlying resource. */
    abstract fun close()

    /** Write data to the underlying resource. May throw. */
    abstract fun send(data: ByteArray)

    /** Short human-readable description, e.g. `CH340 @ 9600 8N1`. */
    abstract fun configSummary(): String

    protected fun emitData(data: ByteArray, tsNanos: Long) { listener?.onData(data, tsNanos) }
    protected fun emitStatus(status: String) { listener?.onStatus(status) }
    protected fun emitError(message: String) { listener?.onError(message) }
}
