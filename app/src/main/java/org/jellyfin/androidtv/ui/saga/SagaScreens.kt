package org.jellyfin.androidtv.ui.saga

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.foundation.layout.wrapContentWidth
import org.jellyfin.androidtv.data.saga.SagaTmdb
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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Size
import org.jellyfin.androidtv.data.saga.SagaTexture
import org.jellyfin.androidtv.data.saga.countdown
import org.jellyfin.androidtv.data.saga.isAnnounced
import org.jellyfin.androidtv.data.saga.release
import kotlin.random.Random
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
/** Colour of the saga on screen, provided by its fragment */
private val LocalAccent = staticCompositionLocalOf { Color(0xFFFFCF5A) }
private val NextColor: Color
	@Composable @ReadOnlyComposable get() = LocalAccent.current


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
		val sagaId = requireArguments().getString(ARG_SAGA_ID).orEmpty()
		val accent = Color(SagaCatalog.byId(sagaId)?.accent ?: 0xFFFFCF5A)
		JellyfinTheme {
			CompositionLocalProvider(LocalAccent provides accent) { SagaScreen(sagaId) }
		}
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
private fun SagaLogo(item: BaseItemDto?, name: String, api: ApiClient, width: Int, height: Int, textSize: Int = 34) {
	val logo = item?.logoUrl(api)
	if (logo != null) {
		Picture(logo, Modifier.size(width.dp, height.dp), fit = true)
	} else {
		Text(
			name.uppercase(), fontSize = textSize.sp, lineHeight = (textSize * 1.05f).sp, letterSpacing = (textSize / 12f).sp,
			fontWeight = FontWeight.Black, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis,
			modifier = Modifier.width(width.dp),
		)
	}
}

/** Left and right at the ends of a row do nothing, instead of jumping to another part of the screen */
private fun Modifier.stayInRow() = focusProperties {
	onExit = {
		if (requestedFocusDirection == FocusDirection.Left || requestedFocusDirection == FocusDirection.Right) cancelFocusChange()
	}
}

/** An image from the server or TMDB: cropped to fill, or fitted to the left for logos */
@Composable
private fun Picture(url: String, modifier: Modifier, fit: Boolean = false, fallback: String? = null) {
	var failed by remember(url) { mutableStateOf(false) }
	if (failed && fallback != null) {
		Box(modifier, contentAlignment = Alignment.Center) {
			Text(fallback, fontSize = 11.sp, color = Muted, textAlign = TextAlign.Center, modifier = Modifier.padding(8.dp))
		}
		return
	}
	coil3.compose.AsyncImage(
		model = url,
		contentDescription = null,
		contentScale = if (fit) ContentScale.Fit else ContentScale.Crop,
		alignment = if (fit) Alignment.CenterStart else Alignment.Center,
		onError = { failed = true },
		modifier = modifier,
	)
}

/** Background of a saga: its collection's, else its main title's */
private fun LoadedSaga.backdropUrl(api: ApiClient) = collection?.backdropUrl(api) ?: hero?.backdropUrl(api)

// Sagas list

