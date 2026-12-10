package org.jellyfin.androidtv.ui.seerr

import android.app.AlertDialog
import android.content.Context
import android.widget.Toast
import androidx.leanback.widget.ArrayObjectAdapter
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.data.repository.SeerrRepository
import org.jellyfin.androidtv.data.repository.SeerrStatus
import org.jellyfin.androidtv.data.repository.TrendingEntry

/**
 * Confirms and sends a Seerr request for [TrendingEntry] cards (home rows and search).
 */
object SeerrRequestDialog {
	private val scope = MainScope()

	fun show(
		context: Context,
		entry: TrendingEntry,
		rowAdapter: ArrayObjectAdapter?,
		onRequested: ((TrendingEntry) -> Unit)? = null,
	) {
		if (!SeerrRepository.isEnabled) {
			Toast.makeText(context, R.string.msg_seerr_not_configured, Toast.LENGTH_LONG).show()
			return
		}

		// Already requested: show its status instead of requesting again
		entry.seerrStatus?.let { status ->
			val message = context.getString(R.string.msg_seerr_already_requested, context.getString(status.labelRes))
			Toast.makeText(context, message, Toast.LENGTH_LONG).show()
			return
		}

		AlertDialog.Builder(context)
			.setTitle(entry.title)
			.setMessage(R.string.msg_seerr_request_confirm)
			.setPositiveButton(R.string.btn_seerr_request) { _, _ ->
				scope.launch {
					val error = SeerrRepository.request(entry)
					if (error == null) onRequested?.invoke(entry.copy(seerrStatus = SeerrStatus.PENDING))
					if (error == null) rowAdapter?.let { adapter ->
						val index = adapter.indexOf(entry)
						if (index >= 0) adapter.replace(index, entry.copy(seerrStatus = SeerrStatus.PENDING))
					}
					val message = if (error == null) context.getString(R.string.msg_seerr_request_sent, entry.title)
					else context.getString(R.string.msg_seerr_request_failed, error)
					Toast.makeText(context, message, Toast.LENGTH_LONG).show()
				}
			}
			.setNegativeButton(R.string.lbl_cancel, null)
			.show()
	}
}
