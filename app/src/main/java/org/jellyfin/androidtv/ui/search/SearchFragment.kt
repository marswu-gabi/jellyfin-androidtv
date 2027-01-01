package org.jellyfin.androidtv.ui.search

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import org.jellyfin.androidtv.data.service.BackgroundService
import org.jellyfin.androidtv.ui.itemhandling.BaseItemDtoBaseRowItem
import org.jellyfin.androidtv.ui.itemhandling.ItemLauncher
import org.jellyfin.androidtv.ui.presentation.MutableObjectAdapter
import org.jellyfin.androidtv.ui.search.composable.SearchTextInput
import org.jellyfin.androidtv.ui.search.composable.SearchVoiceInput
import org.jellyfin.androidtv.ui.shared.toolbar.MainToolbar
import org.jellyfin.androidtv.ui.shared.toolbar.MainToolbarActiveButton
import org.jellyfin.androidtv.util.speech.rememberSpeechRecognizerAvailability
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

class SearchFragment : Fragment() {
	companion object {
		const val EXTRA_QUERY = "query"
	}

	override fun onCreateView(
		inflater: LayoutInflater,
		container: ViewGroup?,
		savedInstanceState: Bundle?
	) = content {
		val context = LocalContext.current
		val viewModel = koinViewModel<SearchViewModel>()
		val backgroundService = koinInject<BackgroundService>()
		val itemLauncher = koinInject<ItemLauncher>()

		var query by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
		val textInputFocusRequester = remember { FocusRequester() }
		val resultFocusRequester = remember { FocusRequester() }
		val speechRecognizerAvailability = rememberSpeechRecognizerAvailability()

		val searchResultGroups by viewModel.searchResultsFlow.collectAsState()

		// 合併所有分類搜尋結果、去重，並將合集（BOX_SET）置頂
		val sortedItems = remember(searchResultGroups) {
			searchResultGroups
				.flatMap { it.items }
				.distinctBy { it.id }
				.sortedBy { item -> if (item.type == BaseItemKind.BOX_SET) 0 else 1 }
		}

		LaunchedEffect(Unit) {
			val extraQuery = arguments?.getString(EXTRA_QUERY)
			if (!extraQuery.isNullOrBlank()) {
				query = query.copy(text = extraQuery)
				viewModel.searchImmediately(extraQuery)
				resultFocusRequester.requestFocus()
			} else {
				textInputFocusRequester.requestFocus()
			}
		}

		Column(modifier = Modifier.fillMaxSize()) {
			MainToolbar(MainToolbarActiveButton.Search)

			Row(
				horizontalArrangement = Arrangement.spacedBy(12.dp),
				verticalAlignment = Alignment.CenterVertically,
				modifier = Modifier
					.focusRestorer()
					.focusGroup()
					.padding(horizontal = 48.dp)
			) {
				if (speechRecognizerAvailability) {
					SearchVoiceInput(
						onQueryChange = { query = query.copy(text = it) },
						onQuerySubmit = {
							viewModel.searchImmediately(query.text)
							resultFocusRequester.requestFocus()
						}
					)
				}

				SearchTextInput(
					query = query.text,
					onQueryChange = {
						query = query.copy(text = it)
						viewModel.searchDebounced(query.text)
					},
					onQuerySubmit = {
						viewModel.searchImmediately(query.text)
						resultFocusRequester.requestFocus()
					},
					modifier = Modifier
						.weight(1f)
						.focusRequester(textInputFocusRequester),
				)
			}

			if (sortedItems.isNotEmpty()) {
				BasicText(
					text = "搜尋結果 (${sortedItems.size})",
					style = TextStyle(
						color = Color.White,
						fontSize = 16.sp,
						fontWeight = FontWeight.Bold,
					),
					modifier = Modifier.padding(start = 48.dp, top = 16.dp, bottom = 8.dp)
				)

				LazyColumn(
					contentPadding = PaddingValues(horizontal = 48.dp, vertical = 8.dp),
					verticalArrangement = Arrangement.spacedBy(8.dp),
					modifier = Modifier
						.fillMaxSize()
						.focusRequester(resultFocusRequester)
				) {
					items(sortedItems, key = { it.id }) { item ->
						SearchTextListItem(
							item = item,
							onFocused = { backgroundService.setBackground(item) },
							onClick = {
								val rowItem = BaseItemDtoBaseRowItem(item)
								val dummyAdapter = MutableObjectAdapter<Any>().apply { add(rowItem) }
								itemLauncher.launch(rowItem, dummyAdapter, context)
							}
						)
					}
				}
			}
		}
	}
}

@Composable
private fun SearchTextListItem(
	item: BaseItemDto,
	onFocused: () -> Unit,
	onClick: () -> Unit,
) {
	var isFocused by remember { mutableStateOf(false) }
	val isBoxSet = item.type == BaseItemKind.BOX_SET
	val displayTitle = if (isBoxSet) {
		"[合集] ${item.name.orEmpty()}"
	} else {
		item.name.orEmpty()
	}

	Box(
		contentAlignment = Alignment.CenterStart,
		modifier = Modifier
			.fillMaxWidth()
			.clip(RoundedCornerShape(8.dp))
			.background(
				if (isFocused) Color(0xFF00A4DC) else Color(0x26FFFFFF)
			)
			.onFocusChanged { focusState ->
				isFocused = focusState.isFocused
				if (focusState.isFocused) {
					onFocused()
				}
			}
			.clickable { onClick() }
			.padding(horizontal = 20.dp, vertical = 12.dp)
	) {
		BasicText(
			text = displayTitle,
			style = TextStyle(
				color = Color.White,
				fontSize = 18.sp,
				fontWeight = if (isBoxSet) FontWeight.Bold else FontWeight.Normal,
			),
			maxLines = 1,
			overflow = TextOverflow.Ellipsis
		)
	}
}