@Composable
fun SagasScreen() {
	val api = koinInject<ApiClient>()
	val navigationRepository = koinInject<NavigationRepository>()
	val context = LocalContext.current
	var sagas by remember { mutableStateOf(SagaRepository.cached?.let { sortSagas(context, it) }) }
	var focusedId by remember { mutableStateOf(lastSagaId) }
	var tileFocused by remember { mutableStateOf(false) }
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
	val upcoming = focused.saga.titles.filter { it.isAnnounced() }.minByOrNull { it.release?.date ?: java.time.LocalDate.MAX }
	val remaining = remainingLabel(focused.remaining(order))
	val accent by animateColorAsState(Color(focused.saga.accent), tween(500), label = "accent")

	Box(Modifier.fillMaxSize().background(Background)) {
		// Background of the selected saga, faded in once the selection settles
		val target = focused.backdropUrl(api)
		var backdrop by remember { mutableStateOf(target) }
		LaunchedEffect(target) {
			delay(250)
			backdrop = target
		}
		Crossfade(targetState = backdrop, animationSpec = tween(600), label = "backdrop") { url ->
			if (url != null) Picture(url, Modifier.fillMaxSize())
			else Box(Modifier.fillMaxSize())
		}
		Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xF50B0E14), 0.5f to Color(0x990B0E14), 1f to Color(0x1A0B0E14))))
		Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x800B0E14), 0.4f to Color.Transparent, 0.68f to Color(0xE60B0E14), 1f to Background)))
		SagaTextureLayer(focused.saga.texture, Modifier.fillMaxSize())

		Column(Modifier.fillMaxSize()) {
			Row(
				modifier = Modifier.padding(start = 48.dp, top = 28.dp),
				horizontalArrangement = Arrangement.spacedBy(12.dp),
				verticalAlignment = Alignment.CenterVertically,
			) {
				Text("SAGAS", fontSize = 13.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold, color = accent)
				Text("${loaded.size} dans ta bibliothèque", fontSize = 13.sp, color = Muted)
			}

			// The selected saga, big
			Column(
				modifier = Modifier.padding(start = 48.dp, top = 36.dp).width(520.dp),
				verticalArrangement = Arrangement.spacedBy(12.dp),
			) {
				SagaLogo(focused.collection, focused.saga.name, api, 400, 120, textSize = 52)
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
					Box(Modifier.width(200.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x553A4258))) {
						Box(
							Modifier
								.fillMaxWidth(if (total == 0) 0f else watched.toFloat() / total)
								.height(4.dp)
								.background(if (next == null && watched > 0) Watched else accent)
						)
					}
					Text("$watched / $total vus", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
					if (remaining != null) Text(remaining, fontSize = 14.sp, color = Color(0xFFC4CAD8))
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
						"Prochainement : ${upcoming.titles.first()}  ·  ${upcoming.countdown() ?: upcoming.upcoming}",
						fontSize = 13.sp, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis,
					)
				}
			}

			Box(Modifier.weight(1f))

			// All sagas, back on the one last opened
			val restoreIndex = loaded.indexOfFirst { it.saga.id == lastSagaId }.coerceAtLeast(0)
			val rowState = rememberLazyListState(initialFirstVisibleItemIndex = (restoreIndex - 1).coerceAtLeast(0))
			LazyRow(
				state = rowState,
				// When focus enters the row (Android gives it on return), it lands on the saga left
				modifier = Modifier.stayInRow().focusRestorer(firstFocus),
				horizontalArrangement = Arrangement.spacedBy(18.dp),
				contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 16.dp, bottom = 40.dp),
			) {
				itemsIndexed(loaded) { index, saga ->
					SagaTile(
						saga = saga,
						api = api,
						modifier = if (index == restoreIndex) Modifier.focusRequester(firstFocus) else Modifier,
						onFocused = {
							focusedId = saga.saga.id
							tileFocused = true
						},
						onClick = {
							lastSagaId = saga.saga.id
							navigationRepository.navigate(Destinations.saga(saga.saga.id))
						},
					)
				}
			}
		}
	}

	// Android first puts the focus on the first tile: move it to the saga to come back on
	LaunchedEffect(Unit) {
		val target = (loaded.firstOrNull { it.saga.id == lastSagaId } ?: loaded.first()).saga.id
		repeat(20) {
			delay(100)
			if (tileFocused && focusedId == target) return@LaunchedEffect
			runCatching { firstFocus.requestFocus() }
		}
	}
}

/** Saga opened last, to come back on it in the list */
private var lastSagaId: String? = null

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
		saga.backdropUrl(api)?.let {
			Picture(it, Modifier.fillMaxSize())
		}
		Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x330B0E14), 1f to Color(0xF00B0E14))))
		Box(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 12.dp, bottom = 14.dp)) {
			SagaLogo(saga.collection, saga.saga.name, api, 160, 44, textSize = 18)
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
					.background(if (finished) Watched else Color(saga.saga.accent))
			)
		}
	}
}

// One saga: a cinematic timeline

/** A title on the timeline, with the chapter it starts and its date when it changes */
private data class TrackItem(val entry: SagaEntry, val chapter: String?, val chapterFaded: Boolean, val time: String?, val chapterSpan: Int = 1)

private fun BaseItemDto.isWatchedSeries() = userData?.played == true

