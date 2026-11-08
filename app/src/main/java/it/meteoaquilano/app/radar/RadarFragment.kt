package it.meteoaquilano.app.radar

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import it.meteoaquilano.app.R
import it.meteoaquilano.app.TabContent
import it.meteoaquilano.app.databinding.FragmentListBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Radar, satellite e carte sinottiche (nativo, con GIF animate e zoom). */
class RadarFragment : Fragment(), TabContent {

    private var _b: FragmentListBinding? = null
    private val b get() = _b!!
    private lateinit var adapter: ImageCardAdapter
    private var stamp = CacheBuster.bucket()
    private var autoRefresh: Job? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _b = FragmentListBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        adapter = ImageCardAdapter(ratio = 0f) { card ->
            ImageViewerActivity.start(requireActivity(), card.imageUrl, card.title)
        }
        val columns = resources.getInteger(R.integer.radar_columns)
        b.list.layoutManager = GridLayoutManager(requireContext(), columns)
        b.list.adapter = adapter
        b.summary.text = getString(R.string.radar_hint)
        b.swipe.setColorSchemeResources(R.color.ma_primary)
        b.swipe.setOnRefreshListener {
            stamp = System.currentTimeMillis()
            render()
            b.swipe.isRefreshing = false
        }
        render()
    }

    private fun render() {
        adapter.submitList(RadarSources.all.map { r ->
            ImageCard(
                key = r.url,
                title = r.title,
                subtitle = r.description + " · " + getString(R.string.radar_source, r.source),
                imageUrl = CacheBuster.apply(r.url, stamp),
            )
        })
    }

    override fun onResume() {
        super.onResume()
        autoRefresh?.cancel()
        autoRefresh = viewLifecycleOwner.lifecycleScope.launch {
            while (isActive) {
                val now = CacheBuster.bucket()
                if (now != stamp && !isHidden) {
                    stamp = now
                    render()
                }
                delay(30_000)
            }
        }
    }

    override fun onPause() {
        autoRefresh?.cancel()
        super.onPause()
    }

    override fun onTabReselected() {
        b.list.smoothScrollToPosition(0)
    }

    override fun onDestroyView() {
        _b = null
        super.onDestroyView()
    }
}
