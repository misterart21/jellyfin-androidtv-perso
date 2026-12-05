package org.jellyfin.androidtv.ui.random

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.androidtv.ui.AsyncImageView
import org.jellyfin.androidtv.ui.navigation.Destinations
import org.jellyfin.androidtv.ui.navigation.NavigationRepository
import org.jellyfin.androidtv.util.apiclient.getUrl
import org.jellyfin.androidtv.util.apiclient.itemImages
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.genresApi
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.ItemFilter
import org.jellyfin.sdk.model.api.ItemSortBy
import timber.log.Timber

/**
 * "Random movie" flow: pick a filter, then choose between 3 random movies (or roll again).
 */
class RandomMoviePicker(
	private val context: Context,
	private val api: ApiClient,
	private val navigationRepository: NavigationRepository,
	private val scope: CoroutineScope,
) {
	private enum class Filter { ANY, UNWATCHED, SHORT }

	fun show() {
		val options = arrayOf(
			context.getString(R.string.lbl_random_any),
			context.getString(R.string.lbl_random_unwatched),
			context.getString(R.string.lbl_random_short),
			context.getString(R.string.lbl_random_by_genre),
		)

		AlertDialog.Builder(context)
			.setTitle(R.string.lbl_random_movie)
			.setItems(options) { _, which ->
				when (which) {
					0 -> roll(Filter.ANY)
					1 -> roll(Filter.UNWATCHED)
					2 -> roll(Filter.SHORT)
					else -> pickGenre()
				}
			}
			.show()
	}

	private fun pickGenre() = scope.launch {
		val genres = runCatching {
			withContext(Dispatchers.IO) {
				api.genresApi.getGenres(
					includeItemTypes = setOf(BaseItemKind.MOVIE),
					sortBy = setOf(ItemSortBy.SORT_NAME),
				).content.items
			}
		}.onFailure { Timber.e(it, "Unable to load genres") }.getOrDefault(emptyList())
			.filter { !it.name.isNullOrBlank() }

		if (genres.isEmpty()) {
			Toast.makeText(context, R.string.msg_no_items, Toast.LENGTH_LONG).show()
			return@launch
		}

		AlertDialog.Builder(context)
			.setTitle(R.string.lbl_random_by_genre)
			.setItems(genres.map { it.name }.toTypedArray()) { _, which -> roll(Filter.ANY, genres[which].name) }
			.show()
	}

	private fun roll(filter: Filter, genre: String? = null) {
		scope.launch {
			val movies = runCatching { withContext(Dispatchers.IO) { fetch(filter, genre) } }
				.onFailure { Timber.e(it, "Unable to pick random movies") }
				.getOrDefault(emptyList())

			if (movies.isEmpty()) {
				Toast.makeText(context, R.string.msg_no_items, Toast.LENGTH_LONG).show()
				return@launch
			}

			showChoices(movies) { roll(filter, genre) }
		}
	}

	private suspend fun fetch(filter: Filter, genre: String?): List<BaseItemDto> {
		val items = api.itemsApi.getItems(
			includeItemTypes = setOf(BaseItemKind.MOVIE),
			recursive = true,
			isMissing = false,
			sortBy = setOf(ItemSortBy.RANDOM),
			// Short movies are filtered here, so ask for more to keep 3 of them
			limit = if (filter == Filter.SHORT) 60 else CHOICES,
			filters = if (filter == Filter.UNWATCHED) setOf(ItemFilter.IS_UNPLAYED) else null,
			genres = genre?.let { setOf(it) },
			fields = ItemRepository.browseFields,
			enableTotalRecordCount = false,
		).content.items

		return when (filter) {
			Filter.SHORT -> items.filter { (it.runTimeTicks ?: Long.MAX_VALUE) <= TWO_HOURS_TICKS }
			else -> items
		}.take(CHOICES)
	}

	/**
	 * Shows the movies as posters side by side with their title; pick one or roll again.
	 */
	private fun showChoices(movies: List<BaseItemDto>, rollAgain: () -> Unit) {
		val dialog = ComponentDialog(context, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar)
		val density = context.resources.displayMetrics.density
		fun dp(value: Int) = (value * density).toInt()

		val posterWidth = dp(150)
		val posterHeight = dp(225)

		val root = LinearLayout(context).apply {
			orientation = LinearLayout.VERTICAL
			gravity = Gravity.CENTER_HORIZONTAL
			setPadding(dp(24), dp(20), dp(24), dp(16))
			background = GradientDrawable().apply {
				setColor(0xF2101418.toInt())
				cornerRadius = dp(12).toFloat()
			}
		}

		root.addView(TextView(context).apply {
			text = context.getString(R.string.lbl_random_choose)
			setTextColor(Color.WHITE)
			textSize = 20f
			setPadding(0, 0, 0, dp(16))
		})

		val posters = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
		val cards = movies.map { movie ->
			LinearLayout(context).apply {
				orientation = LinearLayout.VERTICAL
				gravity = Gravity.CENTER_HORIZONTAL
				isFocusable = true
				isClickable = true
				setPadding(dp(6), dp(6), dp(6), dp(6))
				background = StateListDrawable().apply {
					addState(intArrayOf(android.R.attr.state_focused), GradientDrawable().apply {
						setColor(0x33FFFFFF)
						setStroke(dp(3), Color.WHITE)
						cornerRadius = dp(10).toFloat()
					})
					addState(intArrayOf(), GradientDrawable().apply { setColor(Color.TRANSPARENT) })
				}

				addView(AsyncImageView(context).apply {
					layoutParams = LinearLayout.LayoutParams(posterWidth, posterHeight)
					scaleType = ImageView.ScaleType.CENTER_CROP
					val image = movie.itemImages[ImageType.PRIMARY]
					load(
						url = image?.getUrl(api, maxHeight = posterHeight),
						blurHash = image?.blurHash,
						aspectRatio = 2.0 / 3.0,
					)
				})

				addView(TextView(context).apply {
					layoutParams = LinearLayout.LayoutParams(posterWidth, LinearLayout.LayoutParams.WRAP_CONTENT)
					text = movie.name
					setTextColor(Color.WHITE)
					textSize = 15f
					gravity = Gravity.CENTER
					maxLines = 2
					ellipsize = TextUtils.TruncateAt.END
					setPadding(0, dp(8), 0, 0)
				})

				addView(TextView(context).apply {
					layoutParams = LinearLayout.LayoutParams(posterWidth, LinearLayout.LayoutParams.WRAP_CONTENT)
					text = listOfNotNull(movie.productionYear?.toString(), formatRuntime(movie.runTimeTicks)).joinToString(" · ")
					setTextColor(0xB3FFFFFF.toInt())
					textSize = 13f
					gravity = Gravity.CENTER
				})

				setOnFocusChangeListener { view, hasFocus ->
					view.animate().scaleX(if (hasFocus) 1.08f else 1f).scaleY(if (hasFocus) 1.08f else 1f).setDuration(150).start()
				}
				setOnClickListener {
					dialog.dismiss()
					navigationRepository.navigate(Destinations.itemDetails(movie.id))
				}
			}.also { card ->
				posters.addView(card, LinearLayout.LayoutParams(
					LinearLayout.LayoutParams.WRAP_CONTENT,
					LinearLayout.LayoutParams.WRAP_CONTENT,
				).apply { setMargins(dp(10), 0, dp(10), 0) })
			}
		}
		root.addView(posters)

		val buttons = LinearLayout(context).apply {
			orientation = LinearLayout.HORIZONTAL
			gravity = Gravity.CENTER
			setPadding(0, dp(16), 0, 0)
		}
		buttons.addView(Button(context).apply {
			text = context.getString(R.string.lbl_random_roll_again)
			setOnClickListener {
				dialog.dismiss()
				rollAgain()
			}
		})
		buttons.addView(Button(context).apply {
			text = context.getString(R.string.lbl_cancel)
			setOnClickListener { dialog.dismiss() }
		})
		root.addView(buttons)

		dialog.setContentView(root)
		dialog.show()
		cards.firstOrNull()?.requestFocus()
	}

	private fun formatRuntime(ticks: Long?): String? {
		val minutes = (ticks ?: return null) / TICKS_PER_MINUTE
		if (minutes <= 0) return null
		return if (minutes >= 60) "${minutes / 60} h ${"%02d".format(minutes % 60)}" else "$minutes min"
	}

	private companion object {
		const val CHOICES = 3
		const val TICKS_PER_MINUTE = 600_000_000L
		const val TWO_HOURS_TICKS = 120 * TICKS_PER_MINUTE
	}
}
