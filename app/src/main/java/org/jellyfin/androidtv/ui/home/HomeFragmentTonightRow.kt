package org.jellyfin.androidtv.ui.home

import android.content.Context
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.Row
import org.jellyfin.androidtv.data.repository.TonightSelection
import org.jellyfin.androidtv.ui.itemhandling.ItemRowAdapter
import org.jellyfin.androidtv.ui.presentation.CardPresenter
import org.jellyfin.androidtv.ui.presentation.MutableObjectAdapter

/**
 * Home row with unwatched movies suited to the moment ("Tonight").
 */
class HomeFragmentTonightRow(
	private val selection: TonightSelection,
) : HomeFragmentRow {
	override fun addToRowsAdapter(context: Context, cardPresenter: CardPresenter, rowsAdapter: MutableObjectAdapter<Row>) {
		val rowAdapter = ItemRowAdapter(context, selection.items, cardPresenter, rowsAdapter, true)
		rowAdapter.hidePlayed = true
		rowAdapter.Retrieve()
		val row = ListRow(HeaderItem(context.getString(selection.titleRes)), rowAdapter)
		rowAdapter.setRow(row)
		rowsAdapter.add(row)
	}
}
