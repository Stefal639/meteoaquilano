package it.meteoaquilano.app.stations

import android.os.Bundle
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import it.meteoaquilano.app.Nav
import it.meteoaquilano.app.R
import it.meteoaquilano.app.Site
import it.meteoaquilano.app.TabContent
import it.meteoaquilano.app.databinding.FragmentStationsBinding
import it.meteoaquilano.app.radar.ImageViewerActivity
import it.meteoaquilano.app.widget.StationWidgetProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Date

/**
 * Elenco nativo delle stazioni: molto più leggibile su telefono della tabella
 * a 10 colonne del sito. Le preferite restano in cima e alimentano il widget.
 */
class StationsFragment : Fragment(), TabContent {

    private var _b: FragmentStationsBinding? = null
    private val b get() = _b!!

    private lateinit var favorites: FavoritesStore
    private lateinit var adapter: StationAdapter
    private var data: NetworkData? = null
    private var loadJob: Job? = null
    private var autoRefresh: Job? = null
    private var sort = StationSort.NAME

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _b = FragmentStationsBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        favorites = FavoritesStore(requireContext())
        adapter = StationAdapter(
            onClick = { s -> Nav.openPage(requireActivity(), Site.station(s.id), s.name) },
            onToggleFavorite = { s ->
                favorites.toggle(s.id)
                render()
                StationWidgetProvider.requestUpdate(requireContext())
            },
            onWebcam = { s -> s.webcamUrl?.let { ImageViewerActivity.start(requireActivity(), it, s.name) } },
        )
        b.list.layoutManager = LinearLayoutManager(requireContext())
        b.list.adapter = adapter
        b.list.setHasFixedSize(true)

        b.swipe.setColorSchemeResources(R.color.ma_primary)
        b.swipe.setOnRefreshListener { load(force = true) }
        b.search.doAfterTextChanged { render() }
        b.onlyOnline.setOnCheckedChangeListener { _, _ -> render() }
        sort = StationSort.load(requireContext())
        updateSortChip()
        b.sort.setOnClickListener { chooseSort() }
        b.sort.setOnCloseIconClickListener { chooseSort() }
        b.state.stateRetry.setOnClickListener { load(force = true) }

        load(force = false)
    }

    override fun onResume() {
        super.onResume()
        // Aggiornamento automatico ogni 5 minuti mentre la scheda è visibile.
        autoRefresh?.cancel()
        autoRefresh = viewLifecycleOwner.lifecycleScope.launch {
            while (isActive) {
                delay(AUTO_REFRESH_MS)
                if (!isHidden) load(force = true, silent = true)
            }
        }
    }

    override fun onPause() {
        autoRefresh?.cancel()
        super.onPause()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        val d = data
        if (!hidden && d != null && System.currentTimeMillis() - d.fetchedAt > AUTO_REFRESH_MS) {
            load(force = true, silent = true)
        }
    }

    private fun load(force: Boolean, silent: Boolean = false) {
        loadJob?.cancel()
        if (data == null) showState(loading = true)
        else if (!silent) b.swipe.isRefreshing = true
        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                data = StationRepository.get(requireContext()).load(force)
                render()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (data == null) showState(loading = false, message = getString(R.string.error_message))
            } finally {
                _b?.swipe?.isRefreshing = false
            }
        }
    }

    private fun showState(loading: Boolean, message: String? = null) {
        b.state.stateRoot.isVisible = true
        b.state.stateProgress.isVisible = loading
        b.state.stateIcon.isVisible = !loading
        b.state.stateRetry.isVisible = !loading
        b.state.stateText.text = message ?: getString(R.string.loading)
    }

    private fun render() {
        val d = data ?: return
        val ctx = requireContext()
        val query = b.search.text?.toString()?.trim().orEmpty()
        val onlyOnline = b.onlyOnline.isChecked
        val favIds = favorites.ids()

        val filtered = sort.sort(d.stations.filter { s ->
            (query.isEmpty() || s.name.contains(query, ignoreCase = true)) && (!onlyOnline || s.online)
        })
        // Anche le preferite seguono l'ordinamento scelto.
        val favStations = filtered.filter { it.id in favIds }
        val rows = mutableListOf<StationRow>()
        if (favStations.isNotEmpty()) {
            rows += StationRow.Header(getString(R.string.stations_favorites))
            favStations.forEach { rows += StationRow.Item(it, favorite = true, section = "fav") }
        } else if (query.isEmpty() && favIds.isEmpty()) {
            rows += StationRow.Hint(getString(R.string.favorites_hint))
        }
        if (filtered.isNotEmpty()) {
            rows += StationRow.Header(getString(R.string.stations_all))
            filtered.forEach { rows += StationRow.Item(it, favorite = it.id in favIds, section = "all") }
        }
        adapter.submitList(rows)

        val online = d.stations.count { it.online }
        val time = DateFormat.getTimeFormat(ctx).format(Date(d.fetchedAt))
        b.summary.text = buildString {
            append(getString(R.string.stations_network, online, d.stations.size - online))
            append("  ·  ")
            append(if (d.fromCache) getString(R.string.offline_cached) else getString(R.string.stations_updated, time))
        }

        if (filtered.isEmpty()) showState(loading = false, message = getString(R.string.stations_empty))
            .also { b.state.stateRetry.isVisible = false; b.state.stateIcon.isVisible = false }
        else b.state.stateRoot.isVisible = false
    }

    private fun chooseSort() {
        val options = StationSort.entries
        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.sort_title)
            .setSingleChoiceItems(
                options.map { getString(it.label) }.toTypedArray(),
                options.indexOf(sort),
            ) { dialog, which ->
                sort = options[which]
                StationSort.save(requireContext(), sort)
                updateSortChip()
                render()
                b.list.post { b.list.scrollToPosition(0) }
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun updateSortChip() {
        b.sort.text = getString(sort.chipLabel)
    }

    override fun onTabReselected() {
        val lm = b.list.layoutManager as LinearLayoutManager
        if (lm.findFirstVisibleItemPosition() > 0) b.list.smoothScrollToPosition(0) else load(force = true)
    }

    override fun onDestroyView() {
        _b = null
        super.onDestroyView()
    }

    private companion object {
        const val AUTO_REFRESH_MS = 5 * 60_000L
    }
}
