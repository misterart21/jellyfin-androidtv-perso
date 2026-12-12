package org.jellyfin.androidtv.data.saga

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jellyfin.androidtv.BuildConfig
import timber.log.Timber
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Posters of saga titles that are not in the library, from TMDB.
 */
object SagaTmdb {
	private val posters = ConcurrentHashMap<String, String>()
	private val missing = ConcurrentHashMap.newKeySet<String>()

	fun cached(title: SagaTitle): String? = posters[title.key]

	suspend fun poster(title: SagaTitle): String? = withContext(Dispatchers.IO) {
		posters[title.key]?.let { return@withContext it }
		if (BuildConfig.TMDB_API_KEY.isBlank() || title.key in missing) return@withContext null

		val found = title.titles.take(2).firstNotNullOfOrNull { search(it, title) }
		if (found != null) posters[title.key] = found else missing.add(title.key)
		found
	}

	private fun search(query: String, title: SagaTitle): String? = runCatching {
		val url = URL(
			"https://api.themoviedb.org/3/search/multi?language=fr-FR&include_adult=false" +
				"&query=${URLEncoder.encode(query, "UTF-8")}&api_key=${BuildConfig.TMDB_API_KEY}"
		)
		val connection = url.openConnection() as HttpURLConnection
		connection.connectTimeout = 8_000
		connection.readTimeout = 8_000
		try {
			if (connection.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
			val body = connection.inputStream.bufferedReader().use { it.readText() }
			val wanted = SagaRepository.normalize(query)
			val results = Json.parseToJsonElement(body).jsonObject["results"]?.jsonArray.orEmpty().mapNotNull { element ->
				val obj = element.jsonObject
				fun string(name: String) = obj[name]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() && it != "null" }
				if (string("media_type") !in setOf("movie", "tv")) return@mapNotNull null
				val poster = string("poster_path") ?: return@mapNotNull null
				val year = (string("release_date") ?: string("first_air_date"))?.take(4)?.toIntOrNull()
				// Announced titles may have no date yet
				if (year != null && abs(year - title.year) > 1) return@mapNotNull null
				if (year == null && title.upcoming == null) return@mapNotNull null
				val names = listOfNotNull(string("title"), string("name"), string("original_title"), string("original_name"))
				Triple(poster, names.any { SagaRepository.normalize(it) == wanted }, year)
			}
			(results.firstOrNull { it.second } ?: results.firstOrNull())?.first?.let { "https://image.tmdb.org/t/p/w342$it" }
		} finally {
			connection.disconnect()
		}
	}.onFailure { Timber.w(it, "Unable to find a poster for ${title.key}") }.getOrNull()
}
