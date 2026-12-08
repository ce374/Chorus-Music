package app.slashw.music.viewmodels

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.YTItem
import com.music.innertube.models.filterExplicit
import app.slashw.music.constants.HideExplicitKey
import app.slashw.music.models.ItemsPage
import app.slashw.music.utils.dataStore
import app.slashw.music.utils.get
import app.slashw.music.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.net.URLDecoder
import javax.inject.Inject

/** Search type filter: only results of the selected type are returned. */
enum class SearchTab {
    SONGS,
    ALBUMS,
    ARTISTS,
    PLAYLISTS,
}

@HiltViewModel
class OnlineSearchViewModel
@Inject
constructor(
    @ApplicationContext val context: Context,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    val query = runCatching {
        val raw = savedStateHandle.get<String>("query").orEmpty()
        URLDecoder.decode(raw, "UTF-8")
    }.getOrDefault(savedStateHandle.get<String>("query").orEmpty())

    val tab = MutableStateFlow(SearchTab.SONGS)
    val viewStateMap = mutableStateMapOf<String, ItemsPage?>()

    // separate continuations for the merged Playlists tab
    private var featuredContinuation: String? = null
    private var communityContinuation: String? = null

    init {
        viewModelScope.launch {
            tab.collect { t -> load(t) }
        }
    }

    private fun filterFor(tab: SearchTab): YouTube.SearchFilter? = when (tab) {
        SearchTab.SONGS -> YouTube.SearchFilter.FILTER_SONG
        SearchTab.ALBUMS -> YouTube.SearchFilter.FILTER_ALBUM
        SearchTab.ARTISTS -> YouTube.SearchFilter.FILTER_ARTIST
        SearchTab.PLAYLISTS -> null // handled separately
    }

    private fun load(tab: SearchTab) {
        viewModelScope.launch {
            if (viewStateMap[tab.name] != null) return@launch
            val hideExplicit = context.dataStore.get(HideExplicitKey, false)
            if (tab == SearchTab.PLAYLISTS) {
                loadPlaylistsMerged(hideExplicit)
                return@launch
            }
            val filter = filterFor(tab) ?: return@launch
            YouTube
                .search(query, filter)
                .onSuccess { result ->
                    viewStateMap[tab.name] = ItemsPage(
                        result.items
                            .distinctBy { it.id }
                            .filterExplicit(hideExplicit),
                        result.continuation,
                    )
                }.onFailure {
                    reportException(it)
                }
        }
    }

    private suspend fun loadPlaylistsMerged(hideExplicit: Boolean) {
        val featured = YouTube.search(query, YouTube.SearchFilter.FILTER_FEATURED_PLAYLIST)
        val community = YouTube.search(query, YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST)
        val items = ArrayList<YTItem>()
        var cont: String? = null
        featured.onSuccess { result ->
            items += result.items
            featuredContinuation = result.continuation
            cont = result.continuation
        }.onFailure { reportException(it) }
        community.onSuccess { result ->
            items += result.items
            communityContinuation = result.continuation
            if (cont == null) cont = result.continuation
        }.onFailure { reportException(it) }
        viewStateMap[SearchTab.PLAYLISTS.name] = ItemsPage(
            items.distinctBy { it.id }.filterExplicit(hideExplicit),
            cont,
        )
    }

    fun loadMore() {
        val currentTab = tab.value
        viewModelScope.launch {
            if (currentTab == SearchTab.PLAYLISTS) {
                loadMorePlaylists()
                return@launch
            }
            val viewState = viewStateMap[currentTab.name] ?: return@launch
            val continuation = viewState.continuation ?: return@launch
            val searchResult =
                YouTube.searchContinuation(continuation).getOrNull() ?: return@launch
            val hideExplicit = context.dataStore.get(HideExplicitKey, false)
            val newItems = searchResult.items.filterExplicit(hideExplicit)
            viewStateMap[currentTab.name] = ItemsPage(
                (viewState.items + newItems).distinctBy { it.id },
                searchResult.continuation,
            )
        }
    }

    private suspend fun loadMorePlaylists() {
        val viewState = viewStateMap[SearchTab.PLAYLISTS.name] ?: return
        val cont = featuredContinuation ?: communityContinuation
        if (cont == null) return
        val searchResult = YouTube.searchContinuation(cont).getOrNull() ?: return
        if (cont == featuredContinuation) {
            featuredContinuation = searchResult.continuation
        } else {
            communityContinuation = searchResult.continuation
        }
        val hideExplicit = context.dataStore.get(HideExplicitKey, false)
        viewStateMap[SearchTab.PLAYLISTS.name] = ItemsPage(
            (viewState.items + searchResult.items).distinctBy { it.id }
                .filterExplicit(hideExplicit),
            featuredContinuation ?: communityContinuation,
        )
    }
}
