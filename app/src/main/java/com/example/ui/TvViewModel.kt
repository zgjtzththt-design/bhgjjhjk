package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ArabCountriesCatalog
import com.example.data.model.ArabCountry
import com.example.data.model.ChannelCategory
import com.example.data.model.FootballLeagueGroup
import com.example.data.model.FootballMatch
import com.example.data.model.TunisiaChannelSpec
import com.example.data.model.TunisiaChannelsCatalog
import com.example.data.model.TvChannel
import com.example.data.parser.FootballMatchesParser
import com.example.data.parser.M3uParser
import com.example.data.repository.ChannelRepository
import com.example.data.repository.FootballRepository
import com.example.data.repository.MissingApiSportKeyException
import com.example.data.settings.AppSettings
import com.example.data.settings.ChannelSortOrder
import com.example.data.settings.ChannelSource
import com.example.data.settings.OverlayDuration
import com.example.data.settings.SettingsRepository
import com.example.data.settings.StreamQuality
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface TvUiState {
    data object Loading : TvUiState
    data class Success(
        val allCategories: List<ChannelCategory>,
        val visibleCategories: List<ChannelCategory>,
        val flatChannels: List<TvChannel>,
        val selectedCategoryTitle: String? = null,
        val searchQuery: String = "",
    ) : TvUiState
    data class Error(val message: String) : TvUiState
}

sealed interface CountryUiState {
    data object Idle : CountryUiState
    data class Loading(val country: ArabCountry) : CountryUiState
    data class Success(
        val country: ArabCountry,
        val allCategories: List<ChannelCategory>,
        val visibleCategories: List<ChannelCategory>,
        val flatChannels: List<TvChannel>,
        val selectedCategoryTitle: String? = null,
        val searchQuery: String = "",
        val unavailableCuratedChannels: List<TunisiaChannelSpec> = emptyList(),
    ) : CountryUiState
    data class Error(val country: ArabCountry, val message: String) : CountryUiState
}

sealed interface FootballUiState {
    data object Loading : FootballUiState
    data class Success(
        val allLeagues: List<FootballLeagueGroup>,
        val visibleLeagues: List<FootballLeagueGroup>,
        val totalMatches: Int,
        val liveCount: Int,
        val liveOnly: Boolean = false,
    ) : FootballUiState
    data class Error(val message: String, val isMissingKey: Boolean = false) : FootballUiState
}

class TvViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ChannelRepository()
    private val footballRepository = FootballRepository()
    private val settingsRepository = SettingsRepository(application.applicationContext)

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val arabCountries: List<ArabCountry> = ArabCountriesCatalog.countries

    private val _uiState = MutableStateFlow<TvUiState>(TvUiState.Loading)
    val uiState: StateFlow<TvUiState> = _uiState.asStateFlow()

    private val _countryState = MutableStateFlow<CountryUiState>(CountryUiState.Idle)
    val countryState: StateFlow<CountryUiState> = _countryState.asStateFlow()

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private val _isFootballOpen = MutableStateFlow(false)
    val isFootballOpen: StateFlow<Boolean> = _isFootballOpen.asStateFlow()

    private val _footballState = MutableStateFlow<FootballUiState>(FootballUiState.Loading)
    val footballState: StateFlow<FootballUiState> = _footballState.asStateFlow()

    private var rawFootballMatches: List<FootballMatch> = emptyList()
    private var footballLiveOnly: Boolean = false

    private val _playingChannelIndex = MutableStateFlow<Int?>(null)
    val playingChannelIndex: StateFlow<Int?> = _playingChannelIndex.asStateFlow()

    private var rawHomeChannels: List<TvChannel> = emptyList()
    private var cachedHomeCategories: List<ChannelCategory> = emptyList()
    private var selectedCategory: String? = null
    private var searchQuery: String = ""

    private var activeCountry: ArabCountry? = null
    private var rawCountryChannels: List<TvChannel> = emptyList()
    private var cachedCountryCategories: List<ChannelCategory> = emptyList()
    private var countrySelectedCategory: String? = null
    private var countrySearchQuery: String = ""

    private var playbackFromCountry: Boolean = false

    init {
        viewModelScope.launch {
            val initialSettings = settingsRepository.settingsFlow.first()
            loadChannels(appSettings = initialSettings)
        }
    }

    fun loadChannels(
        appSettings: AppSettings = settings.value,
    ) {
        viewModelScope.launch {
            _uiState.value = TvUiState.Loading
            repository.fetchArabicChannels(settings = appSettings)
                .onSuccess { channels ->
                    rawHomeChannels = channels
                    cachedHomeCategories = M3uParser.groupByCategory(channels, sortOrder = appSettings.sortOrder)
                    selectedCategory = null
                    searchQuery = ""
                    publishHomeState()
                }
                .onFailure { error ->
                    _uiState.value = TvUiState.Error(
                        message = error.localizedMessage ?: "تعذر الاتصال بالخادم"
                    )
                }
        }
    }

    fun selectCategory(categoryTitle: String?) {
        selectedCategory = categoryTitle
        publishHomeState()
    }

    fun updateSearchQuery(query: String) {
        searchQuery = query
        publishHomeState()
    }

    fun openCountry(country: ArabCountry) {
        activeCountry = country
        countrySelectedCategory = null
        countrySearchQuery = ""
        loadCountryChannels(country)
    }

    fun loadCountryChannels(
        country: ArabCountry? = activeCountry,
        appSettings: AppSettings = settings.value,
    ) {
        val targetCountry = country ?: return
        viewModelScope.launch {
            _countryState.value = CountryUiState.Loading(targetCountry)
            repository.fetchCountryChannels(targetCountry, settings = appSettings)
                .onSuccess { channels ->
                    rawCountryChannels = channels
                    cachedCountryCategories = M3uParser.groupByCategory(
                        channels = channels,
                        sortOrder = appSettings.sortOrder,
                    )
                    publishCountryState(targetCountry)
                }
                .onFailure { error ->
                    _countryState.value = CountryUiState.Error(
                        country = targetCountry,
                        message = error.localizedMessage ?: "تعذر تحميل قنوات الدولة"
                    )
                }
        }
    }

    fun selectCountryCategory(categoryTitle: String?) {
        val country = activeCountry ?: return
        countrySelectedCategory = categoryTitle
        publishCountryState(country)
    }

    fun updateCountrySearchQuery(query: String) {
        val country = activeCountry ?: return
        countrySearchQuery = query
        publishCountryState(country)
    }

    fun closeCountry() {
        activeCountry = null
        rawCountryChannels = emptyList()
        cachedCountryCategories = emptyList()
        _countryState.value = CountryUiState.Idle
    }

    fun openSettings() {
        _isSettingsOpen.value = true
    }

    fun closeSettings() {
        _isSettingsOpen.value = false
    }

    fun openFootballMatches() {
        _isFootballOpen.value = true
        loadFootballMatches()
    }

    fun closeFootballMatches() {
        _isFootballOpen.value = false
    }

    fun loadFootballMatches() {
        viewModelScope.launch {
            _footballState.value = FootballUiState.Loading
            footballRepository.fetchLiveMatches()
                .onSuccess { matches ->
                    rawFootballMatches = matches
                    publishFootballState()
                }
                .onFailure { error ->
                    _footballState.value = FootballUiState.Error(
                        message = error.localizedMessage ?: "تعذر تحميل المباريات المباشرة",
                        isMissingKey = error is MissingApiSportKeyException,
                    )
                }
        }
    }

    fun setFootballLiveOnly(liveOnly: Boolean) {
        footballLiveOnly = liveOnly
        publishFootballState()
    }

    private fun publishFootballState() {
        val allLeagues = FootballMatchesParser.groupByLeague(rawFootballMatches)
        val filteredMatches = if (footballLiveOnly) {
            rawFootballMatches.filter { it.isLive }
        } else {
            rawFootballMatches
        }
        val visibleLeagues = FootballMatchesParser.groupByLeague(filteredMatches)
        _footballState.value = FootballUiState.Success(
            allLeagues = allLeagues,
            visibleLeagues = visibleLeagues,
            totalMatches = rawFootballMatches.size,
            liveCount = rawFootballMatches.count { it.isLive },
            liveOnly = footballLiveOnly,
        )
    }

    fun setChannelSource(source: ChannelSource) {
        viewModelScope.launch {
            settingsRepository.setChannelSource(source)
            val updated = settings.value.copy(channelSource = source)
            loadChannels(appSettings = updated)
            activeCountry?.let { loadCountryChannels(country = it, appSettings = updated) }
        }
    }

    fun setXtreamConfig(serverUrl: String, username: String, password: String) {
        viewModelScope.launch {
            settingsRepository.setXtreamConfig(serverUrl, username, password)
            settingsRepository.setChannelSource(ChannelSource.XTREAM)
            repository.invalidateXtreamCache()
            val updated = settings.value.copy(
                channelSource = ChannelSource.XTREAM,
                xtreamServerUrl = serverUrl.trim().trimEnd('/'),
                xtreamUsername = username.trim(),
                xtreamPassword = password.trim(),
            )
            loadChannels(appSettings = updated)
            activeCountry?.let { loadCountryChannels(country = it, appSettings = updated) }
        }
    }

    fun setStreamQuality(quality: StreamQuality) {
        viewModelScope.launch {
            settingsRepository.setStreamQuality(quality)
        }
    }

    fun cycleStreamQuality() {
        setStreamQuality(settings.value.streamQuality.next())
    }

    fun setSortOrder(order: ChannelSortOrder) {
        viewModelScope.launch {
            settingsRepository.setSortOrder(order)
            if (rawHomeChannels.isNotEmpty()) {
                cachedHomeCategories = M3uParser.groupByCategory(rawHomeChannels, sortOrder = order)
                publishHomeState()
            }
            val country = activeCountry
            if (country != null && rawCountryChannels.isNotEmpty()) {
                cachedCountryCategories = M3uParser.groupByCategory(rawCountryChannels, sortOrder = order)
                publishCountryState(country)
            }
        }
    }

    fun setOverlayDuration(duration: OverlayDuration) {
        viewModelScope.launch {
            settingsRepository.setOverlayDuration(duration)
        }
    }

    fun setIncludeMenaExtra(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setIncludeMenaExtra(enabled)
            val updated = settings.value.copy(includeMenaExtra = enabled)
            if (updated.channelSource == ChannelSource.IPTV_ORG) {
                loadChannels(appSettings = updated)
            }
        }
    }

    fun playChannel(channel: TvChannel, fromCountry: Boolean = false) {
        playbackFromCountry = fromCountry
        val list = activePlaybackList()
        val index = list.indexOfFirst { it.id == channel.id }
        _playingChannelIndex.value = if (index >= 0) index else 0
    }

    fun switchToNextChannel() {
        val list = activePlaybackList()
        if (list.isEmpty()) return
        val current = _playingChannelIndex.value ?: 0
        _playingChannelIndex.value = (current + 1) % list.size
    }

    fun switchToPreviousChannel() {
        val list = activePlaybackList()
        if (list.isEmpty()) return
        val current = _playingChannelIndex.value ?: 0
        _playingChannelIndex.value = if (current - 1 < 0) list.lastIndex else current - 1
    }

    fun closePlayer() {
        _playingChannelIndex.value = null
    }

    fun activePlaybackList(): List<TvChannel> {
        if (playbackFromCountry) {
            val cState = _countryState.value
            if (cState is CountryUiState.Success && cState.flatChannels.isNotEmpty()) {
                return cState.flatChannels
            }
        }
        val hState = _uiState.value
        return if (hState is TvUiState.Success && hState.flatChannels.isNotEmpty()) {
            hState.flatChannels
        } else {
            rawHomeChannels
        }
    }

    private fun publishHomeState() {
        val filtered = filterCategories(cachedHomeCategories, selectedCategory, searchQuery)
        _uiState.value = TvUiState.Success(
            allCategories = cachedHomeCategories,
            visibleCategories = filtered,
            flatChannels = filtered.flatMap { it.channels },
            selectedCategoryTitle = selectedCategory,
            searchQuery = searchQuery,
        )
    }

    private fun publishCountryState(country: ArabCountry) {
        val filtered = filterCategories(cachedCountryCategories, countrySelectedCategory, countrySearchQuery)
        val unavailable = if (country.code.equals("tn", ignoreCase = true) && countrySearchQuery.isBlank()) {
            TunisiaChannelsCatalog.unavailableChannels(rawCountryChannels)
        } else {
            emptyList()
        }
        _countryState.value = CountryUiState.Success(
            country = country,
            allCategories = cachedCountryCategories,
            visibleCategories = filtered,
            flatChannels = filtered.flatMap { it.channels },
            selectedCategoryTitle = countrySelectedCategory,
            searchQuery = countrySearchQuery,
            unavailableCuratedChannels = unavailable,
        )
    }

    private fun filterCategories(
        categories: List<ChannelCategory>,
        categoryFilter: String?,
        rawQuery: String,
    ): List<ChannelCategory> {
        val query = rawQuery.trim()
        return categories
            .filter { categoryFilter == null || it.title == categoryFilter }
            .mapNotNull { category ->
                val matching = if (query.isEmpty()) {
                    category.channels
                } else {
                    category.channels.filter {
                        it.name.contains(query, ignoreCase = true) ||
                            category.displayTitle.contains(query, ignoreCase = true)
                    }
                }
                if (matching.isEmpty()) null else category.copy(channels = matching)
            }
    }
}
