package it.meteoaquilano.app.stations

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import it.meteoaquilano.app.R
import it.meteoaquilano.app.databinding.ItemHintBinding
import it.meteoaquilano.app.databinding.ItemSectionHeaderBinding
import it.meteoaquilano.app.databinding.ItemStationBinding

sealed interface StationRow {
    val key: String

    data class Header(val title: String) : StationRow {
        override val key = "h:$title"
    }

    data class Hint(val text: String) : StationRow {
        override val key = "hint"
    }

    data class Item(val station: Station, val favorite: Boolean, val section: String) : StationRow {
        override val key = "$section:${station.id}"
    }
}

class StationAdapter(
    private val onClick: (Station) -> Unit,
    private val onToggleFavorite: (Station) -> Unit,
    private val onWebcam: (Station) -> Unit,
) : ListAdapter<StationRow, RecyclerView.ViewHolder>(Diff) {

    override fun getItemViewType(position: Int) = when (getItem(position)) {
        is StationRow.Header -> TYPE_HEADER
        is StationRow.Hint -> TYPE_HINT
        is StationRow.Item -> TYPE_ITEM
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_HEADER -> HeaderVH(ItemSectionHeaderBinding.inflate(inflater, parent, false))
            TYPE_HINT -> HintVH(ItemHintBinding.inflate(inflater, parent, false))
            else -> ItemVH(ItemStationBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is StationRow.Header -> (holder as HeaderVH).b.header.text = row.title
            is StationRow.Hint -> (holder as HintVH).b.hint.text = row.text
            is StationRow.Item -> (holder as ItemVH).bind(row)
        }
    }

    private class HeaderVH(val b: ItemSectionHeaderBinding) : RecyclerView.ViewHolder(b.root)
    private class HintVH(val b: ItemHintBinding) : RecyclerView.ViewHolder(b.root)

    private inner class ItemVH(val b: ItemStationBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(row: StationRow.Item) {
            val s = row.station
            val ctx = b.root.context
            b.name.text = s.name
            b.meta.text = listOfNotNull(
                s.altitude,
                s.lastUpdate,
                if (!s.online) ctx.getString(R.string.station_offline) else null,
            ).joinToString(" · ")
            b.statusDot.setBackgroundResource(
                if (s.online) R.drawable.bg_status_online else R.drawable.bg_status_offline
            )
            b.temp.text = Format.temp(s.temp)
            b.temp.alpha = if (s.online) 1f else 0.5f
            val trendIcon = when (s.trend) {
                Trend.UP -> R.drawable.ic_trending_up
                Trend.DOWN -> R.drawable.ic_trending_down
                Trend.FLAT -> R.drawable.ic_trending_flat
                Trend.NONE -> 0
            }
            b.trend.isVisible = trendIcon != 0 && s.online
            if (trendIcon != 0) b.trend.setImageResource(trendIcon)

            b.min.text = "↓ " + Format.temp(s.tempMin)
            b.max.text = "↑ " + Format.temp(s.tempMax)
            b.rain.text = Format.rain(s.rainMm)
            b.wind.text = when {
                s.windKmh == null && s.gustKmh == null -> "—"
                else -> "${s.windKmh?.toInt() ?: "—"} / ${Format.wind(s.gustKmh)}"
            }

            b.star.setImageResource(if (row.favorite) R.drawable.ic_star else R.drawable.ic_star_border)
            b.star.contentDescription = ctx.getString(
                if (row.favorite) R.string.station_fav_remove else R.string.station_fav_add
            )
            b.star.setOnClickListener { onToggleFavorite(s) }

            b.webcam.isVisible = s.webcamUrl != null
            b.webcam.setOnClickListener { onWebcam(s) }
            b.card.setOnClickListener { onClick(s) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<StationRow>() {
        override fun areItemsTheSame(a: StationRow, b: StationRow) = a.key == b.key
        override fun areContentsTheSame(a: StationRow, b: StationRow) = a == b
    }

    private companion object {
        const val TYPE_HEADER = 0
        const val TYPE_HINT = 1
        const val TYPE_ITEM = 2
    }
}
