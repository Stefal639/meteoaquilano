package it.meteoaquilano.app.webcam

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import it.meteoaquilano.app.R
import it.meteoaquilano.app.TabContent
import it.meteoaquilano.app.databinding.FragmentListBinding
import it.meteoaquilano.app.radar.CacheBuster
import it.meteoaquilano.app.radar.ImageCard
import it.meteoaquilano.app.radar.ImageCardAdapter
import it.meteoaquilano.app.radar.ImageViewerActivity
import it.meteoaquilano.app.stations.NetworkData
import it.meteoaquilano.app.stations.StationRepository
import kotlinx.coroutines.launch

/** Galleria nativa delle webcam del territorio (elenco preso dal sito). */
class WebcamsFragment : Fragment(), TabContent {

    private var _b: FragmentListBinding? = null
    private val b get() = _b!!
    private lateinit var adapter: ImageCardAdapter
    private var data: NetworkData? = null
    private var stamp = CacheBuster.bucket()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _b = FragmentListBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        adapter = ImageCardAdapter(ratio = 4f / 3f) { card ->
            ImageViewerActivity.start(requireActivity(), card.imageUrl, card.title)
        }
        b.list.layoutManager = GridLayoutManager(requireContext(), resources.getInteger(R.integer.webcam_columns))
        b.list.adapter = adapter
        b.searchLayout.isVisible = true
        b.search.hint = getString(R.string.webcams_search_hint)
        b.search.doAfterTextChanged { render() }
        b.swipe.setColorSchemeResources(R.color.ma_primary)
        b.swipe.setOnRefreshListener {
            stamp = System.currentTimeMillis()
            load(force = true)
        }
        b.state.stateRetry.setOnClickListener { load(force = true) }
        load(force = false)
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        val now = CacheBuster.bucket()
        if (!hidden && now != stamp && data != null) {
            stamp = now
            render()
        }
    }

    private fun load(force: Boolean) {
        if (data == null) {
            b.state.stateRoot.isVisible = true
            b.state.stateProgress.isVisible = true
            b.state.stateIcon.isVisible = false
            b.state.stateRetry.isVisible = false
            b.state.stateText.text = getString(R.string.loading)
        }
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                data = StationRepository.get(requireContext()).load(force)
                render()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (data == null) {
                    b.state.stateProgress.isVisible = false
                    b.state.stateIcon.isVisible = true
                    b.state.stateRetry.isVisible = true
                    b.state.stateText.text = getString(R.string.error_message)
                }
            } finally {
                _b?.swipe?.isRefreshing = false
            }
        }
    }

    private fun render() {
        val d = data ?: return
        val query = b.search.text?.toString()?.trim().orEmpty()
        val list = d.webcams
            .filter { query.isEmpty() || it.name.contains(query, ignoreCase = true) }
            .sortedBy { !it.online }
        adapter.submitList(list.map { w ->
            ImageCard(
                key = w.imageUrl,
                title = w.name.removePrefix("Webcam ").trim(),
                subtitle = w.altitude?.let { getString(R.string.station_altitude, it) }.orEmpty(),
                imageUrl = CacheBuster.apply(w.imageUrl, stamp),
                badge = if (w.online) null else getString(R.string.station_offline),
            )
        })
        b.summary.text = resources.getQuantityString(R.plurals.webcams_count, d.webcams.size, d.webcams.size)
        b.state.stateRoot.isVisible = list.isEmpty()
        if (list.isEmpty()) {
            b.state.stateProgress.isVisible = false
            b.state.stateIcon.isVisible = false
            b.state.stateRetry.isVisible = false
            b.state.stateText.text = getString(R.string.stations_empty)
        }
    }

    override fun onTabReselected() {
        b.list.smoothScrollToPosition(0)
    }

    override fun onDestroyView() {
        _b = null
        super.onDestroyView()
    }
}
