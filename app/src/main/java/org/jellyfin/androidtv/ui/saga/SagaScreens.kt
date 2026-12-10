package org.jellyfin.androidtv.ui.saga

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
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
import org.jellyfin.androidtv.data.saga.SagaBranch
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

private const val PREFS = "sagas"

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

private fun Context.selectedOrderId(sagaId: String) =
	getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("order_$sagaId", null)

private fun Context.saveOrderId(sagaId: String, orderId: String) =
	getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("order_$sagaId", orderId).apply()

private fun LoadedSaga.currentOrder(context: Context) =
	saga.orders.firstOrNull { it.id == context.selectedOrderId(saga.id) } ?: saga.orders.first()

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
	var sagas by remember { mutableStateOf<List<LoadedSaga>?>(null) }
	val firstFocus = remember { FocusRequester() }

	LaunchedEffect(Unit) {
		sagas = SagaRepository.load(api).filter { it.items.size >= SagaCatalog.MIN_OWNED }
	}

	Column(
		modifier = Modifier.fillMaxSize().background(Background).padding(horizontal = 48.dp, vertical = 32.dp),
		verticalArrangement = Arrangement.spacedBy(20.dp),
	) {
		Text("Sagas", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White)

		val loaded = sagas
		when {
			loaded == null -> Text("Chargement…", color = Muted)
			loaded.isEmpty() -> Text("Aucune saga trouvée dans ta bibliothèque.", color = Muted)
			else -> LazyRow(horizontalArrangement = Arrangement.spacedBy(20.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
				items(loaded) { saga ->
					val order = saga.currentOrder(context)
					val total = saga.entries(order).size
					val watched = saga.watchedCount(order)
					val next = saga.next(order)
					var focused by remember { mutableStateOf(false) }

					Column(
						modifier = Modifier
							.width(300.dp)
							.then(if (saga == loaded.first()) Modifier.focusRequester(firstFocus) else Modifier)
							.onFocusChanged { focused = it.isFocused }
							.clickable { navigationRepository.navigate(Destinations.saga(saga.saga.id)) },
						verticalArrangement = Arrangement.spacedBy(8.dp),
					) {
						Box(
							modifier = Modifier
								.fillMaxWidth()
								.height(169.dp)
								.clip(RoundedCornerShape(10.dp))
								.background(CardColor)
								.border(if (focused) 3.dp else 0.dp, if (focused) Color.White else Color.Transparent, RoundedCornerShape(10.dp)),
						) {
							saga.hero?.backdropUrl(api)?.let {
								AsyncImage(url = it, scaleType = ImageView.ScaleType.CENTER_CROP, modifier = Modifier.fillMaxSize())
							}
							Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6080A10)))))
							Box(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
								SagaLogo(saga.hero, saga.saga.name, api, 160, 46)
							}
						}
						Box(Modifier.fillMaxWidth().height(3.dp).background(Color(0xFF232A3A))) {
							Box(Modifier.fillMaxWidth(if (total == 0) 0f else watched.toFloat() / total).height(3.dp).background(Color.White))
						}
						Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
							Text(
								next?.let { "Suite : ${it.displayName}" } ?: "Terminée",
								fontSize = 13.sp, color = Color(0xFFC4CAD8), maxLines = 1, overflow = TextOverflow.Ellipsis,
								modifier = Modifier.weight(1f),
							)
							Text("$watched / $total", fontSize = 13.sp, color = Muted)
						}
					}
				}
			}
		}
	}

	LaunchedEffect(sagas) {
		if (!sagas.isNullOrEmpty()) runCatching { firstFocus.requestFocus() }
	}
}

// One saga

