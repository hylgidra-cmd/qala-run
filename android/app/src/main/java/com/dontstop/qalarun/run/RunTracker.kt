package com.dontstop.qalarun.run

import com.dontstop.qalarun.data.api.ApiFailure
import com.dontstop.qalarun.data.api.ApiResult
import com.dontstop.qalarun.data.api.DontStopApi
import com.dontstop.qalarun.data.api.PointDto
import com.dontstop.qalarun.data.api.PointsBatchRequest
import com.dontstop.qalarun.data.api.RunResultResponse
import com.dontstop.qalarun.data.api.apiCall
import com.dontstop.qalarun.ui.UiError
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RunPhase { Idle, Starting, Running, Finishing }

data class RunUiState(
    val phase: RunPhase = RunPhase.Idle,
    val mode: String = "solo",
    val runId: String? = null,
    val points: List<PointDto> = emptyList(),
    val anchorIndex: Int? = null,
    val distanceM: Double = 0.0,
    val elapsedSeconds: Long = 0L,
    val currentSpeedMs: Double = 0.0,
    val estimatedAreaM2: Double = 0.0,
    val loopReady: Boolean = false,
    val queuedOfflineCount: Int = 0,
    val lastResult: RunResultResponse? = null,
    val subscriptionExpired: Boolean = false,
    val error: UiError? = null,
)

/**
 * Owns the active run lifecycle, offline point queue, loop readiness and server sync.
 * Survives screen rotations and tab switches; fed by RunTrackingService when recording.
 */
@Singleton
class RunTracker @Inject constructor(
    private val api: DontStopApi,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(RunUiState())
    val state: StateFlow<RunUiState> = _state.asStateFlow()

    private val pendingUpload = mutableListOf<PointDto>()
    private var timerJob: Job? = null
    private var startedAtMs: Long = 0L
    private var uploading = false

    fun setMode(mode: String) {
        if (_state.value.phase == RunPhase.Idle) {
            _state.update { it.copy(mode = mode) }
        }
    }

    suspend fun startRun(mode: String = _state.value.mode): Boolean {
        if (_state.value.phase != RunPhase.Idle) return false
        _state.update {
            it.copy(
                phase = RunPhase.Starting,
                mode = mode,
                error = null,
                subscriptionExpired = false,
                lastResult = null,
            )
        }
        return when (val result = apiCall { api.startRun(mode) }) {
            is ApiResult.Success -> {
                pendingUpload.clear()
                startedAtMs = System.currentTimeMillis()
                _state.value = RunUiState(
                    phase = RunPhase.Running,
                    mode = result.value.mode,
                    runId = result.value.runId,
                )
                startTimer()
                true
            }
            is ApiResult.Failure -> {
                val subExpired = result.reason is ApiFailure.Rejected && result.reason.code == 402
                _state.update {
                    it.copy(
                        phase = RunPhase.Idle,
                        subscriptionExpired = subExpired,
                        error = if (subExpired) null else UiError.from(result.reason),
                    )
                }
                false
            }
        }
    }

    fun onLocationFix(point: PointDto) {
        val current = _state.value
        if (current.phase != RunPhase.Running) return
        val prev = current.points.lastOrNull()
        if (!GeoMath.shouldAcceptPoint(prev, point)) return

        val updated = current.points + point
        val stepM = if (prev != null) GeoMath.haversineMeters(prev.lat, prev.lon, point.lat, point.lon) else 0.0
        val speed = point.speed ?: if (prev != null) {
            stepM / (point.ts - prev.ts).coerceAtLeast(0.5)
        } else {
            0.0
        }
        val loopReady = GeoMath.isLoopReady(updated, current.anchorIndex)
        val area = if (updated.size >= 3) GeoMath.estimateAreaM2(updated, current.anchorIndex) else 0.0

        synchronized(pendingUpload) {
            pendingUpload += point
        }

        _state.update {
            it.copy(
                points = updated,
                distanceM = it.distanceM + stepM,
                currentSpeedMs = speed,
                loopReady = loopReady,
                estimatedAreaM2 = area,
                queuedOfflineCount = synchronized(pendingUpload) { pendingUpload.size },
            )
        }

        val shouldFlush = synchronized(pendingUpload) { pendingUpload.size >= 5 }
        if (shouldFlush) {
            scope.launch { flushPendingPoints() }
        }
    }

    fun dropAnchorFlag() {
        val current = _state.value
        if (current.phase != RunPhase.Running || current.points.isEmpty()) return
        val idx = current.points.lastIndex
        _state.update {
            it.copy(
                anchorIndex = idx,
                loopReady = GeoMath.isLoopReady(it.points, idx),
                estimatedAreaM2 = 0.0,
            )
        }
    }

    suspend fun flushPendingPoints() {
        val runId = _state.value.runId ?: return
        if (uploading) return
        val batch = synchronized(pendingUpload) {
            if (pendingUpload.isEmpty()) return
            pendingUpload.toList()
        }
        uploading = true
        try {
            when (apiCall { api.uploadPoints(runId, PointsBatchRequest(batch)) }) {
                is ApiResult.Success -> {
                    synchronized(pendingUpload) {
                        repeat(batch.size.coerceAtMost(pendingUpload.size)) {
                            pendingUpload.removeAt(0)
                        }
                    }
                    _state.update {
                        it.copy(queuedOfflineCount = synchronized(pendingUpload) { pendingUpload.size })
                    }
                }
                is ApiResult.Failure -> {
                    // Keep points queued for the next retry when connectivity returns.
                }
            }
        } finally {
            uploading = false
        }
    }

    suspend fun finishRun(): RunResultResponse? {
        val current = _state.value
        val runId = current.runId ?: return null
        if (current.phase != RunPhase.Running) return null
        timerJob?.cancel()
        _state.update { it.copy(phase = RunPhase.Finishing, error = null) }

        flushPendingPoints()

        return when (val result = apiCall { api.finishRun(runId, current.anchorIndex) }) {
            is ApiResult.Success -> {
                synchronized(pendingUpload) { pendingUpload.clear() }
                _state.value = RunUiState(
                    phase = RunPhase.Idle,
                    mode = current.mode,
                    lastResult = result.value,
                )
                result.value
            }
            is ApiResult.Failure -> {
                _state.update {
                    it.copy(
                        phase = RunPhase.Running,
                        error = UiError.from(result.reason),
                    )
                }
                startTimer()
                null
            }
        }
    }

    suspend fun abandonRun() {
        val current = _state.value
        timerJob?.cancel()
        synchronized(pendingUpload) { pendingUpload.clear() }
        current.runId?.let { id ->
            apiCall { api.abandonRun(id) }
        }
        _state.value = RunUiState(phase = RunPhase.Idle, mode = current.mode)
    }

    fun dismissResult() {
        _state.update { it.copy(lastResult = null, error = null, subscriptionExpired = false) }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (true) {
                delay(1000L)
                if (_state.value.phase != RunPhase.Running) break
                val elapsed = ((System.currentTimeMillis() - startedAtMs) / 1000L).coerceAtLeast(0L)
                _state.update { it.copy(elapsedSeconds = elapsed) }
            }
        }
    }
}
