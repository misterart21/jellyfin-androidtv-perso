package org.jellyfin.androidtv.ui.saga

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import org.jellyfin.androidtv.data.saga.SagaPrefs
import org.jellyfin.androidtv.ui.base.CircularProgressIndicator
import org.jellyfin.androidtv.util.PlaybackHelper
import org.jellyfin.sdk.model.api.BaseItemKind
import android.widget.Toast
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.data.repository.SeerrRepository
import org.jellyfin.androidtv.data.repository.TrendingEntry
import org.jellyfin.androidtv.data.saga.SagaSeerr
import org.jellyfin.androidtv.ui.seerr.SeerrRequestDialog
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import org.jellyfin.androidtv.data.saga.LoadedSaga
import org.jellyfin.androidtv.data.saga.SagaCatalog
import org.jellyfin.androidtv.data.saga.SagaEntry
import org.jellyfin.androidtv.data.saga.SagaRepository
import org.jellyfin.androidtv.ui.base.JellyfinTheme
import org.jellyfin.androidtv.ui.base.Text
import org.jellyfin.androidtv.ui.base.button.Button
import org.jellyfin.androidtv.ui.base.button.ButtonDefaults
import org.jellyfin.androidtv.ui.composable.AsyncImage
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.itemBackdropImages
import org.jellyfin.androidtv.util.apiclient.itemImages
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.ImageType
import org.koin.compose.koinInject

private val Background = Color(0xFF0B0E14)
private val Muted = Color(0xFF9AA3B8)
private val CardColor = Color(0xFF222838)
private val Watched = Color(0xFF5FE0A0)
private val NextColor = Color(0xFFFFCF5A)


// Fragments

class SagasFragment : Fragment() {
	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?) = content {
		JellyfinTheme { SagasScreen() }
	}
}

class SagaFragment : Fragment() {
	companion object {
		const val ARG_SAGA_ID = "saga_id"
	}

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?) = content {
		JellyfinTheme { SagaScreen(requireArguments().getString(ARG_SAGA_ID).orEmpty()) }
	}
}

// Helpers

private fun LoadedSaga.currentOrder(context: Context) = SagaPrefs.currentOrder(context, this)

private fun Context.saveOrderId(sagaId: String, orderId: String) = SagaPrefs.saveOrderId(this, sagaId, orderId)

private fun BaseItemDto.episodeLabel() = listOfNotNull(
	parentIndexNumber?.let { "S$it" },
	indexNumber?.let { "É$it" },
).joinToString(" ").ifEmpty { null }

private fun BaseItemDto.backdropUrl(api: ApiClient) = itemBackdropImages.firstOrNull()?.getUrl(api, maxWidth = 1920)
private fun BaseItemDto.logoUrl(api: ApiClient) = itemImages[ImageType.LOGO]?.getUrl(api, maxWidth = 800)
private fun BaseItemDto.posterUrl(api: ApiClient) = itemImages[ImageType.PRIMARY]?.getUrl(api, maxHeight = 400)

@Composable
private fun SagaLogo(item: BaseItemDto?, name: String, api: ApiClient, width: Int, height: Int) {
	val logo = item?.logoUrl(api)
	if (logo != null) {
		AsyncImage(
			url = logo,
			scaleType = ImageView.ScaleType.FIT_START,
			modifier = Modifier.size(width.dp, height.dp),
		)
	} else {
		Text(name, fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Color.White)
	}
}

// Sagas list

