package com.dontstop.qalarun.data.api

import com.dontstop.qalarun.model.Player
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

@Serializable
data class GoogleAuthRequest(
    @SerialName("id_token") val idToken: String,
)

@Serializable
data class AuthResponse(
    val token: String,
    @SerialName("user_id") val userId: String,
    @SerialName("player_id") val playerId: String,
    @SerialName("display_name") val displayName: String,
    val email: String? = null,
    @SerialName("color_hex") val colorHex: String = "#00ff88",
    val city: String = "nukus",
    @SerialName("avatar_data") val avatarData: String? = null,
    @SerialName("is_new") val isNew: Boolean = false,
) {
    fun toPlayer(): Player = Player(
        userId = userId,
        playerId = playerId,
        displayName = displayName,
        colorHex = colorHex,
        cityId = city,
        avatarData = avatarData,
    )
}

@Serializable
data class PlayerStatsDto(
    @SerialName("runs_accepted") val runsAccepted: Int = 0,
    @SerialName("solo_area_m2") val soloAreaM2: Double = 0.0,
    @SerialName("clan_area_m2") val clanAreaM2: Double = 0.0,
    @SerialName("total_distance_m") val totalDistanceM: Double = 0.0,
    @SerialName("longest_run_m") val longestRunM: Double = 0.0,
    @SerialName("city_rank") val cityRank: Int = 1,
    @SerialName("streak_days") val streakDays: Int = 0,
)

@Serializable
data class ClanBriefDto(
    val id: String,
    val name: String,
    val tag: String,
    @SerialName("color_hex") val colorHex: String,
    val role: String,
    @SerialName("member_count") val memberCount: Int,
)

@Serializable
data class SubscriptionDto(
    val status: String = "trial",
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("trial_ends_at") val trialEndsAt: String? = null,
    @SerialName("paid_until") val paidUntil: String? = null,
    @SerialName("hours_left") val hoursLeft: Double = 72.0,
    @SerialName("days_left") val daysLeft: Int = 3,
    @SerialName("daily_price_uzs") val dailyPriceUzs: Int = 5000,
)

@Serializable
data class MeResponse(
    @SerialName("user_id") val userId: String,
    @SerialName("player_id") val playerId: String,
    @SerialName("display_name") val displayName: String,
    val email: String? = null,
    @SerialName("color_hex") val colorHex: String = "#00ff88",
    val city: String = "nukus",
    @SerialName("avatar_data") val avatarData: String? = null,
    @SerialName("joined_at") val joinedAt: String? = null,
    val stats: PlayerStatsDto = PlayerStatsDto(),
    val clan: ClanBriefDto? = null,
    val subscription: SubscriptionDto? = null,
) {
    fun toPlayer(): Player = Player(
        userId = userId,
        playerId = playerId,
        displayName = displayName,
        colorHex = colorHex,
        cityId = city,
        avatarData = avatarData,
    )
}

@Serializable
data class ProfileUpdate(
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("color_hex") val colorHex: String? = null,
    val city: String? = null,
    @SerialName("avatar_data") val avatarData: String? = null,
)

@Serializable
data class SubscriptionActivateRequest(
    val days: Int,
    val provider: String = "click",
)

// --- Runs ---

@Serializable
data class RunStartedResponse(
    @SerialName("run_id") val runId: String,
    val mode: String,
    @SerialName("started_at") val startedAt: String,
)

@Serializable
data class PointDto(
    val lat: Double,
    val lon: Double,
    val ts: Double,
    val accuracy: Double? = null,
    val speed: Double? = null,
    val mocked: Boolean = false,
)

@Serializable
data class PointsBatchRequest(
    val points: List<PointDto>,
)

@Serializable
data class PointsAcceptedResponse(
    @SerialName("run_id") val runId: String,
    val stored: Int,
    val total: Int,
)

@Serializable
data class ActivityDto(
    val type: String,
    val confidence: Double,
    @SerialName("avg_speed_ms") val avgSpeedMs: Double,
)

