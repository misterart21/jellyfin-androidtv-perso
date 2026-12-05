package org.jellyfin.androidtv.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.jellyfin.androidtv.BuildConfig
import java.net.HttpURLConnection
import java.net.URL

/**
 * Sends media requests to a Seerr / Jellyseerr / Overseerr server.
 */
object SeerrRepository {
	val isEnabled get() = BuildConfig.SEERR_URL.isNotBlank() && BuildConfig.SEERR_API_KEY.isNotBlank()

	/**
	 * Request [entry]. Returns null on success, or an error message.
	 */
	suspend fun request(entry: TrendingEntry): String? = withContext(Dispatchers.IO) {
		runCatching {
			val body = buildJsonObject {
				put("mediaType", entry.mediaType)
				put("mediaId", entry.tmdbId)
				if (entry.mediaType == "tv") put("seasons", "all")
			}.toString()

			val connection = URL("${BuildConfig.SEERR_URL.trimEnd('/')}/api/v1/request").openConnection() as HttpURLConnection
			try {
				connection.requestMethod = "POST"
				connection.connectTimeout = 10_000
				connection.readTimeout = 15_000
				connection.doOutput = true
				connection.setRequestProperty("Content-Type", "application/json")
				connection.setRequestProperty("X-Api-Key", BuildConfig.SEERR_API_KEY)
				connection.outputStream.use { it.write(body.toByteArray()) }

				val code = connection.responseCode
				if (code in 200..299) return@runCatching null

				// Seerr errors look like {"message": "..."}
				val error = connection.errorStream?.bufferedReader()?.use { it.readText() }
				val message = error?.let {
					runCatching { Json.parseToJsonElement(it).jsonObject["message"]?.jsonPrimitive?.content }.getOrNull()
				}
				message ?: "HTTP $code"
			} finally {
				connection.disconnect()
			}
		}.getOrElse { it.message ?: it.javaClass.simpleName }
	}
}
