package com.danielealbano.androidremotecontrolmcp.services.accessibility

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/** The cursor drawn on the phone while an MCP client controls it. It never sends input. */
interface PhoneCursor {
    /** Moves the cursor to the screen point and returns once it is there. */
    suspend fun glideTo(
        x: Float,
        y: Float,
    )

    /** Shows a press at the cursor's current point. */
    fun press()

    /** Moves the cursor to the point over [durationMs] without waiting, next to a gesture that does the same. */
    fun follow(
        x: Float,
        y: Float,
        durationMs: Long,
    )
}

/**
 * The state shared by everything that acts on the phone: the visible [cursor], and the stop switch. Once [halt] is
 * called every further action is refused, also those of a call that was already running, until the server starts again.
 */
object PhoneControl {
    const val HALTED_MESSAGE = "The user pressed Stop on the phone. Do not retry; ask the user first."

    /** Longest an action waits for the cursor: a cursor that is stuck must not hold the action back. */
    private const val CURSOR_TIMEOUT_MS = 800L

    @Volatile
    var cursor: PhoneCursor? = null

    @Volatile
    var isHalted = false
        private set

    fun halt() {
        isHalted = true
    }

    fun resume() {
        isHalted = false
    }

    /** The failure an action must return instead of acting, or null when it may act. */
    fun refusal(): Result<Unit>? = if (isHalted) Result.failure(IllegalStateException(HALTED_MESSAGE)) else null

    /** Moves the cursor to the point and shows a press. The cursor is only a picture: its failures are ignored. */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    suspend fun pointTo(
        x: Float,
        y: Float,
    ) {
        val shown = cursor ?: return
        try {
            withTimeoutOrNull(CURSOR_TIMEOUT_MS) { shown.glideTo(x, y) }
            shown.press()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Nothing: the action goes on without its picture
        }
    }

    fun follow(
        x: Float,
        y: Float,
        durationMs: Long,
    ) {
        runCatching { cursor?.follow(x, y, durationMs) }
    }

    /** Points at the centre of [nodeId] as [windows] last showed it; nothing when it is not there. */
    suspend fun pointToNode(
        nodeId: String,
        windows: List<WindowData>,
    ) {
        if (cursor == null) return
        val bounds = windows.firstNotNullOfOrNull { findNode(it.tree, nodeId) }?.bounds ?: return
        pointTo((bounds.left + bounds.right) / 2f, (bounds.top + bounds.bottom) / 2f)
    }

    private fun findNode(
        node: AccessibilityNodeData,
        nodeId: String,
    ): AccessibilityNodeData? =
        if (node.id == nodeId) node else node.children.firstNotNullOfOrNull { findNode(it, nodeId) }
}
