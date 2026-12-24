package com.example

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChatRoom
import com.example.data.PublicProfile
import com.example.media.ChatoNotificationTracker
import com.example.ui.resolveChatTitle
import com.example.ui.theme.ChatBubbleStyle
import com.example.ui.theme.ChatgramSurfaceStyle
import com.example.ui.theme.ChatgramThemePreset
import com.example.ui.theme.ChatoThemePrefs
import com.example.ui.theme.adaptiveReadTickColor
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `theme presets surface styles and bubble styles round-trip via ChatoThemePrefs`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals(10, ChatgramThemePreset.entries.size)
    assertEquals(4, ChatgramSurfaceStyle.entries.size)
    assertEquals(4, ChatBubbleStyle.entries.size)

    ChatoThemePrefs.saveDisplay(context, darkTheme = false, colorIndex = 9)
    ChatoThemePrefs.saveSurfaceStyle(context, ChatgramSurfaceStyle.VIBRANT_AURORA)
    ChatoThemePrefs.saveBubbleStyle(context, ChatBubbleStyle.GLASS_OUTLINE)
    ChatoThemePrefs.saveDynamicColor(context, true)

    val loaded = ChatoThemePrefs.load(context)
    assertEquals(false, loaded.darkTheme)
    assertEquals(9, loaded.themeColorIndex)
    assertEquals(ChatgramSurfaceStyle.VIBRANT_AURORA, loaded.surfaceStyle)
    assertEquals(ChatBubbleStyle.GLASS_OUTLINE, loaded.bubbleStyle)
    assertEquals(true, loaded.dynamicColor)
  }

  @Test
  fun `adaptive read tick color maintains clear contrast on light and cyan bubbles`() {
    val oceanDarkCyanBubble = Color(0xFF38BDF8)
    val tickOnCyan = adaptiveReadTickColor(oceanDarkCyanBubble, Color(0xFF082F49), isGlassOutline = false)
    assertNotEquals(Color(0xFF38BDF8), tickOnCyan)
    assertTrue("Tick on cyan should be dark navy for crisp contrast", tickOnCyan.luminance() < 0.2f)

    val monochromeWhiteBubble = Color(0xFFFFFFFF)
    val tickOnWhite = adaptiveReadTickColor(monochromeWhiteBubble, Color.Black, isGlassOutline = false)
    assertTrue("Tick on white bubble should not be bright white", tickOnWhite.luminance() < 0.4f)
  }

  @Test
  fun `resolveChatTitle prefers live peer profile displayName over stale participantNames`() {
    val directRoom = ChatRoom(
      id = "dm_1",
      roomType = "direct",
      title = "Direct Chat",
      participantIds = listOf("me", "peer1"),
      participantNames = mapOf("me" to "Me", "peer1" to "Old Name"),
      participantHandles = mapOf("me" to "myid", "peer1" to "old_handle")
    )
    val updatedPeer = PublicProfile(
      userId = "peer1",
      handle = "new_handle",
      displayName = "Fresh Name"
    )
    assertEquals("Fresh Name", resolveChatTitle(directRoom, "me", updatedPeer))
    assertEquals("Old Name", resolveChatTitle(directRoom, "me", null))

    val groupRoom = ChatRoom(
      id = "grp_1",
      roomType = "group",
      title = "Weekend Squad",
      participantIds = listOf("me", "peer1", "peer2")
    )
    assertEquals("Weekend Squad", resolveChatTitle(groupRoom, "me", updatedPeer))
  }

  @Test
  fun `notification tracker deduplicates snapshots resists outgoing clock skew and handles restarts`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    context.getSharedPreferences("chato_notif_state", Context.MODE_PRIVATE).edit().clear().commit()

    val uid = "user_me"
    val now = 1_700_000_000_000L

    // 1. Outgoing ESTIMATE timestamp slightly ahead of server clock must not poison incoming notifications
    val outgoingFutureEstimate = ChatRoom(
      id = "room1",
      participantIds = listOf(uid, "peer1"),
      lastMessageSenderId = uid,
      lastMessageText = "Hey!",
      lastMessageAt = Timestamp(Date(now + 10_000L)),
      unreadCounts = mapOf(uid to 0L)
    )
    assertFalse(
      ChatoNotificationTracker.shouldNotifyIncomingChat(
        context = context,
        uid = uid,
        room = outgoingFutureEstimate,
        hadBaselineBeforeBatch = true,
        nowMs = now
      )
    )

    // 2. Peer replies with timestamp slightly BEFORE our outgoing local ESTIMATE -> must notify!
    val incomingReply = ChatRoom(
      id = "room1",
      participantIds = listOf(uid, "peer1"),
      lastMessageSenderId = "peer1",
      lastMessageText = "Hi there!",
      lastMessageAt = Timestamp(Date(now + 2_000L)),
      unreadCounts = mapOf(uid to 1L)
    )
    assertTrue(
      ChatoNotificationTracker.shouldNotifyIncomingChat(
        context = context,
        uid = uid,
        room = incomingReply,
        hadBaselineBeforeBatch = true,
        nowMs = now + 3_000L
      )
    )

    // 3. Repeated delivery (e.g. Service + ViewModel overlap or cache -> server sync) must NOT duplicate
    assertFalse(
      ChatoNotificationTracker.shouldNotifyIncomingChat(
        context = context,
        uid = uid,
        room = incomingReply,
        hadBaselineBeforeBatch = true,
        nowMs = now + 4_000L
      )
    )

    // 4. Same message text sent again increments unread count -> must notify again!
    val secondIdenticalText = incomingReply.copy(unreadCounts = mapOf(uid to 2L))
    assertTrue(
      ChatoNotificationTracker.shouldNotifyIncomingChat(
        context = context,
        uid = uid,
        room = secondIdenticalText,
        hadBaselineBeforeBatch = true,
        nowMs = now + 5_000L
      )
    )

    // 5. Old unread message during initial cold baseline (>2 min old) is suppressed, fresh unread notifies
    val oldRoom = ChatRoom(
      id = "old_room",
      participantIds = listOf(uid, "peer2"),
      lastMessageSenderId = "peer2",
      lastMessageText = "Last week message",
      lastMessageAt = Timestamp(Date(now - 600_000L)),
      unreadCounts = mapOf(uid to 1L)
    )
    assertFalse(
      ChatoNotificationTracker.shouldNotifyIncomingChat(
        context = context,
        uid = uid,
        room = oldRoom,
        hadBaselineBeforeBatch = false,
        nowMs = now
      )
    )

    val freshUnreadOnStart = ChatRoom(
      id = "fresh_room",
      participantIds = listOf(uid, "peer3"),
      lastMessageSenderId = "peer3",
      lastMessageText = "Just arrived!",
      lastMessageAt = Timestamp(Date(now - 5_000L)),
      unreadCounts = mapOf(uid to 1L)
    )
    assertTrue(
      ChatoNotificationTracker.shouldNotifyIncomingChat(
        context = context,
        uid = uid,
        room = freshUnreadOnStart,
        hadBaselineBeforeBatch = false,
        nowMs = now
      )
    )

    // 6. Call notification deduplication
    assertTrue(ChatoNotificationTracker.shouldNotifyIncomingCall(context, uid, "call_1"))
    assertFalse(ChatoNotificationTracker.shouldNotifyIncomingCall(context, uid, "call_1"))
  }
}
