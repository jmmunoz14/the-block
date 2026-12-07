package com.jmmunoz.theblock.feature.inventory

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.jmmunoz.theblock.R
import com.jmmunoz.theblock.core.clock.Clock
import com.jmmunoz.theblock.core.theme.TheBlockTheme
import com.jmmunoz.theblock.core.ui.AuctionCountdown
import com.jmmunoz.theblock.core.ui.LocalClock
import com.jmmunoz.theblock.domain.model.ReserveStatus
import com.jmmunoz.theblock.domain.model.TitleStatus
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class InventoryScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val origin = Instant.parse("2026-12-06T12:00:00Z")
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** "Now" follows the compose test clock, so advancing it moves `delay()` and the clock together. */
    private fun setContent(content: @Composable () -> Unit) {
        val start = composeRule.mainClock.currentTime
        val clock = Clock { origin.plusMillis(composeRule.mainClock.currentTime - start) }
        composeRule.setContent {
            CompositionLocalProvider(LocalClock provides clock) {
                TheBlockTheme(content = content)
            }
        }
    }

    private fun card(id: String, endsIn: Duration, isExpired: Boolean = false) = VehicleCardUiModel(
        id = id,
        title = "2021 Toyota RAV4 XLE $id",
        imageUrl = null,
        odometerKm = 48_210,
        location = "Mississauga, Ontario",
        currentBid = 21_000,
        startingBid = 15_000,
        bidCount = 11,
        endsAt = origin + endsIn,
        isExpired = isExpired,
        reserveStatus = ReserveStatus.NotMet,
        titleStatus = TitleStatus.Clean,
    )

    @Test
    fun loadingStateShowsProgress() {
        setContent { InventoryScreen(InventoryUiState.Loading, onAction = {}, onVehicleClick = {}) }

        composeRule.onNodeWithContentDescription(context.getString(R.string.inventory_loading)).assertIsDisplayed()
    }

    @Test
    fun errorStateRetrySendsRetryAction() {
        val actions = mutableListOf<InventoryAction>()
        setContent { InventoryScreen(InventoryUiState.Error, onAction = { actions += it }, onVehicleClick = {}) }

        composeRule.onNodeWithText(context.getString(R.string.inventory_error)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.retry)).performClick()

        assertEquals(listOf(InventoryAction.Retry), actions)
    }

    @Test
    fun expiredCardShowsExpiredBadgeInsteadOfCountdown() {
        setContent {
            InventoryScreen(
                InventoryUiState.Content(listOf(card("x", Duration.ofMinutes(-5), isExpired = true))),
                onAction = {},
                onVehicleClick = {},
            )
        }

        composeRule.onNodeWithText(context.getString(R.string.status_expired)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.vehicle_time_left)).assertDoesNotExist()
    }

    @Test
    fun clickingCardOpensThatVehicle() {
        val clicked = mutableListOf<String>()
        setContent {
            InventoryScreen(
                InventoryUiState.Content(listOf(card("x", Duration.ofHours(3)))),
                onAction = {},
                onVehicleClick = { clicked += it },
            )
        }

        composeRule.onNodeWithText("2021 Toyota RAV4 XLE x").performClick()

        assertEquals(listOf("x"), clicked)
    }

    @Test
    fun countdownTicksEverySecondUnderAnHour() {
        composeRule.mainClock.autoAdvance = false
        setContent { AuctionCountdown(endsAt = origin + Duration.ofSeconds(10)) }

        composeRule.onNodeWithText("00:10").assertIsDisplayed()
        // The effect starts a frame after composition, so its first tick lands just past 1 s.
        // Halfway through the next second is unambiguous: 8.5 s left rounds up to 00:09.
        composeRule.mainClock.advanceTimeBy(1_500)
        composeRule.onNodeWithText("00:09").assertIsDisplayed()
    }
}
