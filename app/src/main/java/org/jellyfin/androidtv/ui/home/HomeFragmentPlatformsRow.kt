package org.jellyfin.androidtv.ui.home

import android.content.Context
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.Row
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.data.repository.PlatformEntry
import org.jellyfin.androidtv.ui.presentation.CardPresenter
import org.jellyfin.androidtv.ui.presentation.MutableObjectAdapter
import org.jellyfin.androidtv.ui.presentation.PlatformPresenter

/**
 * Home row with the streaming platforms found in the library (clicks handled in [HomeRowsFragment]).
 */
class HomeFragmentPlatformsRow(
	private val platforms: List<PlatformEntry>,
) : HomeFragmentRow {
	override fun addToRowsAdapter(context: Context, cardPresenter: CardPresenter, rowsAdapter: MutableObjectAdapter<Row>) {
		if (platforms.isEmpty()) return

		val rowAdapter = ArrayObjectAdapter(PlatformPresenter()).apply { addAll(0, platforms) }
		rowsAdapter.add(ListRow(HeaderItem(context.getString(R.string.lbl_platforms)), rowAdapter))
	}
}