@Composable
fun SagasScreen() {
	val api = koinInject<ApiClient>()
	val navigationRepository = koinInject<NavigationRepository>()
	val context = LocalContext.current
	var sagas by remember { mutableStateOf(SagaRepository.cached?.let { sortSagas(context, it) }) }
	var focusedId by remember { mutableStateOf<String?>(null) }
	val firstFocus = remember { FocusRequester() }

	LaunchedEffect(Unit) {
		sagas = sortSagas(context, SagaRepository.load(api))
	}

	val loaded = sagas
	if (loaded.isNullOrEmpty()) {
		Column(
			modifier = Modifier.fillMaxSize().background(Background),
			verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
			horizontalAlignment = Alignment.CenterHorizontally,
		) {
			if (loaded == null) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(36.dp))
			Text(if (loaded == null) "Sagas" else "Aucune saga trouvée dans ta bibliothèque.", fontSize = 20.sp, color = Color.White)
		}
		return
	}

	val focused = loaded.firstOrNull { it.saga.id == focusedId } ?: loaded.first()
	val order = focused.currentOrder(context)
	val total = focused.releasedCount(order)
	val watched = focused.watchedCount(order)
	val next = focused.next(order)
	val years = focused.saga.titles.map { it.year }
	val upcoming = focused.saga.titles.filter { it.upcoming != null }.minByOrNull { it.year }

	Box(Modifier.fillMaxSize().background(Background)) {
		// Background of the selected saga, faded in once the selection settles
		val target = focused.hero?.backdropUrl(api)
		var backdrop by remember { mutableStateOf(target) }
		LaunchedEffect(target) {
			delay(250)
			backdrop = target
		}
		Crossfade(targetState = backdrop, animationSpec = tween(600), label = "backdrop") { url ->
			if (url != null) AsyncImage(url = url, scaleType = ImageView.ScaleType.CENTER_CROP, modifier = Modifier.fillMaxSize())
			else Box(Modifier.fillMaxSize())
		}
		Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xF50B0E14), 0.5f to Color(0x990B0E14), 1f to Color(0x1A0B0E14))))
		Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x800B0E14), 0.4f to Color.Transparent, 0.68f to Color(0xE60B0E14), 1f to Background)))

		Column(Modifier.fillMaxSize()) {
			Row(
				modifier = Modifier.padding(start = 48.dp, top = 28.dp),
				horizontalArrangement = Arrangement.spacedBy(12.dp),
				verticalAlignment = Alignment.CenterVertically,
			) {
				Text("SAGAS", fontSize = 13.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold, color = NextColor)
				Text("${loaded.size} dans ta bibliothèque", fontSize = 13.sp, color = Muted)
			}

			// The selected saga, big
			Column(
				modifier = Modifier.padding(start = 48.dp, top = 36.dp).width(520.dp),
				verticalArrangement = Arrangement.spacedBy(12.dp),
			) {
				SagaLogo(focused.hero, focused.saga.name, api, 380, 110)
				Text(
					listOf(
						if (years.isEmpty()) null else if (years.min() == years.max()) "${years.min()}" else "${years.min()} – ${years.max()}",
						"${focused.saga.titles.size} titres",
						"${focused.saga.orders.size} ordres de visionnage".takeIf { focused.saga.orders.size > 1 },
					).filterNotNull().joinToString("  ·  "),
					fontSize = 14.sp, color = Color(0xFFC4CAD8),
				)

				// Progress through the saga
				Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
					Box(Modifier.width(300.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x553A4258))) {
						Box(
							Modifier
								.fillMaxWidth(if (total == 0) 0f else watched.toFloat() / total)
								.height(4.dp)
								.background(if (next == null && watched > 0) Watched else NextColor)
						)
					}
					Text("$watched / $total vus", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
				}

				val (status, statusColor) = when {
					next == null && watched > 0 -> "✓  Saga terminée" to Watched
					next == null -> "Rien à regarder pour l'instant" to Muted
					watched == 0 -> "Commencer par ${next.displayName}" to Color.White
					else -> "Suite : ${next.displayName}" to Color.White
				}
				Text(status, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = statusColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
				if (upcoming != null) {
					Text(
						"Prochainement : ${upcoming.titles.first()}  ·  ${upcoming.upcoming}",
						fontSize = 13.sp, color = NextColor, maxLines = 1, overflow = TextOverflow.Ellipsis,
					)
				}
			}

			Box(Modifier.weight(1f))

			// All sagas
			LazyRow(
				horizontalArrangement = Arrangement.spacedBy(18.dp),
				contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 16.dp, bottom = 40.dp),
			) {
				itemsIndexed(loaded) { index, saga ->
					SagaTile(
						saga = saga,
						api = api,
						modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
						onFocused = { focusedId = saga.saga.id },
						onClick = { navigationRepository.navigate(Destinations.saga(saga.saga.id)) },
					)
				}
			}
		}
	}

	LaunchedEffect(Unit) {
		delay(100)
		runCatching { firstFocus.requestFocus() }
	}
}

/** Sagas in progress first, then those not started, finished ones last */
private fun sortSagas(context: Context, sagas: List<LoadedSaga>) = sagas
	.filter { it.items.size >= SagaCatalog.MIN_OWNED }
	.sortedBy { saga ->
		val order = saga.currentOrder(context)
		val watched = saga.watchedCount(order)
		when {
			saga.next(order) == null && watched > 0 -> 2
			watched > 0 -> 0
			else -> 1
		}
	}

