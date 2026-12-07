package com.example.ui.player

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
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
import com.example.data.model.TvChannel
import com.example.data.parser.M3uParser
import com.example.data.repository.ChannelRepository
import com.example.data.settings.StreamQuality
import com.example.ui.home.LivePulseDot
import com.example.ui.theme.CardBorderDefault
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanSoft
import com.example.ui.theme.DeepNavySurface
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@kotlin.OptIn(ExperimentalTvMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
fun TvPlayerScreen(
    channel: TvChannel,
    channelIndex: Int,
    totalChannels: Int,
    streamQuality: StreamQuality,
    overlayDurationSeconds: Int,
    onCycleQuality: () -> Unit,
    onNextChannel: () -> Unit,
    onPreviousChannel: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val rootFocusRequester = remember { FocusRequester() }
    val retryFocusRequester = remember { FocusRequester() }

    var showInfoBar by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var isBuffering by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    val trackSelector = remember(context) {
        DefaultTrackSelector(context)
    }

    val exoPlayer = remember(context, trackSelector) {
        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .build()
    }

    // Dynamically apply stream quality constraints to HLS adaptive track selector
    LaunchedEffect(streamQuality, trackSelector) {
        val builder = trackSelector.buildUponParameters()
        if (streamQuality == StreamQuality.AUTO) {
            builder.clearVideoSizeConstraints()
            builder.setMaxVideoBitrate(Int.MAX_VALUE)
        } else {
            builder.setMaxVideoSize(streamQuality.maxWidth, streamQuality.maxHeight)
            builder.setMaxVideoBitrate(streamQuality.maxBitrate)
        }
        trackSelector.setParameters(builder)
    }

    LaunchedEffect(showInfoBar, interactionTick, channel.id, overlayDurationSeconds) {
        if (showInfoBar) {
            delay(overlayDurationSeconds * 1000L)
            showInfoBar = false
        }
    }

    LaunchedEffect(channel.id, playbackError) {
        if (playbackError == null) {
            runCatching { rootFocusRequester.requestFocus() }
        } else {
            runCatching { retryFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(channel.id, reloadNonce) {
        isBuffering = true
        playbackError = null
        showInfoBar = true
        interactionTick++

        val headers = buildMap {
            channel.referrer?.let { put("Referer", it) }
        }

        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
            .setUserAgent(channel.userAgent ?: ChannelRepository.BROWSER_USER_AGENT)
            .apply {
                if (headers.isNotEmpty()) {
                    setDefaultRequestProperties(headers)
                }
            }

        val uri = Uri.parse(channel.streamUrl)
        val isHls = channel.streamUrl.contains(".m3u8", ignoreCase = true)

        val mediaItemBuilder = MediaItem.Builder().setUri(uri)
        if (isHls) {
            mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        val mediaItem = mediaItemBuilder.build()

        val mediaSource = if (isHls) {
            HlsMediaSource.Factory(httpFactory)
                .setAllowChunklessPreparation(true)
                .createMediaSource(mediaItem)
        } else {
            DefaultMediaSourceFactory(httpFactory)
                .createMediaSource(mediaItem)
        }

        exoPlayer.setMediaSource(mediaSource)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playbackError = error.localizedMessage ?: "تعذر تشغيل البث"
                showInfoBar = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> exoPlayer.pause()
                Lifecycle.Event.ON_RESUME -> {
                    if (playbackError == null) {
                        exoPlayer.play()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun triggerInfoBar() {
        showInfoBar = true
        interactionTick++
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (showInfoBar) {
                    showInfoBar = false
                } else {
                    triggerInfoBar()
                }
            }
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                when (keyEvent.key) {
                    Key.DirectionUp, Key.ChannelUp, Key.PageUp -> {
                        triggerInfoBar()
                        onNextChannel()
                        true
                    }
                    Key.DirectionDown, Key.ChannelDown, Key.PageDown -> {
                        triggerInfoBar()
                        onPreviousChannel()
                        true
                    }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        if (playbackError != null) {
                            false
                        } else {
                            showInfoBar = !showInfoBar
                            if (showInfoBar) interactionTick++
                            true
                        }
                    }
                    Key.MediaPlayPause, Key.Spacebar -> {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        triggerInfoBar()
                        true
                    }
                    Key.Back, Key.Escape -> {
                        onBack()
                        true
                    }
                    else -> false
                }
            }
            .testTag("player_root"),
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    keepScreenOn = true
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (isBuffering && playbackError == null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .testTag("player_buffering"),
                colors = SurfaceDefaults.colors(containerColor = MidnightBg.copy(alpha = 0.82f)),
                shape = RoundedCornerShape(18.dp),
                border = Border(BorderStroke(1.dp, CyanGlow.copy(alpha = 0.45f))),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CircularProgressIndicator(
                        color = CyanGlow,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = stringResource(R.string.player_buffering),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                }
            }
        }

        if (playbackError != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.74f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    colors = SurfaceDefaults.colors(containerColor = DeepNavySurface.copy(alpha = 0.96f)),
                    shape = RoundedCornerShape(22.dp),
                    border = Border(BorderStroke(1.dp, GoldAccent.copy(alpha = 0.6f))),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(GoldAccent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = GoldAccent,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Text(
                            text = stringResource(R.string.player_error_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                        )
                        Text(
                            text = stringResource(R.string.player_error_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = { reloadNonce++ },
                                modifier = Modifier
                                    .focusRequester(retryFocusRequester)
                                    .testTag("player_retry_button"),
                                colors = ButtonDefaults.colors(
                                    containerColor = CyanGlow,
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
                                onClick = {
                                    triggerInfoBar()
                                    onNextChannel()
                                },
                                modifier = Modifier.testTag("player_next_error_button"),
                                colors = ButtonDefaults.colors(
                                    containerColor = ElevatedCardSurface,
                                    contentColor = TextPrimary,
                                    focusedContainerColor = GoldAccent,
                                    focusedContentColor = MidnightBg,
                                ),
                            ) {
                                Text(text = stringResource(R.string.next_channel))
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showInfoBar,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            PlayerInfoOverlay(
                channel = channel,
                channelIndex = channelIndex,
                totalChannels = totalChannels,
                streamQuality = streamQuality,
                isPlaying = isPlaying,
                onCycleQuality = {
                    triggerInfoBar()
                    onCycleQuality()
                },
                onPreviousChannel = {
                    triggerInfoBar()
                    onPreviousChannel()
                },
                onNextChannel = {
                    triggerInfoBar()
                    onNextChannel()
                },
                onTogglePlayPause = {
                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                    triggerInfoBar()
                },
                onBack = onBack,
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PlayerInfoOverlay(
    channel: TvChannel,
    channelIndex: Int,
    totalChannels: Int,
    streamQuality: StreamQuality,
    isPlaying: Boolean,
    onCycleQuality: () -> Unit,
    onPreviousChannel: () -> Unit,
    onNextChannel: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onBack: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        MidnightBg.copy(alpha = 0.72f),
                        MidnightBg.copy(alpha = 0.94f),
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 18.dp)
            .testTag("player_info_overlay"),
    ) {
        val isCompactWidth = maxWidth < 600.dp

        Surface(
            colors = SurfaceDefaults.colors(containerColor = DeepNavySurface.copy(alpha = 0.80f)),
            shape = RoundedCornerShape(20.dp),
            border = Border(BorderStroke(1.dp, CyanGlow.copy(alpha = 0.25f))),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (isCompactWidth) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ChannelMetadataRow(
                        channel = channel,
                        channelIndex = channelIndex,
                        totalChannels = totalChannels,
                        showKeycapHints = false,
                    )
                    PlayerTransportControls(
                        streamQuality = streamQuality,
                        isPlaying = isPlaying,
                        onCycleQuality = onCycleQuality,
                        onPreviousChannel = onPreviousChannel,
                        onTogglePlayPause = onTogglePlayPause,
                        onNextChannel = onNextChannel,
                        onBack = onBack,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        ChannelMetadataRow(
                            channel = channel,
                            channelIndex = channelIndex,
                            totalChannels = totalChannels,
                            showKeycapHints = true,
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    PlayerTransportControls(
                        streamQuality = streamQuality,
                        isPlaying = isPlaying,
                        onCycleQuality = onCycleQuality,
                        onPreviousChannel = onPreviousChannel,
                        onTogglePlayPause = onTogglePlayPause,
                        onNextChannel = onNextChannel,
                        onBack = onBack,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelMetadataRow(
    channel: TvChannel,
    channelIndex: Int,
    totalChannels: Int,
    showKeycapHints: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF283A5E),
                            Color(0xFF15223C),
                        )
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (!channel.logoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(channel.logoUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.LiveTv,
                    contentDescription = null,
                    tint = CyanGlow,
                    modifier = Modifier.size(30.dp),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(LiveCrimson)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    LivePulseDot(size = 6.dp)
                    Text(
                        text = stringResource(R.string.live_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = M3uParser.translateCategoryToArabic(channel.groupTitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CyanSoft,
                )
                Text(text = "•", color = TextSecondary)
                Text(
                    text = "${channelIndex + 1} / $totalChannels",
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldAccent,
                )
            }

            if (showKeycapHints) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RemoteKeycapBadge(label = "▲ ▼", caption = "تبديل القناة")
                    RemoteKeycapBadge(label = "OK", caption = "إخفاء الشريط")
                    RemoteKeycapBadge(label = "رجوع", caption = "القائمة")
                }
            }
        }
    }
}

@Composable
private fun RemoteKeycapBadge(
    label: String,
    caption: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = TextPrimary,
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(ElevatedCardSurface)
                .border(1.dp, CardBorderDefault, RoundedCornerShape(5.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        Text(
            text = caption,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
            color = TextSecondary,
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PlayerTransportControls(
    streamQuality: StreamQuality,
    isPlaying: Boolean,
    onCycleQuality: () -> Unit,
    onPreviousChannel: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextChannel: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val buttonColors = IconButtonDefaults.colors(
        containerColor = ElevatedCardSurface.copy(alpha = 0.9f),
        contentColor = TextPrimary,
        focusedContainerColor = CyanGlow,
        focusedContentColor = MidnightBg,
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = onCycleQuality,
            modifier = Modifier.testTag("player_quality_button"),
            colors = ButtonDefaults.colors(
                containerColor = ElevatedCardSurface.copy(alpha = 0.9f),
                contentColor = GoldAccent,
                focusedContainerColor = GoldAccent,
                focusedContentColor = MidnightBg,
            ),
        ) {
            Icon(
                imageVector = Icons.Filled.HighQuality,
                contentDescription = stringResource(R.string.quality_label),
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = streamQuality.shortLabel,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        IconButton(
            onClick = onPreviousChannel,
            colors = buttonColors,
            modifier = Modifier
                .size(48.dp)
                .testTag("player_prev_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(R.string.previous_channel),
            )
        }
        IconButton(
            onClick = onTogglePlayPause,
            colors = IconButtonDefaults.colors(
                containerColor = CyanGlow.copy(alpha = 0.22f),
                contentColor = CyanSoft,
                focusedContainerColor = CyanGlow,
                focusedContentColor = MidnightBg,
            ),
            modifier = Modifier
                .size(48.dp)
                .testTag("player_play_pause_button"),
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = stringResource(R.string.play_pause),
            )
        }
        IconButton(
            onClick = onNextChannel,
            colors = buttonColors,
            modifier = Modifier
                .size(48.dp)
                .testTag("player_next_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowUp,
                contentDescription = stringResource(R.string.next_channel),
            )
        }
        IconButton(
            onClick = onBack,
            colors = buttonColors,
            modifier = Modifier
                .size(48.dp)
                .testTag("player_back_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back_to_channels),
            )
        }
    }
}
