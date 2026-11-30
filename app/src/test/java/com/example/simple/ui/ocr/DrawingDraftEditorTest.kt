package com.example.simple.ui.ocr

import com.example.simple.network.DrawingRequestBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingDraftEditorTest {

    private fun validDraft() = DrawingDraft(
        drawingNumber = "DWG-001",
        parts = listOf(
            OcrPartRow(indexNo = 1, sym = "561-88-86114-07", partName = "PLATE", quantity = 2),
            OcrPartRow(indexNo = 2, sym = "561-88-86115-03", partName = "BRACKET", quantity = 4)
        )
    )

    // 1. withDrawingNumber
    @Test
    fun withDrawingNumber_updatesOnlyDrawingNumber() {
        val draft = validDraft()
        val updated = DrawingDraftEditor.withDrawingNumber(draft, "DWG-002")

        assertEquals("DWG-002", updated.drawingNumber)
        assertEquals(draft.parts, updated.parts)
    }

    // 3. withPartField(SYM) / withPartField(PART_NAME)
    @Test
    fun withPartField_sym_updatesOnlyThatRowAndField() {
        val draft = validDraft()
        val updated = DrawingDraftEditor.withPartField(draft, rowIndex = 0, field = PartField.SYM, value = "NEW-SYM")

        assertEquals("NEW-SYM", updated.parts[0].sym)
        assertEquals(draft.parts[0].partName, updated.parts[0].partName)
        assertEquals(draft.parts[0].quantity, updated.parts[0].quantity)
        assertEquals(draft.parts[0].indexNo, updated.parts[0].indexNo)
        assertEquals(draft.parts[1], updated.parts[1])
    }

    @Test
    fun withPartField_partName_updatesOnlyThatRowAndField() {
        val draft = validDraft()
        val updated = DrawingDraftEditor.withPartField(draft, rowIndex = 1, field = PartField.PART_NAME, value = "NEW-NAME")

        assertEquals("NEW-NAME", updated.parts[1].partName)
        assertEquals(draft.parts[1].sym, updated.parts[1].sym)
        assertEquals(draft.parts[0], updated.parts[0])
    }

    // 4. withPartField(QUANTITY) valid number
    @Test
    fun withPartField_quantity_validNumber_setsParsedInt() {
        val draft = validDraft()
        val updated = DrawingDraftEditor.withPartField(draft, rowIndex = 0, field = PartField.QUANTITY, value = "10")

        assertEquals(10, updated.parts[0].quantity)
    }

    // 5. withPartField(QUANTITY) invalid/blank reverts to null
    @Test
    fun withPartField_quantity_invalidText_setsNull() {
        val draft = validDraft()
        val updated = DrawingDraftEditor.withPartField(draft, rowIndex = 0, field = PartField.QUANTITY, value = "abc")

        assertNull(updated.parts[0].quantity)
    }

    @Test
    fun withPartField_quantity_blank_setsNull() {
        val draft = validDraft()
        val updated = DrawingDraftEditor.withPartField(draft, rowIndex = 0, field = PartField.QUANTITY, value = "   ")

        assertNull(updated.parts[0].quantity)
    }

    // 6. withPartField(INDEX_NO) valid/invalid
    @Test
    fun withPartField_indexNo_validNumber_setsParsedInt() {
        val draft = validDraft()
        val updated = DrawingDraftEditor.withPartField(draft, rowIndex = 0, field = PartField.INDEX_NO, value = "9")

        assertEquals(9, updated.parts[0].indexNo)
    }

    @Test
    fun withPartField_indexNo_invalidText_setsNull() {
        val draft = validDraft()
        val updated = DrawingDraftEditor.withPartField(draft, rowIndex = 0, field = PartField.INDEX_NO, value = "x")

        assertNull(updated.parts[0].indexNo)
    }

    // 7. withPartField out-of-range rowIndex
    @Test
    fun withPartField_outOfRangeRowIndex_returnsDraftUnchanged() {
        val draft = validDraft()

        assertEquals(draft, DrawingDraftEditor.withPartField(draft, rowIndex = -1, field = PartField.SYM, value = "X"))
        assertEquals(draft, DrawingDraftEditor.withPartField(draft, rowIndex = draft.parts.size, field = PartField.SYM, value = "X"))
    }

    // 8. addRow appends empty row, existing rows unchanged
    @Test
    fun addRow_appendsEmptyRowAtEnd_existingRowsUnchanged() {
        val draft = validDraft()
        val updated = DrawingDraftEditor.addRow(draft)

        assertEquals(3, updated.parts.size)
        assertEquals(draft.parts[0], updated.parts[0])
        assertEquals(draft.parts[1], updated.parts[1])
        val newRow = updated.parts[2]
        assertNull(newRow.indexNo)
        assertEquals("", newRow.sym)
        assertEquals("", newRow.partName)
        assertNull(newRow.quantity)
    }

    // 9. addRow called twice, order preserved
    @Test
    fun addRow_calledTwice_appendsTwoRowsInOrder() {
        val draft = validDraft()
        val updated = DrawingDraftEditor.addRow(DrawingDraftEditor.addRow(draft))

        assertEquals(4, updated.parts.size)
        assertEquals(draft.parts[0], updated.parts[0])
        assertEquals(draft.parts[1], updated.parts[1])
    }

    // 10. deleteRow removes only that row, others shift correctly
    @Test
    fun deleteRow_middleRow_removesOnlyThatRowAndShiftsRest() {
        val draft = validDraft().let { DrawingDraftEditor.addRow(it) } // 3行にする
        val middleRow = draft.parts[1]
        val updated = DrawingDraftEditor.deleteRow(draft, rowIndex = 1)

        assertEquals(2, updated.parts.size)
        assertTrue(updated.parts.none { it == middleRow })
        assertEquals(draft.parts[0], updated.parts[0])
        assertEquals(draft.parts[2], updated.parts[1])
    }

    @Test
    fun deleteRow_firstRow_removesFirstAndShiftsRest() {
        val draft = validDraft()
        val updated = DrawingDraftEditor.deleteRow(draft, rowIndex = 0)

        assertEquals(1, updated.parts.size)
        assertEquals(draft.parts[1], updated.parts[0])
    }

    @Test
    fun deleteRow_lastRow_removesLastOnly() {
        val draft = validDraft()
        val updated = DrawingDraftEditor.deleteRow(draft, rowIndex = draft.parts.size - 1)

        assertEquals(1, updated.parts.size)
        assertEquals(draft.parts[0], updated.parts[0])
    }

    // 11. deleteRow on the only remaining row results in empty list
    @Test
    fun deleteRow_onlyRow_resultsInEmptyPartsList() {
        val draft = validDraft().copy(parts = listOf(OcrPartRow(1, "A", "B", 1)))
        val updated = DrawingDraftEditor.deleteRow(draft, rowIndex = 0)

        assertTrue(updated.parts.isEmpty())
    }

    // 12. deleteRow out-of-range rowIndex
    @Test
    fun deleteRow_outOfRangeIndex_returnsDraftUnchanged() {
        val draft = validDraft()

        assertEquals(draft, DrawingDraftEditor.deleteRow(draft, rowIndex = -1))
        assertEquals(draft, DrawingDraftEditor.deleteRow(draft, rowIndex = draft.parts.size))
    }

    // 13. parseQuantityInput valid numbers (with surrounding whitespace)
    @Test
    fun parseQuantityInput_validNumber_returnsInt() {
        assertEquals(12, DrawingDraftEditor.parseQuantityInput("12"))
        assertEquals(12, DrawingDraftEditor.parseQuantityInput(" 12 "))
    }

    // 14. parseQuantityInput blank/whitespace
    @Test
    fun parseQuantityInput_blank_returnsNull() {
        assertNull(DrawingDraftEditor.parseQuantityInput(""))
        assertNull(DrawingDraftEditor.parseQuantityInput("   "))
    }

    // 15. parseQuantityInput non-numeric / decimal
    @Test
    fun parseQuantityInput_nonNumeric_returnsNull() {
        assertNull(DrawingDraftEditor.parseQuantityInput("abc"))
        assertNull(DrawingDraftEditor.parseQuantityInput("12.5"))
    }

    // 16. parseQuantityInput permissive on range (0 / negative) — range check is warningsOf's job
    @Test
    fun parseQuantityInput_zeroOrNegative_parsesAsIs() {
        assertEquals(0, DrawingDraftEditor.parseQuantityInput("0"))
        assertEquals(-3, DrawingDraftEditor.parseQuantityInput("-3"))
    }

    // 17. warningsOf on a fully valid draft
    @Test
    fun warningsOf_validDraft_returnsEmptyList() {
        assertTrue(DrawingDraftEditor.warningsOf(validDraft()).isEmpty())
    }

    // 18. warningsOf blank drawingNumber
    @Test
    fun warningsOf_blankDrawingNumber_includesMessage() {
        val warnings = DrawingDraftEditor.warningsOf(validDraft().copy(drawingNumber = "  "))
        assertTrue(warnings.any { it.contains("図面番号") })
    }

    // 20. warningsOf empty parts
    @Test
    fun warningsOf_emptyParts_includesMessage() {
        val warnings = DrawingDraftEditor.warningsOf(validDraft().copy(parts = emptyList()))
        assertTrue(warnings.any { it.contains("部品") })
    }

    // 21. warningsOf row with null indexNo
    @Test
    fun warningsOf_rowWithNullIndexNo_includesRowLabeledMessage() {
        val draft = validDraft().copy(
            parts = listOf(OcrPartRow(indexNo = null, sym = "A", partName = "B", quantity = 1))
        )
        val warnings = DrawingDraftEditor.warningsOf(draft)
        assertTrue(warnings.any { it.contains("1行目") && it.contains("INDEX") })
    }

    // 22. warningsOf row with blank sym
    @Test
    fun warningsOf_rowWithBlankSym_includesMessage() {
        val draft = validDraft().copy(
            parts = listOf(OcrPartRow(indexNo = 1, sym = "  ", partName = "B", quantity = 1))
        )
        val warnings = DrawingDraftEditor.warningsOf(draft)
        assertTrue(warnings.any { it.contains("1行目") && it.contains("SYM") })
    }

    // 23. warningsOf row with blank partName
    @Test
    fun warningsOf_rowWithBlankPartName_includesMessage() {
        val draft = validDraft().copy(
            parts = listOf(OcrPartRow(indexNo = 1, sym = "A", partName = "", quantity = 1))
        )
        val warnings = DrawingDraftEditor.warningsOf(draft)
        assertTrue(warnings.any { it.contains("1行目") && it.contains("PART NAME") })
    }

    // 24. warningsOf row with null or non-positive quantity
    @Test
    fun warningsOf_rowWithNullOrZeroQuantity_includesMessage() {
        val nullQuantity = validDraft().copy(
            parts = listOf(OcrPartRow(indexNo = 1, sym = "A", partName = "B", quantity = null))
        )
        val zeroQuantity = validDraft().copy(
            parts = listOf(OcrPartRow(indexNo = 1, sym = "A", partName = "B", quantity = 0))
        )

        assertTrue(DrawingDraftEditor.warningsOf(nullQuantity).any { it.contains("1行目") && it.contains("個数") })
        assertTrue(DrawingDraftEditor.warningsOf(zeroQuantity).any { it.contains("1行目") && it.contains("個数") })
    }

    // 25. warningsOf duplicate indexNo across rows
    @Test
    fun warningsOf_duplicateIndexNo_includesMessageForDuplicateRow() {
        val draft = validDraft().copy(
            parts = listOf(
                OcrPartRow(indexNo = 1, sym = "A", partName = "B", quantity = 1),
                OcrPartRow(indexNo = 1, sym = "C", partName = "D", quantity = 2)
            )
        )
        val warnings = DrawingDraftEditor.warningsOf(draft)
        assertTrue(warnings.any { it.contains("2行目") && it.contains("重複") })
    }

    // 26. warningsOf returns every problem, not just the first (unlike DrawingRequestBuilder.build())
    @Test
    fun warningsOf_multipleProblems_returnsAllOfThem() {
        val draft = DrawingDraft(
            drawingNumber = "",
            parts = listOf(
                OcrPartRow(indexNo = null, sym = "", partName = "", quantity = null)
            )
        )
        val warnings = DrawingDraftEditor.warningsOf(draft)

        assertTrue(warnings.any { it.contains("図面番号") })
        assertTrue(warnings.any { it.contains("INDEX") })
        assertTrue(warnings.any { it.contains("SYM") })
        assertTrue(warnings.any { it.contains("PART NAME") })
        assertTrue(warnings.any { it.contains("個数") })
    }

    // 27. warningsOf and DrawingRequestBuilder.build() must agree on validity (drift guard)
    @Test
    fun warningsOf_agreesWithDrawingRequestBuilder_forInvalidDraft() {
        val draft = validDraft().copy(drawingNumber = "")

        assertTrue(DrawingDraftEditor.warningsOf(draft).isNotEmpty())
        assertTrue(DrawingRequestBuilder.build(draft).isFailure)
    }

    @Test
    fun warningsOf_agreesWithDrawingRequestBuilder_forValidDraft() {
        val draft = validDraft()

        assertTrue(DrawingDraftEditor.warningsOf(draft).isEmpty())
        assertTrue(DrawingRequestBuilder.build(draft).isSuccess)
    }
}
