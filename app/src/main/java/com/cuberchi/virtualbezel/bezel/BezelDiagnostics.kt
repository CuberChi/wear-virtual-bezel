package com.cuberchi.virtualbezel.bezel

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-process counters and status flags for the diagnostics screen. Everything here is cheap to
 * update and is also mirrored to logcat under the "VirtualBezel" tag.
 */
data class DiagnosticState(
    val serviceConnected: Boolean = false,
    val overlayAttached: Boolean = false,
    val regionApplied: Boolean = false,
    val regionFailed: Boolean = false,
    val touchCount: Int = 0,
    val stepCount: Int = 0,
    val gestureAccepted: Int = 0,
    val gestureCompleted: Int = 0,
    val gestureRejected: Int = 0,
    val nodeOk: Int = 0,
    val nodeFail: Int = 0,
    val rotaryCount: Int = 0,
    val lastError: String? = null,
) {
    val overlayHealthy: Boolean get() = overlayAttached && regionApplied && !regionFailed
}

object BezelDiagnostics {

    private val _state = MutableStateFlow(DiagnosticState())
    val state: StateFlow<DiagnosticState> = _state.asStateFlow()

    fun serviceConnected(connected: Boolean) = _state.update {
        it.copy(serviceConnected = connected)
    }

    fun overlayAttached(attached: Boolean) = _state.update {
        it.copy(
            overlayAttached = attached,
            regionApplied = if (attached) it.regionApplied else false,
        )
    }

    fun regionApplied() = _state.update {
        it.copy(regionApplied = true, regionFailed = false)
    }

    fun regionFailed(reason: String) = _state.update {
        it.copy(regionFailed = true, regionApplied = false, lastError = reason)
    }

    fun retry() = _state.update {
        it.copy(regionFailed = false, regionApplied = false, lastError = null)
    }

    fun touch() = _state.update { it.copy(touchCount = it.touchCount + 1) }

    fun scroll() = _state.update { it.copy(stepCount = it.stepCount + 1) }

    fun rotary() = _state.update { it.copy(rotaryCount = it.rotaryCount + 1) }

    fun gestureDispatched() = _state.update {
        it.copy(gestureAccepted = it.gestureAccepted + 1)
    }

    fun gestureCompleted() = _state.update {
        it.copy(gestureCompleted = it.gestureCompleted + 1)
    }

    fun gestureRejected() = _state.update {
        it.copy(gestureRejected = it.gestureRejected + 1)
    }

    fun node(ok: Boolean) = _state.update {
        it.copy(
            nodeOk = it.nodeOk + if (ok) 1 else 0,
            nodeFail = it.nodeFail + if (ok) 0 else 1,
        )
    }

    fun error(reason: String) = _state.update { it.copy(lastError = reason) }

    fun resetCounters() = _state.update {
        it.copy(
            touchCount = 0,
            stepCount = 0,
            gestureAccepted = 0,
            gestureCompleted = 0,
            gestureRejected = 0,
            nodeOk = 0,
            nodeFail = 0,
            rotaryCount = 0,
            lastError = null,
        )
    }
}