@Composable
fun SagaScreen(sagaId: String) {
	val api = koinInject<ApiClient>()
	val navigationRepository = koinInject<NavigationRepository>()
	val context = LocalContext.current
	var loaded by remember { mutableStateOf<LoadedSaga?>(null) }
	var orderId by remember { mutableStateOf<String?>(null) }
	val firstFocus = remember { FocusRequester() }

	LaunchedEffect(sagaId) {
		loaded = SagaRepository.load(api).firstOrNull { it.saga.id == sagaId }
	}

	val saga = loaded
	if (saga == null) {
		Box(Modifier.fillMaxSize().background(Background))
		return
	}

	val order = saga.saga.orders.firstOrNull { it.id == orderId } ?: saga.currentOrder(context)
	val entries = saga.entries(order)
	val next = saga.next(order)
	val hero = saga.hero

	Column(
		modifier = Modifier.fillMaxSize().background(Background).verticalScroll(rememberScrollState()),
		verticalArrangement = Arrangement.spacedBy(16.dp),
	) {
		// Header: backdrop, logo, progress and what to watch next
		Box(Modifier.fillMaxWidth().height(170.dp)) {
			hero?.backdropUrl(api)?.let {
				AsyncImage(url = it, scaleType = ImageView.ScaleType.CENTER_CROP, modifier = Modifier.fillMaxSize())
			}
			Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xF20B0E14), Color(0x8C0B0E14), Color(0xD90B0E14)))))
			Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Background))))

			Row(
				modifier = Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 20.dp),
				horizontalArrangement = Arrangement.SpaceBetween,
				verticalAlignment = Alignment.Bottom,
			) {
				Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
					Text("SAGA", fontSize = 11.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold, color = Muted)
					SagaLogo(hero, saga.saga.name, api, 220, 60)
					Text("${saga.watchedCount(order)} / ${entries.size} vus", fontSize = 14.sp, color = Color(0xFFC4CAD8))
				}

				if (next?.item != null) {
					Row(
						modifier = Modifier
							.clip(RoundedCornerShape(12.dp))
							.background(Color(0xD9141924))
							.padding(10.dp),
						horizontalArrangement = Arrangement.spacedBy(12.dp),
						verticalAlignment = Alignment.CenterVertically,
					) {
						Box(Modifier.size(46.dp, 69.dp).clip(RoundedCornerShape(6.dp)).background(CardColor)) {
							next.item.posterUrl(api)?.let {
								AsyncImage(url = it, scaleType = ImageView.ScaleType.CENTER_CROP, modifier = Modifier.fillMaxSize())
							}
						}
						Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
							Text("SUITE DE LA SAGA", fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, color = Muted)
							Text(next.displayName, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
							Button(onClick = { navigationRepository.navigate(Destinations.itemDetails(next.item.id)) }) {
								Text("Ouvrir")
							}
						}
					}
				}
			}
		}

		// Viewing orders
		Column(Modifier.padding(horizontal = 48.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
			Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
				saga.saga.orders.forEachIndexed { index, candidate ->
					val selected = candidate.id == order.id
					Button(
						onClick = {
							orderId = candidate.id
							context.saveOrderId(saga.saga.id, candidate.id)
						},
						colors = if (selected) ButtonDefaults.colors(containerColor = Color.White, contentColor = Background) else ButtonDefaults.colors(),
						modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
					) {
						Text(candidate.name, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
					}
				}
			}
			Text(order.description, fontSize = 13.sp, color = Muted)
		}

		// Titles: one row, or one row per timeline
		val sections = if (order.branched) {
			entries.groupBy { it.title.branch }.map { (branch, list) -> branchName(branch) to list }
		} else {
			listOf(null to entries)
		}

		sections.forEach { (header, list) ->
			Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
				if (header != null) {
					Text(
						header.uppercase(), fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold,
						color = Muted, modifier = Modifier.padding(horizontal = 48.dp),
					)
				}
				LazyRow(
					contentPadding = PaddingValues(horizontal = 48.dp, vertical = 6.dp),
					horizontalArrangement = Arrangement.spacedBy(12.dp),
				) {
					items(list) { entry ->
						PosterCard(
							entry = entry,
							posterUrl = entry.item?.posterUrl(api),
							isNext = entry == next,
							showEra = order.showEras,
							dimmed = entry.title.branch == SagaBranch.ORIGINAL && order.branched,
							onClick = { entry.item?.let { navigationRepository.navigate(Destinations.itemDetails(it.id)) } },
						)
					}
				}
			}
		}

		Box(Modifier.height(24.dp))
	}

	LaunchedEffect(saga) {
		runCatching { firstFocus.requestFocus() }
	}
}

private fun branchName(branch: SagaBranch) = when (branch) {
	SagaBranch.MAIN -> "Avant la bifurcation"
	SagaBranch.REWRITTEN -> "Ligne temporelle réécrite"
	SagaBranch.ORIGINAL -> "Ligne temporelle d'origine · effacée"
}

@Composable
private fun PosterCard(
	entry: SagaEntry,
	posterUrl: String?,
	isNext: Boolean,
	showEra: Boolean,
	dimmed: Boolean,
	onClick: () -> Unit,
) {
	var focused by remember { mutableStateOf(false) }
	val shape = RoundedCornerShape(8.dp)
	val borderColor = when {
		focused -> Color.White
		isNext -> NextColor
		else -> Color.Transparent
	}

	val status = when {
		entry.item == null -> "Absent" to Muted
		entry.isWatched -> "Vu" to Watched
		isNext -> "Suite" to NextColor
		(entry.item.userData?.playedPercentage ?: 0.0) > 0.0 -> "En cours" to Color.White
		else -> "À voir" to Muted
	}
	val statusText = if (showEra && entry.title.era != null) "${status.first} · ${entry.title.era}" else status.first

	Column(
		modifier = Modifier
			.width(92.dp)
			.onFocusChanged { focused = it.isFocused }
			.clickable(enabled = entry.item != null, onClick = onClick),
		verticalArrangement = Arrangement.spacedBy(5.dp),
	) {
		Box(
			modifier = Modifier
				.size(92.dp, 138.dp)
				.clip(shape)
				.background(CardColor)
				.border(if (borderColor == Color.Transparent) 0.dp else 3.dp, borderColor, shape),
			contentAlignment = Alignment.Center,
		) {
			if (posterUrl != null) {
				AsyncImage(
					url = posterUrl,
					scaleType = ImageView.ScaleType.CENTER_CROP,
					modifier = Modifier.fillMaxSize().then(if (dimmed && !focused) Modifier.background(Color.Black) else Modifier),
				)
				if (dimmed && !focused) Box(Modifier.fillMaxSize().background(Color(0x990B0E14)))
			} else {
				Text(entry.displayName, fontSize = 11.sp, color = Muted, modifier = Modifier.padding(6.dp))
			}
		}
		Text(entry.displayName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
		Text(statusText, fontSize = 11.sp, color = status.second, maxLines = 1)
	}
}
