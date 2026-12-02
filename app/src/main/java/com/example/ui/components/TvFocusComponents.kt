package com.example.ui.components

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.webkit.WebView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.MovieItem
import com.example.model.RemoteDestination
import com.example.ui.theme.CinemaCardBorder
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.CinemaCrimsonBright
import com.example.ui.theme.CinemaEmerald
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaObsidian
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceElevated
import com.example.ui.theme.FocusRingWhite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun isAndroidTvDevice(context: Context): Boolean {
    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    return uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
}

fun isRemoteConfirmKey(key: Key): Boolean =
    key == Key.DirectionCenter || key == Key.Enter || key == Key.NumPadEnter

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isPrimary: Boolean = false,
    testTag: String = "tv_action_button"
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1f,
        animationSpec = spring(stiffness = 500f),
        label = "btnScale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isFocused && isPrimary -> CinemaCrimsonBright
            isFocused -> FocusRingWhite
            isPrimary -> CinemaCrimson
            else -> CinemaSurfaceElevated
        },
        label = "btnBg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            isFocused && !isPrimary -> CinemaObsidian
            else -> TextPrimary
        },
        label = "btnContent"
    )
    val borderStroke = if (isFocused) {
        BorderStroke(2.5.dp, if (isPrimary) FocusRingWhite else CinemaGold)
    } else {
        BorderStroke(1.dp, if (isPrimary) CinemaCrimsonBright.copy(alpha = 0.5f) else CinemaCardBorder)
    }

    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()

    Surface(
        modifier = modifier
            .testTag(testTag)
            .scale(scale)
            .bringIntoViewRequester(bringIntoViewRequester)
            .onFocusChanged { state ->
                isFocused = state.isFocused
                if (state.isFocused) {
                    scope.launch { bringIntoViewRequester.bringIntoView() }
                }
            }
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyUp && isRemoteConfirmKey(ev.key)) {
                    onClick()
                    true
                } else {
                    false
                }
            }
            .focusable()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = FocusRingWhite),
                onClick = onClick
            ),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        contentColor = contentColor,
        border = borderStroke,
        shadowElevation = if (isFocused) 12.dp else 2.dp
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MoviePosterCard(
    movie: MovieItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidthDp: Int? = 156
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.07f else 1f,
        animationSpec = spring(stiffness = 460f),
        label = "posterScale"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isFocused) 3.dp else 1.dp,
        label = "posterBorder"
    )
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()

    val widthModifier = if (cardWidthDp != null) {
        modifier.width(cardWidthDp.dp)
    } else {
        modifier.fillMaxWidth()
    }

    Column(
        modifier = widthModifier
            .testTag("movie_card_${movie.id.hashCode()}")
            .scale(scale)
            .bringIntoViewRequester(bringIntoViewRequester)
            .onFocusChanged { state ->
                isFocused = state.isFocused
                if (state.isFocused) {
                    scope.launch { bringIntoViewRequester.bringIntoView() }
                }
            }
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyUp && isRemoteConfirmKey(ev.key)) {
                    onClick()
                    true
                } else {
                    false
                }
            }
            .focusable()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = FocusRingWhite),
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .shadow(
                    elevation = if (isFocused) 18.dp else 4.dp,
                    shape = RoundedCornerShape(14.dp),
                    ambientColor = if (isFocused) CinemaCrimson else Color.Black,
                    spotColor = if (isFocused) CinemaGold else Color.Black
                )
                .clip(RoundedCornerShape(14.dp))
                .background(CinemaSurfaceElevated)
                .border(
                    width = borderWidth,
                    color = if (isFocused) FocusRingWhite else CinemaCardBorder,
                    shape = RoundedCornerShape(14.dp)
                )
        ) {
            if (movie.posterUrl.isNotBlank()) {
                AsyncImage(
                    model = movie.posterUrl,
                    contentDescription = movie.title,
                    placeholder = painterResource(R.drawable.img_cinema_backdrop),
                    error = painterResource(R.drawable.img_cinema_backdrop),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(R.drawable.img_cinema_backdrop),
                    contentDescription = movie.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.72f)
                            ),
                            startY = 160f
                        )
                    )
            )

            // Quality pill top-left
            if (movie.quality.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = CinemaCrimson.copy(alpha = 0.92f)
                ) {
                    Text(
                        text = movie.quality,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // Rating pill top-right
            if (movie.rating.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.75f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = CinemaGold,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = movie.rating,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }
                }
            }

            if (movie.year.isNotBlank()) {
                Text(
                    text = movie.year,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = movie.title,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (isFocused) FocusRingWhite else TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

@Composable
fun TvNavigationRail(
    selectedTab: RemoteDestination,
    onSelectTab: (RemoteDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    var railHasFocus by remember { mutableStateOf(false) }
    val railWidth by animateDpAsState(
        targetValue = if (railHasFocus) 208.dp else 76.dp,
        animationSpec = spring(stiffness = 400f),
        label = "railWidth"
    )

    Column(
        modifier = modifier
            .width(railWidth)
            .fillMaxHeight()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        CinemaSurface,
                        CinemaObsidian.copy(alpha = 0.94f)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = CinemaCardBorder.copy(alpha = 0.5f)
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .verticalScroll(rememberScrollState())
            .onFocusChanged { railHasFocus = it.hasFocus }
            .padding(vertical = 16.dp, horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Brand Logo Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_art),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            if (railHasFocus) {
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        RemoteDestination.entries.forEach { dest ->
            val selected = dest == selectedTab
            TvRailItem(
                destination = dest,
                selected = selected,
                expanded = railHasFocus,
                onClick = { onSelectTab(dest) }
            )
        }
    }
}

@Composable
private fun TvRailItem(
    destination: RemoteDestination,
    selected: Boolean,
    expanded: Boolean,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val icon = destinationIcon(destination, selected || isFocused)
    val bgColor by animateColorAsState(
        targetValue = when {
            isFocused -> FocusRingWhite
            selected -> CinemaCrimson.copy(alpha = 0.22f)
            else -> Color.Transparent
        },
        label = "railItemBg"
    )
    val fgColor by animateColorAsState(
        targetValue = when {
            isFocused -> CinemaObsidian
            selected -> CinemaCrimsonBright
            else -> TextSecondary
        },
        label = "railItemFg"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("nav_${destination.name.lowercase()}")
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(
                width = if (isFocused) 2.dp else if (selected) 1.dp else 0.dp,
                color = if (isFocused) CinemaGold else if (selected) CinemaCrimson.copy(alpha = 0.6f) else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyUp && isRemoteConfirmKey(ev.key)) {
                    onClick()
                    true
                } else {
                    false
                }
            }
            .focusable()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = FocusRingWhite),
                onClick = onClick
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = destination.label,
            tint = fgColor,
            modifier = Modifier.size(24.dp)
        )
        if (expanded) {
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = destination.label,
                style = MaterialTheme.typography.labelLarge,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TvBottomNavigationBar(
    selectedTab: RemoteDestination,
    onSelectTab: (RemoteDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationBar(
        modifier = modifier,
        containerColor = CinemaSurface.copy(alpha = 0.97f),
        contentColor = TextPrimary,
        windowInsets = WindowInsets.navigationBars
    ) {
        RemoteDestination.entries.forEach { dest ->
            val selected = dest == selectedTab
            val shortLabel = when (dest) {
                RemoteDestination.HOME -> "Beranda"
                RemoteDestination.SEARCH -> "Cari"
                RemoteDestination.CATEGORIES -> "Kategori"
                RemoteDestination.FAVORITES -> "Favorit"
                RemoteDestination.SETTINGS -> "Atur"
            }
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(dest) },
                icon = {
                    Icon(
                        imageVector = destinationIcon(dest, selected),
                        contentDescription = dest.label,
                        modifier = Modifier.size(22.dp)
                    )
                },
                label = {
                    Text(
                        text = shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                alwaysShowLabel = selected,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = CinemaCrimsonBright,
                    selectedTextColor = TextPrimary,
                    indicatorColor = CinemaCrimson.copy(alpha = 0.22f),
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary
                ),
                modifier = Modifier.testTag("bottom_nav_${dest.name.lowercase()}")
            )
        }
    }
}

@Composable
fun TvTopStatusBar(
    currentTab: RemoteDestination,
    sourceUrl: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isTv = remember(context) { isAndroidTvDevice(context) }
    var timeText by remember { mutableStateOf("") }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            timeText = fmt.format(Date())
            delay(15_000L)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .displayCutoutPadding()
    ) {
        val isCompact = maxWidth < 520.dp
        val hPad = if (isCompact) 16.dp else 28.dp
        val vPad = if (isCompact) 10.dp else 14.dp

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = hPad, vertical = vPad),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CinemaCrimson.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, CinemaCrimson.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = if (isCompact) 8.dp else 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tv,
                            contentDescription = null,
                            tint = CinemaCrimsonBright,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isTv) "ANDROID TV" else stringResource(R.string.app_name),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            maxLines = 1
                        )
                    }
                }

                Text(
                    text = currentTab.label,
                    style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!isCompact) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CinemaSurfaceElevated,
                        border = BorderStroke(1.dp, CinemaCardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LiveTv,
                                contentDescription = null,
                                tint = CinemaEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = sourceUrl.removePrefix("https://").trimEnd('/'),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (timeText.isNotBlank()) {
                    Text(
                        text = timeText,
                        style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

private fun destinationIcon(destination: RemoteDestination, active: Boolean): ImageVector {
    return when (destination) {
        RemoteDestination.HOME -> if (active) Icons.Filled.Home else Icons.Outlined.Home
        RemoteDestination.SEARCH -> if (active) Icons.Filled.Search else Icons.Outlined.Search
        RemoteDestination.CATEGORIES -> if (active) Icons.Filled.Category else Icons.Outlined.Category
        RemoteDestination.FAVORITES -> if (active) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder
        RemoteDestination.SETTINGS -> if (active) Icons.Filled.Settings else Icons.Outlined.Settings
    }
}

@Composable
fun RemoteHintFooter(
    text: String = stringResource(R.string.remote_hint_bar),
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = CinemaSurface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, CinemaCardBorder)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )
    }
}

fun dispatchTouchClickToWebView(webView: WebView, x: Float, y: Float) {
    val downTime = SystemClock.uptimeMillis()
    val downEvent = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0).apply {
        source = InputDevice.SOURCE_TOUCHSCREEN
    }
    webView.dispatchTouchEvent(downEvent)
    downEvent.recycle()

    Handler(Looper.getMainLooper()).postDelayed({
        val upTime = SystemClock.uptimeMillis().coerceAtLeast(downTime + 10L)
        val upEvent = MotionEvent.obtain(downTime, upTime, MotionEvent.ACTION_UP, x, y, 0).apply {
            source = InputDevice.SOURCE_TOUCHSCREEN
        }
        runCatching { webView.dispatchTouchEvent(upEvent) }
        upEvent.recycle()
    }, 40L)
}