@Composable
private fun SagaTile(
	saga: LoadedSaga,
	api: ApiClient,
	modifier: Modifier,
	onFocused: () -> Unit,
	onClick: () -> Unit,
) {
	val context = LocalContext.current
	var focused by remember { mutableStateOf(false) }
	val scale by animateFloatAsState(if (focused) 1.1f else 1f, label = "scale")
	val order = saga.currentOrder(context)
	val total = saga.releasedCount(order)
	val watched = saga.watchedCount(order)
	val finished = saga.next(order) == null && watched > 0
	val shape = RoundedCornerShape(10.dp)

	Box(
		modifier = modifier
			.width(232.dp)
			.height(130.dp)
			.zIndex(if (focused) 1f else 0f)
			.graphicsLayer {
				scaleX = scale
				scaleY = scale
				transformOrigin = TransformOrigin(0.5f, 1f)
			}
			.onFocusChanged {
				focused = it.isFocused
				if (it.isFocused) onFocused()
			}
			.clickable(onClick = onClick)
			.clip(shape)
			.background(CardColor)
			.border(if (focused) 3.dp else 1.dp, if (focused) Color.White else Color(0x33FFFFFF), shape),
	) {
		saga.hero?.backdropUrl(api)?.let {
			AsyncImage(url = it, scaleType = ImageView.ScaleType.CENTER_CROP, modifier = Modifier.fillMaxSize())
		}
		Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x330B0E14), 1f to Color(0xF00B0E14))))
		Box(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 12.dp, bottom = 14.dp)) {
			SagaLogo(saga.hero, saga.saga.name, api, 150, 42)
		}
		if (finished) {
			Box(
				Modifier.align(Alignment.TopEnd).padding(8.dp).size(22.dp).clip(RoundedCornerShape(11.dp)).background(Watched),
				contentAlignment = Alignment.Center,
			) {
				Text("✓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Background)
			}
		}
		// Progress, along the bottom edge
		Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color(0x553A4258))) {
			Box(
				Modifier
					.fillMaxWidth(if (total == 0) 0f else watched.toFloat() / total)
					.height(4.dp)
					.background(if (finished) Watched else NextColor)
			)
		}
	}
}

// One saga: a cinematic timeline

private sealed interface TrackItem {
	data class Chapter(val name: String, val faded: Boolean) : TrackItem
	data class Title(val entry: SagaEntry) : TrackItem
}

private fun BaseItemDto.isWatchedSeries() = userData?.played == true

private fun formatRuntime(ticks: Long?): String? {
	val minutes = (ticks ?: return null) / 600_000_000L
	if (minutes <= 0) return null
	return if (minutes >= 60) "${minutes / 60} h ${"%02d".format(minutes % 60)}" else "$minutes min"
}

private fun SagaEntry.statusLabel(isNext: Boolean) = when {
	item == null && title.upcoming != null -> "Prochainement · ${title.upcoming}" to Color(0xFFC4CAD8)
	item == null -> "Pas dans ta bibliothèque" to Muted
	isWatched -> "Vu" to Watched
	isNext -> "Suite de la saga" to NextColor
	(item.userData?.playedPercentage ?: 0.0) > 0.0 -> "En cours" to Color.White
	else -> "À voir" to Color(0xFFC4CAD8)
}

