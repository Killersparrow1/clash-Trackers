package com.killersparrow1.clashtrackers.online

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CocModelsTest {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Test fun playerReadsWithExtraAndMissingFields() {
        val p = json.decodeFromString<PlayerResponse>(
            """{"tag":"#2PP0","name":"Chief","townHallLevel":16,"trophies":5200,"warStars":900,"donations":10,"extra":{"a":1},"leagueTier":{"id":1,"name":"Legend League"}}""",
        )
        assertEquals(16, p.townHallLevel)
        assertEquals(5200, p.trophies)
        assertEquals(0, p.donationsReceived)
        assertEquals("Legend League", p.leagueTier?.name)
        assertNull(p.clan)
    }

    @Test fun warReads() {
        val w = json.decodeFromString<CurrentWarResponse>(
            """{"state":"inWar","teamSize":15,"attacksPerMember":2,"endTime":"20261209T080000.000Z","clan":{"name":"A","stars":10,"destructionPercentage":55.5},"opponent":{"name":"B","stars":8}}""",
        )
        assertEquals("inWar", w.state)
        assertEquals(10, w.clan?.stars)
        assertEquals(8, w.opponent?.stars)
    }

    @Test fun notInWarIsTheDefault() = assertEquals("notInWar", json.decodeFromString<CurrentWarResponse>("{}").state)

    @Test fun goldPassReads() {
        assertEquals("20261201T080000.000Z", json.decodeFromString<GoldPassResponse>("""{"startTime":"20261101T080000.000Z","endTime":"20261201T080000.000Z"}""").endTime)
    }

    @Test fun cwlTagsSkipUndrawnRounds() {
        val g = json.decodeFromString<LeagueGroupResponse>(
            """{"state":"inWar","rounds":[{"warTags":["#A","#B"]},{"warTags":["#C","#D"]},{"warTags":["#E","#F"]},{"warTags":["#0","#0"]}]}""",
        )
        assertEquals(listOf("#C", "#D", "#E", "#F"), CocApi.cwlWarTags(g))
    }

    @Test fun cwlPicksOursFromOurSide() {
        fun w(state: String, a: String, b: String) = CurrentWarResponse(state = state, clan = WarClan(tag = a, name = a), opponent = WarClan(tag = b, name = b))
        val wars = listOf(w("warEnded", "#2PP", "#8Q8"), w("inWar", "#9Y9", "#2PP"), w("preparation", "#2PP", "#LL0"), w("inWar", "#PP0", "#QQ0"))
        val picked = CocApi.pickCwlWar(wars, "#2pp")!!
        assertEquals("inWar", picked.state)
        assertEquals("#2PP", picked.clan?.tag)
        assertEquals("#9Y9", picked.opponent?.tag)
        assertEquals(null, CocApi.pickCwlWar(listOf(w("inWar", "#PP0", "#QQ0")), "#2PP"))
    }

    @Test fun clanWarLogAndRaidRead() {
        val c = json.decodeFromString<ClanResponse>("""{"tag":"#2PP","name":"Crew","clanLevel":12,"members":40,"warWins":100,"isWarLogPublic":false,"warLeague":{"id":1,"name":"Crystal League I"},"x":1}""")
        assertEquals(12, c.clanLevel)
        assertEquals(false, c.isWarLogPublic)
        assertEquals("Crystal League I", c.warLeague?.name)
        val log = json.decodeFromString<WarLogResponse>("""{"items":[{"result":"win","teamSize":15,"clan":{"stars":40},"opponent":{"name":"B","stars":30}},{"teamSize":15}]}""")
        assertEquals("win", log.items[0].result)
        assertNull(log.items[1].result)
        val r = json.decodeFromString<RaidSeasonsResponse>("""{"items":[{"state":"ongoing","capitalTotalLoot":1200,"members":[{"name":"A","attacks":4,"attackLimit":5,"bonusAttackLimit":1,"capitalResourcesLooted":900}]}]}""")
        assertEquals(1200, r.items.first().capitalTotalLoot)
        assertEquals(900, r.items.first().members.first().capitalResourcesLooted)
    }

    @Test fun roleAndMemberListRead() {
        assertEquals("coLeader", json.decodeFromString<PlayerResponse>("""{"tag":"#2PP","role":"coLeader","clan":{"tag":"#8Q8"}}""").role)
        assertEquals(151, json.decodeFromString<PlayerResponse>("""{"tag":"#2PP","expLevel":151}""").expLevel)
        val c = json.decodeFromString<ClanResponse>("""{"tag":"#8Q8","memberList":[{"tag":"#2PP","name":"A","role":"admin","clanRank":1,"donations":30,"donationsReceived":5,"leagueTier":{"name":"Legend League"}}]}""")
        assertEquals("admin", c.memberList.single().role)
        assertEquals(30, c.memberList.single().donations)
        val r = json.decodeFromString<RaidSeasonsResponse>("""{"items":[{"attackLog":[{"defender":{"tag":"#X","name":"Foe"},"attackCount":6,"districtCount":7,"districtsDestroyed":5,"districts":[]}]}]}""")
        assertEquals(5, r.items.first().attackLog.single().districtsDestroyed)
    }

    @Test fun achievementsRead() {
        val p = json.decodeFromString<PlayerResponse>("""{"tag":"#2PP","achievements":[{"name":"War Hero","stars":1,"value":1500,"target":3000,"info":"Win stars","completionInfo":null,"village":"home"},{"name":"Done","stars":3,"value":9,"target":9,"village":"builderBase"}]}""")
        val a = p.achievements.first()
        assertEquals(0.5f, a.progress, 0.001f)
        assertEquals(false, a.completed)
        assertEquals(true, p.achievements[1].completed)
    }

    @Test fun singleStepAchievementWithZeroStarsCountsAsDone() {
        val a = json.decodeFromString<Achievement>("""{"name":"Keep Your Account Safe!","stars":0,"value":0,"target":1,"completionInfo":"Completed!"}""")
        assertEquals(true, a.completed)
        assertEquals(3, a.shownStars)
        assertEquals(1, Achievement(name = "x", stars = 1, value = 1, target = 3).shownStars)
    }
}
