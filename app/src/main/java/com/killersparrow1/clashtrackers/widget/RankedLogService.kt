package com.killersparrow1.clashtrackers.widget

import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.killersparrow1.clashtrackers.R
import com.killersparrow1.clashtrackers.online.BattleLogEntry
import com.killersparrow1.clashtrackers.online.OnlineData

/** Feeds the scrolling battle log of the trophies widget: one row per battle, newest first. */
class RankedLogService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        Factory(applicationContext, intent.getBooleanExtra(EXTRA_MINIMAL, false), intent.getIntExtra(EXTRA_COLOR, 0xFF9AA0A6.toInt()))

    companion object {
        const val EXTRA_MINIMAL = "minimal"
        const val EXTRA_COLOR = "color"

        /** Attack and defence counts and how many defences lost 1, 2 or 3 stars, from the saved log. */
        class Summary(val attacks: Int, val defenses: Int, val lost1: Int, val lost2: Int, val lost3: Int)

        fun summary(log: List<BattleLogEntry>): Summary = Summary(
            attacks = log.count { it.attack },
            defenses = log.count { !it.attack },
            lost1 = log.count { !it.attack && it.stars == 1 },
            lost2 = log.count { !it.attack && it.stars == 2 },
            lost3 = log.count { !it.attack && it.stars >= 3 },
        )
    }

    private class Factory(private val context: Context, private val minimal: Boolean, private val color: Int) : RemoteViewsFactory {
        private var items: List<BattleLogEntry> = emptyList()

        override fun onCreate() {}
        override fun onDataSetChanged() {
            OnlineData.load(context)
            items = OnlineData.battleLog
        }
        override fun onDestroy() { items = emptyList() }
        override fun getCount() = items.size
        override fun getViewAt(position: Int): RemoteViews {
            val e = items.getOrNull(position) ?: return RemoteViews(context.packageName, R.layout.widget_ranked_log_row)
            val rv = RemoteViews(context.packageName, if (minimal) R.layout.widget_ranked_log_row_minimal else R.layout.widget_ranked_log_row)
            rv.setViewVisibility(R.id.kind_attack, if (e.attack) View.VISIBLE else View.GONE)
            rv.setViewVisibility(R.id.kind_defense, if (e.attack) View.GONE else View.VISIBLE)
            val stars = e.stars.coerceIn(0, 3)
            rv.setImageViewResource(R.id.star1, if (stars >= 1) R.drawable.log_star_on else R.drawable.log_star_off)
            rv.setImageViewResource(R.id.star2, if (stars >= 2) R.drawable.log_star_on else R.drawable.log_star_off)
            rv.setImageViewResource(R.id.star3, if (stars >= 3) R.drawable.log_star_on else R.drawable.log_star_off)
            val pct = "${e.destructionPercentage}%"
            rv.setTextViewText(R.id.pct, pct)
            if (minimal) WidgetTextImage.applyDoto(context, rv, R.id.pct, R.id.pct_img, pct, 12f, color, 60f)
            else WidgetTextImage.apply(context, rv, R.id.pct, R.id.pct_img, listOf(WidgetTextImage.Part(pct, 12f, color)), maxWidthDp = 60f)
            return rv
        }
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 2
        override fun getItemId(position: Int) = position.toLong()
        override fun hasStableIds() = false
    }
}
