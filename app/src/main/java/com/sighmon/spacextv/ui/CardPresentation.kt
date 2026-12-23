package com.sighmon.spacextv.ui

import com.sighmon.spacextv.data.Broadcast
import com.sighmon.spacextv.data.ContentKind
import com.sighmon.spacextv.data.SourceKind
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val publicationDate = DateTimeFormatter.ofPattern("MMM d, yyyy").withZone(ZoneId.systemDefault())

internal fun Broadcast.cardStatus(): String? = when {
    isLive == true -> "LIVE"
    isUpcoming -> "UPCOMING"
    else -> null
}

internal fun Broadcast.showsPin(): Boolean = isPinned && sourceKind == SourceKind.X_BROADCAST

internal fun Broadcast.cardCaption(): String {
    mediaSummaryLabel?.let { return it.replace(" - ", " · ") }
    publishedAt?.let { return publicationDate.format(it) }
    return when {
        contentKind == ContentKind.GALLERY -> "Photos"
        contentKind == ContentKind.COLLECTION -> "Collection"
        isStarshipFlightTest -> "Flight test"
        sourceKind == SourceKind.X_BROADCAST -> "Broadcast"
        else -> subtitle.ifBlank { "Video" }
    }
}
