package com.killersparrow1.clashtrackers.online

import kotlinx.serialization.Serializable

/** The parts of the official API's answers the app uses. Unknown fields are ignored, missing ones fall back to defaults. */
@Serializable
data class IconUrls(val small: String? = null, val medium: String? = null, val large: String? = null)

@Serializable
data class ClanRef(val tag: String = "", val name: String = "", val badgeUrls: IconUrls? = null)

@Serializable
data class LeagueTier(val name: String = "", val iconUrls: IconUrls? = null)

@Serializable
data class PlayerResponse(
    val tag: String = "",
    val name: String = "",
    val townHallLevel: Int = 0,
    val trophies: Int = 0,
    val bestTrophies: Int = 0,
    val warStars: Int = 0,
    val donations: Int = 0,
    val donationsReceived: Int = 0,
    val leagueTier: LeagueTier? = null,
    val clan: ClanRef? = null,
)

@Serializable
data class WarAttack(val stars: Int = 0, val destructionPercentage: Double = 0.0)

@Serializable
data class WarMember(
    val tag: String = "",
    val name: String = "",
    val mapPosition: Int = 0,
    val attacks: List<WarAttack>? = null,
)

@Serializable
data class WarClan(
    val tag: String = "",
    val name: String = "",
    val stars: Int = 0,
    val destructionPercentage: Double = 0.0,
    val attacks: Int = 0,
    val badgeUrls: IconUrls? = null,
    val members: List<WarMember> = emptyList(),
)

@Serializable
data class CurrentWarResponse(
    val state: String = "notInWar",
    val teamSize: Int = 0,
    val attacksPerMember: Int = 0,
    val startTime: String? = null,
    val endTime: String? = null,
    val clan: WarClan? = null,
    val opponent: WarClan? = null,
    /** True when this war is a Clan War League round (set by the app; the servers never send it). */
    val cwl: Boolean = false,
)

@Serializable
data class LeagueRound(val warTags: List<String> = emptyList())

/** `GET /clans/{tag}/currentwar/leaguegroup`: the rounds of the current Clan War League. */
@Serializable
data class LeagueGroupResponse(val state: String = "", val rounds: List<LeagueRound> = emptyList())

/** `GET /goldpass/seasons/current` (the plain `/goldpass` path does not exist). */
@Serializable
data class GoldPassResponse(val startTime: String? = null, val endTime: String? = null)
