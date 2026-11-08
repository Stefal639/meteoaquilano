package it.meteoaquilano.app.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import it.meteoaquilano.app.R
import it.meteoaquilano.app.databinding.ActivityWidgetConfigBinding
import it.meteoaquilano.app.databinding.ItemStationPickBinding
import it.meteoaquilano.app.stations.FavoritesStore
import it.meteoaquilano.app.stations.Format
import it.meteoaquilano.app.stations.NetworkData
import it.meteoaquilano.app.stations.Station
import it.meteoaquilano.app.stations.StationRepository
import it.meteoaquilano.app.util.Insets
import kotlinx.coroutines.launch

/** Scelta della stazione quando si aggiunge il widget alla schermata Home. */
class WidgetConfigActivity : AppCompatActivity() {

    private lateinit var b: ActivityWidgetConfigBinding
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        widgetId = intent.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()

        b = ActivityWidgetConfigBinding.inflate(layoutInflater)
        setContentView(b.root)
        Insets.padTop(b.toolbar)
        Insets.padBottom(b.list)
        b.toolbar.title = getString(R.string.widget_config_title)
        b.list.layoutManager = LinearLayoutManager(this)
        b.state.stateRetry.setOnClickListener { load() }
        load()
    }

    private fun load() {
        b.state.stateRoot.isVisible = true
        b.state.stateProgress.isVisible = true
        b.state.stateIcon.isVisible = false
        b.state.stateRetry.isVisible = false
        b.state.stateText.text = getString(R.string.loading)
        lifecycleScope.launch {
            try {
                show(StationRepository.get(this@WidgetConfigActivity).load())
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                b.state.stateProgress.isVisible = false
                b.state.stateIcon.isVisible = true
                b.state.stateRetry.isVisible = true
                b.state.stateText.text = getString(R.string.error_message)
            }
        }
    }

    private fun show(data: NetworkData) {
        b.state.stateRoot.isVisible = false
        val favs = FavoritesStore(this).ids()
        val sorted = data.stations.sortedWith(
            compareBy<Station> { s -> favs.indexOf(s.id).let { if (it < 0) Int.MAX_VALUE else it } }
                .thenBy { !it.online }
                .thenBy { it.name }
        )
        b.list.adapter = PickAdapter(sorted) { station -> choose(station, data) }
    }

    private fun choose(station: Station, data: NetworkData) {
        WidgetPrefs.setStation(this, widgetId, station.id)
        val manager = AppWidgetManager.getInstance(this)
        manager.updateAppWidget(widgetId, WidgetUpdateWorker.buildViews(this, widgetId, data))
        StationWidgetProvider.requestUpdate(this)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }

    private class PickAdapter(
        val items: List<Station>,
        val onPick: (Station) -> Unit,
    ) : RecyclerView.Adapter<PickAdapter.VH>() {
        class VH(val b: ItemStationPickBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(ItemStationPickBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount() = items.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val s = items[position]
            holder.b.pickName.text = s.name
            holder.b.pickTemp.text = Format.temp(s.temp)
            holder.b.root.alpha = if (s.online) 1f else 0.5f
            holder.b.root.setOnClickListener { onPick(s) }
        }
    }
}
