package com.dontstop.qalarun.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dontstop.qalarun.data.api.ApiResult
import com.dontstop.qalarun.data.api.DontStopApi
import com.dontstop.qalarun.data.api.MeResponse
import com.dontstop.qalarun.data.api.ProfileUpdate
import com.dontstop.qalarun.data.api.SubscriptionActivateRequest
import com.dontstop.qalarun.data.api.apiCall
import com.dontstop.qalarun.data.auth.AuthRepository
import com.dontstop.qalarun.data.auth.SessionState
import com.dontstop.qalarun.model.City
import com.dontstop.qalarun.model.Nickname
import com.dontstop.qalarun.model.TerritoryColor
import com.dontstop.qalarun.ui.UiError
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val me: MeResponse? = null,
    val nickname: String = "",
    val color: TerritoryColor = TerritoryColor.Default,
    val city: City = City.Default,
    val loading: Boolean = false,
    val saving: Boolean = false,
    val showSubscription: Boolean = false,
    val activatingPlan: Boolean = false,
    val error: UiError? = null,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val api: DontStopApi,
    private val auth: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    fun load() {
        if (auth.state.value !is SessionState.SignedIn) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val res = apiCall { api.me() }) {
                is ApiResult.Success -> {
                    val me = res.value
                    _state.update {
                        it.copy(
                            me = me,
                            nickname = me.displayName,
                            color = TerritoryColor.fromHex(me.colorHex) ?: TerritoryColor.Default,
                            city = City.fromId(me.city),
                            loading = false,
                        )
                    }
                }
                is ApiResult.Failure -> _state.update { it.copy(loading = false, error = UiError.from(res.reason)) }
            }
        }
    }

    fun onNickname(v: String) = _state.update { it.copy(nickname = v.take(Nickname.MAX), error = null) }
    fun onColor(c: TerritoryColor) = _state.update { it.copy(color = c) }
    fun onCity(c: City) = _state.update { it.copy(city = c) }
    fun openSubscription() = _state.update { it.copy(showSubscription = true, error = null) }
    fun closeSubscription() = _state.update { it.copy(showSubscription = false) }

    fun saveProfile() {
        val s = _state.value
        if (!Nickname.isValid(s.nickname) || s.saving) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true, error = null) }
            val result = auth.updateProfile(
                ProfileUpdate(
                    displayName = s.nickname.trim(),
                    colorHex = s.color.hex,
                    city = s.city.id,
                ),
            )
            when (result) {
                is ApiResult.Success -> {
                    _state.update { it.copy(saving = false) }
                    load()
                }
                is ApiResult.Failure -> _state.update { it.copy(saving = false, error = UiError.from(result.reason)) }
            }
        }
    }

    fun activatePlan(days: Int, provider: String) {
        if (_state.value.activatingPlan) return
        viewModelScope.launch {
            _state.update { it.copy(activatingPlan = true, error = null) }
            when (val res = apiCall { api.activateSubscription(SubscriptionActivateRequest(days, provider)) }) {
                is ApiResult.Success -> _state.update {
                    it.copy(me = res.value, activatingPlan = false, showSubscription = false)
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(activatingPlan = false, error = UiError.from(res.reason))
                }
            }
        }
    }
}
