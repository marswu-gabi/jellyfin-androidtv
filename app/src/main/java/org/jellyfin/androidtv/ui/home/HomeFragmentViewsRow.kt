package org.jellyfin.androidtv.ui.home

import android.content.Context
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.Row
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.constant.QueryType
import org.jellyfin.androidtv.ui.itemhandling.ItemRowAdapter
import org.jellyfin.androidtv.ui.presentation.CardPresenter
import org.jellyfin.androidtv.ui.presentation.MutableObjectAdapter
import org.jellyfin.sdk.model.api.BaseItemDto

class HomeFragmentViewsRow(
	val small: Boolean,
	private val views: Collection<BaseItemDto> = emptyList(),
) : HomeFragmentRow {
	private companion object {
		val smallCardPresenter = CardPresenter(true, 75)
		val largeCardPresenter = CardPresenter(true, 126)
		const val COLUMNS_PER_ROW = 4
	}

	override fun addToRowsAdapter(context: Context, cardPresenter: CardPresenter, rowsAdapter: MutableObjectAdapter<Row>) {
		val presenter = if (small) smallCardPresenter else largeCardPresenter
		val chunks = views.chunked(COLUMNS_PER_ROW)

		chunks.forEachIndexed { index, chunkItems ->
			val rowAdapter = ItemRowAdapter(context, chunkItems, presenter, rowsAdapter, QueryType.StaticItems)
			val header = if (index == 0) {
				HeaderItem(context.getString(R.string.lbl_my_media))
			} else {
				null
			}
			val row = ListRow(header, rowAdapter)
			rowAdapter.setRow(row)
			rowAdapter.Retrieve()
			rowsAdapter.add(row)
		}
	}
}
