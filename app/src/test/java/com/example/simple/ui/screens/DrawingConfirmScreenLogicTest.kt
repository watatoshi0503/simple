package com.example.simple.ui.screens

import com.example.simple.network.DrawingRegisterError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingConfirmScreenLogicTest {

    // 1. canRetryImmediately
    @Test
    fun canRetryImmediately_network_returnsTrue() {
        assertTrue(canRetryImmediately(DrawingRegisterError.Network(RuntimeException("timeout"))))
    }

    @Test
    fun canRetryImmediately_serverError_returnsTrue() {
        assertTrue(canRetryImmediately(DrawingRegisterError.ServerError(500)))
    }

    @Test
    fun canRetryImmediately_alreadyRegistered_returnsFalse() {
        assertFalse(canRetryImmediately(DrawingRegisterError.AlreadyRegistered))
    }

    @Test
    fun canRetryImmediately_invalidFormat_returnsFalse() {
        assertFalse(canRetryImmediately(DrawingRegisterError.InvalidFormat("形式が不正です")))
    }

    @Test
    fun canRetryImmediately_partCountMismatch_returnsFalse() {
        assertFalse(canRetryImmediately(DrawingRegisterError.PartCountMismatch(sentCount = 2, receivedCount = 1)))
    }

    @Test
    fun canRetryImmediately_input_returnsFalse() {
        assertFalse(canRetryImmediately(DrawingRegisterError.Input("入力内容を確認してください。")))
    }

    @Test
    fun canRetryImmediately_unexpected_returnsFalse() {
        assertFalse(canRetryImmediately(DrawingRegisterError.Unexpected(418)))
    }

    // 2. displayMessageFor(AlreadyRegistered)
    @Test
    fun displayMessageFor_alreadyRegistered_includesMessageAndGuidanceToChangeDrawingNumber() {
        val error = DrawingRegisterError.AlreadyRegistered
        val displayed = displayMessageFor(error)

        assertTrue(displayed.contains(error.message))
        assertTrue(displayed.contains("図面番号を変えてください"))
    }

    // 3. displayMessageFor(PartCountMismatch)
    @Test
    fun displayMessageFor_partCountMismatch_includesMessageAndGuidanceToAskServerTeam() {
        val error = DrawingRegisterError.PartCountMismatch(sentCount = 2, receivedCount = 1)
        val displayed = displayMessageFor(error)

        assertTrue(displayed.contains(error.message))
        assertTrue(displayed.contains("サーバー担当に確認してください"))
    }

    // 4. displayMessageFor(other errors) returns message as-is
    @Test
    fun displayMessageFor_otherErrors_returnsMessageAsIs() {
        val input = DrawingRegisterError.Input("入力内容を確認してください。")
        val invalidFormat = DrawingRegisterError.InvalidFormat("形式が不正です")
        val network = DrawingRegisterError.Network(RuntimeException("timeout"))
        val serverError = DrawingRegisterError.ServerError(500)
        val unexpected = DrawingRegisterError.Unexpected(418)

        assertEquals(input.message, displayMessageFor(input))
        assertEquals(invalidFormat.message, displayMessageFor(invalidFormat))
        assertEquals(network.message, displayMessageFor(network))
        assertEquals(serverError.message, displayMessageFor(serverError))
        assertEquals(unexpected.message, displayMessageFor(unexpected))
    }
}
