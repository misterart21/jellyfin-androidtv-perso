package org.jellyfin.androidtv.ui.home

import android.content.Context
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.Row
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.itemhandling.ItemRowAdapter
import org.jellyfin.androidtv.ui.presentation.CardPresenter
import org.jellyfin.androidtv.ui.presentation.MutableObjectAdapter
import org.jellyfin.sdk.model.api.BaseItemDto

/**
 * Home row with the next title of each saga in progress.
 */
class HomeFragmentSagaRow(
	private val items: List<BaseItemDto>,
) : HomeFragmentRow {
	override fun addToRowsAdapter(context: Context, cardPresenter: CardPresenter, rowsAdapter: MutableObjectAdapter<Row>) {
		if (items.isEmpty()) return

		val rowAdapter = ItemRowAdapter(context, items, cardPresenter, rowsAdapter, true)
		rowAdapter.hidePlayed = true
		rowAdapter.Retrieve()
		val row = ListRow(HeaderItem(context.getString(R.string.lbl_continue_sagas)), rowAdapter)
		rowAdapter.setRow(row)
		rowsAdapter.add(row)
	}
}
