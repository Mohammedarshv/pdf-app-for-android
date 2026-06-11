package com.example

import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun greeting_screenshot() {
    composeTestRule.setContent {
      MyApplicationTheme {
        Surface(modifier = androidx.compose.ui.Modifier.fillMaxSize()) {
          com.example.ui.screens.PdfFileRow(
            pdf = com.example.data.model.PdfFileModel(
              title = "Kotlin_Compose_Guide.pdf",
              filePath = "/mock/path/guide.pdf",
              size = 1524330L,
              lastModified = System.currentTimeMillis() - 86450000,
              pageCount = 14,
              isFavorite = true,
              isLocked = false
            ),
            onItemClick = {},
            onToggleFavorite = {},
            onRename = {},
            onDelete = {},
            onLock = {},
            onShare = {}
          )
        }
      }
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/greeting.png")
  }
}
