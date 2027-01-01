package org.jellyfin.androidtv.ui.search

import android.content.Context
import android.graphics.Color
import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup
import android.widget.TextView
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.OnItemViewClickedListener
import androidx.leanback.widget.OnItemViewSelectedListener
import androidx.leanback.widget.Presenter
import androidx.leanback.widget.Row
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.ui.itemhandling.BaseItemDtoBaseRowItem
import org.jellyfin.androidtv.ui.itemhandling.BaseRowItem
import org.jellyfin.androidtv.ui.itemhandling.ItemLauncher
import org.jellyfin.androidtv.ui.presentation.CustomListRowPresenter
import org.jellyfin.androidtv.ui.presentation.MutableObjectAdapter
import org.jellyfin.sdk.model.api.BaseItemKind

class SearchFragmentDelegate(
	private val context: Context,
	private val backgroundService: BackgroundService,
	private val itemLauncher: ItemLauncher,
) {
	val rowsAdapter = MutableObjectAdapter<Row>(CustomListRowPresenter())
	private val textOnlyPresenter = TextOnlySearchPresenter()

	fun showResults(searchResultGroups: Collection<SearchResultGroup>) {
		rowsAdapter.clear()

		// 1. 將所有分類搜尋結果合併為單一清單並依 ID 去重
		val allItems = searchResultGroups
			.flatMap { it.items }
			.distinctBy { it.id }

		if (allItems.isEmpty()) return

		// 2. 排序：合集（BOX_SET）放最前面，其餘影片類型排在後面
		val sortedItems = allItems.sortedBy { item ->
			if (item.type == BaseItemKind.BOX_SET) 0 else 1
		}

		// 3. 單一純文字垂直清單：改用 ArrayObjectAdapter 徹底鎖定純文字樣式，不被覆寫為圖片卡片
		sortedItems.forEachIndexed { index, baseItem ->
			val header = if (index == 0) {
				HeaderItem("搜尋結果 (${sortedItems.size})")
			} else {
				null
			}
			val rowAdapter = ArrayObjectAdapter(textOnlyPresenter).apply {
				add(BaseItemDtoBaseRowItem(baseItem))
			}
			rowsAdapter.add(ListRow(header, rowAdapter))
		}
	}

	val onItemViewClickedListener = OnItemViewClickedListener { _, item, _, _ ->
		val rowItem = item as? BaseRowItem ?: return@OnItemViewClickedListener
		val dummyAdapter = MutableObjectAdapter<Any>().apply { add(rowItem) }
		itemLauncher.launch(rowItem, dummyAdapter, context)
	}

	val onItemViewSelectedListener = OnItemViewSelectedListener { _, item, _, _ ->
		val baseItem = (item as? BaseRowItem)?.baseItem
		if (baseItem != null) {
			backgroundService.setBackground(baseItem)
		} else {
			backgroundService.clearBackgrounds()
		}
	}

	private class TextOnlySearchPresenter : Presenter() {
		override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
			val density = parent.resources.displayMetrics.density
			val textView = TextView(parent.context).apply {
				layoutParams = ViewGroup.LayoutParams(
					(820 * density).toInt(),
					(44 * density).toInt()
				)
				gravity = Gravity.CENTER_VERTICAL
				setPadding((16 * density).toInt(), 0, (16 * density).toInt(), 0)
				textSize = 18f
				maxLines = 1
				ellipsize = TextUtils.TruncateAt.END
				isFocusable = true
				isFocusableInTouchMode = true
				setTextColor(Color.WHITE)
				setBackgroundColor(Color.parseColor("#33FFFFFF"))
				setOnFocusChangeListener { view, hasFocus ->
					val tv = view as TextView
					if (hasFocus) {
						tv.setBackgroundColor(Color.parseColor("#FF00A4DC"))
						tv.setTextColor(Color.WHITE)
					} else {
						tv.setBackgroundColor(Color.parseColor("#33FFFFFF"))
						tv.setTextColor(Color.WHITE)
					}
				}
			}
			return ViewHolder(textView)
		}

		override fun onBindViewHolder(viewHolder: ViewHolder, item: Any?) {
			val textView = viewHolder.view as TextView
			val rowItem = item as? BaseRowItem
			val baseItem = rowItem?.baseItem
			val rawName = baseItem?.name ?: rowItem?.getFullName(textView.context).orEmpty()

			textView.text = if (baseItem?.type == BaseItemKind.BOX_SET) {
				"[合集] $rawName"
			} else {
				rawName
			}
		}

		override fun onUnbindViewHolder(viewHolder: ViewHolder) {
			(viewHolder.view as TextView).text = null
		}
	}
}
