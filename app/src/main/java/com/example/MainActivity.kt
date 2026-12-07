package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.CountryUiState
import com.example.ui.TvViewModel
import com.example.ui.country.CountryChannelsScreen
import com.example.ui.football.FootballMatchesScreen
import com.example.ui.home.TvHomeScreen
import com.example.ui.player.TvPlayerScreen
import com.example.ui.settings.TvSettingsScreen
import com.example.ui.theme.ArabicTvTheme

private enum class ActiveDestination {
    HOME,
    COUNTRY,
    FOOTBALL,
    SETTINGS,
    PLAYER,
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            ArabicTvTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val tvViewModel: TvViewModel = viewModel()
                    val uiState by tvViewModel.uiState.collectAsStateWithLifecycle()
                    val countryState by tvViewModel.countryState.collectAsStateWithLifecycle()
                    val footballState by tvViewModel.footballState.collectAsStateWithLifecycle()
                    val isSettingsOpen by tvViewModel.isSettingsOpen.collectAsStateWithLifecycle()
                    val isFootballOpen by tvViewModel.isFootballOpen.collectAsStateWithLifecycle()
                    val settings by tvViewModel.settings.collectAsStateWithLifecycle()
                    val playingIndex by tvViewModel.playingChannelIndex.collectAsStateWithLifecycle()
                    val activeChannels = tvViewModel.activePlaybackList()

                    val currentChannel = playingIndex?.let { index ->
                        activeChannels.getOrNull(index)
                    }

                    val destination = when {
                        currentChannel != null && playingIndex != null -> ActiveDestination.PLAYER
                        isSettingsOpen -> ActiveDestination.SETTINGS
                        isFootballOpen -> ActiveDestination.FOOTBALL
                        countryState !is CountryUiState.Idle -> ActiveDestination.COUNTRY
                        else -> ActiveDestination.HOME
                    }

                    AnimatedContent(
                        targetState = destination,
                        transitionSpec = {
                            (fadeIn(tween(280)) + scaleIn(initialScale = 0.97f, animationSpec = tween(280))) togetherWith
                                (fadeOut(tween(200)) + scaleOut(targetScale = 1.02f, animationSpec = tween(200)))
                        },
                        label = "app_navigation_transition",
                    ) { target ->
                        when (target) {
                            ActiveDestination.PLAYER -> {
                                if (currentChannel != null && playingIndex != null) {
                                    TvPlayerScreen(
                                        channel = currentChannel,
                                        channelIndex = playingIndex!!,
                                        totalChannels = activeChannels.size,
                                        streamQuality = settings.streamQuality,
                                        overlayDurationSeconds = settings.overlayDuration.seconds,
                                        onCycleQuality = tvViewModel::cycleStreamQuality,
                                        onNextChannel = tvViewModel::switchToNextChannel,
                                        onPreviousChannel = tvViewModel::switchToPreviousChannel,
                                        onBack = tvViewModel::closePlayer,
                                    )
                                }
                            }

                            ActiveDestination.SETTINGS -> {
                                TvSettingsScreen(
                                    settings = settings,
                                    onChannelSourceSelected = tvViewModel::setChannelSource,
                                    onSaveXtreamConfig = tvViewModel::setXtreamConfig,
                                    onQualitySelected = tvViewModel::setStreamQuality,
                                    onSortOrderSelected = tvViewModel::setSortOrder,
                                    onOverlayDurationSelected = tvViewModel::setOverlayDuration,
                                    onIncludeMenaExtraChanged = tvViewModel::setIncludeMenaExtra,
                                    onBack = tvViewModel::closeSettings,
                                )
                            }

                            ActiveDestination.FOOTBALL -> {
                                FootballMatchesScreen(
                                    state = footballState,
                                    onToggleLiveFilter = tvViewModel::setFootballLiveOnly,
                                    onRefresh = tvViewModel::loadFootballMatches,
                                    onBack = tvViewModel::closeFootballMatches,
                                )
                            }

                            ActiveDestination.COUNTRY -> {
                                CountryChannelsScreen(
                                    state = countryState,
                                    onChannelSelected = { channel ->
                                        tvViewModel.playChannel(channel, fromCountry = true)
                                    },
                                    onCategorySelected = tvViewModel::selectCountryCategory,
                                    onSearchQueryChanged = tvViewModel::updateCountrySearchQuery,
                                    onRefresh = { tvViewModel.loadCountryChannels() },
                                    onBack = tvViewModel::closeCountry,
                                )
                            }

                            ActiveDestination.HOME -> {
                                TvHomeScreen(
                                    uiState = uiState,
                                    arabCountries = tvViewModel.arabCountries,
                                    currentQuality = settings.streamQuality,
                                    currentSource = settings.channelSource,
                                    onChannelSelected = { channel ->
                                        tvViewModel.playChannel(channel, fromCountry = false)
                                    },
                                    onCountrySelected = tvViewModel::openCountry,
                                    onCategorySelected = tvViewModel::selectCategory,
                                    onSearchQueryChanged = tvViewModel::updateSearchQuery,
                                    onOpenFootballMatches = tvViewModel::openFootballMatches,
                                    onOpenSettings = tvViewModel::openSettings,
                                    onRefresh = { tvViewModel.loadChannels() },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
