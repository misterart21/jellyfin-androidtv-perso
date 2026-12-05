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
 * Finds the movies and series that are trending right now (according to TMDB)
 * and that are available in the user's Jellyfin libraries.
 */
object TrendingRepository {
	private const val TMDB_PAGES = 3
	private const val MAX_ITEMS = 20

	val isEnabled get() = BuildConfig.TMDB_API_KEY.isNotBlank()

	suspend fun getTrendingInLibrary(api: ApiClient): List<BaseItemDto> = withContext(Dispatchers.IO) {
		if (!isEnabled) return@withContext emptyList()

		runCatching {
			// 1. Trending TMDB ids, most popular first: "movie:123", "tv:456"
			val trendingKeys = fetchTrendingKeys()
			if (trendingKeys.isEmpty()) return@runCatching emptyList()

			// 2. Every movie and series of the library that has a TMDB id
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

			// 3. Keep the TMDB popularity order
			trendingKeys.mapNotNull { itemsByKey[it] }.distinctBy { it.id }.take(MAX_ITEMS)
		}.onFailure { Timber.w(it, "Unable to load trending items") }.getOrDefault(emptyList())
	}

	private fun fetchTrendingKeys(): List<String> = (1..TMDB_PAGES).flatMap { page ->
		val url = URL("https://api.themoviedb.org/3/trending/all/week?page=$page&api_key=${BuildConfig.TMDB_API_KEY}")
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
				val type = obj["media_type"]?.jsonPrimitive?.content
				val id = obj["id"]?.jsonPrimitive?.intOrNull
				if (id != null && (type == "movie" || type == "tv")) "$type:$id" else null
			}
		} finally {
			connection.disconnect()
		}
	}
}
