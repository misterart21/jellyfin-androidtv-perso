package org.jellyfin.androidtv.data.saga

import org.jellyfin.androidtv.data.repository.SeerrRepository
import org.jellyfin.androidtv.data.repository.TrendingEntry
import kotlin.math.abs

/**
 * Finds a saga title that is missing from the library on Seerr, to show its status and request it.
 */
object SagaSeerr {
	suspend fun find(title: SagaTitle): TrendingEntry? {
		if (!SeerrRepository.isEnabled) return null

		val aliases = title.titles.map(SagaRepository::normalize).toSet()
		val candidates = title.titles.take(2).flatMap { SeerrRepository.search(it) }.distinctBy { it.key }
			.filter { result -> result.year?.toIntOrNull()?.let { abs(it - title.year) <= 1 } ?: (title.upcoming != null) }

		return candidates.firstOrNull { SagaRepository.normalize(it.title) in aliases } ?: candidates.firstOrNull()
	}
}
