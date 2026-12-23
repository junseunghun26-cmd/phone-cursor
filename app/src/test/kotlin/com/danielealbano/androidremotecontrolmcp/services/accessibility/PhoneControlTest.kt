package com.danielealbano.androidremotecontrolmcp.services.accessibility

import com.danielealbano.androidremotecontrolmcp.mcp.tools.guardedToolHandler
import io.modelcontextprotocol.kotlin.sdk.types.CallToolRequest
import io.modelcontextprotocol.kotlin.sdk.types.CallToolRequestParams
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@DisplayName("PhoneControl and PhoneGuard")
class PhoneControlTest {
    private class RecordingCursor(
        private val stuck: Boolean = false,
    ) : PhoneCursor {
        val calls = mutableListOf<String>()

        override suspend fun glideTo(
            x: Float,
            y: Float,
        ) {
            calls += "glide $x,$y"
            if (stuck) awaitCancellation()
        }

        override fun press() {
            calls += "press"
        }

        override fun follow(
            x: Float,
            y: Float,
            durationMs: Long,
        ) {
            calls += "follow $x,$y"
        }
    }

    @AfterEach
    fun tearDown() {
        PhoneControl.cursor = null
        PhoneControl.resume()
    }

    private fun node(
        id: String,
        bounds: BoundsData,
        children: List<AccessibilityNodeData> = emptyList(),
    ) = AccessibilityNodeData(id = id, bounds = bounds, children = children)

    @Test
    fun `the cursor arrives before it presses`() =
        runTest {
            val cursor = RecordingCursor().also { PhoneControl.cursor = it }

            PhoneControl.pointTo(10f, 20f)

            assertEquals(listOf("glide 10.0,20.0", "press"), cursor.calls)
        }

    @Test
    fun `a stuck cursor does not hold the action back`() =
        runTest {
            val cursor = RecordingCursor(stuck = true).also { PhoneControl.cursor = it }

            PhoneControl.pointTo(1f, 2f)

            assertEquals("press", cursor.calls.last())
        }

    @Test
    fun `a node is pointed at in its centre`() =
        runTest {
            val cursor = RecordingCursor().also { PhoneControl.cursor = it }
            val child = node("target", BoundsData(100, 200, 300, 400))
            val window =
                WindowData(
                    windowId = 1,
                    windowType = "APPLICATION",
                    tree = node("root", BoundsData(0, 0, 1000, 2000), listOf(child)),
                    focused = true,
                )

            PhoneControl.pointToNode("target", listOf(window))

            assertEquals("glide 200.0,300.0", cursor.calls.first())
        }

    @Test
    fun `stop refuses until the server starts again`() {
        assertNull(PhoneControl.refusal())
        PhoneControl.halt()
        assertTrue(PhoneControl.refusal()!!.isFailure)
        PhoneControl.resume()
        assertNull(PhoneControl.refusal())
    }

    @Test
    fun `banks and wallets are sensitive, everyday apps are not`() {
        listOf("viva.republica.toss", "com.kakaobank.channel", "com.kbstar.kbbank", "com.paypal.android.p2pmobile")
            .forEach { assertTrue(SensitiveApps.isSensitive(it), it) }
        listOf("com.google.android.youtube", "com.kakao.talk", "com.android.settings", "com.sec.android.app.launcher")
            .forEach { assertFalse(SensitiveApps.isSensitive(it), it) }
    }

    @Test
    fun `in front of a bank only leaving works`() {
        val bank = { listOf("com.kakaobank.channel") }

        assertNotNull(PhoneGuard.refusal("tap", null, false, bank))
        assertNotNull(PhoneGuard.refusal("get_screen_state", null, false, bank))
        assertNull(PhoneGuard.refusal("press_home", null, false, bank))
        assertNull(PhoneGuard.refusal("open_app", "com.google.android.youtube", false, bank))
        assertNotNull(PhoneGuard.refusal("open_app", "viva.republica.toss", false) { emptyList() })
    }

    @Test
    fun `a refused call never reaches the tool`() =
        runTest {
            PhoneControl.halt()
            var ran = false
            val handler =
                guardedToolHandler("tap", { emptyList() }) {
                    ran = true
                    CallToolResult(content = emptyList())
                }

            val result = handler(CallToolRequest(CallToolRequestParams(name = "tap")))

            assertFalse(ran)
            assertEquals(true, result.isError)
        }
}
