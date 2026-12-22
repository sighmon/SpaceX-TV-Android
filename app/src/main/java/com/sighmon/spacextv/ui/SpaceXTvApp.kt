package com.sighmon.spacextv.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.MotionEvent
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.sighmon.spacextv.R
import com.sighmon.spacextv.data.Broadcast
import com.sighmon.spacextv.data.ContentKind
import com.sighmon.spacextv.data.GalleryImage
import com.sighmon.spacextv.data.MediaKind
import com.sighmon.spacextv.data.NextLaunch
import com.sighmon.spacextv.data.PostMediaItem
import com.sighmon.spacextv.data.SourceKind
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SpaceBlack = Color(0xFF05070A)
private val Panel = Color(0xFF111722)
private val PanelFocused = Color(0xFF163E6D)
private val SelectedPanel = Color(0xFFACD5FF)
private val FocusedButtonPanel = Color(0xFF2B3F57)
private val Line = Color(0xFF35465F)
private val FocusOutline = Color.White
private val SelectedAccent = Color(0xFF92D7FF)
private val SoftText = Color(0xFFB9C4D4)

@Composable
fun SpaceXTvApp(model: SpaceXTvViewModel) {
    val state by model.state.collectAsState()
    val homeScroll = rememberScrollState()
    val filterScroll = rememberScrollState()
    var filter by rememberSaveable { mutableStateOf(CardFilter.ALL) }
    var lastCard by remember { mutableStateOf<String?>(null) }
    var showsSettings by rememberSaveable { mutableStateOf(false) }
    val galleryBroadcast = state.galleryBroadcast
    val selectedBroadcast = state.selectedBroadcast
    val collectionBroadcast = state.collectionBroadcast

    Box(Modifier.fillMaxSize().background(SpaceBlack).safeDrawingPadding()) {
        when {
            selectedBroadcast != null -> PlayerScreen(state, model::closePlayer)
            galleryBroadcast != null -> GalleryScreen(galleryBroadcast, model::closeGallery)
            collectionBroadcast != null -> CollectionScreen(
                collection = collectionBroadcast,
                onBack = model::closeCollection,
                onVideo = model::playCollectionVideo,
                onPhotos = model::openCollectionPhotos,
            )
            showsSettings -> SettingsScreen(
                state = state,
                onTokenChange = model::setToken,
                onUseTokenChange = model::setUsesXApiBearerToken,
                onDebugOverlayChange = model::setShowsPlayerDebugOverlay,
                onCountdownChange = model::setShowsNextLaunchCountdown,
                onCardFiltersChange = model::setShowsCardFilters,
                onLogosChange = model::setShowsSpaceXLogos,
                onMp4PreferenceChange = model::setPrefersMp4Playback,
                onClearCaches = model::clearCaches,
                onRefresh = {
                    showsSettings = false
                    model.refresh()
                },
                onBack = { showsSettings = false },
            )
            else -> BrowserScreen(
                homeScrollState = homeScroll,
                filterScroll = filterScroll,
                filter = if (state.showsCardFilters) filter else CardFilter.ALL,
                onFilter = {
                    lastCard = null
                    filter = it
                },
                lastCard = lastCard,
                state = state,
                onSettings = {
                    lastCard = null
                    showsSettings = true
                },
                onRefresh = model::refresh,
                onLoadMore = model::loadMore,
                onLogoToggle = { model.setShowsSpaceXLogos(!state.showsSpaceXLogos) },
                onPlay = {
                    lastCard = it.id
                    model.play(it)
                },
            )
        }
    }
}

@Composable
private fun BrowserScreen(
    homeScrollState: ScrollState,
    filterScroll: ScrollState,
    filter: CardFilter,
    onFilter: (CardFilter) -> Unit,
    lastCard: String?,
    state: SpaceXTvState,
    onSettings: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onLogoToggle: () -> Unit,
    onPlay: (Broadcast) -> Unit,
) {
    val settingsFocusRequester = remember { FocusRequester() }
    val filterFocusRequesters = remember { CardFilter.entries.map { FocusRequester() } }
    val isTv = isTelevisionUi()
    val firstAction = if (state.showsCardFilters) filterFocusRequesters[filter.ordinal] else settingsFocusRequester
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 600.dp
        val horizontalPadding = when {
            isTv -> 48.dp
            compact -> 16.dp
            else -> 32.dp
        }
        val topPadding = if (isTv) 24.dp else 8.dp
        val homeBrandSize = if (isTv) 52 else 40
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(homeScrollState)
                .padding(horizontal = horizontalPadding, vertical = topPadding),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BrandIcon(showSpaceX = state.showsSpaceXLogos, sizeDp = homeBrandSize)
                Spacer(Modifier.weight(1f))
                HeaderIconButton(R.drawable.ic_refresh, "Refresh", onRefresh)
                Spacer(Modifier.width(8.dp))
                HeaderIconButton(R.drawable.ic_settings, "Settings", onSettings, focusRequester = settingsFocusRequester)
            }
            if (state.showsNextLaunchCountdown) {
                Spacer(Modifier.height(12.dp))
                LaunchStrip(state.nextLaunch, state.nextLaunchError)
            }
            Spacer(Modifier.height(if (compact || isTv) 16.dp else 24.dp))
            if (state.showsCardFilters) {
                FilterBar(
                    selected = filter,
                    onFilter = onFilter,
                    scroll = filterScroll,
                    filterFocusRequesters = filterFocusRequesters,
                    upFocusRequester = settingsFocusRequester,
                )
                Spacer(Modifier.height(18.dp))
            }
            LaunchedEffect(state.loadingState) {
                if (isTv && state.loadingState is LoadingState.Loaded && state.broadcasts.none { it.id == lastCard }) {
                    firstAction.requestFocus()
                }
            }
            when (val loading = state.loadingState) {
                LoadingState.Idle, LoadingState.Loading -> Box(Modifier.fillMaxWidth().height(360.dp), contentAlignment = Alignment.Center) {
                    BasicText("Loading broadcasts…", style = TextStyle(Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold))
                }
                is LoadingState.Failed -> MissingTokenOrError(loading.message, onSettings)
                LoadingState.Loaded -> BroadcastGrid(
                    state = state,
                    filter = filter,
                    firstRowUpRequester = firstAction,
                    restoreId = if (isTv) lastCard else null,
                    onPlay = onPlay,
                    onLoadMore = onLoadMore,
                    onLogoToggle = onLogoToggle,
                )
            }
        }
    }
}

