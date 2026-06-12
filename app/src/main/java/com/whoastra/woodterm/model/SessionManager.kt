package com.whoastra.woodterm.model

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue

/** App-wide session registry — survives configuration changes. */
@SuppressLint("StaticFieldLeak") // holds the application context only
object SessionManager {

    private lateinit var app: Context
    private var nextId = 1

    val sessions = mutableStateListOf<Session>()
    var currentIndex by mutableIntStateOf(0)
    var fontSize by mutableIntStateOf(13) // sp, for the terminal view

    fun init(context: Context) {
        if (!::app.isInitialized) {
            app = context.applicationContext
        }
        if (sessions.isEmpty()) newSession()
    }

    fun current(): Session? = sessions.getOrNull(currentIndex)

    fun appContext(): Context = app

    fun newSession(): Session {
        val s = Session(nextId++, app)
        sessions.add(s)
        currentIndex = sessions.size - 1
        return s
    }

    fun closeSession(index: Int) {
        val s = sessions.getOrNull(index) ?: return
        s.shutdown()
        sessions.removeAt(index)
        if (sessions.isEmpty()) newSession() // always keep at least one session
        currentIndex = currentIndex.coerceIn(0, sessions.size - 1)
    }

    fun shutdownAll() {
        for (s in sessions) s.shutdown()
    }

    fun adjustFont(delta: Int) {
        fontSize = (fontSize + delta).coerceIn(8, 32)
    }

    fun resetFont() {
        fontSize = 13
    }
}
