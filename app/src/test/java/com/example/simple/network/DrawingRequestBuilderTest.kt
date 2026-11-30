package com.example.simple.network

import com.example.simple.ui.ocr.DrawingDraft
import com.example.simple.ui.ocr.OcrPartRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingRequestBuilderTest {

    private fun validDraft() = DrawingDraft(
        drawingNumber = "  DWG-001  ",
        parts = listOf(
            OcrPartRow(indexNo = 1, sym = "  561-88-86114-07  ", partName = "  PLATE  ", quantity = 2),
            OcrPartRow(indexNo = 2, sym = "561-88-86115-03", partName = "BRACKET", quantity = 4)
        )
    )

    @Test
    fun build_validDraft_trimsAndSucceeds() {
        val request = DrawingRequestBuilder.build(validDraft()).getOrThrow()

        assertEquals("DWG-001", request.drawingNumber)
        assertEquals("DWG-001", request.drawingName)
        assertEquals(2, request.parts.size)
        assertEquals("561-88-86114-07", request.parts[0].sym)
        assertEquals("PLATE", request.parts[0].partName)
    }

    @Test
    fun build_blankDrawingNumber_fails() {
        val error = DrawingRequestBuilder.build(validDraft().copy(drawingNumber = "   ")).exceptionOrNull()
        assertTrue(error?.message.orEmpty().contains("図面番号"))
    }

    @Test
    fun build_setsDrawingNameToTrimmedDrawingNumber() {
        val request = DrawingRequestBuilder.build(validDraft().copy(drawingNumber = "  DWG-999  ")).getOrThrow()
        assertEquals("DWG-999", request.drawingName)
        assertEquals("DWG-999", request.drawingNumber)
    }

    @Test
    fun build_emptyParts_fails() {
        val error = DrawingRequestBuilder.build(validDraft().copy(parts = emptyList())).exceptionOrNull()
        assertTrue(error?.message.orEmpty().contains("部品"))
    }

    @Test
    fun build_nullIndexNo_fails_withRowNumberInMessage() {
        val draft = validDraft().copy(
            parts = listOf(OcrPartRow(indexNo = null, sym = "A", partName = "B", quantity = 1))
        )
        val error = DrawingRequestBuilder.build(draft).exceptionOrNull()
        assertTrue(error?.message.orEmpty().contains("1行目"))
    }

    @Test
    fun build_blankSym_fails() {
        val draft = validDraft().copy(
            parts = listOf(OcrPartRow(indexNo = 1, sym = "  ", partName = "B", quantity = 1))
        )
        val error = DrawingRequestBuilder.build(draft).exceptionOrNull()
        assertTrue(error?.message.orEmpty().contains("SYM"))
    }

    @Test
    fun build_blankPartName_fails() {
        val draft = validDraft().copy(
            parts = listOf(OcrPartRow(indexNo = 1, sym = "A", partName = "", quantity = 1))
        )
        val error = DrawingRequestBuilder.build(draft).exceptionOrNull()
        assertTrue(error?.message.orEmpty().contains("PART NAME"))
    }

    @Test
    fun build_nullQuantity_fails() {
        val draft = validDraft().copy(
            parts = listOf(OcrPartRow(indexNo = 1, sym = "A", partName = "B", quantity = null))
        )
        val error = DrawingRequestBuilder.build(draft).exceptionOrNull()
        assertTrue(error?.message.orEmpty().contains("個数"))
    }

    @Test
    fun build_quantityLessThanOne_fails() {
        val draft = validDraft().copy(
            parts = listOf(OcrPartRow(indexNo = 1, sym = "A", partName = "B", quantity = 0))
        )
        val error = DrawingRequestBuilder.build(draft).exceptionOrNull()
        assertTrue(error?.message.orEmpty().contains("個数"))
    }

    @Test
    fun build_duplicateIndexNo_fails_withRowNumberAndIndexInMessage() {
        val draft = validDraft().copy(
            parts = listOf(
                OcrPartRow(indexNo = 1, sym = "A", partName = "B", quantity = 1),
                OcrPartRow(indexNo = 1, sym = "C", partName = "D", quantity = 2)
            )
        )
        val error = DrawingRequestBuilder.build(draft).exceptionOrNull()
        assertTrue(error?.message.orEmpty().contains("2行目"))
        assertTrue(error?.message.orEmpty().contains("重複"))
    }
}
