package org.jellyfin.androidtv.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import org.jellyfin.androidtv.BuildConfig
import org.jellyfin.androidtv.R
import timber.log.Timber
import java.net.HttpURLConnection
import java.net.URL

/**
 * Status of a media on Seerr, from the most to the least advanced.
 */
enum class SeerrStatus(val labelRes: Int, val color: Long) {
	AVAILABLE(R.string.lbl_seerr_available, 0xFF16A34A),
	PARTIAL(R.string.lbl_seerr_partial, 0xFF22C55E),
	PROCESSING(R.string.lbl_seerr_processing, 0xFF6366F1),
	PENDING(R.string.lbl_seerr_pending, 0xFFEAB308),
	DECLINED(R.string.lbl_seerr_declined, 0xFFDC2626),
}

/**
 * Reads and sends media requests to a Seerr / Jellyseerr / Overseerr server.
 */
object SeerrRepository {
	val isEnabled get() = BuildConfig.SEERR_URL.isNotBlank() && BuildConfig.SEERR_API_KEY.isNotBlank()

	/**
	 * Status of every requested media, keyed like [TrendingEntry.key] ("movie:123", "tv:456").
	 */
	suspend fun getStatuses(): Map<String, SeerrStatus> = withContext(Dispatchers.IO) {
		if (!isEnabled) return@withContext emptyMap()

		runCatching {
			val statuses = mutableMapOf<String, SeerrStatus>()
			var page = 0
			do {
				val body = get("/api/v1/request?take=$PAGE_SIZE&skip=${page * PAGE_SIZE}&filter=all&sort=added")
				val json = Json.parseToJsonElement(body).jsonObject
				for (request in json["results"]?.jsonArray.orEmpty()) {
					val obj = request.jsonObject
					val media = obj["media"]?.jsonObject ?: continue
					val tmdbId = media["tmdbId"]?.jsonPrimitive?.intOrNull ?: continue
					val type = media["mediaType"]?.jsonPrimitive?.content ?: continue
					val status = toStatus(
						requestStatus = obj["status"]?.jsonPrimitive?.intOrNull,
						mediaStatus = media["status"]?.jsonPrimitive?.intOrNull,
					)
					// Keep the most advanced status when a media has several requests
					val key = "$type:$tmdbId"
					val current = statuses[key]
					if (current == null || status.ordinal < current.ordinal) statuses[key] = status
				}
				val pages = json["pageInfo"]?.jsonObject?.get("pages")?.jsonPrimitive?.intOrNull ?: 1
				page++
			} while (page < pages && page < MAX_PAGES)
			statuses
		}.onFailure { Timber.w(it, "Unable to load Seerr requests") }.getOrDefault(emptyMap())
	}

	// Seerr media status: 2 pending, 3 processing, 4 partially available, 5 available
	// Seerr request status: 1 pending approval, 2 approved, 3 declined
	private fun toStatus(requestStatus: Int?, mediaStatus: Int?) = when {
		mediaStatus == 5 -> SeerrStatus.AVAILABLE
		mediaStatus == 4 -> SeerrStatus.PARTIAL
		requestStatus == 3 -> SeerrStatus.DECLINED
		requestStatus == 1 -> SeerrStatus.PENDING
		else -> SeerrStatus.PROCESSING
	}

	private fun get(path: String): String {
		val connection = URL("${BuildConfig.SEERR_URL.trimEnd('/')}$path").openConnection() as HttpURLConnection
		try {
			connection.connectTimeout = 10_000
			connection.readTimeout = 15_000
			connection.setRequestProperty("X-Api-Key", BuildConfig.SEERR_API_KEY)
			if (connection.responseCode !in 200..299) error("Seerr returned HTTP ${connection.responseCode}")
			return connection.inputStream.bufferedReader().use { it.readText() }
		} finally {
			connection.disconnect()
		}
	}

	private const val PAGE_SIZE = 100
	private const val MAX_PAGES = 10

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
