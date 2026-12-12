package com.dontstop.qalarun.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dontstop.qalarun.data.api.ApiResult
import com.dontstop.qalarun.data.api.DontStopApi
import com.dontstop.qalarun.data.api.apiCall
import com.dontstop.qalarun.data.auth.AuthRepository
import com.dontstop.qalarun.data.auth.SessionState
import com.dontstop.qalarun.model.City
import com.dontstop.qalarun.run.RunTracker
import com.dontstop.qalarun.run.RunUiState
import com.dontstop.qalarun.ui.UiError
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GeoPoint(val lat: Double, val lon: Double)

data class MapUiState(
    val city: City = City.Default,
    val mode: String = "solo",
    val showExclusions: Boolean = false,
    val territoriesGeoJson: String = EMPTY_FC,
    val exclusionsGeoJson: String = EMPTY_FC,
    val onlineCount: Int = 0,
    val userLocation: GeoPoint? = null,
    val loading: Boolean = false,
    val error: UiError? = null,
) {
    companion object {
        const val EMPTY_FC = """{"type":"FeatureCollection","features":[]}"""
    }
}

@HiltViewModel
class MapViewModel @Inject constructor(
    private val api: DontStopApi,
    private val auth: AuthRepository,
    val runTracker: RunTracker,
) : ViewModel() {

    private val _state = MutableStateFlow(
        MapUiState(
            city = (auth.state.value as? SessionState.SignedIn)?.player?.cityId?.let(City::fromId)
                ?: City.Default,
        ),
    )
    val state: StateFlow<MapUiState> = _state.asStateFlow()
    val runState: StateFlow<RunUiState> = runTracker.state

    init {
        refreshMapLayers()
    }

    fun selectCity(city: City) {
        if (_state.value.city == city) return
        _state.update { it.copy(city = city) }
        refreshMapLayers()
    }

    fun selectMode(mode: String) {
        if (_state.value.mode == mode) return
        _state.update { it.copy(mode = mode) }
        runTracker.setMode(mode)
        refreshMapLayers()
    }

    fun toggleExclusions() {
        val next = !_state.value.showExclusions
        _state.update { it.copy(showExclusions = next) }
        if (next && _state.value.exclusionsGeoJson == MapUiState.EMPTY_FC) {
            loadExclusions()
        }
    }

    fun onUserLocation(lat: Double, lon: Double) {
        _state.update { it.copy(userLocation = GeoPoint(lat, lon)) }
    }

    fun refreshMapLayers() {
        val current = _state.value
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val res = apiCall { api.territories(current.city.bboxParam, current.mode) }) {
                is ApiResult.Success -> _state.update {
                    it.copy(territoriesGeoJson = res.value.toString(), loading = false)
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(loading = false, error = UiError.from(res.reason))
                }
            }
        }
        viewModelScope.launch {
            val online = apiCall { api.chatOnline(current.city.id) }
            if (online is ApiResult.Success) {
                _state.update { it.copy(onlineCount = online.value.online) }
            }
        }
        if (current.showExclusions) {
            loadExclusions()
        }
    }

    private fun loadExclusions() {
        val bbox = _state.value.city.bboxParam
        viewModelScope.launch {
            val res = apiCall { api.exclusions(bbox) }
            if (res is ApiResult.Success) {
                _state.update { it.copy(exclusionsGeoJson = res.value.toString()) }
            }
        }
    }

    fun startRun(onStarted: () -> Unit) {
        val mode = _state.value.mode
        viewModelScope.launch {
            if (runTracker.startRun(mode)) {
                onStarted()
            }
        }
    }

    fun dropAnchor() = runTracker.dropAnchorFlag()

    fun finishRun(onFinished: () -> Unit) {
        viewModelScope.launch {
            val result = runTracker.finishRun()
            if (result != null) {
                onFinished()
                if (result.status == "accepted") {
                    refreshMapLayers()
                }
            }
        }
    }

    fun abandonRun(onAbandoned: () -> Unit) {
        viewModelScope.launch {
            runTracker.abandonRun()
            onAbandoned()
        }
    }

    fun dismissResult() = runTracker.dismissResult()
}
