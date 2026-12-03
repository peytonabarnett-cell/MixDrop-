package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("MixDrop", appName)
    }

    @Test
    fun `upload and combine tabs switch cleanly`() {
        composeRule.onNodeWithTag("upload_track_1_button").assertIsDisplayed()
        composeRule.onNodeWithTag("upload_track_2_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_combine").performClick()
        composeRule.onNodeWithTag("back_to_upload_button").assertIsDisplayed()
        composeRule.onNodeWithTag("export_mashup_button").assertIsDisplayed()
    }
}
