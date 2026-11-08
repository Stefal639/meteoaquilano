package it.meteoaquilano.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import it.meteoaquilano.app.MainActivity
import it.meteoaquilano.app.R
import it.meteoaquilano.app.Site
import it.meteoaquilano.app.stations.FavoritesStore
import it.meteoaquilano.app.stations.Format
import it.meteoaquilano.app.stations.NetworkData
import it.meteoaquilano.app.stations.Station
import it.meteoaquilano.app.stations.StationRepository

/** Scarica i dati delle stazioni e ridisegna tutti i widget. */
class WidgetUpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val ids = StationWidgetProvider.widgetIds(ctx)
        if (ids.isEmpty()) return Result.success()
        val data = try {
            StationRepository.get(ctx).load(forceRefresh = true)
        } catch (_: Exception) {
            return Result.retry()
        }
        val manager = AppWidgetManager.getInstance(ctx)
        ids.forEach { id -> manager.updateAppWidget(id, buildViews(ctx, id, data)) }
        return Result.success()
    }

    companion object {
        fun buildViews(ctx: Context, widgetId: Int, data: NetworkData?): RemoteViews {
            val views = RemoteViews(ctx.packageName, R.layout.widget_station)
            val station = data?.let { pickStation(ctx, widgetId, it) }

            if (station != null) {
                views.setTextViewText(R.id.w_name, station.name)
                views.setTextViewText(R.id.w_temp, Format.temp(station.temp))
                views.setTextViewText(
                    R.id.w_details,
                    "↓ ${Format.temp(station.tempMin)}  ↑ ${Format.temp(station.tempMax)}  ·  " +
                        "${Format.rain(station.rainMm)}  ·  ${Format.wind(station.gustKmh)}",
                )
                val updated = station.lastUpdate ?: ""
                views.setTextViewText(
                    R.id.w_updated,
                    if (station.online) updated else "$updated · ${ctx.getString(R.string.station_offline)}",
                )
            }

            // Tocco sul widget: apre la pagina della stazione nell'app.
            val url = station?.let { Site.station(it.id) } ?: Site.STATIONS
            val open = Intent(ctx, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .setData(Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            views.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                    ctx, widgetId, open,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )

            val refresh = Intent(ctx, StationWidgetProvider::class.java)
                .setAction(StationWidgetProvider.ACTION_REFRESH)
            views.setOnClickPendingIntent(
                R.id.w_refresh,
                PendingIntent.getBroadcast(
                    ctx, 0, refresh,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            return views
        }

        /** Stazione scelta per il widget, altrimenti la prima preferita, altrimenti la prima online. */
        private fun pickStation(ctx: Context, widgetId: Int, data: NetworkData): Station? {
            val byId = data.stations.associateBy { it.id }
            WidgetPrefs.stationFor(ctx, widgetId)?.let { byId[it] }?.let { return it }
            FavoritesStore(ctx).ids().firstNotNullOfOrNull { byId[it] }?.let { return it }
            return data.stations.firstOrNull { it.online }
        }
    }
}
