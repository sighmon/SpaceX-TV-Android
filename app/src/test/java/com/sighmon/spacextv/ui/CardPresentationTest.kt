package com.sighmon.spacextv.ui

import com.sighmon.spacextv.data.Broadcast
import com.sighmon.spacextv.data.ContentKind
import com.sighmon.spacextv.data.GalleryImage
import com.sighmon.spacextv.data.MediaKind
import com.sighmon.spacextv.data.PostMediaItem
import com.sighmon.spacextv.data.SourceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class CardPresentationTest {
    private val post = Broadcast(
        title = "Launch",
        subtitle = "Pinned SpaceX status 12345678",
        sourceUrl = "",
        sourceKind = SourceKind.X_BROADCAST,
        isPinned = true,
    )

    @Test fun timeSensitiveStatusTakesPriority() {
        assertEquals("LIVE", post.copy(isLive = true, isUpcoming = true).cardStatus())
        assertEquals("UPCOMING", post.copy(isUpcoming = true).cardStatus())
        assertNull(post.cardStatus())
        assertNull(post.copy(isPinned = false).cardStatus())
    }

    @Test fun pinIsIndependentOfLiveStatus() {
        assertTrue(post.copy(isLive = true).showsPin())
        assertTrue(post.copy(isUpcoming = true).showsPin())
        assertFalse(post.copy(isPinned = false).showsPin())
        assertFalse(post.copy(sourceKind = SourceKind.HLS).showsPin())
    }

    @Test fun captionsDoNotRepeatPinsOrPostIds() {
        assertEquals("Broadcast", post.cardCaption())
        val gallery = post.copy(contentKind = ContentKind.GALLERY, galleryImages = listOf(GalleryImage("photo")))
        assertEquals("1 photo", gallery.cardCaption())
    }

    @Test fun collectionsShowEachCountOnce() {
        val collection = post.copy(
            contentKind = ContentKind.COLLECTION,
            subtitle = "X media collection - 1 video - 2 photos",
            mediaItems = listOf(
                PostMediaItem("a", MediaKind.VIDEO),
                PostMediaItem("b", MediaKind.PHOTO),
                PostMediaItem("c", MediaKind.PHOTO),
            ),
        )
        assertEquals("1 video · 2 photos", collection.cardCaption())
    }
}
