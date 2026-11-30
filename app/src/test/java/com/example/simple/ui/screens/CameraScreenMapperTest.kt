package com.example.simple.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraScreenMapperTest {

    // 1. drawingNumber ← partNo
    @Test
    fun toDrawingDraft_setsDrawingNumberFromPartNo() {
        val draft = toDrawingDraft(partNo = "DWG-001", rows = emptyList())

        assertEquals("DWG-001", draft.drawingNumber)
    }

    // 3. empty rows -> empty parts
    @Test
    fun toDrawingDraft_emptyRows_returnsEmptyPartsList() {
        val draft = toDrawingDraft(partNo = "DWG-001", rows = emptyList())

        assertTrue(draft.parts.isEmpty())
    }

    // 4. valid row: index/quantity become Int, sym/partName pass through
    @Test
    fun toDrawingDraft_validRow_convertsIndexAndQuantityToInt() {
        val row = RawPartRow(index = "1", sym = "561-88-86114-07", partName = "PLATE", quantity = "4")
        val draft = toDrawingDraft(partNo = "DWG-001", rows = listOf(row))

        val part = draft.parts[0]
        assertEquals(1, part.indexNo)
        assertEquals("561-88-86114-07", part.sym)
        assertEquals("PLATE", part.partName)
        assertEquals(4, part.quantity)
    }

    // 5. multiple rows preserve order
    @Test
    fun toDrawingDraft_multipleRows_preservesOrder() {
        val rows = listOf(
            RawPartRow(index = "1", sym = "A", partName = "PLATE", quantity = "2"),
            RawPartRow(index = "2", sym = "B", partName = "BRACKET", quantity = "3")
        )
        val draft = toDrawingDraft(partNo = "DWG-001", rows = rows)

        assertEquals(1, draft.parts[0].indexNo)
        assertEquals("A", draft.parts[0].sym)
        assertEquals(2, draft.parts[1].indexNo)
        assertEquals("B", draft.parts[1].sym)
    }

    // 6. blank or non-numeric index -> indexNo null
    @Test
    fun toDrawingDraft_blankOrNonNumericIndex_setsIndexNoNull() {
        val blank = RawPartRow(index = "", sym = "A", partName = "B", quantity = "1")
        val nonNumeric = RawPartRow(index = "abc", sym = "A", partName = "B", quantity = "1")
        val draft = toDrawingDraft(partNo = "DWG-001", rows = listOf(blank, nonNumeric))

        assertNull(draft.parts[0].indexNo)
        assertNull(draft.parts[1].indexNo)
    }

    // 7. blank or non-numeric quantity -> quantity null
    @Test
    fun toDrawingDraft_blankOrNonNumericQuantity_setsQuantityNull() {
        val blank = RawPartRow(index = "1", sym = "A", partName = "B", quantity = "")
        val nonNumeric = RawPartRow(index = "1", sym = "A", partName = "B", quantity = "xyz")
        val draft = toDrawingDraft(partNo = "DWG-001", rows = listOf(blank, nonNumeric))

        assertNull(draft.parts[0].quantity)
        assertNull(draft.parts[1].quantity)
    }

    // 8. numeric string with surrounding spaces is trimmed before parsing (matches DrawingDraftEditor.parseIntInput)
    @Test
    fun toDrawingDraft_numericStringWithSurroundingSpaces_trimsBeforeParsing() {
        val row = RawPartRow(index = " 12 ", sym = "A", partName = "B", quantity = " 3 ")
        val draft = toDrawingDraft(partNo = "DWG-001", rows = listOf(row))

        assertEquals(12, draft.parts[0].indexNo)
        assertEquals(3, draft.parts[0].quantity)
    }

    // 8b. whitespace-only string -> null
    @Test
    fun toDrawingDraft_whitespaceOnlyIndexOrQuantity_setsNull() {
        val row = RawPartRow(index = "   ", sym = "A", partName = "B", quantity = "   ")
        val draft = toDrawingDraft(partNo = "DWG-001", rows = listOf(row))

        assertNull(draft.parts[0].indexNo)
        assertNull(draft.parts[0].quantity)
    }

    // 9. blank partNo passes through as-is (validation is DrawingConfirmScreen's responsibility)
    @Test
    fun toDrawingDraft_blankPartNo_passesThroughAsIs() {
        val draft = toDrawingDraft(partNo = "", rows = emptyList())

        assertEquals("", draft.drawingNumber)
    }
}
