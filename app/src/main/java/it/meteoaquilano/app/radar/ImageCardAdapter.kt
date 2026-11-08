package it.meteoaquilano.app.radar

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import it.meteoaquilano.app.databinding.ItemImageCardBinding

/** Elemento generico con immagine (mappa radar o webcam). */
data class ImageCard(
    val key: String,
    val title: String,
    val subtitle: String,
    val imageUrl: String,
    val badge: String? = null,
)

class ImageCardAdapter(
    /** Proporzioni fisse dell'immagine (0 = naturali). */
    private val ratio: Float,
    private val onClick: (ImageCard) -> Unit,
) : ListAdapter<ImageCard, ImageCardAdapter.VH>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemImageCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    inner class VH(private val b: ItemImageCardBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(item: ImageCard) {
            b.title.text = item.title
            b.subtitle.text = item.subtitle
            b.badge.isVisible = item.badge != null
            b.badge.text = item.badge
            b.imageError.isVisible = false
            b.image.ratio = ratio
            b.image.scaleType = if (ratio > 0) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER
            b.image.load(item.imageUrl) {
                listener(
                    onError = { _, _ -> b.imageError.isVisible = true },
                    onSuccess = { _, _ -> b.imageError.isVisible = false },
                )
            }
            b.card.setOnClickListener { onClick(item) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<ImageCard>() {
        override fun areItemsTheSame(a: ImageCard, b: ImageCard) = a.key == b.key
        override fun areContentsTheSame(a: ImageCard, b: ImageCard) = a == b
    }
}
