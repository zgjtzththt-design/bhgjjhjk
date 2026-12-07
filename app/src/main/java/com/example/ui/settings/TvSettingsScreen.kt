package com.example.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Switch
import androidx.tv.material3.SwitchDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import com.example.R
import com.example.data.settings.AppSettings
import com.example.data.settings.ChannelSortOrder
import com.example.data.settings.OverlayDuration
import com.example.data.settings.StreamQuality
import com.example.ui.theme.CardBorderDefault
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.DeepNavySurface
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvSettingsScreen(
    settings: AppSettings,
    onQualitySelected: (StreamQuality) -> Unit,
    onSortOrderSelected: (ChannelSortOrder) -> Unit,
    onOverlayDurationSelected: (OverlayDuration) -> Unit,
    onIncludeMenaExtraChanged: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val firstOptionFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstOptionFocusRequester.requestFocus() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightBg)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0E1B33),
                        MidnightBg,
                    )
                )
            )
            .safeDrawingPadding()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isCompactWidth = maxWidth < 640.dp
            val horizontalPadding = if (isCompactWidth) 16.dp else 40.dp

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("settings_list"),
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = 20.dp,
                    bottom = 36.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                item(key = "settings_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("settings_back_button"),
                            colors = IconButtonDefaults.colors(
                                containerColor = ElevatedCardSurface,
                                contentColor = TextPrimary,
                                focusedContainerColor = CyanGlow,
                                focusedContentColor = MidnightBg,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                            )
                        }

                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = null,
                            tint = CyanGlow,
                            modifier = Modifier.size(30.dp),
                        )

                        Column {
                            Text(
                                text = stringResource(R.string.settings_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                            )
                            Text(
                                text = stringResource(R.string.app_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                }

                // 1. Stream Quality Section
                item(key = "section_quality") {
                    SettingsSectionHeader(
                        icon = Icons.Filled.HighQuality,
                        title = stringResource(R.string.settings_quality_title),
                        accent = CyanGlow,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(vertical = 6.dp),
                    ) {
                        itemsIndexed(StreamQuality.entries) { index, quality ->
                            val isSelected = settings.streamQuality == quality
                            val cardMod = if (index == 0) {
                                Modifier.focusRequester(firstOptionFocusRequester)
                            } else {
                                Modifier
                            }
                            SettingsOptionCard(
                                title = quality.labelAr,
                                subtitle = quality.descriptionAr,
                                isSelected = isSelected,
                                accent = CyanGlow,
                                onClick = { onQualitySelected(quality) },
                                modifier = cardMod
                                    .width(220.dp)
                                    .testTag("quality_option_${quality.name}"),
                            )
                        }
                    }
                }

                // 2. Channel List Sort Order Section
                item(key = "section_sort") {
                    SettingsSectionHeader(
                        icon = Icons.AutoMirrored.Filled.Sort,
                        title = stringResource(R.string.settings_sort_title),
                        accent = GoldAccent,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(vertical = 6.dp),
                    ) {
                        itemsIndexed(ChannelSortOrder.entries) { _, order ->
                            SettingsOptionCard(
                                title = order.labelAr,
                                subtitle = order.descriptionAr,
                                isSelected = settings.sortOrder == order,
                                accent = GoldAccent,
                                onClick = { onSortOrderSelected(order) },
                                modifier = Modifier
                                    .width(250.dp)
                                    .testTag("sort_option_${order.name}"),
                            )
                        }
                    }
                }

                // 3. Player Info Overlay Duration
                item(key = "section_overlay_duration") {
                    SettingsSectionHeader(
                        icon = Icons.Filled.Timer,
                        title = stringResource(R.string.settings_overlay_title),
                        accent = EmeraldLive,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(vertical = 6.dp),
                    ) {
                        itemsIndexed(OverlayDuration.entries) { _, duration ->
                            SettingsOptionCard(
                                title = duration.labelAr,
                                subtitle = "المدة قبل الإخفاء التلقائي لشريط القناة",
                                isSelected = settings.overlayDuration == duration,
                                accent = EmeraldLive,
                                onClick = { onOverlayDurationSelected(duration) },
                                modifier = Modifier
                                    .width(210.dp)
                                    .testTag("duration_option_${duration.name}"),
                            )
                        }
                    }
                }

                // 4. Extra Regional Channels Toggle (MENA)
                item(key = "section_extra_channels") {
                    SettingsSectionHeader(
                        icon = Icons.Filled.Public,
                        title = stringResource(R.string.settings_extra_channels_title),
                        accent = CyanSoft,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Card(
                        onClick = { onIncludeMenaExtraChanged(!settings.includeMenaExtra) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("toggle_mena_extra"),
                        shape = CardDefaults.shape(shape = RoundedCornerShape(16.dp)),
                        colors = CardDefaults.colors(
                            containerColor = DeepNavySurface,
                            focusedContainerColor = ElevatedCardSurface,
                        ),
                        scale = CardDefaults.scale(focusedScale = 1.02f),
                        border = CardDefaults.border(
                            border = Border(BorderStroke(1.dp, CardBorderDefault)),
                            focusedBorder = Border(BorderStroke(2.dp, CyanGlow)),
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_extra_channels_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = stringResource(R.string.settings_extra_channels_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Switch(
                                checked = settings.includeMenaExtra,
                                onCheckedChange = null,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MidnightBg,
                                    checkedTrackColor = CyanGlow,
                                    uncheckedThumbColor = TextSecondary,
                                    uncheckedTrackColor = ElevatedCardSurface,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    icon: ImageVector,
    title: String,
    accent: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SettingsOptionCard(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) accent.copy(alpha = 0.16f) else DeepNavySurface,
        animationSpec = tween(250),
        label = "option_bg",
    )

    Card(
        onClick = onClick,
        modifier = modifier,
        shape = CardDefaults.shape(shape = RoundedCornerShape(16.dp)),
        colors = CardDefaults.colors(
            containerColor = bgColor,
            focusedContainerColor = ElevatedCardSurface,
        ),
        scale = CardDefaults.scale(focusedScale = 1.05f),
        border = CardDefaults.border(
            border = Border(
                BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) accent else CardBorderDefault,
                )
            ),
            focusedBorder = Border(BorderStroke(2.5.dp, accent)),
        ),
        glow = CardDefaults.glow(
            focusedGlow = Glow(elevationColor = accent.copy(alpha = 0.45f), elevation = 14.dp),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isSelected) accent else TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 2,
            )
        }
    }
}
