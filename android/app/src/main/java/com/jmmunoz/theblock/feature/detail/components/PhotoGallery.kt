package com.jmmunoz.theblock.feature.detail.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.ui.PreviewTheme

/**
 * Swipeable photos with a page indicator. The caller sizes it: a 4:3 band in portrait, a full-height
 * pane in landscape (D27). The caller also resets it per vehicle (with `key`), so a new vehicle
 * always starts on its first photo, and can hoist [pagerState] to keep the photo across a layout change.
 */
@Composable
fun PhotoGallery(
    imageUrls: List<String>,
    title: String,
    modifier: Modifier = Modifier,
    pagerState: PagerState = rememberPagerState(pageCount = { imageUrls.size }),
) {
    if (imageUrls.isEmpty()) {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
        return
    }
    Box(modifier = modifier) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            GalleryImage(
                url = imageUrls[page],
                contentDescription = stringResource(R.string.detail_photo_description, page + 1, imageUrls.size, title),
            )
        }
        if (imageUrls.size > 1) {
            PagePosition(pagerState, Modifier.align(Alignment.TopEnd).padding(12.dp))
            PageDots(pagerState, Modifier.align(Alignment.BottomCenter).padding(12.dp))
        }
    }
}

@Composable
private fun GalleryImage(url: String, contentDescription: String) {
    val placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceVariant)
    // No explicit size: Coil takes it from the layout, so the photo decodes at screen width, not full size.
    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current)
            .data(url)
            .crossfade(true)
            .build(),
        contentDescription = contentDescription,
        placeholder = placeholder,
        error = placeholder,
        fallback = placeholder,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
    )
}

// The two indicators are the only readers of currentPage, so a swipe recomposes them and not the screen.

/** "2 / 5", readable on any photo. */
@Composable
private fun PagePosition(pagerState: PagerState, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.7f),
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
    ) {
        Text(
            text = stringResource(R.string.detail_photo_position, pagerState.currentPage + 1, pagerState.pageCount),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

/** Decorative: the position text and each photo's description already say where you are. */
@Composable
private fun PageDots(pagerState: PagerState, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(pagerState.pageCount) { index ->
            val color = if (index == pagerState.currentPage) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
            }
            Box(
                Modifier
                    .size(8.dp)
                    .background(color, CircleShape),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PhotoGalleryPreview() {
    PreviewTheme {
        PhotoGallery(
            imageUrls = List(5) { "photo-$it" },
            title = "2021 Toyota RAV4 XLE",
            modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f),
        )
    }
}
