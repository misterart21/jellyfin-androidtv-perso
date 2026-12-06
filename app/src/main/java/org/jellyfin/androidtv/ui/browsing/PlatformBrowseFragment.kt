package org.jellyfin.androidtv.ui.browsing

import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFilter
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.sdk.model.api.request.GetItemsRequest
import java.util.UUID

/**
 * Everything in the library from one streaming platform (a group of Jellyfin studios).
 */
class PlatformBrowseFragment : BrowseFolderFragment() {
	companion object {
		const val EXTRA_STUDIO_IDS = "platform_studio_ids"
	}

	override suspend fun setupQueries(rowLoader: RowLoader) {
		val studioIds = arguments?.getString(EXTRA_STUDIO_IDS)
			?.split(",")
			?.mapNotNull { runCatching { UUID.fromString(it) }.getOrNull() }
			.orEmpty()
		if (studioIds.isEmpty()) return

		fun request(
			types: Set<BaseItemKind>,
			sortBy: ItemSortBy,
			sortOrder: SortOrder = SortOrder.DESCENDING,
			filters: Set<ItemFilter>? = null,
		) = GetItemsRequest(
			studioIds = studioIds,
			includeItemTypes = types,
			recursive = true,
			isMissing = false,
			sortBy = setOf(sortBy),
			sortOrder = setOf(sortOrder),
			filters = filters,
			fields = ItemRepository.itemFields,
		)

		rows.add(BrowseRowDef(
			getString(R.string.lbl_platform_discover),
			request(setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES), ItemSortBy.RANDOM, filters = setOf(ItemFilter.IS_UNPLAYED)),
			40,
		))
		rows.add(BrowseRowDef(getString(R.string.lbl_series), request(setOf(BaseItemKind.SERIES), ItemSortBy.PREMIERE_DATE), 40))
		rows.add(BrowseRowDef(getString(R.string.lbl_movies), request(setOf(BaseItemKind.MOVIE), ItemSortBy.PREMIERE_DATE), 40))

		rowLoader.loadRows(rows)
	}
}