@Composable
fun SagaScreen(sagaId: String) {
	val api = koinInject<ApiClient>()
	val navigationRepository = koinInject<NavigationRepository>()
	val context = LocalContext.current
	val playbackHelper = koinInject<PlaybackHelper>()
	var loaded by remember { mutableStateOf(SagaRepository.cached?.firstOrNull { it.saga.id == sagaId }) }
	var orderId by remember { mutableStateOf<String?>(null) }

	// Show the last known state at once, then refresh (watched status changes after playback)
	LaunchedEffect(sagaId) {
		SagaRepository.load(api).firstOrNull { it.saga.id == sagaId }?.let { loaded = it }
	}

	val saga = loaded
	if (saga == null) {
		Column(
			modifier = Modifier.fillMaxSize().background(Background),
			verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
			horizontalAlignment = Alignment.CenterHorizontally,
		) {
			CircularProgressIndicator(color = Color.White, modifier = Modifier.size(36.dp))
			Text(SagaCatalog.byId(sagaId)?.name ?: "Saga", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
		}
		return
	}

	val order = saga.saga.orders.firstOrNull { it.id == orderId } ?: saga.currentOrder(context)
	val entries = saga.entries(order)
	val next = saga.next(order)
	var focusedEntry by remember(order.id) { mutableStateOf<SagaEntry?>(null) }
	val scope = rememberCoroutineScope()
	// Missing titles looked up on Seerr, by title key (null: not found)
	val seerr = remember { mutableStateMapOf<String, TrendingEntry?>() }
	val shown = focusedEntry ?: next ?: entries.firstOrNull()
	val shownItem = shown?.item
	val backdropItem = shownItem ?: saga.hero

	// Titles, with a chapter marker each time the group changes
	val track = remember(order.id, saga) {
		buildList<TrackItem> {
			var lastGroup: String? = null
			entries.forEachIndexed { index, entry ->
				val group = entry.title.group
				if (order.grouped && group != null && (index == 0 || group != lastGroup)) add(TrackItem.Chapter(group, entry.title.faded))
				lastGroup = group
				add(TrackItem.Title(entry))
			}
		}
	}
	LaunchedEffect(shown?.title?.key) {
		val current = shown ?: return@LaunchedEffect
		val title = current.title
		if (current.item == null && SeerrRepository.isEnabled && !seerr.containsKey(title.key)) {
			seerr[title.key] = SagaSeerr.find(title)
		}
	}

	// Next episode of the series shown, by title key
	val episodes = remember { mutableStateMapOf<String, BaseItemDto?>() }
	LaunchedEffect(shownItem?.id) {
		val item = shownItem ?: return@LaunchedEffect
		val key = shown?.title?.key ?: return@LaunchedEffect
		if (item.type == BaseItemKind.SERIES && !item.isWatchedSeries() && !episodes.containsKey(key)) {
			episodes[key] = SagaRepository.nextEpisode(api, item.id)
		}
	}

	fun play(entry: SagaEntry) {
		val item = entry.item ?: return
		scope.launch {
			val target = if (item.type == BaseItemKind.SERIES) {
				(episodes[entry.title.key] ?: SagaRepository.nextEpisode(api, item.id))?.id ?: item.id
			} else item.id
			playbackHelper.retrieveAndPlay(target, false, context)
		}
	}

	fun requestMissing(entry: SagaEntry) {
		scope.launch {
			val key = entry.title.key
			val found = if (seerr.containsKey(key)) seerr[key] else SagaSeerr.find(entry.title).also { seerr[key] = it }
			if (found == null) {
				val message = if (SeerrRepository.isEnabled) "Introuvable sur Seerr" else "Pas dans la bibliothèque"
				Toast.makeText(context, message, Toast.LENGTH_LONG).show()
			} else {
				SeerrRequestDialog.show(context, found, null) { seerr[key] = it }
			}
		}
	}

	val listState = rememberLazyListState()
	val nextFocus = remember(order.id) { FocusRequester() }
	val nextIndex = track.indexOfFirst { it is TrackItem.Title && it.entry == (next ?: entries.firstOrNull()) }.coerceAtLeast(0)

	Box(Modifier.fillMaxSize().background(Background)) {
		// Full screen background of the selected title
		// Wait until the selection settles, then fade to the new background
		val targetBackdrop = backdropItem?.backdropUrl(api)
		var backdrop by remember { mutableStateOf(targetBackdrop) }
		LaunchedEffect(targetBackdrop) {
			delay(280)
			backdrop = targetBackdrop
		}
		Crossfade(targetState = backdrop, animationSpec = tween(600), label = "backdrop") { url ->
			if (url != null) AsyncImage(url = url, scaleType = ImageView.ScaleType.CENTER_CROP, modifier = Modifier.fillMaxSize())
			else Box(Modifier.fillMaxSize())
		}
		Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xF50B0E14), 0.45f to Color(0x990B0E14), 1f to Color(0x1A0B0E14))))
		Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x660B0E14), 0.45f to Color.Transparent, 0.72f to Color(0xE60B0E14), 1f to Background)))

		Column(Modifier.fillMaxSize()) {
			// Saga name and viewing orders
			Row(
				modifier = Modifier.fillMaxWidth().padding(start = 48.dp, end = 48.dp, top = 24.dp),
				horizontalArrangement = Arrangement.SpaceBetween,
				verticalAlignment = Alignment.CenterVertically,
			) {
				Text(
					"SAGA ${saga.saga.name.uppercase()} · ${saga.watchedCount(order)} / ${saga.releasedCount(order)} VUS",
					fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold, color = Color(0xFFC4CAD8),
				)
				Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
					saga.saga.orders.forEach { candidate ->
						val selected = candidate.id == order.id
						Button(
							onClick = {
								orderId = candidate.id
								context.saveOrderId(saga.saga.id, candidate.id)
							},
							colors = if (selected) ButtonDefaults.colors(containerColor = Color.White, contentColor = Background) else ButtonDefaults.colors(),
						) {
							Text(candidate.name, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
						}
					}
				}
			}

			// Selected title, in large
			Column(
				modifier = Modifier.weight(1f).width(470.dp).padding(start = 48.dp),
				verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom),
			) {
				val logo = shownItem?.logoUrl(api)
				if (logo != null) {
					key(logo) {
						AsyncImage(url = logo, scaleType = ImageView.ScaleType.FIT_START, modifier = Modifier.size(300.dp, 90.dp))
					}
				} else if (shown != null) {
					Text(shown.displayName, fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Color.White, lineHeight = 38.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
				}

				if (shown != null) {
					val seerrStatus = seerr[shown.title.key]?.seerrStatus
					val status = if (shown.item == null && seerrStatus != null) {
						"${context.getString(seerrStatus.labelRes)} sur Seerr" to Color(0xFFF5CF55)
					} else {
						shown.statusLabel(shown == next)
					}
					Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
						Text(status.first, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = status.second)
						val meta = listOfNotNull(
							shown.title.era?.takeIf { order.showEras },
							(shownItem?.productionYear ?: shown.title.year).toString(),
							formatRuntime(shownItem?.runTimeTicks),
						).joinToString("  ·  ")
						Text(meta, fontSize = 14.sp, color = Color(0xFFC4CAD8))
					}
					if (shown.item == null && SeerrRepository.isEnabled && seerrStatus == null) {
						Text("Appuie sur OK pour le demander sur Seerr", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NextColor)
					}
					val episode = episodes[shown.title.key]
					if (shownItem != null && episode != null) {
						Text(
							listOfNotNull(episode.episodeLabel(), episode.name).joinToString(" · "),
							fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
						)
					}
					if (shownItem != null) {
						val action = when {
							shownItem.type == BaseItemKind.SERIES && episode != null -> "OK : lancer ${episode.episodeLabel() ?: "l'épisode"}"
							(shownItem.userData?.playbackPositionTicks ?: 0L) > 0L -> "OK : reprendre"
							else -> "OK : lancer"
						}
						Text("$action  ·  appui long : fiche", fontSize = 12.sp, color = Muted)
					}
					shownItem?.overview?.let {
						Text(it, fontSize = 14.sp, lineHeight = 20.sp, color = Color(0xFFD5DAE4), maxLines = 3, overflow = TextOverflow.Ellipsis)
					}
				}
				Text(order.description, fontSize = 12.sp, color = Muted, maxLines = 2)
			}

			// The timeline
			LazyRow(
				state = listState,
				contentPadding = PaddingValues(start = 48.dp, end = 120.dp),
				verticalAlignment = Alignment.Bottom,
				modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 26.dp),
			) {
				itemsIndexed(track) { index, item ->
					when (item) {
						is TrackItem.Chapter -> ChapterMarker(item)
						is TrackItem.Title -> {
							val entry = item.entry
							TimelineCard(
								entry = entry,
								posterUrl = entry.item?.posterUrl(api),
								isNext = entry == next,
								faded = entry.title.faded && order.grouped,
								lineLit = entry.isWatched,
								era = entry.title.era?.takeIf { order.showEras } ?: entry.title.upcoming ?: (entry.item?.productionYear ?: entry.title.year).toString(),
								modifier = if (index == nextIndex) Modifier.focusRequester(nextFocus) else Modifier,
								onFocused = { focusedEntry = entry },
								onClick = { if (entry.item != null) play(entry) else requestMissing(entry) },
								onLongClick = { entry.item?.let { navigationRepository.navigate(Destinations.itemDetails(it.id)) } },
							)
						}
					}
				}
			}
		}
	}

	// Open on what to watch next
	LaunchedEffect(order.id, saga) {
		listState.scrollToItem((nextIndex - 1).coerceAtLeast(0))
		delay(150)
		runCatching { nextFocus.requestFocus() }
	}
}

