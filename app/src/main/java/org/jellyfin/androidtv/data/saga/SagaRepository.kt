package org.jellyfin.androidtv.data.saga

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.api.client.extensions.tvShowsApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import timber.log.Timber
import java.text.Normalizer
import java.util.UUID

data class SagaEntry(val title: SagaTitle, val item: BaseItemDto?) {
	val displayName get() = item?.name ?: title.titles.first()
	val isWatched get() = item?.userData?.played == true
}

/** A saga with the library items found for it, keyed by [SagaTitle.key]. */
data class LoadedSaga(
	val saga: Saga,
	val items: Map<String, BaseItemDto>,
	/** The matching collection of the library, for its logo and background */
	val collection: BaseItemDto? = null,
) {
	fun entries(order: SagaOrder) = order.keys.mapNotNull { key -> saga.title(key)?.let { SagaEntry(it, items[key]) } }

	/** First title of [order] that is in the library and not watched yet */
	fun next(order: SagaOrder) = entries(order).firstOrNull { it.item != null && !it.isWatched }

	fun watchedCount(order: SagaOrder) = entries(order).count { it.isWatched }

	/** Titles that count in progress: released ones and those already in the library */
	fun releasedCount(order: SagaOrder) = entries(order).count { it.item != null || !it.title.isAnnounced() }

	/** Time left to watch in this order: films not finished, and the number of series not finished */
	fun remaining(order: SagaOrder): Pair<Long, Int> {
		var ticks = 0L
		var series = 0
		entries(order).filter { it.item != null && !it.isWatched }.forEach { entry ->
			val item = entry.item!!
			if (item.type == BaseItemKind.SERIES) series++
			else ticks += ((item.runTimeTicks ?: 0L) - (item.userData?.playbackPositionTicks ?: 0L)).coerceAtLeast(0L)
		}
		return ticks to series
	}

	val hero get() = items[saga.heroKey] ?: items.values.firstOrNull()
}

object SagaRepository {
	/** Last loaded sagas, shown instantly while a fresh load runs */
	@Volatile
	var cached: List<LoadedSaga>? = null
		private set

	suspend fun load(api: ApiClient): List<LoadedSaga> = loadFromServer(api).also { if (it.isNotEmpty()) cached = it }

	/** Next episode to watch of a series (its first one when not started) */
	suspend fun nextEpisode(api: ApiClient, seriesId: UUID): BaseItemDto? = withContext(Dispatchers.IO) {
		runCatching {
			api.tvShowsApi.getNextUp(seriesId = seriesId, fields = ItemRepository.itemFields, limit = 1).content.items.firstOrNull()
		}.onFailure { Timber.w(it, "Unable to get next episode") }.getOrNull()
	}

	private suspend fun loadFromServer(api: ApiClient): List<LoadedSaga> = withContext(Dispatchers.IO) {
		runCatching {
			val library = api.itemsApi.getItems(
				includeItemTypes = setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
				recursive = true,
				isMissing = false,
				fields = ItemRepository.browseFields + ItemFields.ORIGINAL_TITLE,
				enableUserData = true,
				enableTotalRecordCount = false,
			).content.items

			// Normalized title → library items with that title
			val byTitle = HashMap<String, MutableList<BaseItemDto>>()
			for (item in library) {
				listOfNotNull(item.originalTitle, item.name).map(::normalize).distinct().forEach { title ->
					byTitle.getOrPut(title) { mutableListOf() }.add(item)
				}
			}

			val collections = runCatching {
				api.itemsApi.getItems(
					includeItemTypes = setOf(BaseItemKind.BOX_SET),
					recursive = true,
					enableTotalRecordCount = false,
				).content.items
			}.getOrDefault(emptyList())

			SagaCatalog.all.map { saga ->
				val items = saga.titles.mapNotNull { title ->
					val match = title.titles.map(::normalize).distinct()
						.flatMap { byTitle[it].orEmpty() }
						.filter { item -> (item.productionYear ?: title.year) in (title.year - 1)..(title.year + 1) }
						// Duplicates (other versions): prefer the one with a poster, then the one watched
						.sortedWith(compareByDescending<BaseItemDto> { it.imageTags?.containsKey(ImageType.PRIMARY) == true }.thenByDescending { it.userData?.played == true })
						.firstOrNull()
					match?.let { title.key to it }
				}.toMap()
				val keys = COLLECTION_KEYS[saga.id].orEmpty()
				val collection = keys.firstNotNullOfOrNull { key ->
					collections.firstOrNull { normalize(it.name.orEmpty()).contains(key) }
				}
				LoadedSaga(saga, items, collection)
			}
		}.onFailure { Timber.w(it, "Unable to load sagas") }.getOrDefault(emptyList())
	}

	/** Words that name each saga's collection in the library, most specific first */
	private val COLLECTION_KEYS = mapOf(
		"xmen" to listOf("xmen"),
		"starwars" to listOf("starwars"),
		"alien" to listOf("alien"),
		"middleearth" to listOf("seigneurdesanneaux", "lordoftherings", "terredumilieu", "middleearth"),
		"wizardingworld" to listOf("harrypotter", "wizardingworld", "mondedessorciers"),
		"conjuring" to listOf("conjuring"),
		"fastfurious" to listOf("fastfurious", "fastandfurious", "fastandthefurious"),
		"monsterverse" to listOf("monsterverse", "godzillakong", "godzilla"),
		"spiderman" to listOf("spidermansaga", "spiderman"),
		"hungergames" to listOf("hungergames"),
		"transformers" to listOf("transformers"),
	)

	/** "X-Men : Le Commencement" → "xmenlecommencement" */
	fun normalize(value: String) = Normalizer.normalize(value, Normalizer.Form.NFD)
		.replace(Regex("\\p{M}+"), "")
		.lowercase()
		.replace(Regex("[^a-z0-9]"), "")
}
