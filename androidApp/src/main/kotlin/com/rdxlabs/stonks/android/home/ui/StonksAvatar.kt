package com.rdxlabs.stonks.android.home.ui

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage

/**
 * User/server avatar: the image from the media service (GIFs animate, like
 * desktop), falling back to the name monogram while loading or on failure.
 */
@Composable
fun StonksAvatar(
    name: String,
    url: String?,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    if (url == null) {
        AvatarMonogram(name, size, modifier)
        return
    }
    SubcomposeAsyncImage(
        model = url,
        contentDescription = name,
        modifier = modifier
            .size(size)
            .clip(CircleShape),
        contentScale = ContentScale.Crop,
        loading = { AvatarMonogram(name, size) },
        error = { AvatarMonogram(name, size) },
    )
}
