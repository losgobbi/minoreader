package org.dev.minoreader.ui

import org.dev.minoreader.data.ArticleDetail
import org.dev.minoreader.data.ArticleListItem
import org.dev.minoreader.data.ArticleRepository
import org.dev.minoreader.data.BlacklistRepository
import org.dev.minoreader.data.FeedRepository
import org.dev.minoreader.db.Feed
import org.dev.minoreader.reader.ContentBlock
import org.dev.minoreader.reader.ReaderService
import org.dev.minoreader.rss.FeedService
import org.dev.minoreader.sync.SyncScheduler
import org.dev.minoreader.sync.SyncService
import org.dev.minoreader.sync.SyncSettings
import org.dev.minoreader.sync.SyncStatus
import org.dev.minoreader.util.currentTimeMillis
import org.dev.minoreader.util.sanitizeCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MainViewModel(
    private val feedRepo: FeedRepository,
    private val articleRepo: ArticleRepository,
    private val feedService: FeedService,
    private val readerService: ReaderService,
    private val blacklistRepo: BlacklistRepository,
    private val syncService: SyncService,
    private val syncSettings: SyncSettings,
    private val syncScheduler: SyncScheduler,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    val syncStatus: StateFlow<SyncStatus> = syncService.status

    init {
        // Auto-refresh once on app start, but only if the freshest feed is stale, so simply
        // reopening the app doesn't hammer every server. The manual Refresh button still works.
        scope.launch {
            runCatching { feedRepo.cleanupCategories() } // heal any category polluted with a newline
            val feeds = feedRepo.allFeeds()
            if (feeds.isEmpty()) return@launch
            val newest = feeds.maxOf { it.lastFetchedAt ?: 0L }
            if (currentTimeMillis() - newest >= AUTO_REFRESH_STALE_MS) refresh(announce = false)
        }
    }

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    val categories: StateFlow<List<String>> =
        feedRepo.categories().stateIn(scope, SharingStarted.Eagerly, emptyList())

    val feeds: StateFlow<List<Feed>> =
        feedRepo.feeds().stateIn(scope, SharingStarted.Eagerly, emptyList())

    val blacklist: StateFlow<List<String>> =
        blacklistRepo.terms().stateIn(scope, SharingStarted.Eagerly, emptyList())

    val feed: StateFlow<List<ArticleListItem>> =
        combine(
            _selectedCategory.flatMapLatest { category -> articleRepo.unread(category) },
            blacklistRepo.terms(),
        ) { items, terms -> items.filterNot { it.title.isMuted(terms) } }
            .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val favorites: StateFlow<List<ArticleListItem>> =
        articleRepo.favorites().stateIn(scope, SharingStarted.Eagerly, emptyList())

    val read: StateFlow<List<ArticleListItem>> =
        articleRepo.read().stateIn(scope, SharingStarted.Eagerly, emptyList())

    val readCount: StateFlow<Long> =
        articleRepo.readCount().stateIn(scope, SharingStarted.Eagerly, 0L)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val searchResults: StateFlow<List<ArticleListItem>> =
        combine(
            _searchQuery
                .debounce(250)
                .flatMapLatest { query ->
                    if (query.isBlank()) flowOf(emptyList()) else articleRepo.search(query.trim())
                },
            blacklistRepo.terms(),
        ) { items, terms -> items.filterNot { it.title.isMuted(terms) } }
            .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    fun selectCategory(category: String?) {
        _selectedCategory.value = category
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun markRead(id: Long, read: Boolean = true) {
        scope.launch { articleRepo.setRead(id, read) }
        syncScheduler.onLocalChange()
    }

    fun toggleFavorite(item: ArticleListItem) {
        scope.launch { articleRepo.setFavorite(item.id, !item.isFavorite) }
        syncSettings.favoritesUpdatedAt = currentTimeMillis()
        syncScheduler.onLocalChange()
    }

    fun setFavorite(id: Long, favorite: Boolean) {
        scope.launch { articleRepo.setFavorite(id, favorite) }
        syncSettings.favoritesUpdatedAt = currentTimeMillis()
        syncScheduler.onLocalChange()
    }

    fun addFeed(url: String, category: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return
        scope.launch {
            _status.value = "Adding feed…"
            val result = feedService.addFeedFromUrl(cleanUrl, category.trim().ifBlank { "General" })
            result.onSuccess {
                syncSettings.feedsUpdatedAt = currentTimeMillis()
                syncScheduler.onLocalChange()
            }
            _status.value = result.fold(
                onSuccess = { "Feed added: $it" },
                onFailure = { "Failed to add: ${it.message ?: "unknown"}" },
            )
        }
    }

    fun updateFeed(id: Long, url: String, title: String, category: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return
        scope.launch {
            val result = runCatching {
                feedRepo.updateFeed(
                    id = id,
                    url = cleanUrl,
                    title = title.trim().ifBlank { cleanUrl },
                    category = sanitizeCategory(category),
                )
            }
            result.onSuccess {
                syncSettings.feedsUpdatedAt = currentTimeMillis()
                syncScheduler.onLocalChange()
            }
            _status.value = result.fold(
                onSuccess = { "Feed updated" },
                onFailure = { "Failed to update: ${it.message ?: "unknown"}" },
            )
        }
    }

    fun deleteFeed(id: Long) {
        scope.launch { feedRepo.deleteFeed(id) }
        syncSettings.feedsUpdatedAt = currentTimeMillis()
        syncScheduler.onLocalChange()
    }

    fun addBlacklistTerm(term: String) {
        val t = term.trim()
        if (t.isBlank()) return
        scope.launch { blacklistRepo.add(t) }
        syncSettings.blacklistUpdatedAt = currentTimeMillis()
        syncScheduler.onLocalChange()
    }

    fun removeBlacklistTerm(term: String) {
        scope.launch { blacklistRepo.remove(term) }
        syncSettings.blacklistUpdatedAt = currentTimeMillis()
        syncScheduler.onLocalChange()
    }

    fun refresh(announce: Boolean = true) {
        if (_refreshing.value) return
        scope.launch {
            _refreshing.value = true
            val n = runCatching { feedService.refreshAll() }.getOrElse { 0 }
            _refreshing.value = false
            if (announce) _status.value = "Refreshed $n feed(s)"
            // New articles just arrived; sync so the shared read-set marks the ones read elsewhere.
            syncScheduler.onLocalChange()
        }
    }

    fun clearStatus() {
        _status.value = null
    }

    // ---- Sync ----
    val syncConfigured: Boolean get() = syncService.isConfigured
    val syncOwner: String get() = syncSettings.owner
    val syncRepo: String get() = syncSettings.repo
    val syncToken: String get() = syncSettings.token

    fun saveSyncConfig(owner: String, repo: String, token: String) {
        syncSettings.owner = owner
        syncSettings.repo = repo
        syncSettings.token = token
    }

    fun syncNow() {
        scope.launch { syncService.syncNow() }
    }

    suspend fun loadDetail(id: Long): ArticleDetail? = articleRepo.detail(id)

    /** Loads the article content as blocks (cache → fetch+extract → excerpt). */
    suspend fun loadArticleBlocks(detail: ArticleDetail): List<ContentBlock> = readerService.load(detail)

    private companion object {
        /** Skip the on-open auto-refresh if a feed was fetched within this window. */
        const val AUTO_REFRESH_STALE_MS = 15 * 60 * 1000L
    }
}

/** True if this title contains any muted term (case-insensitive substring). */
private fun String.isMuted(terms: List<String>): Boolean =
    terms.any { it.isNotBlank() && contains(it, ignoreCase = true) }