private fun formatRuntime(ticks: Long?): String? {
	val minutes = (ticks ?: return null) / 600_000_000L
	if (minutes <= 0) return null
	return if (minutes >= 60) "${minutes / 60} h ${"%02d".format(minutes % 60)}" else "$minutes min"
}

@Composable
private fun SagaEntry.statusLabel(isNext: Boolean) = when {
	item == null && title.isAnnounced() -> "${title.countdown() ?: "Prochainement"} · ${title.upcoming}" to Color(0xFFC4CAD8)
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

	// Titles, each chapter named above its first title
	val track = remember(order.id, saga) {
		var lastGroup: String? = null
		var lastTime: String? = null
		entries.mapIndexed { index, entry ->
			val group = entry.title.group
			val chapter = if (order.grouped) {
				group.takeIf { group != null && (index == 0 || group != lastGroup) }
			} else {
				order.chapters[entry.title.key]
			}
			lastGroup = group
			// The date is only written when it changes, like the scale of a real timeline
			val time = when {
				entry.title.isAnnounced() -> entry.title.upcoming
				order.showEras -> entry.title.era
				else -> (entry.item?.productionYear ?: entry.title.year).toString()
			}
			val shownTime = time.takeIf { it != null && (it != lastTime || chapter != null) }
			if (time != null) lastTime = time
			TrackItem(entry, chapter, entry.title.faded && order.grouped, shownTime)
		}.let { items ->
			// Number of titles of each chapter, to keep its name above them
			items.mapIndexed { index, item ->
				if (item.chapter == null) item
				else item.copy(chapterSpan = 1 + items.drop(index + 1).takeWhile { it.chapter == null }.size)
			}
		}
	}

	// Posters of the titles missing from the library
	val missingPosters = remember { mutableStateMapOf<String, String>() }
	LaunchedEffect(saga.saga.id) {
		saga.saga.titles.filter { saga.items[it.key] == null }.forEach { title ->
			SagaTmdb.poster(title)?.let { missingPosters[title.key] = it }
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
	val nextIndex = track.indexOfFirst { it.entry == (next ?: entries.firstOrNull()) }.coerceAtLeast(0)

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
			if (url != null) Picture(url, Modifier.fillMaxSize())
			else Box(Modifier.fillMaxSize())
		}
		Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color(0xF50B0E14), 0.45f to Color(0x990B0E14), 1f to Color(0x1A0B0E14))))
		Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x660B0E14), 0.45f to Color.Transparent, 0.72f to Color(0xE60B0E14), 1f to Background)))
		SagaTextureLayer(saga.saga.texture, Modifier.fillMaxSize())

		Column(Modifier.fillMaxSize()) {
			// Saga name and viewing orders
			Row(
				modifier = Modifier.fillMaxWidth().padding(start = 48.dp, end = 48.dp, top = 24.dp),
				horizontalArrangement = Arrangement.SpaceBetween,
				verticalAlignment = Alignment.CenterVertically,
			) {
				Text(
					listOfNotNull(
						"SAGA ${saga.saga.name.uppercase()}",
						"${saga.watchedCount(order)} / ${saga.releasedCount(order)} VUS",
						remainingLabel(saga.remaining(order))?.uppercase(),
					).joinToString(" · "),
					fontSize = 12.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold, color = Color(0xFFC4CAD8),
				)
				Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
					Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
						saga.saga.orders.forEach { candidate ->
							val selected = candidate.id == order.id
							Button(
								onClick = {
									orderId = candidate.id
									context.saveOrderId(saga.saga.id, candidate.id)
								},
								colors = if (selected) {
									ButtonDefaults.colors(containerColor = Color(0x33FFFFFF), contentColor = Color.White)
								} else {
									ButtonDefaults.colors(containerColor = Color.Transparent, contentColor = Color(0xFFAEB6C8))
								},
							) {
								Text(candidate.name, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
							}
						}
					}
					Text(order.description, fontSize = 12.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(420.dp), textAlign = TextAlign.End)
				}
			}

			// Selected title, in large
			Column(
				modifier = Modifier.weight(1f).width(500.dp).padding(start = 48.dp, bottom = 8.dp),
				verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom),
			) {
				val logo = shownItem?.logoUrl(api)
				if (logo != null) {
					key(logo) {
						Picture(logo, Modifier.size(300.dp, 76.dp), fit = true)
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
						ActionHint("OK", "Demander sur Seerr")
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
							shownItem.type == BaseItemKind.SERIES && episode != null -> "Lancer ${episode.episodeLabel() ?: "l'épisode"}"
							(shownItem.userData?.playbackPositionTicks ?: 0L) > 0L -> "Reprendre"
							else -> "Lancer"
						}
						Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
							ActionHint("OK", action)
							ActionHint("Appui long", "Fiche")
						}
					}
					shownItem?.overview?.let {
						Text(it, fontSize = 14.sp, lineHeight = 20.sp, color = Color(0xFFD5DAE4), maxLines = 2, overflow = TextOverflow.Ellipsis)
					}
				}
			}

			// The timeline
			LazyRow(
				state = listState,
				contentPadding = PaddingValues(start = 48.dp, end = 120.dp),
				verticalAlignment = Alignment.Bottom,
				modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 18.dp).stayInRow().focusRestorer(nextFocus),
			) {
				itemsIndexed(track) { index, item ->
					val entry = item.entry
					TimelineCard(
						entry = entry,
						chapter = item.chapter,
						chapterFaded = item.chapterFaded,
						chapterSpan = item.chapterSpan,
						posterUrl = entry.item?.posterUrl(api),
						missingPosterUrl = missingPosters[entry.title.key],
						isNext = entry == next,
						faded = entry.title.faded && order.grouped,
						time = item.time,
						modifier = if (index == nextIndex) Modifier.focusRequester(nextFocus) else Modifier,
						onFocused = { focusedEntry = entry },
						onClick = { if (entry.item != null) play(entry) else requestMissing(entry) },
						onLongClick = { entry.item?.let { navigationRepository.navigate(Destinations.itemDetails(it.id)) } },
					)
				}
			}
		}
	}

	// Open on what to watch next (only when the order changes: a refresh must not move the focus)
	LaunchedEffect(order.id) {
		listState.scrollToItem((nextIndex - 1).coerceAtLeast(0))
		repeat(20) {
			delay(100)
			if (focusedEntry != null && focusedEntry == (next ?: entries.firstOrNull())) return@LaunchedEffect
			runCatching { nextFocus.requestFocus() }
		}
	}
}