@Composable
private fun ChapterMarker(chapter: TrackItem.Chapter) {
	Column(Modifier.width(150.dp).padding(end = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
		Text(
			chapter.name.uppercase(), fontSize = 13.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, lineHeight = 17.sp,
			color = if (chapter.faded) Muted else NextColor, maxLines = 3,
		)
		Box(Modifier.width(1.dp).height(96.dp).background(if (chapter.faded) Color(0x335D6578) else Color(0x66FFCF5A)))
		Box(Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.CenterStart) {
			Canvas(Modifier.fillMaxWidth().height(2.dp)) {
				drawLine(
					Color(0x553A4258), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), size.height,
					pathEffect = if (chapter.faded) PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null,
				)
			}
			Box(Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)).background(if (chapter.faded) Muted else NextColor))
		}
		Text(" ", fontSize = 11.sp)
	}
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimelineCard(
	entry: SagaEntry,
	posterUrl: String?,
	isNext: Boolean,
	faded: Boolean,
	lineLit: Boolean,
	era: String,
	modifier: Modifier,
	onFocused: () -> Unit,
	onClick: () -> Unit,
	onLongClick: () -> Unit,
) {
	var focused by remember { mutableStateOf(false) }
	val scale by animateFloatAsState(if (focused) 1.14f else 1f, label = "scale")
	val shape = RoundedCornerShape(8.dp)
	val borderColor = when {
		focused -> Color.White
		isNext -> NextColor
		else -> Color.Transparent
	}

	Column(
		modifier = modifier
			.width(112.dp)
			.zIndex(if (focused) 1f else 0f)
			.onFocusChanged {
				focused = it.isFocused
				if (it.isFocused) onFocused()
			}
			.combinedClickable(onClick = onClick, onLongClick = onLongClick),
		verticalArrangement = Arrangement.spacedBy(8.dp),
	) {
		Box(
			modifier = Modifier
				.padding(horizontal = 8.dp)
				.size(96.dp, 144.dp)
				.graphicsLayer {
					scaleX = scale
					scaleY = scale
					transformOrigin = TransformOrigin(0.5f, 1f)
					alpha = if (faded && !focused) 0.45f else 1f
				}
				.clip(shape)
				.background(CardColor)
				.border(if (borderColor == Color.Transparent) 1.dp else 3.dp, if (borderColor == Color.Transparent) Color(0x22FFFFFF) else borderColor, shape),
			contentAlignment = Alignment.Center,
		) {
			if (posterUrl != null) {
				AsyncImage(url = posterUrl, scaleType = ImageView.ScaleType.CENTER_CROP, modifier = Modifier.fillMaxSize())
			} else {
				Text(entry.displayName, fontSize = 11.sp, color = Muted, modifier = Modifier.padding(8.dp))
			}

			if (entry.isWatched) {
				Box(
					Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xE60B0E14)),
					contentAlignment = Alignment.Center,
				) { Text("✓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Watched) }
			}
			if (entry.item == null) {
				Box(
					Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xE60B0E14)),
					contentAlignment = Alignment.Center,
				) { Text("+", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NextColor) }
			}
			if (isNext) {
				Box(Modifier.align(Alignment.TopStart).padding(6.dp).clip(RoundedCornerShape(4.dp)).background(NextColor).padding(horizontal = 6.dp, vertical = 2.dp)) {
					Text("SUITE", fontSize = 9.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold, color = Background)
				}
			}
		}

		// Timeline segment: lit once watched
		Box(Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.Center) {
			val lineColor = if (lineLit) Color(0xCCFFFFFF) else Color(0x553A4258)
			Canvas(Modifier.fillMaxSize()) {
				val y = size.height / 2
				val stroke = 2.dp.toPx()
				if (entry.title.splits) {
					// The timeline forks in two here
					drawLine(lineColor, Offset(0f, y), Offset(size.width / 2, y), stroke)
					drawLine(Color(0x88FFFFFF), Offset(size.width / 2, y), Offset(size.width, 2f), stroke)
					drawLine(Color(0x553A4258), Offset(size.width / 2, y), Offset(size.width, size.height - 2f), stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
				} else {
					drawLine(
						lineColor, Offset(0f, y), Offset(size.width, y), stroke,
						pathEffect = if (faded) PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null,
					)
				}
			}
			Box(
				Modifier
					.size(if (isNext || focused) 14.dp else 9.dp)
					.clip(RoundedCornerShape(7.dp))
					.background(
						when {
							isNext -> NextColor
							entry.isWatched -> Color.White
							entry.item == null -> Color(0xFF3A4258)
							else -> Color(0xFF8D95A9)
						}
					),
			)
		}
		Text(
			era, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
			color = if (focused || isNext) Color.White else Muted,
			modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
		)
	}
}
