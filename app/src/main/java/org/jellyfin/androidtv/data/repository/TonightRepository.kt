package org.jellyfin.androidtv.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.R
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFilter
import org.jellyfin.sdk.model.api.ItemSortBy
import timber.log.Timber
import java.time.DayOfWeek
import java.time.LocalDateTime

data class TonightSelection(val titleRes: Int, val items: List<BaseItemDto>)

/**
 * Unwatched movies suited to the moment:
 * short ones on weeknights, long ones on Friday and Saturday evenings, anything otherwise.
 */
object TonightRepository {
	private const val TICKS_PER_MINUTE = 600_000_000L
	private const val MAX_ITEMS = 15

	suspend fun getTonight(api: ApiClient, now: LocalDateTime = LocalDateTime.now()): TonightSelection? = withContext(Dispatchers.IO) {
		val weekendEvening = now.hour >= 18 && now.dayOfWeek in setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY)
		val lateWeeknight = !weekendEvening && now.hour >= 21

		val (titleRes, keep) = when {
			weekendEvening -> R.string.lbl_tonight_long to { minutes: Long -> minutes >= 110 }
			lateWeeknight -> R.string.lbl_tonight_short to { minutes: Long -> minutes in 1L..105L }
			else -> R.string.lbl_tonight_any to { _: Long -> true }
		}

		runCatching {
			val items = api.itemsApi.getItems(
				includeItemTypes = setOf(BaseItemKind.MOVIE),
				recursive = true,
				isMissing = false,
				filters = setOf(ItemFilter.IS_UNPLAYED),
				sortBy = setOf(ItemSortBy.RANDOM),
				limit = 100,
				fields = ItemRepository.browseFields,
				imageTypeLimit = 1,
				enableTotalRecordCount = false,
			).content.items
				.filter { keep((it.runTimeTicks ?: 0) / TICKS_PER_MINUTE) }
				.take(MAX_ITEMS)

			if (items.isEmpty()) null else TonightSelection(titleRes, items)
		}.onFailure { Timber.w(it, "Unable to load tonight selection") }.getOrNull()
	}
}
