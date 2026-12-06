package org.jellyfin.androidtv.ui.presentation

import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.leanback.widget.Presenter
import org.jellyfin.androidtv.data.repository.PlatformEntry
import org.jellyfin.androidtv.ui.AsyncImageView

/**
 * Landscape tile with the logo of a streaming platform (in white), or its name.
 */
class PlatformPresenter : Presenter() {
	override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
		val context = parent.context
		val density = context.resources.displayMetrics.density
		fun dp(value: Int) = (value * density).toInt()

		val logo = AsyncImageView(context).apply {
			scaleType = ImageView.ScaleType.FIT_CENTER
		}
		val label = TextView(context).apply {
			setTextColor(Color.WHITE)
			textSize = 20f
			gravity = Gravity.CENTER
		}

		val card = FrameLayout(context).apply {
			layoutParams = ViewGroup.LayoutParams(dp(240), dp(135))
			isFocusable = true
			isFocusableInTouchMode = true
			setPadding(dp(28), dp(24), dp(28), dp(24))
			background = StateListDrawable().apply {
				addState(intArrayOf(android.R.attr.state_focused), GradientDrawable().apply {
					setColor(0xFF2B3445.toInt())
					setStroke(dp(3), Color.WHITE)
					cornerRadius = dp(12).toFloat()
				})
				addState(intArrayOf(), GradientDrawable().apply {
					setColor(0xFF1C222D.toInt())
					setStroke(dp(1), 0x33FFFFFF)
					cornerRadius = dp(12).toFloat()
				})
			}
			addView(logo, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
			addView(label, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
			setOnFocusChangeListener { view, hasFocus ->
				val scale = if (hasFocus) 1.06f else 1f
				view.animate().scaleX(scale).scaleY(scale).setDuration(150).start()
			}
		}

		return PlatformViewHolder(card, logo, label)
	}

	override fun onBindViewHolder(viewHolder: ViewHolder, item: Any?) {
		val holder = viewHolder as? PlatformViewHolder ?: return
		val platform = item as? PlatformEntry ?: return

		holder.view.contentDescription = platform.name
		if (platform.logoUrl != null) {
			holder.logo.visibility = View.VISIBLE
			holder.label.visibility = View.GONE
			// Logos are often black or colored: make them white like Seerr does
			if (platform.whiteLogo) holder.logo.setColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
			else holder.logo.clearColorFilter()
			holder.logo.load(url = platform.logoUrl, aspectRatio = 16.0 / 9.0)
		} else {
			holder.logo.visibility = View.GONE
			holder.label.visibility = View.VISIBLE
			holder.label.text = platform.name
		}
	}

	override fun onUnbindViewHolder(viewHolder: ViewHolder) = Unit

	private class PlatformViewHolder(view: View, val logo: AsyncImageView, val label: TextView) : ViewHolder(view)
}
