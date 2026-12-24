package com.example

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.test.core.app.ApplicationProvider
import com.example.ui.theme.ChatBubbleStyle
import com.example.ui.theme.ChatgramSurfaceStyle
import com.example.ui.theme.ChatgramThemePreset
import com.example.ui.theme.ChatoThemePrefs
import com.example.ui.theme.adaptiveReadTickColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
}
