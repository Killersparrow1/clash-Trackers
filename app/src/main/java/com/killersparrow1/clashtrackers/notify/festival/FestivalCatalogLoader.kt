package com.killersparrow1.clashtrackers.notify.festival

import android.content.Context
import com.killersparrow1.clashtrackers.core.festival.FestivalCatalog
import com.killersparrow1.clashtrackers.core.festival.FestivalCatalogParser
import com.killersparrow1.clashtrackers.update.RemoteConfig

/** The bundled assets/festivals.json merged with the remote override (festival_catalog_json); a bad override is ignored. */
object FestivalCatalogLoader {
    fun asset(c: Context): FestivalCatalog =
        runCatching { c.assets.open("festivals.json").bufferedReader().use { it.readText() } }.getOrNull()
            ?.let { FestivalCatalogParser.parse(it) } ?: FestivalCatalog(0, emptyList())

    fun load(c: Context): FestivalCatalog {
        val remote = RemoteConfig.get(c).festivalCatalogJson?.let { FestivalCatalogParser.parse(it) }
        return FestivalCatalogParser.merge(asset(c), remote)
    }
}
