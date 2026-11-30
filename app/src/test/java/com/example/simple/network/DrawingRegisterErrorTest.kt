package com.example.simple.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingRegisterErrorTest {

    @Test
    fun classifyHttpError_409_isAlreadyRegistered() {
        assertTrue(classifyHttpError(409, null) is DrawingRegisterError.AlreadyRegistered)
    }

    @Test
    fun classifyHttpError_422_withValidationDetail_includesLocAndMsg() {
        val body = """{"detail":[{"type":"missing","loc":["body","drawing_name"],"msg":"Field required","input":{}}]}"""
        val error = classifyHttpError(422, body) as DrawingRegisterError.InvalidFormat
        assertTrue(error.message.contains("drawing_name"))
        assertTrue(error.message.contains("Field required"))
    }

    @Test
    fun classifyHttpError_422_withUnparsableBody_doesNotThrow() {
        assertTrue(classifyHttpError(422, "not json") is DrawingRegisterError.InvalidFormat)
    }

    @Test
    fun classifyHttpError_422_withNullBody_doesNotThrow() {
        assertTrue(classifyHttpError(422, null) is DrawingRegisterError.InvalidFormat)
    }

    @Test
    fun classifyHttpError_500_isServerError() {
        val error = classifyHttpError(500, "Internal Server Error") as DrawingRegisterError.ServerError
        assertEquals(500, error.httpCode)
    }

    @Test
    fun classifyHttpError_503_isServerError() {
        val error = classifyHttpError(503, null) as DrawingRegisterError.ServerError
        assertEquals(503, error.httpCode)
    }

    @Test
    fun classifyHttpError_404_isUnexpected() {
        val error = classifyHttpError(404, null) as DrawingRegisterError.Unexpected
        assertEquals(404, error.httpCode)
    }

    @Test
    fun checkPartCountMatch_equal_returnsNull() {
        assertNull(checkPartCountMatch(sentCount = 3, receivedCount = 3))
    }

    @Test
    fun checkPartCountMatch_mismatch_returnsPartCountMismatchWithBothNumbers() {
        val error = checkPartCountMatch(sentCount = 3, receivedCount = 2) as DrawingRegisterError.PartCountMismatch
        assertEquals(3, error.sentCount)
        assertEquals(2, error.receivedCount)
        assertTrue(error.message.contains("3"))
        assertTrue(error.message.contains("2"))
    }

    @Test
    fun network_message_suggestsResendingRatherThanDuplicateRisk() {
        val error = DrawingRegisterError.Network(RuntimeException("timeout"))
        assertTrue(error.message.contains("もう一度送信"))
    }
}
