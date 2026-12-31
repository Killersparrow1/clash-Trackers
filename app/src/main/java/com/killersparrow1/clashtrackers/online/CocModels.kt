package com.killersparrow1.clashtrackers.online

import kotlinx.serialization.Serializable

/** The parts of the official API's answers the app uses. Unknown fields are ignored, missing ones fall back to defaults. */
@Serializable
data class IconUrls(val small: String? = null, val medium: String? = null, val large: String? = null)

@Serializable
data class ClanRef(val tag: String = "", val name: String = "", val badgeUrls: IconUrls? = null)

@Serializable
data class LeagueTier(val name: String = "", val iconUrls: IconUrls? = null)

/** One entry of the player's `achievements` list. [village] is `home`, `builderBase` or `clanCapital`. */
@Serializable
data class Achievement(
    val name: String = "",
    val stars: Int = 0,
    val value: Int = 0,
    val target: Int = 0,
    val info: String = "",
    /** The line the game shows on the right, such as "Total Gold looted: 1 205 125 824". */
    val completionInfo: String? = null,
    val village: String = "home",
) {
    /** All three stars earned, or the servers say so in words (single-step achievements come with 0 or 1 stars and "Completed!", or a value at or past the target, such as Dragon Slayer 2 / 1). */
    val completed: Boolean get() = stars >= 3 || (target > 0 && value >= target) ||
        completionInfo?.trim()?.equals("Completed!", ignoreCase = true) == true
    /** The stars to light: a finished achievement always shows all three, as in the game. */
    val shownStars: Int get() = if (completed) 3 else stars.coerceIn(0, 3)
    /** 0..1 progress to the next star's target (the target the servers give is already the next one). */
    val progress: Float get() = if (target > 0) (value.toFloat() / target).coerceIn(0f, 1f) else if (completed) 1f else 0f
}

@Serializable
data class PlayerResponse(
    val tag: String = "",
    val name: String = "",
    val townHallLevel: Int = 0,
    /** The blue XP star level. */
    val expLevel: Int = 0,
    val trophies: Int = 0,
    val bestTrophies: Int = 0,
    val warStars: Int = 0,
    val donations: Int = 0,
    val donationsReceived: Int = 0,
    val leagueTier: LeagueTier? = null,
    /** Builder Base figures; zero or null for a player without a Builder Hall. */
    val builderHallLevel: Int = 0,
    val builderBaseTrophies: Int = 0,
    val bestBuilderBaseTrophies: Int = 0,
    val versusBattleWins: Int = 0,
    /** Gold given to the Clan Capital over time. */
    val clanCapitalContributions: Int = 0,
    val builderBaseLeague: LeagueRef? = null,
    val clan: ClanRef? = null,
    /** Role in the clan: leader, coLeader, admin (elder) or member. */
    val role: String? = null,
    val achievements: List<Achievement> = emptyList(),
    val heroes: List<HeroLevel> = emptyList(),
)

/** One entry of the player's `heroes` list; the Battle Machine and Battle Copter come with village `builderBase`. */
@Serializable
data class HeroLevel(val name: String = "", val level: Int = 0, val maxLevel: Int = 0, val village: String = "home")

@Serializable
data class WarAttack(
    val stars: Int = 0,
    val destructionPercentage: Double = 0.0,
    val attackerTag: String = "",
    val defenderTag: String = "",
    val order: Int = 0,
)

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

@Serializable
data class LeagueRef(val name: String = "")

/** `GET /clans/{tag}`. */
@Serializable
data class ClanMember(
    val tag: String = "",
    val name: String = "",
    val role: String = "member",
    val clanRank: Int = 0,
    val previousClanRank: Int = 0,
    val townHallLevel: Int = 0,
    val expLevel: Int = 0,
    val builderBaseTrophies: Int = 0,
    val trophies: Int = 0,
    val donations: Int = 0,
    val donationsReceived: Int = 0,
    val leagueTier: LeagueTier? = null,
)

/** The `clanCapital` part of a clan: the Capital Hall level. */
@Serializable
data class ClanCapitalInfo(val capitalHallLevel: Int = 0, val districts: List<CapitalDistrict> = emptyList())

/** One built district of the Clan Capital (the Capital Peak is one of them). */
@Serializable
data class CapitalDistrict(val id: Int = 0, val name: String = "", val districtHallLevel: Int = 0)

@Serializable
data class ClanResponse(
    val tag: String = "",
    val name: String = "",
    val badgeUrls: IconUrls? = null,
    val clanLevel: Int = 0,
    val clanCapitalPoints: Int = 0,
    val members: Int = 0,
    val warWins: Int = 0,
    val warLosses: Int = 0,
    val warTies: Int = 0,
    val warWinStreak: Int = 0,
    val isWarLogPublic: Boolean = true,
    val warLeague: LeagueRef? = null,
    val capitalLeague: LeagueRef? = null,
    val clanCapital: ClanCapitalInfo? = null,
    val memberList: List<ClanMember> = emptyList(),
)

@Serializable
data class WarLogSide(
    val tag: String = "",
    val name: String = "",
    val badgeUrls: IconUrls? = null,
    val stars: Int = 0,
    val destructionPercentage: Double = 0.0,
)

/** One finished war in `GET /clans/{tag}/warlog`; `result` is missing for Clan War League rounds. */
@Serializable
data class WarLogEntry(
    val result: String? = null,
    val endTime: String? = null,
    val teamSize: Int = 0,
    val clan: WarLogSide? = null,
    val opponent: WarLogSide? = null,
)

@Serializable
data class WarLogResponse(val items: List<WarLogEntry> = emptyList())

@Serializable
data class RaidMember(
    val name: String = "",
    val attacks: Int = 0,
    val attackLimit: Int = 0,
    val bonusAttackLimit: Int = 0,
    val capitalResourcesLooted: Int = 0,
)

/** One enemy clan's capital that this clan raided during the weekend. */
@Serializable
data class RaidAttackLog(
    val defender: ClanRef? = null,
    val attackCount: Int = 0,
    val districtCount: Int = 0,
    val districtsDestroyed: Int = 0,
)

/** One raid weekend in `GET /clans/{tag}/capitalraidseasons`. */
@Serializable
data class RaidSeason(
    val state: String = "",
    val startTime: String? = null,
    val endTime: String? = null,
    val capitalTotalLoot: Int = 0,
    val raidsCompleted: Int = 0,
    val totalAttacks: Int = 0,
    val enemyDistrictsDestroyed: Int = 0,
    val offensiveReward: Int = 0,
    val defensiveReward: Int = 0,
    val members: List<RaidMember> = emptyList(),
    val attackLog: List<RaidAttackLog> = emptyList(),
)

@Serializable
data class RaidSeasonsResponse(val items: List<RaidSeason> = emptyList())

/** One entry of the player's battle log. Every field is optional because the servers may leave some out. */
@Serializable
data class BattleLogEntry(
    val battleType: String = "",
    /** True when the player attacked, false when the player was attacked. */
    val attack: Boolean = false,
    val stars: Int = 0,
    val destructionPercentage: Int = 0,
    val opponentPlayerTag: String = "",
)

@Serializable
data class BattleLogResponse(val items: List<BattleLogEntry> = emptyList())
