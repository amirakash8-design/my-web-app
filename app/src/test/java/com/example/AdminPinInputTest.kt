package com.example

import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.ui.components.AdminPinModal
import com.example.ui.components.DeduplicatingInputTransformation
import com.example.ui.theme.HazariTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminPinInputTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun builtInKeypad_entersRepeatedDigitsAndSupportsClearAndBackspace() {
        var submitted = ""
        composeRule.setContent {
            HazariTheme {
                AdminPinModal(
                    errorMessage = null,
                    onDismiss = {},
                    onVerify = { submitted = it }
                )
            }
        }

        composeRule.onNodeWithTag("pin_key_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_2").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_9").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_backspace").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_2").performScrollTo().performClick()
        composeRule.onNodeWithTag("admin_pin_submit").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("1122", submitted)

        composeRule.onNodeWithTag("pin_key_clear").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_2").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_3").performScrollTo().performClick()
        composeRule.onNodeWithTag("pin_key_4").performScrollTo().performClick()
        composeRule.onNodeWithTag("admin_pin_submit").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("1234", submitted)
    }

    @Test
    fun deduplicatingTransformation_collapsesAtomicAndRapidDuplicates_allowsIntentionalRepeat() {
        var fakeTime = 1000L
        var currentText = ""

        composeRule.setContent {
            val state = rememberTextFieldState("")
            val guard = remember {
                DeduplicatingInputTransformation(
                    maxLength = 8,
                    minRepeatMs = 120L,
                    clockMs = { fakeTime }
                )
            }
            currentText = state.text.toString()
            OutlinedTextField(
                state = state,
                inputTransformation = guard,
                modifier = Modifier.testTag("guarded_input")
            )
        }

        val node = composeRule.onNodeWithTag("guarded_input")

        // Atomic double insert ("11") collapses to single "1"
        node.performTextInput("11")
        composeRule.waitForIdle()
        assertEquals("1", currentText)

        // Rapid duplicate single char ("1" within 30ms) is ignored
        fakeTime = 1030L
        node.performTextInput("1")
        composeRule.waitForIdle()
        assertEquals("1", currentText)

        // Intentional repeat after > 120ms is accepted
        fakeTime = 1300L
        node.performTextInput("1")
        composeRule.waitForIdle()
        assertEquals("11", currentText)

        // Atomic double letter ("aa") collapses to single "a"
        fakeTime = 1500L
        node.performTextInput("aa")
        composeRule.waitForIdle()
        assertEquals("11a", currentText)

        // Rapid duplicate letter ("a" within 20ms) is ignored
        fakeTime = 1520L
        node.performTextInput("a")
        composeRule.waitForIdle()
        assertEquals("11a", currentText)
    }
}
