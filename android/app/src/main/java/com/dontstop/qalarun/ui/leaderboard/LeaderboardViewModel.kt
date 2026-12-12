package com.dontstop.qalarun.ui.leaderboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dontstop.qalarun.data.api.ApiResult
import com.dontstop.qalarun.data.api.ClanStandingDto
import com.dontstop.qalarun.data.api.DontStopApi
import com.dontstop.qalarun.data.api.MyStandingDto
import com.dontstop.qalarun.data.api.PlayerStandingDto
import com.dontstop.qalarun.data.api.apiCall
import com.dontstop.qalarun.data.auth.AuthRepository
import com.dontstop.qalarun.data.auth.SessionState
import com.dontstop.qalarun.model.City
import com.dontstop.qalarun.ui.UiError
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LeaderboardUiState(
    val city: City = City.Default,
    val period: String = "all", // "all" | "week"
    val tab: String = "solo", // "solo" | "clan"
    val players: List<PlayerStandingDto> = emptyList(),
    val clans: List<ClanStandingDto> = emptyList(),
    val myStanding: MyStandingDto? = null,
    val loading: Boolean = false,
    val error: UiError? = null,
)

@HiltViewModel
class LeaderboardViewModel @Inject constructor(
    private val api: DontStopApi,
    private val auth: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(
        LeaderboardUiState(
            city = (auth.state.value as? SessionState.SignedIn)?.player?.cityId?.let(City::fromId)
                ?: City.Default,
        ),
    )
    val state: StateFlow<LeaderboardUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun selectCity(city: City) {
        _state.update { it.copy(city = city) }
        refresh()
    }

    fun selectPeriod(period: String) {
        _state.update { it.copy(period = period) }
        refresh()
    }

    fun selectTab(tab: String) {
        _state.update { it.copy(tab = tab) }
        refresh()
    }

    fun refresh() {
        val current = _state.value
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            if (current.tab == "clan") {
                when (val res = apiCall { api.clanLeaderboard(50) }) {
                    is ApiResult.Success -> _state.update { it.copy(clans = res.value, loading = false) }
                    is ApiResult.Failure -> _state.update { it.copy(loading = false, error = UiError.from(res.reason)) }
                }
            } else {
                when (val res = apiCall { api.leaderboard(current.city.id, current.period, 50) }) {
                    is ApiResult.Success -> _state.update { it.copy(players = res.value, loading = false) }
                    is ApiResult.Failure -> _state.update { it.copy(loading = false, error = UiError.from(res.reason)) }
                }
                if (auth.state.value is SessionState.SignedIn) {
                    val mine = apiCall { api.myStanding(current.city.id, current.period) }
                    if (mine is ApiResult.Success) {
                        _state.update { it.copy(myStanding = mine.value) }
                    }
                }
            }
        }
    }
}