internal class CardGridLayout(width: Dp, fontScale: Float) {
    private val compact = width < 600.dp
    private val minimum = when {
        fontScale > 1.3f -> 220.dp
        compact -> 144.dp
        else -> 240.dp
    }
    val spacing = if (compact) 12.dp else 20.dp
    val verticalSpacing = if (compact) 16.dp else 24.dp
    val columns = ((width + spacing) / (minimum + spacing)).toInt().coerceAtLeast(1)
    val cardWidth = (width - spacing * (columns - 1)) / columns
    val stackLaunch = columns == 1 || (width - cardWidth - spacing) / fontScale.coerceAtLeast(1f) < 144.dp
}

@Composable
private fun BroadcastGrid(
    state: SpaceXTvState,
    filter: CardFilter,
    restoreId: String?,
    firstRowUpRequester: FocusRequester?,
    onPlay: (Broadcast) -> Unit,
    onLoadMore: () -> Unit,
    onLogoToggle: () -> Unit,
) {
    val xBroadcasts = state.broadcasts.filter { it.sourceKind == SourceKind.X_BROADCAST && !it.isStarshipFlightTest }.takeIf { filter == CardFilter.ALL || filter == CardFilter.BROADCASTS }.orEmpty()
    val films = state.broadcasts.filter { it.sourceKind == SourceKind.HLS && it.subtitle.startsWith("Starship film", ignoreCase = true) }.takeIf { filter == CardFilter.ALL || filter == CardFilter.FILMS }.orEmpty()
    val tests = state.broadcasts.filter { it.isStarshipFlightTest }.takeIf { filter == CardFilter.ALL || filter == CardFilter.FLIGHT_TESTS }.orEmpty()
    val talks = state.broadcasts.filter { it.sourceKind == SourceKind.HLS && it.subtitle.startsWith("Starship talk", ignoreCase = true) }.takeIf { filter == CardFilter.ALL || filter == CardFilter.TALKS }.orEmpty()

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val layout = CardGridLayout(maxWidth, LocalDensity.current.fontScale)
        val columns = layout.columns
        val spacing = layout.spacing
        val verticalSpacing = layout.verticalSpacing
        val xRows = remember(xBroadcasts, columns) { xBroadcasts.chunked(columns) }
        val filmRows = remember(films, columns) { films.chunked(columns) }
        val testRows = remember(tests, columns) { tests.chunked(columns) }
        val talkRows = remember(talks, columns) { talks.chunked(columns) }
        val allRows = remember(xRows, filmRows, testRows, talkRows) { xRows + filmRows + testRows + talkRows }
        val rowFocusRequesters = remember(allRows.map { row -> row.map { it.id } }, columns) {
            allRows.map { row -> List(row.size) { FocusRequester() } }
        }
        LaunchedEffect(Unit) {
            if (restoreId != null) {
                allRows.forEachIndexed { index, row ->
                    val column = row.indexOfFirst { it.id == restoreId }
                    if (column >= 0) rowFocusRequesters[index][column].requestFocus()
                }
            }
        }
        val showMore = state.canLoadMore && (filter == CardFilter.ALL || filter == CardFilter.BROADCASTS)
        val moreFocus = remember { FocusRequester() }
        val moreAfter = if (showMore) xRows.size else -1
        var rowOffset = 0
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(26.dp)) {
            if (xBroadcasts.isNotEmpty()) {
                SectionGrid(null, xRows, rowFocusRequesters, rowOffset, columns, spacing, verticalSpacing, moreAfter, moreFocus, firstRowUpRequester, onPlay)
                rowOffset += xRows.size
            }
            if (showMore) {
                TvButton(if (state.isLoadingMore) "Loading…" else "Load more broadcasts", onLoadMore,
                    Modifier.align(Alignment.CenterHorizontally).focusRequester(moreFocus))
            }
            if (films.isNotEmpty()) {
                SectionGrid("Starship films", filmRows, rowFocusRequesters, rowOffset, columns, spacing, verticalSpacing, moreAfter, moreFocus, firstRowUpRequester, onPlay)
                rowOffset += filmRows.size
            }
            if (tests.isNotEmpty()) {
                SectionGrid("Starship flight tests", testRows, rowFocusRequesters, rowOffset, columns, spacing, verticalSpacing, moreAfter, moreFocus, firstRowUpRequester, onPlay)
                rowOffset += testRows.size
            }
            if (talks.isNotEmpty()) {
                SectionGrid("Starship talks", talkRows, rowFocusRequesters, rowOffset, columns, spacing, verticalSpacing, moreAfter, moreFocus, firstRowUpRequester, onPlay)
            }
            if (xBroadcasts.isEmpty() && films.isEmpty() && tests.isEmpty() && talks.isEmpty()) Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                BasicText("No broadcasts in this category", style = TextStyle(Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold))
            }
            if (state.broadcasts.isNotEmpty()) HomeFooter(state, onLogoToggle)
        }
    }
}