@Composable
private fun ActionHint(key: String, label: String) {
	Row(
		modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0x26FFFFFF)).padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
		horizontalArrangement = Arrangement.spacedBy(8.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Box(Modifier.clip(RoundedCornerShape(4.dp)).background(Color(0xE6FFFFFF)).padding(horizontal = 6.dp, vertical = 1.dp)) {
			Text(key, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Background)
		}
		Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
	}
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimelineCard(
	entry: SagaEntry,
	chapter: String?,
	chapterFaded: Boolean,
	chapterSpan: Int,
	posterUrl: String?,
	missingPosterUrl: String?,
	isNext: Boolean,
	faded: Boolean,
	time: String?,
	modifier: Modifier,
	onFocused: () -> Unit,
	onClick: () -> Unit,
	onLongClick: () -> Unit,
) {
	var focused by remember { mutableStateOf(false) }
	val scale by animateFloatAsState(if (focused) 1.08f else 1f, label = "scale")
	val shape = RoundedCornerShape(8.dp)
	val missing = entry.item == null
	val watched = entry.isWatched
	val borderColor = when {
		focused -> Color.White
		isNext -> NextColor
		else -> Color.Transparent
	}
	val chapterColor = if (chapterFaded) Muted else NextColor

	Column(
		modifier = modifier
			.width(112.dp)
			.zIndex(if (focused) 1f else 0f)
			.onFocusChanged {
				focused = it.isFocused
				if (it.isFocused) onFocused()
			}
			.combinedClickable(onClick = onClick, onLongClick = onLongClick),
	) {
		// Chapter name, above the first title of each chapter (may overflow to the right)
		Box(Modifier.fillMaxWidth().height(28.dp).padding(start = 8.dp), contentAlignment = Alignment.TopStart) {
			if (chapter != null) {
				Row(
					modifier = Modifier.wrapContentWidth(Alignment.Start, unbounded = true).width((chapterSpan * 112 - 24).dp),
					horizontalArrangement = Arrangement.spacedBy(8.dp),
					verticalAlignment = Alignment.CenterVertically,
				) {
					Box(Modifier.size(width = 3.dp, height = 12.dp).background(chapterColor))
					Text(chapter.uppercase(), fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = chapterColor)
				}
			}
		}

		Box(
			modifier = Modifier
				.padding(horizontal = 8.dp)
				.size(96.dp, 144.dp)
				.graphicsLayer {
					scaleX = scale
					scaleY = scale
					transformOrigin = TransformOrigin(0.5f, 1f)
				}
				.clip(shape)
				.background(CardColor)
				.border(if (borderColor == Color.Transparent) 1.dp else 3.dp, if (borderColor == Color.Transparent) Color(0x22FFFFFF) else borderColor, shape),
			contentAlignment = Alignment.Center,
		) {
			val image = posterUrl ?: missingPosterUrl
			Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (focused) 1f else if (faded) 0.4f else if (watched) 0.6f else 1f }) {
				if (image != null) {
					Picture(image, Modifier.fillMaxSize(), fallback = entry.displayName)
				} else {
					Text(entry.displayName, fontSize = 11.sp, color = Muted, textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center).padding(8.dp))
				}
			}

			if (missing) {
				// Not in the library: dimmed, with what it is
				Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x800B0E14), 0.55f to Color(0x990B0E14), 1f to Color(0xF20B0E14))))
				Text(
					entry.title.countdown()?.uppercase() ?: "MANQUANT",
					fontSize = 9.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold,
					color = if (entry.title.isAnnounced()) NextColor else Color(0xFFC4CAD8),
					modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
				)
			} else if (watched) {
				Box(
					Modifier.align(Alignment.BottomEnd).padding(6.dp).size(18.dp).clip(RoundedCornerShape(9.dp)).background(Watched),
					contentAlignment = Alignment.Center,
				) { Text("✓", fontSize = 10.sp, fontWeight = FontWeight.Black, color = Background) }
			}
		}

		// What comes next
		Box(Modifier.fillMaxWidth().height(18.dp), contentAlignment = Alignment.BottomCenter) {
			if (isNext) Text("▲ SUITE", fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold, color = NextColor)
		}

		// Time scale: one continuous line, a tick each time the date changes
		Canvas(Modifier.fillMaxWidth().padding(top = 6.dp).height(14.dp)) {
			val y = size.height / 2
			val stroke = 2.dp.toPx()
			val lineColor = Color(0x664D566C)
			if (entry.title.splits) {
				// The timeline forks in two here
				drawLine(lineColor, Offset(0f, y), Offset(size.width / 2, y), stroke)
				drawLine(Color(0xAAFFFFFF), Offset(size.width / 2, y), Offset(size.width, 1f), stroke)
				drawLine(lineColor, Offset(size.width / 2, y), Offset(size.width, size.height - 1f), stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
			} else {
				drawLine(lineColor, Offset(0f, y), Offset(size.width, y), stroke, pathEffect = if (faded) PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null)
			}
			if (chapter != null) {
				drawLine(chapterColor, Offset(1f, 0f), Offset(1f, size.height), 2.dp.toPx())
			}
			if (time != null) {
				val x = size.width / 2
				drawLine(if (focused || isNext) Color.White else Color(0xFF8D95A9), Offset(x, y - 5.dp.toPx()), Offset(x, y + 5.dp.toPx()), 2.dp.toPx())
			}
		}
		Text(
			time ?: "",
			fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
			color = if (focused || isNext) Color.White else Muted,
			modifier = Modifier.fillMaxWidth().padding(top = 4.dp), textAlign = TextAlign.Center,
		)
	}
}