@Serializable
data class CapturedFromDto(
    @SerialName("user_id") val userId: String,
    val username: String,
    @SerialName("area_lost_m2") val areaLostM2: Double,
)

@Serializable
data class RunResultResponse(
    @SerialName("run_id") val runId: String,
    val status: String,
    val reason: String? = null,
    val mode: String = "solo",
    @SerialName("closing_gap_m") val closingGapM: Double? = null,
    @SerialName("raw_area_m2") val rawAreaM2: Double? = null,
    @SerialName("excluded_area_m2") val excludedAreaM2: Double? = null,
    @SerialName("awarded_area_m2") val awardedAreaM2: Double? = null,
    @SerialName("territory_id") val territoryId: String? = null,
    val activity: ActivityDto? = null,
    @SerialName("captured_from") val capturedFrom: List<CapturedFromDto> = emptyList(),
    val warnings: List<String> = emptyList(),
    @SerialName("distance_m") val distanceM: Double? = null,
    @SerialName("duration_s") val durationS: Double? = null,
    @SerialName("rank_before") val rankBefore: Int? = null,
    @SerialName("rank_after") val rankAfter: Int? = null,
)

// --- History & Leaderboard ---

@Serializable
data class RunHistoryItemDto(
    val id: String,
    @SerialName("started_at") val startedAt: String,
    @SerialName("finished_at") val finishedAt: String? = null,
    val status: String,
    val mode: String,
    @SerialName("avg_speed_ms") val avgSpeedMs: Double? = null,
    @SerialName("distance_m") val distanceM: Double? = null,
    @SerialName("awarded_area_m2") val awardedAreaM2: Double? = null,
    @SerialName("activity_type") val activityType: String? = null,
    val track: List<List<Double>> = emptyList(),
)

@Serializable
data class PlayerStandingDto(
    @SerialName("user_id") val userId: String,
    @SerialName("player_id") val playerId: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("color_hex") val colorHex: String,
    val city: String,
    @SerialName("avatar_data") val avatarData: String? = null,
    @SerialName("runs_count") val runsCount: Int = 0,
    @SerialName("total_area_m2") val totalAreaM2: Double = 0.0,
)

@Serializable
data class MyStandingDto(
    val rank: Int,
    val city: String,
    val period: String,
    @SerialName("total_area_m2") val totalAreaM2: Double,
)

@Serializable
data class ClanStandingDto(
    val id: String,
    val name: String,
    val tag: String,
    @SerialName("color_hex") val colorHex: String,
    @SerialName("member_count") val memberCount: Int,
    @SerialName("area_m2") val areaM2: Double,
)

// --- Clans ---

@Serializable
data class ClanMemberDto(
    @SerialName("user_id") val userId: String,
    @SerialName("player_id") val playerId: String,
    @SerialName("display_name") val displayName: String,
    val role: String,
    @SerialName("joined_at") val joinedAt: String,
    @SerialName("color_hex") val colorHex: String = "#00ff88",
    @SerialName("week_area_m2") val weekAreaM2: Double = 0.0,
)

@Serializable
data class ClanOutDto(
    val id: String,
    val name: String,
    val tag: String,
    @SerialName("color_hex") val colorHex: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("member_count") val memberCount: Int,
    @SerialName("area_m2") val areaM2: Double,
    val rank: Int = 1,
    @SerialName("week_area_m2") val weekAreaM2: Double = 0.0,
    val members: List<ClanMemberDto> = emptyList(),
    @SerialName("invite_code") val inviteCode: String? = null,
)

@Serializable
data class ClanCreateRequest(
    val name: String,
    val tag: String,
    @SerialName("color_hex") val colorHex: String,
)

@Serializable
data class ClanJoinRequest(
    @SerialName("invite_code") val inviteCode: String,
)

// --- Chat ---

@Serializable
data class ChatSenderDto(
    @SerialName("user_id") val userId: String,
    @SerialName("player_id") val playerId: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("color_hex") val colorHex: String,
    @SerialName("avatar_data") val avatarData: String? = null,
)