@Composable
private fun SectionGrid(
    title: String?,
    rows: List<List<Broadcast>>,
    rowFocusRequesters: List<List<FocusRequester>>,
    startRowIndex: Int,
    columns: Int,
    horizontalSpacing: Dp,
    verticalSpacing: Dp,
    moreAfter: Int,
    moreFocus: FocusRequester,
    firstRowUpRequester: FocusRequester?,
    onPlay: (Broadcast) -> Unit,
) {
    Column {
        if (title != null) {
            BasicText(title, style = TextStyle(SoftText, fontSize = 18.sp, fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(12.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(verticalSpacing)) {
            rows.forEachIndexed { localRowIndex, row ->
                val globalRowIndex = startRowIndex + localRowIndex
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(horizontalSpacing)) {
                    row.forEachIndexed { columnIndex, broadcast ->
                        val upRequester = rowFocusRequesters.getOrNull(globalRowIndex - 1)?.let { previousRow ->
                            previousRow.getOrNull(columnIndex) ?: previousRow.lastOrNull()
                        }
                        val downRequester = rowFocusRequesters.getOrNull(globalRowIndex + 1)?.let { nextRow ->
                            nextRow.getOrNull(columnIndex) ?: nextRow.lastOrNull()
                        }
                        BroadcastTile(
                            broadcast = broadcast,
                            onClick = { onPlay(broadcast) },
                            modifier = Modifier
                                .focusRequester(rowFocusRequesters[globalRowIndex][columnIndex])
                                .focusProperties {
                                    if (globalRowIndex == moreAfter) {
                                        up = moreFocus
                                    } else if (upRequester != null) {
                                        up = upRequester
                                    } else if (firstRowUpRequester != null) {
                                        up = firstRowUpRequester
                                    }
                                    if (globalRowIndex + 1 == moreAfter) down = moreFocus
                                    else if (downRequester != null) down = downRequester
                                }
                                .weight(1f),
                        )
                    }
                    repeat(columns - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun BroadcastTile(broadcast: Broadcast, onClick: () -> Unit, titleOverride: String? = null, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(16.dp)
    val status = broadcast.cardStatus()
    val tv = isTelevisionUi()
    Column(
        modifier.clip(shape)
            .background(if (focused) PanelFocused else Panel)
            .border(if (focused) 3.dp else 1.dp, if (focused) FocusOutline else Color.White.copy(alpha = 0.08f), shape)
            .clickable(interactionSource = interactionSource, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
            RemoteImage(broadcast.thumbnailUrl, Modifier.fillMaxSize())
            CardActionIcon(broadcast, Modifier.align(Alignment.BottomEnd).padding(8.dp))
            if (status != null) {
                BasicText(
                    status,
                    Modifier.align(Alignment.TopStart).padding(10.dp).clip(RoundedCornerShape(50))
                        .background(if (broadcast.isLive == true) Color(0xFFB32036) else Color(0xEB071321))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                )
            }
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            BasicText(
                titleOverride ?: broadcast.title,
                minLines = if (titleOverride == null) 2 else 1,
                maxLines = if (titleOverride == null) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(Color.White, fontSize = if (tv) 17.sp else 15.sp,
                    lineHeight = if (tv) 22.sp else 20.sp, fontWeight = FontWeight.SemiBold),
            )
            if (titleOverride == null) {
                Spacer(Modifier.height(6.dp))
                BasicText(
                    broadcast.cardCaption(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(SoftText, fontSize = if (tv) 14.sp else 13.sp),
                )
            }
        }
    }
}

@Composable
private fun CardActionIcon(broadcast: Broadcast, modifier: Modifier = Modifier) {
    val icon = when {
        broadcast.isUpcoming -> R.drawable.ic_schedule
        broadcast.contentKind == ContentKind.GALLERY -> R.drawable.ic_gallery
        broadcast.contentKind == ContentKind.COLLECTION -> R.drawable.ic_collection
        else -> R.drawable.ic_play
    }
    Box(
        modifier
            .size(30.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(Color.Black.copy(alpha = 0.76f)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            colorFilter = ColorFilter.tint(Color.White),
        )
    }
}

private enum class CardFilter(val title: String) {
    ALL("All"),
    BROADCASTS("Broadcasts"),
    FILMS("Films"),
    FLIGHT_TESTS("Flight Tests"),
    TALKS("Talks"),
}

@Composable
private fun FilterBar(
    selected: CardFilter,
    scroll: ScrollState,
    onFilter: (CardFilter) -> Unit,
    filterFocusRequesters: List<FocusRequester>,
    upFocusRequester: FocusRequester,
) {
    Row(Modifier.horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CardFilter.entries.forEach { filter ->
            TvButton(
                filter.title,
                onClick = { onFilter(filter) },
                modifier = Modifier
                    .focusRequester(filterFocusRequesters[filter.ordinal])
                    .focusProperties { up = upFocusRequester },
                isSelected = filter == selected,
            )
        }
    }
}

@Composable
private fun LaunchStrip(nextLaunch: NextLaunch?, error: String?) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = if (isTelevisionUi()) 14.dp else 16.dp)) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val layout = CardGridLayout(maxWidth, scale)
        when {
            nextLaunch != null -> NextLaunchCountdown(
                nextLaunch,
                compact = maxWidth / scale < 700.dp,
                layout = layout,
            )
            error != null -> BasicText("Next launch unavailable. $error", style = TextStyle(SoftText, fontSize = 16.sp))
            else -> BasicText("Loading next launch…", style = TextStyle(SoftText, fontSize = 16.sp))
        }
    }
}

@Composable
private fun NextLaunchCountdown(launch: NextLaunch, compact: Boolean, layout: CardGridLayout) {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(launch.launchDate) {
        while (true) {
            now = Instant.now()
            delay(1_000)
        }
    }
    val remaining = CountdownRemaining.between(now, launch.launchDate)
    val metadata = listOfNotNull(launch.vehicle, launch.launchSite).joinToString(" · ")
    val launchDate = displayDate.format(launch.launchDate)
    val narrowSummary = !layout.stackLaunch && layout.columns == 2 && layout.cardWidth < 240.dp
    val titleSize = when {
        narrowSummary -> 18.sp
        compact -> 22.sp
        else -> 30.sp
    }
    val detailStyle = TextStyle(SoftText, fontSize = if (narrowSummary) 13.sp else 14.sp)

    val summary: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            BasicText("NEXT LAUNCH", style = TextStyle(SelectedAccent, letterSpacing = 1.6.sp, fontSize = 12.sp, fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(6.dp))
            BasicText(launch.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = TextStyle(Color.White, fontSize = titleSize, fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(5.dp))
            if (metadata.isNotEmpty()) {
                BasicText(metadata, maxLines = 2, overflow = TextOverflow.Ellipsis, style = detailStyle)
                Spacer(Modifier.height(3.dp))
            }
            BasicText(launchDate, style = detailStyle)
        }
    }
    val timer: @Composable () -> Unit = {
        val units = listOf(remaining.days to "DAYS", remaining.hours to "HRS",
            remaining.minutes to "MIN", remaining.seconds to "SEC")
        BoxWithConstraints(Modifier.width(layout.cardWidth)) {
            val available = maxWidth / LocalDensity.current.fontScale.coerceAtLeast(1f)
            val columns = if (available < 144.dp || (remaining.days >= 100 && available < 168.dp)) 2 else 4
            val digitSize = when {
                available < 168.dp -> 20.sp
                compact || available < 208.dp -> 24.sp
                else -> 32.sp
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                units.chunked(columns).forEach { row ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        row.forEachIndexed { index, (value, label) ->
                            if (index > 0) Spacer(Modifier.width(1.dp).height(28.dp).background(Line))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                BasicText("%02d".format(value), style = TextStyle(Color.White,
                                    fontSize = digitSize, fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum"))
                                BasicText(label, style = TextStyle(SoftText, fontSize = 11.sp,
                                    letterSpacing = if (available < 168.dp) 0.sp else 1.sp, fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }
                }
            }
        }
    }
    if (layout.stackLaunch) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.End) {
            summary()
            timer()
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(layout.spacing)) {
            Box(Modifier.weight(1f)) { summary() }
            timer()
        }
    }
}

private data class CountdownRemaining(val days: Int, val hours: Int, val minutes: Int, val seconds: Int) {
    companion object {
        fun between(now: Instant, target: Instant): CountdownRemaining {
            val total = Duration.between(now, target).seconds.coerceAtLeast(0)
            val days = total / 86_400
            val hours = (total % 86_400) / 3_600
            val minutes = (total % 3_600) / 60
            val seconds = total % 60
            return CountdownRemaining(days.toInt(), hours.toInt(), minutes.toInt(), seconds.toInt())
        }
    }
}

@Composable
private fun SettingsScreen(
    state: SpaceXTvState,
    onTokenChange: (String) -> Unit,
    onUseTokenChange: (Boolean) -> Unit,
    onDebugOverlayChange: (Boolean) -> Unit,
    onCountdownChange: (Boolean) -> Unit,
    onCardFiltersChange: (Boolean) -> Unit,
    onLogosChange: (Boolean) -> Unit,
    onMp4PreferenceChange: (Boolean) -> Unit,
    onClearCaches: () -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().padding(horizontal = if (isTelevisionUi()) 48.dp else 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            HeaderIconButton(R.drawable.ic_arrow_back, "Back", onBack, requestInitialFocus = isTelevisionUi())
            BasicText("Settings", Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold))
            HeaderIconButton(R.drawable.ic_save, "Save and refresh", onRefresh)
        }
        Column(Modifier.widthIn(max = 680.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            SettingsGroup("Home") {
                ToggleRow("Next launch countdown", state.showsNextLaunchCountdown, onCountdownChange)
                ToggleRow("Card filters", state.showsCardFilters, onCardFiltersChange)
                ToggleRow("SpaceX logos", state.showsSpaceXLogos, onLogosChange)
            }
            SettingsGroup("Playback") {
                ToggleRow("Prefer MP4 playback", state.prefersMp4Playback, onMp4PreferenceChange)
                ToggleRow("Player debug overlay", state.showsPlayerDebugOverlay, onDebugOverlayChange)
            }
            SettingsGroup("X API") {
                ToggleRow("Use your bearer token", state.usesXApiBearerToken, onUseTokenChange)
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BasicText("Bearer token", style = TextStyle(SoftText, fontSize = 14.sp))
                    TokenField(state.xApiBearerToken, onTokenChange)
                }
            }
            SettingsGroup("Storage") {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    BasicText(cacheStatus(state), style = TextStyle(SoftText, fontSize = 14.sp, lineHeight = 21.sp))
                    TvButton("Clear caches", onClearCaches)
                }
            }
            SettingsFooter(state)
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BasicText(title, Modifier.padding(start = 12.dp), style = TextStyle(SelectedAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Panel)) { content() }
    }
}

private fun cacheStatus(state: SpaceXTvState): String =
    "X API cache: ${state.xApiCacheGeneratedAt ?: "Unavailable"}\nApp cache: ${state.appDataCacheCreatedAt ?: "Unavailable"}\nCard checks: ${state.cardCheckHits} hits, ${state.cardCheckMisses} misses"

@Composable
private fun SettingsFooter(state: SpaceXTvState) {
    val context = LocalContext.current
    val version = remember { appVersionText(context) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        AppIcon(64)
        BasicText("Made on Earth by humans", style = TextStyle(SoftText, fontSize = 16.sp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            BasicText("T+", style = TextStyle(Color.White.copy(alpha = 0.38f), fontSize = 16.sp, fontWeight = FontWeight.Bold))
            BasicText(formatViewingTime(state.totalViewingTimeSeconds), style = TextStyle(Color.White.copy(alpha = 0.68f), fontSize = 16.sp, fontWeight = FontWeight.Bold))
        }
        if (version.isNotEmpty()) {
            BasicText(version, style = TextStyle(SoftText.copy(alpha = 0.6f), fontSize = 16.sp))
        }
    }
}

@Composable
private fun HomeFooter(state: SpaceXTvState, onLogoToggle: () -> Unit) {
    var paranoidTapCount by remember { mutableStateOf(0) }
    val brandSize = if (isTelevisionUi()) 72 else 52
    Column(
        Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        BrandIcon(showSpaceX = state.showsSpaceXLogos, sizeDp = brandSize)
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.22f)))
        BasicText(
            "ONLY THE PARANOID SURVIVE",
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    paranoidTapCount += 1
                    if (paranoidTapCount >= 10) {
                        onLogoToggle()
                        paranoidTapCount = 0
                    }
                }
                .padding(vertical = 16.dp),
            style = TextStyle(SoftText, letterSpacing = 1.sp, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
        )
        BasicText(
            cacheStatus(state),
            style = TextStyle(SoftText, lineHeight = 19.sp, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            BasicText("T+", style = TextStyle(Color.White.copy(alpha = 0.38f), fontSize = 13.sp, fontWeight = FontWeight.Bold))
            BasicText(formatViewingTime(state.totalViewingTimeSeconds), style = TextStyle(Color.White.copy(alpha = 0.68f), fontSize = 13.sp, fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun AppIcon(sizeDp: Int) {
    Image(
        painter = painterResource(R.drawable.app_icon),
        contentDescription = null,
        modifier = Modifier.size(sizeDp.dp).clip(RoundedCornerShape(8.dp)),
    )
}

@Composable
private fun BrandIcon(showSpaceX: Boolean, sizeDp: Int) {
    if (showSpaceX) {
        Image(
            painter = painterResource(R.drawable.ic_spacex),
            contentDescription = null,
            modifier = Modifier.width((sizeDp * 2.4f).dp).height(sizeDp.dp),
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(Color.White.copy(alpha = 0.72f)),
        )
    } else {
        AppIcon(sizeDp)
    }
}

@Composable
private fun isTelevisionUi(): Boolean {
    val uiMode = LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK
    return uiMode == Configuration.UI_MODE_TYPE_TELEVISION
}

private fun appVersionText(context: Context): String {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    val versionName = info.versionName ?: ""
    val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        info.longVersionCode
    } else {
        @Suppress("DEPRECATION")
        info.versionCode.toLong()
    }
    return when {
        versionName.isNotBlank() -> "Version $versionName ($versionCode)"
        versionCode > 0 -> "Build $versionCode"
        else -> ""
    }
}

@Composable
private fun TokenField(value: String, onChange: (String) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val field = remember { TextFieldState(value) }
    LaunchedEffect(field) {
        var previous = value
        snapshotFlow { field.text.toString() }.collect { token ->
            if (token != previous) onChange(token)
            previous = token
        }
    }
    BasicSecureTextField(
        state = field,
        textObfuscationMode = TextObfuscationMode.Hidden,
        cursorBrush = SolidColor(SelectedAccent),
        textStyle = TextStyle(Color.White, fontSize = 16.sp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(SpaceBlack)
            .border(if (focused) 2.dp else 1.dp, if (focused) SelectedAccent else Line, RoundedCornerShape(8.dp))
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = "X API bearer token" }
            .padding(horizontal = 16.dp, vertical = 15.dp),
    )
}

@Composable
private fun ToggleRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp)
            .background(if (focused) PanelFocused else Color.Transparent)
            .border(2.dp, if (focused) FocusOutline else Color.Transparent, RoundedCornerShape(16.dp))
            .toggleable(value, interactionSource = interactions, indication = LocalIndication.current,
                role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BasicText(label, Modifier.weight(1f), style = TextStyle(Color.White, fontSize = 16.sp))
        Box(Modifier.size(52.dp, 32.dp).clip(RoundedCornerShape(50))
            .background(if (value) SelectedPanel else Line).padding(4.dp),
            contentAlignment = if (value) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.size(if (value) 24.dp else 18.dp).clip(RoundedCornerShape(50))
                .background(if (value) Panel else SoftText))
        }
    }
}

@Composable
private fun PlayerScreen(state: SpaceXTvState, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val resolved = state.resolvedBroadcast
    var hasPlaybackStarted by remember(resolved?.streamUrl) { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when {
            resolved != null -> VideoPlayer(resolved.streamUrl, onPlaybackStarted = { hasPlaybackStarted = true }, onPlaybackEnded = onBack)
            state.playerError != null -> CenterMessage(state.playerError)
            else -> CenterMessage("Opening stream…")
        }
        if (state.showsPlayerDebugOverlay) {
            Column(Modifier.align(Alignment.TopStart).padding(start = 24.dp, end = 24.dp, top = if (hasPlaybackStarted) 24.dp else 84.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xAA000000)).padding(12.dp)) {
                BasicText(state.selectedBroadcast?.title ?: "Broadcast", style = TextStyle(Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold))
                BasicText(resolved?.streamUrl ?: state.playerError ?: "Pending", maxLines = 3, overflow = TextOverflow.Ellipsis, style = TextStyle(SoftText, fontSize = 11.sp))
            }
        }
        if (!hasPlaybackStarted) {
            HeaderIconButton(R.drawable.ic_arrow_back, "Back", onBack, Modifier.align(Alignment.TopStart).padding(24.dp))
        }
    }
}

@Composable
private fun VideoPlayer(url: String, onPlaybackStarted: () -> Unit, onPlaybackEnded: () -> Unit) {
    val context = LocalContext.current
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = {
            VideoView(context).apply {
                val controller = MediaController(context).also { mediaController ->
                    mediaController.setAnchorView(this)
                }
                tag = url
                setVideoURI(Uri.parse(url))
                setMediaController(controller)
                setOnPreparedListener { player ->
                    player.isLooping = false
                    start()
                    onPlaybackStarted()
                    controller.hide()
                }
                setOnCompletionListener {
                    onPlaybackEnded()
                }
                setOnClickListener {
                    controller.show(3_000)
                }
                setOnTouchListener { _, event ->
                    if (event.action == MotionEvent.ACTION_UP) {
                        controller.show(3_000)
                    }
                    false
                }
            }
        },
        update = { view ->
            if (view.tag != url) {
                view.tag = url
                view.setVideoURI(Uri.parse(url))
            }
        },
    )
}

@Composable
private fun MediaHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        HeaderIconButton(R.drawable.ic_arrow_back, "Back", onBack, requestInitialFocus = isTelevisionUi())
        BasicText(title, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
            style = TextStyle(Color.White, fontSize = if (isTelevisionUi()) 26.sp else 20.sp, fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun GalleryScreen(broadcast: Broadcast, onBack: () -> Unit) {
    var fullScreenImage by remember(broadcast.id) { mutableStateOf<GalleryImage?>(null) }
    if (fullScreenImage != null) {
        BackHandler { fullScreenImage = null }
    } else {
        BackHandler(onBack = onBack)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 600.dp
        if (fullScreenImage == null) Column(Modifier.fillMaxSize().padding(horizontal = if (compact) 16.dp else 40.dp, vertical = if (compact) 12.dp else 24.dp)) {
            MediaHeader(broadcast.title, onBack)
            LazyVerticalGrid(
                columns = GridCells.Adaptive(if (compact) 144.dp else 260.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(broadcast.galleryImages) { image ->
                    GalleryImageTile(image, onClick = { fullScreenImage = image })
                }
            }
        }
        fullScreenImage?.let { image ->
            FullScreenGalleryImage(broadcast.galleryImages, image, onDismiss = { fullScreenImage = null })
        }
    }
}

@Composable
private fun CollectionScreen(
    collection: Broadcast,
    onBack: () -> Unit,
    onVideo: (PostMediaItem, Int, Int) -> Unit,
    onPhotos: (List<GalleryImage>) -> Unit,
) {
    BackHandler(onBack = onBack)
    val entries = remember(collection) { collectionEntries(collection) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 600.dp
        Column(Modifier.fillMaxSize().padding(horizontal = if (compact) 16.dp else 40.dp, vertical = if (compact) 12.dp else 24.dp)) {
            MediaHeader(collection.tweetText?.withoutLinks()?.ifBlank { null } ?: collection.title, onBack)
            LazyVerticalGrid(
                columns = GridCells.Adaptive(if (compact) 144.dp else 260.dp),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 22.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 24.dp),
            ) {
                items(entries, key = { it.id }) { entry ->
                    when (entry) {
                        is CollectionEntry.Video -> BroadcastTile(
                            collection.videoBroadcast(entry.item, entry.index, entry.totalVideos),
                            onClick = { onVideo(entry.item, entry.index, entry.totalVideos) },
                            titleOverride = if (entry.totalVideos > 1) "Video ${entry.index} of ${entry.totalVideos}" else "Video",
                        )
                        is CollectionEntry.Photos -> BroadcastTile(
                            collection.photoGalleryBroadcast(entry.images),
                            onClick = { onPhotos(entry.images) },
                            titleOverride = if (entry.images.size == 1) "1 photo" else "${entry.images.size} photos",
                        )
                    }
                }
            }
        }
    }
}

private sealed interface CollectionEntry {
    val id: String
    data class Video(val item: PostMediaItem, val index: Int, val totalVideos: Int) : CollectionEntry {
        override val id: String = "video:${item.id}:$index"
    }
    data class Photos(val images: List<GalleryImage>) : CollectionEntry {
        override val id: String = "photos:${images.joinToString("|") { it.url }}"
    }
}

private fun collectionEntries(collection: Broadcast): List<CollectionEntry> {
    val result = mutableListOf<CollectionEntry>()
    val videos = collection.videoMediaItems
    val photoBuffer = mutableListOf<GalleryImage>()
    fun flushPhotos() {
        if (photoBuffer.isNotEmpty()) {
            result += CollectionEntry.Photos(photoBuffer.toList())
            photoBuffer.clear()
        }
    }
    var videoIndex = 0
    collection.mediaItems.forEach { item ->
        when (item.kind) {
            MediaKind.VIDEO -> {
                flushPhotos()
                videoIndex += 1
                result += CollectionEntry.Video(item, videoIndex, videos.size.coerceAtLeast(1))
            }
            MediaKind.PHOTO -> {
                val url = item.photoUrl ?: item.thumbnailUrl
                if (url != null) photoBuffer += GalleryImage(url, item.width, item.height, item.altText)
            }
        }
    }
    flushPhotos()
    if (result.isEmpty() && collection.galleryImages.isNotEmpty()) result += CollectionEntry.Photos(collection.galleryImages)
    return result
}

@Composable
private fun GalleryImageTile(image: GalleryImage, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Box(
        Modifier.fillMaxWidth()
            .aspectRatio(16f / 10f)
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused) PanelFocused else Panel)
            .border(if (focused) 4.dp else 1.dp, if (focused) FocusOutline else Color.Transparent, RoundedCornerShape(8.dp))
            .semantics { contentDescription = image.altText ?: "View photo" }
            .clickable(interactionSource = interactionSource, indication = LocalIndication.current, onClick = onClick)
    ) {
        RemoteImage(image.url, Modifier.fillMaxSize())
    }
}

@Composable
private fun FullScreenGalleryImage(images: List<GalleryImage>, initialImage: GalleryImage, onDismiss: () -> Unit) {
    var index by remember(initialImage) { mutableStateOf(images.indexOf(initialImage).coerceAtLeast(0)) }
    var displayed by remember(initialImage) { mutableStateOf<Pair<Int, Bitmap>?>(null) }
    var forward by remember { mutableStateOf(true) }
    var playing by remember { mutableStateOf(false) }
    var fill by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var failedTarget by remember { mutableStateOf<Int?>(null) }
    var complete by remember { mutableStateOf(false) }
    var navigationJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun show(target: Int, movesForward: Boolean): Boolean {
        val bitmap = BitmapMemoryCache.load(images[target].url)
        if (bitmap == null) {
            playing = false
            error = true
            failedTarget = target
            return false
        }
        forward = movesForward
        displayed = target to bitmap
        index = target
        error = false
        failedTarget = null
        complete = false
        return true
    }
    fun move(offset: Int) {
        navigationJob?.cancel()
        playing = false
        navigationJob = scope.launch {
            show((index + offset + images.size) % images.size, offset >= 0)
        }
    }
    LaunchedEffect(initialImage) { navigationJob = scope.launch { show(index, true) } }
    LaunchedEffect(index, displayed != null) {
        if (displayed != null) {
            listOf(index + 1, index - 1).filter { it in images.indices }.forEach { BitmapMemoryCache.load(images[it].url) }
        }
    }
    LaunchedEffect(playing, index, displayed != null) {
        if (playing && displayed != null) {
            delay(5_000)
            if (index == images.lastIndex) {
                playing = false
                complete = true
            } else {
                show(index + 1, true)
            }
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        AnimatedContent(
            targetState = displayed,
            transitionSpec = {
                slideInHorizontally { if (forward) it else -it } togetherWith
                    slideOutHorizontally { if (forward) -it else it }
            },
            contentKey = { it?.first },
            label = "Gallery photo",
        ) { page ->
            if (page != null) {
                Image(page.second.asImageBitmap(), images[page.first].altText, Modifier.fillMaxSize(),
                    contentScale = if (fill) ContentScale.Crop else ContentScale.Fit)
            }
        }
        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xBF000000), Color.Transparent)))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeaderIconButton(R.drawable.ic_arrow_back, "Back", onDismiss, requestInitialFocus = isTelevisionUi())
            BasicText("${index + 1} / ${images.size}", Modifier.weight(1f),
                style = TextStyle(Color.White, fontSize = 16.sp, textAlign = TextAlign.Center))
            TvButton(if (fill) "Fit" else "Fill", { fill = !fill })
        }
        if (displayed == null && !error) CenterMessage("Loading photo…")
        if (images.size > 1 || error) {
            Column(
                Modifier.align(Alignment.BottomCenter).padding(16.dp)
                    .clip(RoundedCornerShape(28.dp)).background(Color.Black.copy(alpha = 0.8f)).padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (error) {
                    BasicText("Couldn’t load photo", style = TextStyle(Color.White))
                    TvButton("Retry", {
                        navigationJob?.cancel()
                        navigationJob = scope.launch { show(failedTarget ?: index, true) }
                    })
                }
                if (complete) BasicText("Slideshow complete", style = TextStyle(Color.White))
                if (images.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        HeaderIconButton(R.drawable.ic_previous, "Previous photo", { move(-1) })
                        TvButton(if (playing) "Pause" else if (complete) "Replay" else "Play", {
                            navigationJob?.cancel()
                            if (complete || displayed == null) {
                                navigationJob = scope.launch { if (show(if (complete) 0 else index, true)) playing = true }
                            } else playing = !playing
                        })
                        HeaderIconButton(R.drawable.ic_next, "Next photo", { move(1) })
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingTokenOrError(message: String, onSettings: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText(message, style = TextStyle(Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold))
        Spacer(Modifier.height(18.dp))
        TvButton("Open Settings", onSettings)
    }
}

@Composable
private fun CenterMessage(message: String) {
    Box(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 80.dp)
        .verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
        BasicText(message, style = TextStyle(SoftText, fontSize = 18.sp, textAlign = TextAlign.Center))
    }
}

private fun String.withoutLinks(): String = split(Regex("""\s+""")).filterNot { it.startsWith("http://") || it.startsWith("https://") }.joinToString(" ")

private fun formatViewingTime(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, seconds)
}

@Composable
private fun TvButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, isSelected: Boolean? = null) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(50)
    val active = isSelected == true
    val background = when {
        active && focused -> Color(0xFF538CC0)
        active -> SelectedPanel
        focused -> FocusedButtonPanel
        else -> Panel
    }
    Box(
        modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(shape)
            .background(background)
            .border(if (focused) 3.dp else 1.dp, if (focused) FocusOutline else if (active) SelectedAccent else Line, shape)
            .semantics { if (isSelected != null) selected = isSelected }
            .clickable(interactionSource = interactionSource, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text, style = TextStyle(if (active) SpaceBlack else Color.White,
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center))
    }
}

