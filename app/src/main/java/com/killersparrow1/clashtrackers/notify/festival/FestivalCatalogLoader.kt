package com.killersparrow1.clashtrackers.notify.festival

import android.content.Context
import com.killersparrow1.clashtrackers.core.festival.FestivalCatalog
import com.killersparrow1.clashtrackers.core.festival.FestivalCatalogParser

/** The bundled assets/festivals.json. */
object FestivalCatalogLoader {
    fun asset(c: Context): FestivalCatalog =
        runCatching { c.assets.open("festivals.json").bufferedReader().use { it.readText() } }.getOrNull()
            ?.let { FestivalCatalogParser.parse(it) } ?: FestivalCatalog(0, emptyList())

    fun load(c: Context): FestivalCatalog = asset(c)
}
