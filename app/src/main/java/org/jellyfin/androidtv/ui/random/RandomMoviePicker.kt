package org.jellyfin.androidtv.ui.random

import android.app.AlertDialog
import android.content.Context
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.genresApi
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFilter
import org.jellyfin.sdk.model.api.ItemSortBy
import timber.log.Timber

/**
 * "Random movie" flow: pick a filter, then choose between 3 random movies (or roll again).
 */
class RandomMoviePicker(
	private val context: Context,
	private val api: ApiClient,
	private val navigationRepository: NavigationRepository,
	private val scope: CoroutineScope,
) {
	private enum class Filter { ANY, UNWATCHED, SHORT }

	fun show() {
		val options = arrayOf(
			context.getString(R.string.lbl_random_any),
			context.getString(R.string.lbl_random_unwatched),
			context.getString(R.string.lbl_random_short),
			context.getString(R.string.lbl_random_by_genre),
		)

		AlertDialog.Builder(context)
			.setTitle(R.string.lbl_random_movie)
			.setItems(options) { _, which ->
				when (which) {
					0 -> roll(Filter.ANY)
					1 -> roll(Filter.UNWATCHED)
					2 -> roll(Filter.SHORT)
					else -> pickGenre()
				}
			}
			.show()
	}

	private fun pickGenre() = scope.launch {
		val genres = runCatching {
			withContext(Dispatchers.IO) {
				api.genresApi.getGenres(
					includeItemTypes = setOf(BaseItemKind.MOVIE),
					sortBy = setOf(ItemSortBy.SORT_NAME),
				).content.items
			}
		}.onFailure { Timber.e(it, "Unable to load genres") }.getOrDefault(emptyList())
			.filter { !it.name.isNullOrBlank() }

		if (genres.isEmpty()) {
			Toast.makeText(context, R.string.msg_no_items, Toast.LENGTH_LONG).show()
			return@launch
		}

		AlertDialog.Builder(context)
			.setTitle(R.string.lbl_random_by_genre)
			.setItems(genres.map { it.name }.toTypedArray()) { _, which -> roll(Filter.ANY, genres[which].name) }
			.show()
	}

	private fun roll(filter: Filter, genre: String? = null) {
		scope.launch {
			val movies = runCatching { withContext(Dispatchers.IO) { fetch(filter, genre) } }
				.onFailure { Timber.e(it, "Unable to pick random movies") }
				.getOrDefault(emptyList())

			if (movies.isEmpty()) {
				Toast.makeText(context, R.string.msg_no_items, Toast.LENGTH_LONG).show()
				return@launch
			}

			showChoices(movies) { roll(filter, genre) }
		}
	}

	private suspend fun fetch(filter: Filter, genre: String?): List<BaseItemDto> {
		val items = api.itemsApi.getItems(
			includeItemTypes = setOf(BaseItemKind.MOVIE),
			recursive = true,
			isMissing = false,
			sortBy = setOf(ItemSortBy.RANDOM),
			// Short movies are filtered here, so ask for more to keep 3 of them
			limit = if (filter == Filter.SHORT) 60 else CHOICES,
			filters = if (filter == Filter.UNWATCHED) setOf(ItemFilter.IS_UNPLAYED) else null,
			genres = genre?.let { setOf(it) },
			fields = ItemRepository.browseFields,
			enableTotalRecordCount = false,
		).content.items

		return when (filter) {
			Filter.SHORT -> items.filter { (it.runTimeTicks ?: Long.MAX_VALUE) <= TWO_HOURS_TICKS }
			else -> items
		}.take(CHOICES)
	}

	private fun showChoices(movies: List<BaseItemDto>, rollAgain: () -> Unit) {
		val labels = movies.map { movie ->
			listOfNotNull(movie.name, movie.productionYear?.toString(), formatRuntime(movie.runTimeTicks))
				.joinToString(" · ")
		}.toTypedArray()

		AlertDialog.Builder(context)
			.setTitle(R.string.lbl_random_choose)
			.setItems(labels) { _, which -> navigationRepository.navigate(Destinations.itemDetails(movies[which].id)) }
			.setPositiveButton(R.string.lbl_random_roll_again) { _, _ -> rollAgain() }
			.setNegativeButton(R.string.lbl_cancel, null)
			.show()
	}

	private fun formatRuntime(ticks: Long?): String? {
		val minutes = (ticks ?: return null) / TICKS_PER_MINUTE
		if (minutes <= 0) return null
		return if (minutes >= 60) "${minutes / 60} h ${"%02d".format(minutes % 60)}" else "$minutes min"
	}

	private companion object {
		const val CHOICES = 3
		const val TICKS_PER_MINUTE = 600_000_000L
		const val TWO_HOURS_TICKS = 120 * TICKS_PER_MINUTE
	}
}
