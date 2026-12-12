package com.dontstop.qalarun.model

import kotlinx.serialization.Serializable

/** The signed-in player as the rest of the app sees them. */
@Serializable
data class Player(
    val userId: String,
    /** The public 8-digit id a player reads out to a friend. */
    val playerId: String,
    val displayName: String,
    val colorHex: String,
    val cityId: String,
    val avatarData: String? = null,
)

/** A city the game is played in. Ids and coordinates match backend/app/geo/cities.py. */
enum class City(
    val id: String,
    val displayName: String,
    val centerLat: Double,
    val centerLon: Double,
    val west: Double,
    val south: Double,
    val east: Double,
    val north: Double,
) {
    Nukus("nukus", "Nukus", 42.4531, 59.6103, 59.45, 42.36, 59.75, 42.55),
    Tashkent("tashkent", "Toshkent", 41.2995, 69.2401, 69.05, 41.15, 69.45, 41.45),
    Almaty("almaty", "Almaty", 43.2389, 76.8897, 76.70, 43.10, 77.10, 43.40),
    Istanbul("istanbul", "Istanbul", 41.0082, 28.9784, 28.60, 40.80, 29.40, 41.30),
    ;

    val bboxParam: String get() = "$west,$south,$east,$north"

    companion object {
        val Default = Nukus

        fun fromId(id: String?): City = entries.firstOrNull { it.id == id?.lowercase() } ?: Default
    }
}

/** The twelve territory colours offered at setup, in the design's order. */
enum class TerritoryColor(val hex: String) {
    Mint("#13B585"),
    Blue("#2F6BFF"),
    Gold("#E8B464"),
    Orange("#FF5A1F"),
    Violet("#8B5CF6"),
    Pink("#EC4899"),
    Sky("#0EA5E9"),
    Lime("#84CC16"),
    Rose("#F43F5E"),
    Teal("#14B8A6"),
    Brown("#A16207"),
    Slate("#64748B"),
    ;

    companion object {
        val Default = Mint

        fun fromHex(hex: String?): TerritoryColor? =
            entries.firstOrNull { it.hex.equals(hex, ignoreCase = true) }
    }
}

/** What the API accepts as a display name (DisplayNameIn: 2 to 24 characters). */
object Nickname {
    const val MIN = 2
    const val MAX = 24

    fun isValid(value: String): Boolean = value.trim().length in MIN..MAX
}
