package com.lumiqo.app.service

import android.os.SystemClock
import com.lumiqo.app.data.LumiqoRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReadingSessionManager {

    private var sessionStartTimeMs: Long = 0L
    private var lastIntervalTimeMs: Long = 0L
    private var isSessionActive = false
    private var tickerJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Default)

    fun startSession() {
        checkDateRollover()
        val now = SystemClock.elapsedRealtime()
        sessionStartTimeMs = now
        lastIntervalTimeMs = now
        isSessionActive = true
        startTicker()
    }

    fun pauseSession() {
        if (!isSessionActive) return
        commitElapsedInterval()
        isSessionActive = false
        stopTicker()
    }

    fun resumeSession() {
        checkDateRollover()
        val now = SystemClock.elapsedRealtime()
        lastIntervalTimeMs = now
        isSessionActive = true
        startTicker()
    }

    fun endSession() {
        if (isSessionActive) {
            commitElapsedInterval()
        }
        isSessionActive = false
        stopTicker()
    }

    private fun commitElapsedInterval() {
        val now = SystemClock.elapsedRealtime()
        val elapsedMs = now - lastIntervalTimeMs
        if (elapsedMs > 0) {
            val elapsedSeconds = elapsedMs / 1000L
            if (elapsedSeconds > 0) {
                LumiqoRepository.addActiveReadingSeconds(elapsedSeconds)
                lastIntervalTimeMs += (elapsedSeconds * 1000L)
            }
        }
        checkDateRollover()
    }

    private fun startTicker() {
        stopTicker()
        tickerJob = scope.launch {
            while (isSessionActive) {
                delay(3000)
                if (isSessionActive) {
                    commitElapsedInterval()
                }
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    fun checkDateRollover() {
        val currentDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        LumiqoRepository.checkDateAndResetIfNeeded(currentDate)
    }
}
