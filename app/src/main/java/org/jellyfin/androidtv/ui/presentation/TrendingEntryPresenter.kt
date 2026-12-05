package org.jellyfin.androidtv.ui.presentation

import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.findViewTreeCompositionContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.leanback.widget.Presenter
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import android.view.ViewGroup
import kotlinx.coroutines.flow.MutableStateFlow
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.data.repository.TrendingEntry
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.composable.AsyncImage
import org.jellyfin.androidtv.ui.composable.item.ItemCard
import org.jellyfin.androidtv.ui.composable.item.ItemPreview
import org.jellyfin.androidtv.util.ImageHelper

/**
 * Poster card for a [TrendingEntry] that is not in the library (image from TMDB).
 */
class TrendingEntryPresenter : Presenter() {
	override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
		val view = ComposeView(parent.context).apply {
			setParentCompositionContext(parent.findViewTreeCompositionContext())
			setViewTreeLifecycleOwner(parent.findViewTreeLifecycleOwner())
			setViewTreeSavedStateRegistryOwner(parent.findViewTreeSavedStateRegistryOwner())
			isFocusable = true
			isFocusableInTouchMode = true
		}
		return EntryViewHolder(view)
	}

	override fun onBindViewHolder(viewHolder: ViewHolder, item: Any?) {
		if (viewHolder is EntryViewHolder) viewHolder.entry.value = item as? TrendingEntry
	}

	override fun onUnbindViewHolder(viewHolder: ViewHolder) {
		if (viewHolder is EntryViewHolder) viewHolder.entry.value = null
	}

	private class EntryViewHolder(composeView: ComposeView) : ViewHolder(composeView) {
		val entry = MutableStateFlow<TrendingEntry?>(null)
		private val focused = MutableStateFlow(false)

		init {
			composeView.onFocusChangeListener = { _, hasFocus -> focused.value = hasFocus }
			composeView.setContent {
				val entry by entry.collectAsState()
				val isFocused by focused.collectAsState()
				val current = entry ?: return@setContent

				val aspectRatio = ImageHelper.ASPECT_RATIO_2_3.toFloat()
				val focusModifier = if (isFocused) Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 0) else Modifier

				ItemPreview(
					card = {
						ItemCard(
							image = {
								if (current.posterUrl != null) {
									AsyncImage(
										url = current.posterUrl,
										aspectRatio = aspectRatio,
										scaleType = ImageView.ScaleType.CENTER_CROP,
										modifier = Modifier.fillMaxSize(),
									)
								} else {
									Image(
										painter = painterResource(R.drawable.ic_clapperboard),
										contentDescription = null,
										modifier = Modifier.fillMaxSize(0.4f).align(Alignment.Center),
									)
								}
							},
							overlay = {
								// Seerr request status badge
								val status = current.seerrStatus
								if (status != null) {
									Box(
										modifier = Modifier
											.align(Alignment.TopEnd)
											.padding(4.dp)
											.background(Color(status.color), RoundedCornerShape(50))
											.padding(horizontal = 6.dp, vertical = 2.dp),
									) {
										Text(
											text = stringResource(status.labelRes),
											color = Color.White,
											fontSize = 11.sp,
											maxLines = 1,
										)
									}
								}
							},
							modifier = Modifier.size(DpSize(150.dp * aspectRatio, 150.dp)),
						)
					},
					title = {
						Text(
							text = current.title,
							maxLines = 1,
							overflow = TextOverflow.Ellipsis,
							textAlign = TextAlign.Center,
							modifier = focusModifier,
						)
					},
					subtitle = current.year?.let { year ->
						{
							Text(
								text = year,
								maxLines = 1,
								textAlign = TextAlign.Center,
							)
						}
					},
				)
			}
		}
	}
}