@Composable
private fun HeaderIconButton(
    iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    requestInitialFocus: Boolean = false,
    focusRequester: FocusRequester? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val buttonFocusRequester = focusRequester ?: remember { FocusRequester() }
    LaunchedEffect(requestInitialFocus) {
        if (requestInitialFocus) buttonFocusRequester.requestFocus()
    }
    Box(
        modifier
            .focusRequester(buttonFocusRequester)
            .size(48.dp)
            .clip(RoundedCornerShape(50))
            .background(if (focused) FocusedButtonPanel else Color(0xF01B2738))
            .border(3.dp, if (focused) FocusOutline else Color.Transparent, RoundedCornerShape(50))
            .clickable(interactionSource = interactionSource, indication = LocalIndication.current, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            modifier = Modifier.size(24.dp),
            colorFilter = ColorFilter.tint(Color.White),
        )
    }
}

@Composable
private fun RemoteImage(url: String?, modifier: Modifier) {
    var bitmap by remember(url) { mutableStateOf(BitmapMemoryCache.get(url)) }
    LaunchedEffect(url) {
        bitmap = BitmapMemoryCache.get(url)
        if (!url.isNullOrBlank()) {
            val loaded = bitmap ?: BitmapMemoryCache.load(url)
            if (loaded != null) {
                BitmapMemoryCache.put(url, loaded)
                bitmap = loaded
            }
        }
    }
    val image = bitmap
    if (image != null) {
        Image(image.asImageBitmap(), contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(Brush.linearGradient(listOf(Line, Panel))), contentAlignment = Alignment.Center) {
            AppIcon(40)
        }
    }
}

