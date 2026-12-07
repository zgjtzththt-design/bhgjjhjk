package com.example.ui.country

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SignalWifiOff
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.FilterChip
import androidx.tv.material3.FilterChipDefaults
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
import com.example.data.model.ArabCountry
import com.example.data.model.TunisiaChannelSpec
import com.example.data.model.TvChannel
import com.example.ui.CountryUiState
import com.example.ui.home.ChannelCategoryRow
import com.example.ui.home.PulsingBroadcastLoader
import com.example.ui.home.SearchPill
import com.example.ui.theme.CardBorderDefault
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.DeepNavySurface
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CountryChannelsScreen(
    state: CountryUiState,
    onChannelSelected: (TvChannel) -> Unit,
    onCategorySelected: (String?) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val country = when (state) {
        is CountryUiState.Loading -> state.country
        is CountryUiState.Success -> state.country
        is CountryUiState.Error -> state.country
        CountryUiState.Idle -> return
    }

    val countryAccent by animateColorAsState(
        targetValue = Color(country.accentHex),
        animationSpec = tween(500),
        label = "country_accent",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightBg)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        countryAccent.copy(alpha = 0.22f),
                        MidnightBg.copy(alpha = 0.94f),
                        MidnightBg,
                    )
                )
            )
            .safeDrawingPadding()
    ) {
        when (state) {
            is CountryUiState.Loading -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    CountryTopHeader(
                        country = country,
                        accent = countryAccent,
                        totalChannels = 0,
                        searchQuery = "",
                        showSearch = false,
                        onSearchQueryChanged = {},
                        onRefresh = onRefresh,
                        onBack = onBack,
                    )
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        PulsingBroadcastLoader(
                            message = stringResource(R.string.loading_country_channels, country.nameAr),
                            accent = countryAccent,
                        )
                    }
                }
            }

            is CountryUiState.Error -> {
                val retryFocusRequester = remember { FocusRequester() }
                LaunchedEffect(country.code) {
                    runCatching { retryFocusRequester.requestFocus() }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    CountryTopHeader(
                        country = country,
                        accent = countryAccent,
                        totalChannels = 0,
                        searchQuery = "",
                        showSearch = false,
                        onSearchQueryChanged = {},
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
                            colors = SurfaceDefaults.colors(containerColor = DeepNavySurface.copy(alpha = 0.94f)),
                            shape = RoundedCornerShape(22.dp),
                            border = Border(BorderStroke(1.dp, CardBorderDefault)),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 36.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SignalWifiOff,
                                    contentDescription = null,
                                    tint = GoldAccent,
                                    modifier = Modifier.size(40.dp),
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = TextPrimary,
                                    textAlign = TextAlign.Center,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Button(
                                        onClick = onRefresh,
                                        modifier = Modifier.focusRequester(retryFocusRequester),
                                        colors = ButtonDefaults.colors(
                                            containerColor = countryAccent,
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

            is CountryUiState.Success -> {
                var focusedChannel by remember(state.flatChannels) {
                    mutableStateOf(state.flatChannels.firstOrNull())
                }
                val firstCardFocusRequester = remember { FocusRequester() }
                var requestedInitialFocus by remember(state.country.code) { mutableStateOf(false) }

                LaunchedEffect(state.visibleCategories) {
                    if (!requestedInitialFocus && state.visibleCategories.isNotEmpty()) {
                        requestedInitialFocus = true
                        runCatching { firstCardFocusRequester.requestFocus() }
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isCompactWidth = maxWidth < 640.dp
                    val horizontalPadding = if (isCompactWidth) 16.dp else 36.dp
                    val cardWidth = if (isCompactWidth) 162.dp else 204.dp
                    val cardHeight = if (isCompactWidth) 118.dp else 138.dp

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("country_channel_list_${country.code}"),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        item(key = "country_header") {
                            CountryTopHeader(
                                country = country,
                                accent = countryAccent,
                                totalChannels = state.flatChannels.size,
                                searchQuery = state.searchQuery,
                                showSearch = true,
                                isCompactWidth = isCompactWidth,
                                horizontalPadding = horizontalPadding,
                                onSearchQueryChanged = onSearchQueryChanged,
                                onRefresh = onRefresh,
                                onBack = onBack,
                            )
                        }

                        if (focusedChannel != null) {
                            item(key = "country_spotlight") {
                                Surface(
                                    colors = SurfaceDefaults.colors(
                                        containerColor = DeepNavySurface.copy(alpha = 0.78f)
                                    ),
                                    shape = RoundedCornerShape(18.dp),
                                    border = Border(BorderStroke(1.dp, countryAccent.copy(alpha = 0.4f))),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = horizontalPadding),
                                ) {
                                    AnimatedContent(
                                        targetState = focusedChannel!!,
                                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                                        label = "country_focused_channel",
                                    ) { channel ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 20.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = channel.name,
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    color = TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = channel.descriptionAr ?: stringResource(R.string.press_ok_to_watch),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = countryAccent,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Button(
                                                onClick = { onChannelSelected(channel) },
                                                colors = ButtonDefaults.colors(
                                                    containerColor = countryAccent,
                                                    contentColor = MidnightBg,
                                                    focusedContainerColor = CyanSoft,
                                                    focusedContentColor = MidnightBg,
                                                ),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.PlayArrow,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(text = stringResource(R.string.watch_now))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "country_filters") {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                item(key = "all") {
                                    FilterChip(
                                        selected = state.selectedCategoryTitle == null,
                                        onClick = { onCategorySelected(null) },
                                        colors = FilterChipDefaults.colors(
                                            containerColor = DeepNavySurface.copy(alpha = 0.85f),
                                            contentColor = TextSecondary,
                                            focusedContainerColor = countryAccent,
                                            focusedContentColor = MidnightBg,
                                            selectedContainerColor = countryAccent.copy(alpha = 0.2f),
                                            selectedContentColor = countryAccent,
                                            focusedSelectedContainerColor = countryAccent,
                                            focusedSelectedContentColor = MidnightBg,
                                        ),
                                    ) {
                                        Text(text = stringResource(R.string.all_categories))
                                    }
                                }
                                itemsIndexed(
                                    items = state.allCategories,
                                    key = { _, cat -> "country_chip_${cat.title}" },
                                ) { _, category ->
                                    val isSelected = state.selectedCategoryTitle == category.title
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            onCategorySelected(if (isSelected) null else category.title)
                                        },
                                        colors = FilterChipDefaults.colors(
                                            containerColor = DeepNavySurface.copy(alpha = 0.85f),
                                            contentColor = TextSecondary,
                                            focusedContainerColor = countryAccent,
                                            focusedContentColor = MidnightBg,
                                            selectedContainerColor = countryAccent.copy(alpha = 0.2f),
                                            selectedContentColor = countryAccent,
                                            focusedSelectedContainerColor = countryAccent,
                                            focusedSelectedContentColor = MidnightBg,
                                        ),
                                    ) {
                                        Text(text = "${category.displayTitle} (${category.channels.size})")
                                    }
                                }
                            }
                        }

                        if (state.visibleCategories.isEmpty()) {
                            item(key = "country_empty") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 48.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.no_channels_found),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = TextSecondary,
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(
                                items = state.visibleCategories,
                                key = { _, cat -> "country_cat_${cat.title}" },
                            ) { catIndex, category ->
                                ChannelCategoryRow(
                                    category = category,
                                    isFirstRow = catIndex == 0,
                                    horizontalPadding = horizontalPadding,
                                    cardWidth = cardWidth,
                                    cardHeight = cardHeight,
                                    firstCardFocusRequester = firstCardFocusRequester,
                                    onChannelFocused = { focusedChannel = it },
                                    onChannelSelected = onChannelSelected,
                                )
                            }

                            if (state.unavailableCuratedChannels.isNotEmpty()) {
                                item(key = "country_unavailable_catalog") {
                                    TunisiaUnavailableCatalogSection(
                                        specs = state.unavailableCuratedChannels,
                                        accent = countryAccent,
                                        horizontalPadding = horizontalPadding,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            CountryUiState.Idle -> Unit
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun CountryTopHeader(
    country: ArabCountry,
    accent: Color,
    totalChannels: Int,
    searchQuery: String,
    showSearch: Boolean,
    isCompactWidth: Boolean = false,
    horizontalPadding: androidx.compose.ui.unit.Dp = 36.dp,
    onSearchQueryChanged: (String) -> Unit,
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
                        .testTag("country_back_button"),
                    colors = IconButtonDefaults.colors(
                        containerColor = ElevatedCardSurface,
                        contentColor = TextPrimary,
                        focusedContainerColor = accent,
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
                        .size(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ElevatedCardSurface)
                        .border(1.5.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = country.flagEmoji,
                        fontSize = 30.sp,
                    )
                }

                Column {
                    Text(
                        text = "قنوات ${country.nameAr}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                    )
                    if (totalChannels > 0) {
                        Text(
                            text = stringResource(R.string.channels_count, totalChannels),
                            style = MaterialTheme.typography.bodyMedium,
                            color = accent,
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (showSearch && !isCompactWidth) {
                    SearchPill(
                        query = searchQuery,
                        onQueryChanged = onSearchQueryChanged,
                        modifier = Modifier.width(240.dp),
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(48.dp),
                    colors = IconButtonDefaults.colors(
                        containerColor = ElevatedCardSurface,
                        contentColor = TextPrimary,
                        focusedContainerColor = accent,
                        focusedContentColor = MidnightBg,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.refresh),
                    )
                }
            }
        }

        if (showSearch && isCompactWidth) {
            SearchPill(
                query = searchQuery,
                onQueryChanged = onSearchQueryChanged,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TunisiaUnavailableCatalogSection(
    specs: List<TunisiaChannelSpec>,
    accent: Color,
    horizontalPadding: androidx.compose.ui.unit.Dp,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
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
                    .background(TextMuted),
            )
            Text(
                text = stringResource(R.string.tunisia_unavailable_section),
                style = MaterialTheme.typography.titleMedium,
                color = TextSecondary,
            )
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tunisia_unavailable_row"),
            contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(
                items = specs,
                key = { _, spec -> "unavailable_${spec.tvgIdPrefix}" },
            ) { _, spec ->
                Surface(
                    colors = SurfaceDefaults.colors(containerColor = DeepNavySurface.copy(alpha = 0.72f)),
                    shape = RoundedCornerShape(16.dp),
                    border = Border(BorderStroke(1.dp, CardBorderDefault)),
                    modifier = Modifier.width(248.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF1A2844))
                                    .padding(6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(spec.officialLogoUrl)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = spec.arabicName,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${spec.rank}. ${spec.arabicName}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = spec.englishName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = accent.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Text(
                            text = spec.descriptionAr,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )

                        Text(
                            text = stringResource(R.string.stream_unavailable_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldAccent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(GoldAccent.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }
}
