package com.dontstop.qalarun.data.auth

import com.dontstop.qalarun.data.api.ApiFailure
import com.dontstop.qalarun.data.api.ApiResult
import com.dontstop.qalarun.data.api.DontStopApi
import com.dontstop.qalarun.data.api.GoogleAuthRequest
import com.dontstop.qalarun.data.api.ProfileUpdate
import com.dontstop.qalarun.data.api.apiCall
import com.dontstop.qalarun.data.session.SessionStore
import com.dontstop.qalarun.data.session.StoredSession
import com.dontstop.qalarun.model.Player
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface SessionState {
    data object Loading : SessionState
    data object SignedOut : SessionState
    data object Guest : SessionState
    data class NeedsSetup(val player: Player) : SessionState
    data class SignedIn(val player: Player) : SessionState
}

@Singleton
class AuthRepository @Inject constructor(
    private val api: DontStopApi,
    private val store: SessionStore,
) : TokenSource {

    private val _state = MutableStateFlow<SessionState>(SessionState.Loading)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    @Volatile
    override var token: String? = null
        private set

    suspend fun restore() {
        val stored = store.read()
        if (stored == null) {
            token = null
            _state.value = SessionState.SignedOut
            return
        }
        token = stored.token
        when (val result = apiCall { api.me() }) {
            is ApiResult.Success -> {
                val refreshed = result.value.toPlayer()
                store.write(stored.copy(player = refreshed))
                _state.value = if (stored.needsSetup) {
                    SessionState.NeedsSetup(refreshed)
                } else {
                    SessionState.SignedIn(refreshed)
                }
            }
            is ApiResult.Failure -> {
                if (result.reason == ApiFailure.Unauthorized) {
                    token = null
                    store.clear()
                    _state.value = SessionState.SignedOut
                } else {
                    _state.value = if (stored.needsSetup) {
                        SessionState.NeedsSetup(stored.player)
                    } else {
                        SessionState.SignedIn(stored.player)
                    }
                }
            }
        }
    }

    suspend fun signInWithGoogle(idToken: String): ApiResult<Player> {
        return when (val result = apiCall { api.signInWithGoogle(GoogleAuthRequest(idToken)) }) {
            is ApiResult.Success -> {
                val auth = result.value
                val player = auth.toPlayer()
                token = auth.token
                store.write(StoredSession(auth.token, player, needsSetup = auth.isNew))
                _state.value = if (auth.isNew) {
                    SessionState.NeedsSetup(player)
                } else {
                    SessionState.SignedIn(player)
                }
                ApiResult.Success(player)
            }
            is ApiResult.Failure -> result
        }
    }

    suspend fun completeSetup(update: ProfileUpdate): ApiResult<Player> {
        val currentToken = token ?: return ApiResult.Failure(ApiFailure.Unauthorized)
        return when (val result = apiCall { api.updateProfile(update) }) {
            is ApiResult.Success -> {
                val saved = result.value.toPlayer()
                store.write(StoredSession(currentToken, saved, needsSetup = false))
                _state.value = SessionState.SignedIn(saved)
                ApiResult.Success(saved)
            }
            is ApiResult.Failure -> result
        }
    }

    suspend fun updateProfile(update: ProfileUpdate): ApiResult<Player> {
        val currentToken = token ?: return ApiResult.Failure(ApiFailure.Unauthorized)
        return when (val result = apiCall { api.updateProfile(update) }) {
            is ApiResult.Success -> {
                val saved = result.value.toPlayer()
                store.write(StoredSession(currentToken, saved, needsSetup = false))
                _state.value = SessionState.SignedIn(saved)
                ApiResult.Success(saved)
            }
            is ApiResult.Failure -> result
        }
    }

    fun browseAsGuest() {
        _state.value = SessionState.Guest
    }

    fun leaveGuestMode() {
        _state.value = SessionState.SignedOut
    }

    suspend fun signOut() {
        token = null
        store.clear()
        _state.value = SessionState.SignedOut
    }
}
