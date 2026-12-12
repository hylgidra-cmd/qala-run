package com.dontstop.qalarun.ui.clan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dontstop.qalarun.data.api.ApiResult
import com.dontstop.qalarun.data.api.ChatMessageDto
import com.dontstop.qalarun.data.api.ChatMessageRequest
import com.dontstop.qalarun.data.api.ClanCreateRequest
import com.dontstop.qalarun.data.api.ClanJoinRequest
import com.dontstop.qalarun.data.api.ClanOutDto
import com.dontstop.qalarun.data.api.DontStopApi
import com.dontstop.qalarun.data.api.apiCall
import com.dontstop.qalarun.data.auth.AuthRepository
import com.dontstop.qalarun.data.auth.SessionState
import com.dontstop.qalarun.model.City
import com.dontstop.qalarun.model.TerritoryColor
import com.dontstop.qalarun.ui.UiError
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ClanUiState(
    val subTab: String = "clan", // "clan" | "chat"
    val clan: ClanOutDto? = null,
    val messages: List<ChatMessageDto> = emptyList(),
    val chatChannel: String = "global", // "global" | "clan"
    val draftMessage: String = "",
    val createName: String = "",
    val createTag: String = "",
    val createColor: TerritoryColor = TerritoryColor.Default,
    val joinCode: String = "",
    val loading: Boolean = false,
    val busy: Boolean = false,
    val error: UiError? = null,
)

@HiltViewModel
class ClanViewModel @Inject constructor(
    private val api: DontStopApi,
    private val auth: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ClanUiState())
    val state: StateFlow<ClanUiState> = _state.asStateFlow()

    private fun currentCityId(): String =
        (auth.state.value as? SessionState.SignedIn)?.player?.cityId ?: City.Default.id

    fun load() {
        if (auth.state.value !is SessionState.SignedIn) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            when (val meRes = apiCall { api.me() }) {
                is ApiResult.Success -> {
                    val clanId = meRes.value.clan?.id
                    if (clanId != null) {
                        when (val clanRes = apiCall { api.clan(clanId) }) {
                            is ApiResult.Success -> _state.update { it.copy(clan = clanRes.value, loading = false) }
                            is ApiResult.Failure -> _state.update { it.copy(loading = false, error = UiError.from(clanRes.reason)) }
                        }
                    } else {
                        _state.update { it.copy(clan = null, loading = false) }
                    }
                    loadChat()
                }
                is ApiResult.Failure -> _state.update { it.copy(loading = false, error = UiError.from(meRes.reason)) }
            }
        }
    }

    fun selectSubTab(tab: String) {
        _state.update { it.copy(subTab = tab) }
        if (tab == "chat") loadChat()
    }

    fun selectChatChannel(channel: String) {
        _state.update { it.copy(chatChannel = channel) }
        loadChat()
    }

    fun onCreateName(v: String) = _state.update { it.copy(createName = v.take(48), error = null) }
    fun onCreateTag(v: String) = _state.update { it.copy(createTag = v.uppercase().take(5), error = null) }
    fun onCreateColor(c: TerritoryColor) = _state.update { it.copy(createColor = c) }
    fun onJoinCode(v: String) = _state.update { it.copy(joinCode = v.uppercase().take(6), error = null) }
    fun onDraftMessage(v: String) = _state.update { it.copy(draftMessage = v.take(500)) }

    fun createClan() {
        val s = _state.value
        if (s.createName.trim().length < 3 || s.createTag.length < 2 || s.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            when (
                val res = apiCall {
                    api.createClan(ClanCreateRequest(s.createName.trim(), s.createTag, s.createColor.hex))
                }
            ) {
                is ApiResult.Success -> _state.update {
                    it.copy(clan = res.value, createName = "", createTag = "", busy = false)
                }
                is ApiResult.Failure -> _state.update { it.copy(busy = false, error = UiError.from(res.reason)) }
            }
        }
    }

    fun joinClan() {
        val code = _state.value.joinCode.trim()
        if (code.length != 6 || _state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            when (val res = apiCall { api.joinClan(ClanJoinRequest(code)) }) {
                is ApiResult.Success -> _state.update { it.copy(clan = res.value, joinCode = "", busy = false) }
                is ApiResult.Failure -> _state.update { it.copy(busy = false, error = UiError.from(res.reason)) }
            }
        }
    }

    fun leaveClan() {
        val clanId = _state.value.clan?.id ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            when (val res = apiCall { api.leaveClan(clanId) }) {
                is ApiResult.Success -> _state.update {
                    it.copy(clan = null, chatChannel = "global", busy = false)
                }
                is ApiResult.Failure -> _state.update { it.copy(busy = false, error = UiError.from(res.reason)) }
            }
        }
    }

    fun loadChat() {
        if (auth.state.value !is SessionState.SignedIn) return
        val s = _state.value
        val channelType = if (s.chatChannel == "clan" && s.clan != null) "clan" else "global"
        val channelId = if (channelType == "clan") s.clan!!.id else currentCityId()
        viewModelScope.launch {
            val res = apiCall { api.chatMessages(channelType, channelId, 50) }
            if (res is ApiResult.Success) {
                _state.update { it.copy(messages = res.value) }
            }
        }
    }

    fun sendMessage() {
        val text = _state.value.draftMessage.trim()
        if (text.isEmpty() || _state.value.busy) return
        val s = _state.value
        val channelType = if (s.chatChannel == "clan" && s.clan != null) "clan" else "global"
        val channelId = if (channelType == "clan") s.clan!!.id else currentCityId()
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            when (val res = apiCall { api.sendChatMessage(ChatMessageRequest(channelType, channelId, text)) }) {
                is ApiResult.Success -> _state.update {
                    it.copy(messages = it.messages + res.value, draftMessage = "", busy = false)
                }
                is ApiResult.Failure -> _state.update { it.copy(busy = false, error = UiError.from(res.reason)) }
            }
        }
    }
}
