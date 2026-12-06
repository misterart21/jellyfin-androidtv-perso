package org.jellyfin.androidtv.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jellyfin.androidtv.BuildConfig
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.studiosApi
import org.jellyfin.sdk.model.api.BaseItemKind
import timber.log.Timber
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * A streaming platform with the Jellyfin studios that belong to it.
 */
data class PlatformEntry(
	val name: String,
	val logoUrl: String?,
	val studioIds: List<UUID>,
	/** Draw the logo in white (false for logos that are a filled shape, like Canal+) */
	val whiteLogo: Boolean = true,
)

/**
 * Groups the library by streaming platform, using the "studios" Jellyfin stores
 * (for series this is usually the network: Netflix, HBO...).
 */
object PlatformRepository {
	private class Platform(
		val name: String,
		/** TMDB network id, used for the logo */
		val tmdbNetworkId: Int,
		/** The TMDB network name must contain this, otherwise the logo is not used */
		val tmdbNameKeyword: String,
		/** Jellyfin studio names containing one of these belong to the platform */
		val aliases: List<String>,
		/** Jellyfin studio names equal to one of these belong to the platform */
		val exactNames: List<String> = emptyList(),
		/** False when the logo is a filled shape with the text cut out: painting it white would hide the text */
		val whiteLogo: Boolean = true,
	)

	private val platforms = listOf(
		Platform("Netflix", 213, "netflix", listOf("netflix")),
		Platform("Prime Video", 1024, "prime", listOf("amazon", "prime video")),
		// Disney+ also gathers the studios Disney owns: Walt Disney Pictures/Animation, Pixar, Lucasfilm, Marvel, 20th Century
		Platform("Disney+", 2739, "disney", listOf("disney", "pixar", "lucasfilm", "marvel studios", "20th century")),
		Platform("Apple TV+", 2552, "apple", listOf("apple tv", "apple studios", "apple original")),
		Platform("HBO Max", 3186, "max", listOf("hbo"), exactNames = listOf("max")),
		Platform("Canal+", 285, "canal", listOf("canal+", "canal plus"), whiteLogo = false),
		Platform("Paramount+", 4330, "paramount", listOf("paramount+", "paramount plus")),
	)

	suspend fun getPlatforms(api: ApiClient): List<PlatformEntry> = withContext(Dispatchers.IO) {
		runCatching {
			val studios = api.studiosApi.getStudios(
				includeItemTypes = setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
				enableTotalRecordCount = false,
			).content.items

			coroutineScope {
				platforms.map { platform ->
					async {
						val studioIds = studios.filter { studio ->
							val name = studio.name?.trim()?.lowercase() ?: return@filter false
							platform.aliases.any { name.contains(it) } || name in platform.exactNames
						}.map { it.id }

						if (studioIds.isEmpty()) null
						else PlatformEntry(platform.name, fetchLogo(platform), studioIds, platform.whiteLogo)
					}
				}.awaitAll().filterNotNull()
			}
		}.onFailure { Timber.w(it, "Unable to load platforms") }.getOrDefault(emptyList())
	}

	private fun fetchLogo(platform: Platform): String? {
		if (BuildConfig.TMDB_API_KEY.isBlank()) return null

		return runCatching {
			val url = URL("https://api.themoviedb.org/3/network/${platform.tmdbNetworkId}?api_key=${BuildConfig.TMDB_API_KEY}")
			val connection = url.openConnection() as HttpURLConnection
			try {
				connection.connectTimeout = 10_000
				connection.readTimeout = 10_000
				if (connection.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
				val json = Json.parseToJsonElement(connection.inputStream.bufferedReader().use { it.readText() }).jsonObject

				// Only trust the logo when TMDB confirms it is the expected network
				val name = json["name"]?.jsonPrimitive?.content.orEmpty().lowercase()
				val logoPath = json["logo_path"]?.jsonPrimitive?.content?.takeIf { it.startsWith("/") }
				if (platform.tmdbNameKeyword in name && logoPath != null) "https://image.tmdb.org/t/p/w300$logoPath" else null
			} finally {
				connection.disconnect()
			}
		}.onFailure { Timber.w(it, "Unable to load logo for ${platform.name}") }.getOrNull()
	}
}
