package app.chatheads.data

import app.chatheads.service.isEmpty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordCodecTest {

    private fun record(
        title: String? = null,
        text: String? = null,
        bigText: String? = null,
        lines: String? = null,
        conversationTitle: String? = null,
        iconPath: String? = null,
        media: List<MediaItem> = emptyList(),
        messages: List<MessageItem> = emptyList(),
    ) = NotificationRecord(
        sbnKey = "k", packageName = "com.example", appLabel = "Example",
        title = title, text = text, bigText = bigText, subText = null,
        conversationTitle = conversationTitle, lines = lines, postedAt = 1L,
        iconPath = iconPath, mediaJson = encodeMedia(media), messagesJson = encodeMessages(messages),
        category = null,
    )

    @Test fun emptyListsEncodeToNull() {
        assertNull(encodeMedia(emptyList()))
        assertNull(encodeMessages(emptyList()))
        assertTrue(decodeMedia(null).isEmpty())
        assertTrue(decodeMessages("").isEmpty())
    }

    @Test fun mediaRoundTrips() {
        val items = listOf(MediaItem("/a.jpg", "image/jpeg"), MediaItem("/b.gif", "image/gif"))
        assertEquals(items, decodeMedia(encodeMedia(items)))
    }

    @Test fun messagesRoundTripIncludingNullsAndEmoji() {
        val items = listOf(
            MessageItem("Ana", "Hi 👋🏽", 10L, null, null, isSelf = false),
            MessageItem(null, null, 20L, "/v.mp4", "video/mp4", isSelf = true),
        )
        assertEquals(items, decodeMessages(encodeMessages(items)))
    }

    @Test fun malformedJsonDecodesToEmpty() {
        assertTrue(decodeMedia("not json").isEmpty())
        assertTrue(decodeMessages("{").isEmpty())
    }

    @Test fun oneBadEntryDoesNotHideTheRest() {
        val media = """[{"path":"/ok.jpg","mime":"image/jpeg"},{"mime":"image/png"},42]"""
        assertEquals(listOf(MediaItem("/ok.jpg", "image/jpeg")), decodeMedia(media))
        val msgs = """[{"text":"one","time":1},"oops",{"text":"two","time":2}]"""
        assertEquals(listOf("one", "two"), decodeMessages(msgs).map { it.text })
    }

    @Test fun missingMimeDefaultsToImage() {
        assertEquals("image/*", decodeMedia("""[{"path":"/x"}]""").single().mime)
    }

    @Test fun headlinePrefersConversationThenTitleThenApp() {
        assertEquals("Group", record(title = "T", conversationTitle = "Group").headline())
        assertEquals("T", record(title = "T").headline())
        assertEquals("Example", record().headline())
    }

    @Test fun previewUsesLastMessage() {
        val r = record(text = "fallback", messages = listOf(
            MessageItem("Ana", "first", 1, null, null, false),
            MessageItem("Ben", "second", 2, null, null, false),
        ))
        assertEquals("Ben: second", r.preview())
    }

    @Test fun previewShowsMediaLabelForPictureOnlyMessage() {
        val r = record(messages = listOf(MessageItem("Ana", null, 1, "/p.jpg", "image/jpeg", false)))
        assertEquals("Ana: 📎 Media", r.preview())
    }

    @Test fun previewFallsBackToText() {
        assertEquals("hello", record(text = "hello", bigText = "big").preview())
        assertEquals("big", record(bigText = "big").preview())
        assertEquals("l1\nl2", record(lines = "l1\nl2").preview())
        assertEquals("", record().preview())
    }

    @Test fun allMediaPathsCollectsEverything() {
        val r = record(
            iconPath = "/icon.png",
            media = listOf(MediaItem("/pic.jpg", "image/jpeg")),
            messages = listOf(MessageItem("A", "x", 1, "/m.gif", "image/gif", false)),
        )
        assertEquals(listOf("/pic.jpg", "/m.gif", "/icon.png"), r.allMediaPaths())
    }

    @Test fun isEmptyOnlyWhenNothingToShow() {
        assertTrue(record().isEmpty())
        assertFalse(record(title = "t").isEmpty())
        assertFalse(record(media = listOf(MediaItem("/p", "image/jpeg"))).isEmpty())
    }
}
