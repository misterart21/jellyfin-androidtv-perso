package org.jellyfin.androidtv.ui.home

import android.content.Context
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.Row
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.data.repository.TrendingEntry
import org.jellyfin.androidtv.ui.presentation.CardPresenter
import org.jellyfin.androidtv.ui.presentation.MutableObjectAdapter
import org.jellyfin.androidtv.ui.presentation.TrendingEntryPresenter

/**
 * Home row showing what is trending right now but missing from the library.
 * Clicking an entry sends a request to Seerr (handled in [HomeRowsFragment]).
 */
class HomeFragmentTrendingMissingRow(
	private val entries: List<TrendingEntry>,
) : HomeFragmentRow {
	override fun addToRowsAdapter(context: Context, cardPresenter: CardPresenter, rowsAdapter: MutableObjectAdapter<Row>) {
		if (entries.isEmpty()) return

		val rowAdapter = ArrayObjectAdapter(TrendingEntryPresenter()).apply { addAll(0, entries) }
		rowsAdapter.add(ListRow(HeaderItem(context.getString(R.string.lbl_trending_to_add)), rowAdapter))
	}
}
