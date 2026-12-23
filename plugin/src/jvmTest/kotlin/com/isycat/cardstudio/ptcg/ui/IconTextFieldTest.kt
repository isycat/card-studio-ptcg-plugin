package com.isycat.cardstudio.ptcg.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class IconTextFieldTest {
    @Test
    fun `typing a token and moving the caret through it keeps the field whole`() = runSkikoComposeUiTest {
        var text by mutableStateOf("Shadow ")
        setContent {
            MaterialTheme {
                val current = remember { mutableStateOf(text) }
                IconTextField(text, {
                    text = it
                    current.value = it
                }, FieldIcons.DRAWN, Modifier.testTag("field"))
            }
        }
        val field = onNodeWithTag("field")
        field.performClick()
        field.performTextInputSelection(TextRange(text.length))
        "[ex] Ball [P]".forEach { c ->
            field.performTextInput(c.toString())
            waitForIdle()
        }
        assertEquals("Shadow [ex] Ball [P]", text)
        // Through the icons and back, one step at a time.
        repeat(text.length + 2) {
            field.performKeyInput { pressKey(Key.DirectionLeft) }
            waitForIdle()
        }
        repeat(text.length + 2) {
            field.performKeyInput { pressKey(Key.DirectionRight) }
            waitForIdle()
        }
        // Every caret position, as clicking would put it.
        for (at in 0..text.length) {
            field.performTextInputSelection(TextRange(at))
            waitForIdle()
        }
        for (at in 0 until text.length) {
            field.performTextInputSelection(TextRange(at, text.length))
            waitForIdle()
        }
    }
}
