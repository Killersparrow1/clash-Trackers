package com.killersparrow1.clashtrackers.core

import com.killersparrow1.clashtrackers.online.CocApi
import com.killersparrow1.clashtrackers.online.CurrentWarResponse

/** What the clan war widget shows besides the score, worked out from the saved war. Pure, so it is easy to test. */
data class WarWidgetInfo(
    /** True when the player's own tag is in our clan's war roster. */
    val hasMe: Boolean,
    val myAllowed: Int,
    val myUsed: Int,
    val myLeft: Int,
    val myBestStars: Int,
    val myBestPercent: Int,
    val ourUsed: Int,
    val ourTotal: Int,
    val theirUsed: Int,
    val theirTotal: Int,
    /** Our share of all stars, 0..1 (0.5 while nobody has a star). */
    val starShare: Float,
    /** Clan mates with attacks left, in roster order (only while the war is on). */
    val unused: List<String>,
)

object WarWidgetLogic {
    fun build(war: CurrentWarResponse, playerTag: String?): WarWidgetInfo {
        val allowed = war.attacksPerMember.takeIf { it > 0 } ?: if (war.cwl) 1 else 2
        val total = war.teamSize * allowed
        val me = playerTag?.let { CocApi.normaliseTag(it) }
        val mine = me?.let { tag -> war.clan?.members?.firstOrNull { CocApi.normaliseTag(it.tag) == tag } }
        val attacks = mine?.attacks.orEmpty()
        val ourStars = war.clan?.stars ?: 0
        val theirStars = war.opponent?.stars ?: 0
        val sum = ourStars + theirStars
        val unused = if (war.state == "inWar") {
            war.clan?.members.orEmpty()
                .filter { it.attacks.orEmpty().size < allowed && it.name.isNotBlank() }
                .sortedBy { it.mapPosition }
                .map { it.name }
        } else emptyList()
        val best = attacks.maxWithOrNull(compareBy({ it.stars }, { it.destructionPercentage }))
        return WarWidgetInfo(
            hasMe = mine != null,
            myAllowed = allowed,
            myUsed = attacks.size.coerceAtMost(allowed),
            myLeft = (allowed - attacks.size).coerceAtLeast(0),
            myBestStars = best?.stars ?: 0,
            myBestPercent = best?.destructionPercentage?.toInt() ?: 0,
            ourUsed = war.clan?.attacks ?: 0,
            ourTotal = total,
            theirUsed = war.opponent?.attacks ?: 0,
            theirTotal = total,
            starShare = if (sum == 0) 0.5f else ourStars.toFloat() / sum,
            unused = unused,
        )
    }

    /** "Alice, Bob, Cara +4" for a one-line list; empty when everyone has attacked. */
    fun unusedLine(names: List<String>, show: Int = 3): String {
        if (names.isEmpty()) return ""
        val shown = names.take(show).joinToString(", ")
        val more = names.size - show
        return if (more > 0) "$shown +$more" else shown
    }
}
