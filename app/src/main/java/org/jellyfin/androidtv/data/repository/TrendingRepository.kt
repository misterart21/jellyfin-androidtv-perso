package org.jellyfin.androidtv.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jellyfin.androidtv.BuildConfig
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import timber.log.Timber
import java.net.HttpURLConnection
import java.net.URL

/**
 * A movie or series that is trending on TMDB.
 */
data class TrendingEntry(
	val tmdbId: Int,
	/** "movie" or "tv" */
	val mediaType: String,
	val title: String,
	val year: String?,
	val posterPath: String?,
	/** Status of this entry on Seerr, null when never requested */
	val seerrStatus: SeerrStatus? = null,
) {
	val key get() = "$mediaType:$tmdbId"
	val posterUrl get() = posterPath?.let { "https://image.tmdb.org/t/p/w342$it" }
}

data class TrendingResult(
	/** Trending items available in the library, most popular first */
	val inLibrary: List<BaseItemDto>,
	/** Trending items missing from the library, most popular first */
	val missing: List<TrendingEntry>,
)

/**
 * Finds the movies and series that are trending right now (according to TMDB)
 * and splits them between the ones in the Jellyfin libraries and the missing ones.
 */
object TrendingRepository {
	private const val TMDB_PAGES = 3
	private const val MAX_ITEMS = 20

	val isEnabled get() = BuildConfig.TMDB_API_KEY.isNotBlank()

	suspend fun getTrending(api: ApiClient): TrendingResult = withContext(Dispatchers.IO) {
		val empty = TrendingResult(emptyList(), emptyList())
		if (!isEnabled) return@withContext empty

		runCatching {
			val trending = fetchTrending().distinctBy { it.key }
			if (trending.isEmpty()) return@runCatching empty

			// Every movie and series of the library that has a TMDB id
			val libraryItems = api.itemsApi.getItems(
				includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
				recursive = true,
				isMissing = false,
				fields = ItemRepository.browseFields + ItemFields.PROVIDER_IDS,
				imageTypeLimit = 1,
				enableTotalRecordCount = false,
			).content.items

			val itemsByKey = libraryItems.mapNotNull { item ->
				val tmdbId = item.providerIds?.entries
					?.firstOrNull { it.key.equals("Tmdb", ignoreCase = true) }
					?.value?.takeIf { it.isNotBlank() }
					?: return@mapNotNull null
				val type = if (item.type == BaseItemKind.SERIES) "tv" else "movie"
				"$type:$tmdbId" to item
			}.toMap()

			// Add the Seerr request status of the missing entries
			val missing = trending.filter { it.key !in itemsByKey }.take(MAX_ITEMS)
			val seerrStatuses = SeerrRepository.getStatuses()

			TrendingResult(
				inLibrary = trending.mapNotNull { itemsByKey[it.key] }.distinctBy { it.id }.take(MAX_ITEMS),
				missing = missing.map { it.copy(seerrStatus = seerrStatuses[it.key]) },
			)
		}.onFailure { Timber.w(it, "Unable to load trending items") }.getOrDefault(empty)
	}

	private fun fetchTrending(): List<TrendingEntry> = (1..TMDB_PAGES).flatMap { page ->
		val url = URL("https://api.themoviedb.org/3/trending/all/week?page=$page&language=fr-FR&api_key=${BuildConfig.TMDB_API_KEY}")
		val connection = url.openConnection() as HttpURLConnection
		try {
			connection.connectTimeout = 10_000
			connection.readTimeout = 10_000
			if (connection.responseCode != HttpURLConnection.HTTP_OK) {
				Timber.w("TMDB returned HTTP ${connection.responseCode}")
				return@flatMap emptyList()
			}
			val body = connection.inputStream.bufferedReader().use { it.readText() }
			Json.parseToJsonElement(body).jsonObject["results"]?.jsonArray.orEmpty().mapNotNull { result ->
				val obj = result.jsonObject
				fun string(name: String) = obj[name]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() && it != "null" }

				val type = string("media_type")
				val id = obj["id"]?.jsonPrimitive?.intOrNull
				if (id == null || (type != "movie" && type != "tv")) return@mapNotNull null

				TrendingEntry(
					tmdbId = id,
					mediaType = type,
					title = string("title") ?: string("name") ?: return@mapNotNull null,
					year = (string("release_date") ?: string("first_air_date"))?.take(4),
					posterPath = string("poster_path"),
				)
			}
		} finally {
			connection.disconnect()
		}
	}
}
