package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.ui.DashboardScreen
import com.example.viewmodel.DashboardStats
import com.example.ui.theme.AtiswiniTheme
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
      AtiswiniTheme { 
        DashboardScreen(
          stats = DashboardStats(
            todaySales = 1250.0,
            weeklySales = 5400.0,
            monthlySales = 22000.0,
            profitToday = 225.0,
            momoCommissionToday = 45.0,
            momoCommissionMonthly = 950.0,
            outstandingDebts = 450.0,
            inventoryValue = 75000.0,
            lowStockCount = 1
          ), 
          onNavigate = {}
        ) 
      } 
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/greeting.png")
  }
}
