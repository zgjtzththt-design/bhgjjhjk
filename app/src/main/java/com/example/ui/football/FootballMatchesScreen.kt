package com.example.ui.football

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SignalWifiOff
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.FilterChip
import androidx.tv.material3.FilterChipDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.FootballLeagueGroup
import com.example.data.model.FootballMatch
import com.example.ui.FootballUiState
import com.example.ui.home.LivePulseDot
import com.example.ui.home.PulsingBroadcastLoader
import com.example.ui.theme.CardBorderDefault
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.DeepNavySurface
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun FootballMatchesScreen(
    state: FootballUiState,
    onToggleLiveFilter: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightBg)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        EmeraldLive.copy(alpha = 0.20f),
                        MidnightBg.copy(alpha = 0.94f),
                        MidnightBg,
                    )
                )
            )
            .safeDrawingPadding()
    ) {
        when (state) {
            is FootballUiState.Loading -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    FootballTopHeader(
                        liveOnly = false,
                        totalMatches = 0,
                        liveCount = 0,
                        showFilters = false,
                        onToggleLiveFilter = {},
                        onRefresh = onRefresh,
                        onBack = onBack,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("football_loading"),
                        contentAlignment = Alignment.Center,
                    ) {
                        PulsingBroadcastLoader(
                            message = stringResource(R.string.loading_matches),
                            accent = EmeraldLive,
                        )
                    }
                }
            }

            is FootballUiState.Error -> {
                val retryFocusRequester = remember { FocusRequester() }
                LaunchedEffect(Unit) {
                    runCatching { retryFocusRequester.requestFocus() }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    FootballTopHeader(
                        liveOnly = false,
                        totalMatches = 0,
                        liveCount = 0,
                        showFilters = false,
                        onToggleLiveFilter = {},
                        onRefresh = onRefresh,
                        onBack = onBack,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            colors = SurfaceDefaults.colors(containerColor = DeepNavySurface.copy(alpha = 0.95f)),
                            shape = RoundedCornerShape(22.dp),
                            border = Border(BorderStroke(1.dp, CardBorderDefault)),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 34.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = if (state.isMissingKey) Icons.Filled.Key else Icons.Filled.SignalWifiOff,
                                    contentDescription = null,
                                    tint = GoldAccent,
                                    modifier = Modifier.size(40.dp),
                                )
                                Text(
                                    text = if (state.isMissingKey) {
                                        stringResource(R.string.missing_apisport_key)
                                    } else {
                                        state.message
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    textAlign = TextAlign.Center,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Button(
                                        onClick = onRefresh,
                                        modifier = Modifier.focusRequester(retryFocusRequester),
                                        colors = ButtonDefaults.colors(
                                            containerColor = EmeraldLive,
                                            contentColor = MidnightBg,
                                            focusedContainerColor = CyanSoft,
                                            focusedContentColor = MidnightBg,
                                        ),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(text = stringResource(R.string.retry))
                                    }
                                    Button(
                                        onClick = onBack,
                                        colors = ButtonDefaults.colors(
                                            containerColor = ElevatedCardSurface,
                                            contentColor = TextPrimary,
                                            focusedContainerColor = CyanGlow,
                                            focusedContentColor = MidnightBg,
                                        ),
                                    ) {
                                        Text(text = stringResource(R.string.back))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            is FootballUiState.Success -> {
                val firstCardFocusRequester = remember { FocusRequester() }
                var requestedInitialFocus by remember { mutableStateOf(false) }

                LaunchedEffect(state.visibleLeagues) {
                    if (!requestedInitialFocus && state.visibleLeagues.isNotEmpty()) {
                        requestedInitialFocus = true
                        runCatching { firstCardFocusRequester.requestFocus() }
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isCompactWidth = maxWidth < 640.dp
                    val horizontalPadding = if (isCompactWidth) 16.dp else 36.dp

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("football_leagues_list"),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        item(key = "football_header") {
                            FootballTopHeader(
                                liveOnly = state.liveOnly,
                                totalMatches = state.totalMatches,
                                liveCount = state.liveCount,
                                showFilters = true,
                                isCompactWidth = isCompactWidth,
                                horizontalPadding = horizontalPadding,
                                onToggleLiveFilter = onToggleLiveFilter,
                                onRefresh = onRefresh,
                                onBack = onBack,
                            )
                        }

                        if (state.visibleLeagues.isEmpty()) {
                            item(key = "football_empty") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 56.dp, horizontal = horizontalPadding),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.SportsSoccer,
                                            contentDescription = null,
                                            tint = TextMuted,
                                            modifier = Modifier.size(44.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.no_live_matches),
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = TextSecondary,
                                        )
                                    }
                                }
                            }
                        } else {
                            itemsIndexed(
                                items = state.visibleLeagues,
                                key = { _, league -> "${league.leagueName}_${league.leagueCountry}" },
                            ) { leagueIndex, league ->
                                LeagueMatchesSection(
                                    league = league,
                                    isFirstLeague = leagueIndex == 0,
                                    isCompactWidth = isCompactWidth,
                                    horizontalPadding = horizontalPadding,
                                    firstCardFocusRequester = firstCardFocusRequester,
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun FootballTopHeader(
    liveOnly: Boolean,
    totalMatches: Int,
    liveCount: Int,
    showFilters: Boolean,
    isCompactWidth: Boolean = false,
    horizontalPadding: Dp = 36.dp,
    onToggleLiveFilter: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("football_back_button"),
                    colors = IconButtonDefaults.colors(
                        containerColor = ElevatedCardSurface,
                        contentColor = TextPrimary,
                        focusedContainerColor = EmeraldLive,
                        focusedContentColor = MidnightBg,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(EmeraldLive.copy(alpha = 0.18f))
                        .border(1.5.dp, EmeraldLive.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.SportsSoccer,
                        contentDescription = null,
                        tint = EmeraldLive,
                        modifier = Modifier.size(28.dp),
                    )
                }

                Column {
                    Text(
                        text = stringResource(R.string.football_matches),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = if (totalMatches > 0) {
                            "$totalMatches مباراة • $liveCount مباشر"
                        } else {
                            stringResource(R.string.football_subtitle)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = EmeraldLive,
                    )
                }
            }

            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("football_refresh_button"),
                colors = IconButtonDefaults.colors(
                    containerColor = ElevatedCardSurface,
                    contentColor = TextPrimary,
                    focusedContainerColor = EmeraldLive,
                    focusedContentColor = MidnightBg,
                ),
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.refresh),
                )
            }
        }

        if (showFilters) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                item(key = "filter_all") {
                    FilterChip(
                        selected = !liveOnly,
                        onClick = { onToggleLiveFilter(false) },
                        colors = FilterChipDefaults.colors(
                            containerColor = DeepNavySurface,
                            contentColor = TextSecondary,
                            focusedContainerColor = EmeraldLive,
                            focusedContentColor = MidnightBg,
                            selectedContainerColor = EmeraldLive.copy(alpha = 0.2f),
                            selectedContentColor = EmeraldLive,
                            focusedSelectedContainerColor = EmeraldLive,
                            focusedSelectedContentColor = MidnightBg,
                        ),
                    ) {
                        Text(text = "${stringResource(R.string.all_matches)} ($totalMatches)")
                    }
                }
                item(key = "filter_live") {
                    FilterChip(
                        selected = liveOnly,
                        onClick = { onToggleLiveFilter(true) },
                        colors = FilterChipDefaults.colors(
                            containerColor = DeepNavySurface,
                            contentColor = TextSecondary,
                            focusedContainerColor = LiveCrimson,
                            focusedContentColor = Color.White,
                            selectedContainerColor = LiveCrimson.copy(alpha = 0.24f),
                            selectedContentColor = Color.White,
                            focusedSelectedContainerColor = LiveCrimson,
                            focusedSelectedContentColor = Color.White,
                        ),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            LivePulseDot(size = 6.dp, color = LiveCrimson)
                            Text(text = "${stringResource(R.string.live_matches_only)} ($liveCount)")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeagueMatchesSection(
    league: FootballLeagueGroup,
    isFirstLeague: Boolean,
    isCompactWidth: Boolean,
    horizontalPadding: Dp,
    firstCardFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(EmeraldLive),
            )
            if (!league.leagueLogoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(league.leagueLogoUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = league.leagueName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = if (league.leagueCountry.isNotBlank()) {
                    "${league.leagueName} • ${league.leagueCountry}"
                } else {
                    league.leagueName
                },
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(
                items = league.matches,
                key = { _, match -> match.id },
            ) { idx, match ->
                val cardMod = if (isFirstLeague && idx == 0) {
                    Modifier.focusRequester(firstCardFocusRequester)
                } else {
                    Modifier
                }
                FootballMatchCard(
                    match = match,
                    cardWidth = if (isCompactWidth) 300.dp else 340.dp,
                    modifier = cardMod.animateItem(),
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun FootballMatchCard(
    match: FootballMatch,
    cardWidth: Dp,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val borderAccent = if (match.isLive) EmeraldLive else CyanGlow

    Card(
        onClick = {},
        modifier = modifier
            .width(cardWidth)
            .onFocusChanged { isFocused = it.isFocused }
            .testTag("match_card_${match.id}"),
        shape = CardDefaults.shape(shape = RoundedCornerShape(18.dp)),
        colors = CardDefaults.colors(
            containerColor = DeepNavySurface.copy(alpha = 0.94f),
            focusedContainerColor = ElevatedCardSurface,
        ),
        scale = CardDefaults.scale(focusedScale = 1.05f),
        border = CardDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                shape = RoundedCornerShape(18.dp),
            ),
            focusedBorder = Border(
                border = BorderStroke(2.5.dp, borderAccent),
                shape = RoundedCornerShape(18.dp),
            ),
        ),
        glow = CardDefaults.glow(
            focusedGlow = Glow(elevationColor = borderAccent.copy(alpha = 0.55f), elevation = 16.dp),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top Status Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (match.isLive) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(LiveCrimson)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        LivePulseDot(size = 6.dp)
                        Text(
                            text = match.elapsedMinutes?.let { "$it'" } ?: stringResource(R.string.live_now),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                } else {
                    val statusLabel = when {
                        match.isHalfTime -> stringResource(R.string.halftime_match)
                        match.isFinished -> stringResource(R.string.finished_match)
                        else -> match.statusShort
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (match.isHalfTime) GoldAccent else TextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(ElevatedCardSurface)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }

                Text(
                    text = match.statusLong,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Teams & Score Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TeamBadgeColumn(
                    name = match.homeTeamName,
                    logoUrl = match.homeTeamLogoUrl,
                    modifier = Modifier.weight(1f),
                )

                Column(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val scoreText = if (match.homeScore != null && match.awayScore != null) {
                        "${match.homeScore}  -  ${match.awayScore}"
                    } else {
                        "VS"
                    }
                    Text(
                        text = scoreText,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (match.isLive) EmeraldLive else TextPrimary,
                    )
                }

                TeamBadgeColumn(
                    name = match.awayTeamName,
                    logoUrl = match.awayTeamLogoUrl,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TeamBadgeColumn(
    name: String,
    logoUrl: String?,
    modifier: Modifier = Modifier,
) {
    var logoFailed by remember(logoUrl) { mutableStateOf(false) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(Color(0xFF1F2F4E))
                .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (!logoUrl.isNullOrBlank() && !logoFailed) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(logoUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    onError = { logoFailed = true },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = CyanSoft,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Text(
            text = name,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