@Serializable
data class ChatMessageDto(
    val id: Long,
    @SerialName("channel_type") val channelType: String,
    @SerialName("channel_id") val channelId: String,
    val sender: ChatSenderDto,
    val content: String,
    @SerialName("msg_type") val msgType: String = "text",
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class ChatMessageRequest(
    @SerialName("channel_type") val channelType: String,
    @SerialName("channel_id") val channelId: String,
    val content: String,
    @SerialName("msg_type") val msgType: String = "text",
)

@Serializable
data class ChatOnlineResponse(
    val online: Int = 0,
)

interface DontStopApi {
    @POST("auth/google")
    suspend fun signInWithGoogle(@Body body: GoogleAuthRequest): AuthResponse

    @GET("me")
    suspend fun me(): MeResponse

    @PATCH("me")
    suspend fun updateProfile(@Body body: ProfileUpdate): MeResponse

    @POST("subscription/activate")
    suspend fun activateSubscription(@Body body: SubscriptionActivateRequest): MeResponse =
        throw UnsupportedOperationException()

    @GET("territories")
    suspend fun territories(
        @Query("bbox") bbox: String,
        @Query("mode") mode: String = "solo",
    ): JsonObject = throw UnsupportedOperationException()

    @GET("zones/exclusions")
    suspend fun exclusions(
        @Query("bbox") bbox: String,
    ): JsonObject = throw UnsupportedOperationException()

    @POST("runs/start")
    suspend fun startRun(@Query("mode") mode: String = "solo"): RunStartedResponse =
        throw UnsupportedOperationException()

    @POST("runs/{id}/points")
    suspend fun uploadPoints(
        @Path("id") runId: String,
        @Body body: PointsBatchRequest,
    ): PointsAcceptedResponse = throw UnsupportedOperationException()

    @POST("runs/{id}/finish")
    suspend fun finishRun(
        @Path("id") runId: String,
        @Query("anchor_index") anchorIndex: Int? = null,
    ): RunResultResponse = throw UnsupportedOperationException()

    @POST("runs/{id}/abandon")
    suspend fun abandonRun(@Path("id") runId: String): Unit =
        throw UnsupportedOperationException()

    @GET("me/runs")
    suspend fun myRuns(@Query("limit") limit: Int = 50): List<RunHistoryItemDto> =
        throw UnsupportedOperationException()

    @GET("players/leaderboard")
    suspend fun leaderboard(
        @Query("city") city: String? = null,
        @Query("period") period: String = "all",
        @Query("limit") limit: Int = 50,
    ): List<PlayerStandingDto> = throw UnsupportedOperationException()

    @GET("players/leaderboard/me")
    suspend fun myStanding(
        @Query("city") city: String? = null,
        @Query("period") period: String = "all",
    ): MyStandingDto = throw UnsupportedOperationException()

    @GET("clans/leaderboard")
    suspend fun clanLeaderboard(@Query("limit") limit: Int = 50): List<ClanStandingDto> =
        throw UnsupportedOperationException()

    @POST("clans")
    suspend fun createClan(@Body body: ClanCreateRequest): ClanOutDto =
        throw UnsupportedOperationException()

    @POST("clans/join")
    suspend fun joinClan(@Body body: ClanJoinRequest): ClanOutDto =
        throw UnsupportedOperationException()

    @GET("clans/{id}")
    suspend fun clan(@Path("id") clanId: String): ClanOutDto =
        throw UnsupportedOperationException()

    @POST("clans/{id}/leave")
    suspend fun leaveClan(@Path("id") clanId: String): Unit =
        throw UnsupportedOperationException()

    @GET("chat/messages")
    suspend fun chatMessages(
        @Query("channel_type") channelType: String,
        @Query("channel_id") channelId: String,
        @Query("limit") limit: Int = 50,
    ): List<ChatMessageDto> = throw UnsupportedOperationException()

    @POST("chat/messages")
    suspend fun sendChatMessage(@Body body: ChatMessageRequest): ChatMessageDto =
        throw UnsupportedOperationException()

    @GET("chat/online")
    suspend fun chatOnline(@Query("city") city: String): ChatOnlineResponse =
        throw UnsupportedOperationException()
}
