package com.dontstop.qalarun.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dontstop.qalarun.data.api.ApiResult
import com.dontstop.qalarun.data.api.DontStopApi
import com.dontstop.qalarun.data.api.RunHistoryItemDto
import com.dontstop.qalarun.data.api.apiCall
import com.dontstop.qalarun.ui.UiError
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HistoryUiState(
    val runs: List<RunHistoryItemDto> = emptyList(),
    val loading: Boolean = false,
    val error: UiError? = null,
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val api: DontStopApi,
) : ViewModel() {

    private val _state = MutableStateFlow(HistoryUiState())
    val state: StateFlow<HistoryUiState> = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val res = apiCall { api.myRuns(50) }) {
                is ApiResult.Success -> _state.update { it.copy(runs = res.value, loading = false) }
                is ApiResult.Failure -> _state.update { it.copy(loading = false, error = UiError.from(res.reason)) }
            }
        }
    }
}