private val displayDate: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a").withZone(ZoneId.systemDefault())

@Preview(name = "Phone", widthDp = 360, heightDp = 800)
@Preview(name = "Large text", widthDp = 360, heightDp = 800, fontScale = 1.5f)
@Preview(name = "TV", widthDp = 960, heightDp = 540, uiMode = Configuration.UI_MODE_TYPE_TELEVISION)
@Composable
private fun BrowserPreview() {
    val post = Broadcast(
        title = "Falcon 9 launches from Cape Canaveral Space Force Station",
        subtitle = "X broadcast link",
        sourceUrl = "",
        sourceKind = SourceKind.X_BROADCAST,
    )
    val sample = SpaceXTvState(
        loadingState = LoadingState.Loaded,
        nextLaunch = NextLaunch(
            title = "Starlink Mission",
            vehicle = "Falcon 9",
            launchSite = "SLC-40, Florida",
            launchDate = Instant.now().plusSeconds(91332),
            windowCloseDate = null,
            isLaunchTimePrecise = true,
            sourceUrl = "",
            imageUrl = null,
        ),
        broadcasts = listOf(
            post.copy(isLive = true),
            post.copy(id = "photos", title = "Booster landing", contentKind = ContentKind.GALLERY,
                galleryImages = listOf(GalleryImage(""), GalleryImage(""))),
            post.copy(id = "pinned", title = "Introducing Starbase", isPinned = true),
        ),
    )
    Box(Modifier.fillMaxSize().background(SpaceBlack)) {
        BrowserScreen(
            homeScrollState = rememberScrollState(),
            filterScroll = rememberScrollState(),
            filter = CardFilter.ALL,
            onFilter = {},
            lastCard = null,
            state = sample,
            onSettings = {},
            onRefresh = {},
            onLoadMore = {},
            onLogoToggle = {},
            onPlay = {},
        )
    }
}
