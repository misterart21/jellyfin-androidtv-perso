package org.jellyfin.androidtv.data.saga

import android.content.Context

/** The viewing order chosen for each saga, kept on the device. */
object SagaPrefs {
	private const val PREFS = "sagas"

	fun orderId(context: Context, sagaId: String) =
		context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("order_$sagaId", null)

	fun saveOrderId(context: Context, sagaId: String, orderId: String) =
		context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("order_$sagaId", orderId).apply()

	fun currentOrder(context: Context, saga: LoadedSaga) =
		saga.saga.orders.firstOrNull { it.id == orderId(context, saga.saga.id) } ?: saga.saga.orders.first()

	/** Sagas started but not finished, with the title to watch next */
	fun inProgress(context: Context, sagas: List<LoadedSaga>) = sagas.mapNotNull { saga ->
		val order = currentOrder(context, saga)
		val next = saga.next(order)?.item
		if (saga.watchedCount(order) > 0 && next != null) next else null
	}
}