/** Discreet background texture of a saga, drawn over its background image */
@Composable
private fun SagaTextureLayer(texture: SagaTexture, modifier: Modifier) {
	when (texture) {
		SagaTexture.NONE -> Unit

		// Star Wars: a star field drifting very slowly
		SagaTexture.STARS -> {
			val stars = remember {
				val random = Random(7)
				List(110) { Triple(random.nextFloat(), random.nextFloat(), 0.08f + random.nextFloat() * 0.27f) }
			}
			val drift by rememberInfiniteTransition(label = "stars").animateFloat(
				initialValue = 0f, targetValue = 1f,
				animationSpec = infiniteRepeatable(tween(180_000, easing = LinearEasing)), label = "drift",
			)
			Canvas(modifier) {
				stars.forEachIndexed { index, (x, y, alpha) ->
					val px = ((x + drift * (0.5f + alpha)) % 1f) * size.width
					val radius = if (index % 11 == 0) 1.3.dp.toPx() else 0.8.dp.toPx()
					drawCircle(Color.White.copy(alpha = alpha), radius, Offset(px, y * size.height))
				}
			}
		}

		// Alien: the scan lines of an old terminal
		SagaTexture.SCANLINES -> Canvas(modifier) {
			// Amber phosphor glow, with dark and lit lines so they show on dark and bright areas alike
			drawRect(Color(0x0AFFB547))
			val step = 4.dp.toPx()
			var y = 0f
			while (y < size.height) {
				drawLine(Color(0x1F000000), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
				drawLine(Color(0x09FFC870), Offset(0f, y + step / 2), Offset(size.width, y + step / 2), 1.dp.toPx())
				y += step
			}
		}

		// Conjuring: film grain and a darker vignette
		SagaTexture.GRAIN -> {
			val grain = remember {
				val random = Random(13)
				List(2200) { Triple(random.nextFloat(), random.nextFloat(), random.nextBoolean()) }
			}
			Canvas(modifier) {
				grain.forEach { (x, y, light) ->
					drawRect(
						if (light) Color(0x0DFFFFFF) else Color(0x14000000),
						Offset(x * size.width, y * size.height), Size(1.5.dp.toPx(), 1.5.dp.toPx()),
					)
				}
				drawRect(
					Brush.radialGradient(
						0.6f to Color.Transparent, 1f to Color(0x8C000000),
						center = Offset(size.width / 2, size.height / 2), radius = size.maxDimension * 0.7f,
					)
				)
			}
		}

		// Middle-earth: a warm grade over the whole picture, like an old map
		SagaTexture.WARM -> Canvas(modifier) {
			drawRect(Color(0x10FFA040))
			drawRect(
				Brush.radialGradient(
					0.65f to Color.Transparent, 1f to Color(0x66140800),
					center = Offset(size.width / 2, size.height / 2), radius = size.maxDimension * 0.7f,
				)
			)
		}

		// Wizarding World: golden dust rising slowly, like magic in the air
		SagaTexture.DUST -> {
			val motes = remember {
				val random = Random(21)
				List(70) { floatArrayOf(random.nextFloat(), random.nextFloat(), 0.08f + random.nextFloat() * 0.3f, random.nextFloat()) }
			}
			val rise by rememberInfiniteTransition(label = "dust").animateFloat(
				initialValue = 0f, targetValue = 1f,
				animationSpec = infiniteRepeatable(tween(90_000, easing = LinearEasing)), label = "rise",
			)
			Canvas(modifier) {
				motes.forEach { (x, y, alpha, speed) ->
					val py = ((y - rise * (0.4f + speed)) % 1f + 1f) % 1f
					// Gentle sideways sway
					val px = x * size.width + kotlin.math.sin((py + x) * 12f) * 6.dp.toPx()
					val radius = (0.8f + speed * 1.2f).dp.toPx()
					drawCircle(Color(0xFFFFD27A).copy(alpha = alpha), radius, Offset(px, py * size.height))
				}
			}
		}
	}
}

/** "Encore 14 h 32", with the series not finished, or null when nothing is left */
private fun remainingLabel(remaining: Pair<Long, Int>): String? {
	val (ticks, series) = remaining
	val minutes = ticks / 600_000_000L
	val time = when {
		minutes <= 0L -> null
		minutes < 60L -> "$minutes min"
		else -> "${minutes / 60} h ${(minutes % 60).toString().padStart(2, '0')}"
	}
	val seriesText = when (series) {
		0 -> null
		1 -> "1 série"
		else -> "$series séries"
	}
	if (time == null && seriesText == null) return null
	return "Encore " + listOfNotNull(time, seriesText).joinToString(" + ")
}
