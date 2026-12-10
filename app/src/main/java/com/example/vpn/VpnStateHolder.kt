package com.example.vpn

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class VpnRuntimeState(
    val isVpnRunning: Boolean = false,
    val isStarting: Boolean = false,
    val sessionBlockedCount: Long = 0L,
    val sessionTotalCount: Long = 0L,
    val sessionBytesSaved: Long = 0L,
    val connectedSinceMs: Long? = null,
    val lastBlockedDomain: String? = null,
    val errorMessage: String? = null
)

object VpnStateHolder {
    private val _state = MutableStateFlow(VpnRuntimeState())
    val state: StateFlow<VpnRuntimeState> = _state.asStateFlow()

    fun setStarting() {
        _state.update { it.copy(isStarting = true, errorMessage = null) }
    }

    fun setRunning(running: Boolean) {
        _state.update { current ->
            if (running) {
                current.copy(
                    isVpnRunning = true,
                    isStarting = false,
                    connectedSinceMs = current.connectedSinceMs ?: System.currentTimeMillis(),
                    errorMessage = null
                )
            } else {
                current.copy(
                    isVpnRunning = false,
                    isStarting = false,
                    connectedSinceMs = null,
                    sessionBlockedCount = 0L,
                    sessionTotalCount = 0L,
                    sessionBytesSaved = 0L,
                    lastBlockedDomain = null
                )
            }
        }
    }

    fun recordQuery(blocked: Boolean, bytesSaved: Long, domain: String) {
        _state.update { current ->
            current.copy(
                sessionTotalCount = current.sessionTotalCount + 1,
                sessionBlockedCount = if (blocked) current.sessionBlockedCount + 1 else current.sessionBlockedCount,
                sessionBytesSaved = if (blocked) current.sessionBytesSaved + bytesSaved else current.sessionBytesSaved,
                lastBlockedDomain = if (blocked) domain else current.lastBlockedDomain
            )
        }
    }

    fun setError(message: String?) {
        _state.update { it.copy(isStarting = false, isVpnRunning = false, errorMessage = message) }
    }
}
