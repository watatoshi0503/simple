package com.example.simple.network

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingListDtosTest {

    private val gson = Gson()
    private val listType = object : TypeToken<List<DrawingListItemResponse>>() {}.type

    @Test
    fun `一覧のJSONがDTOに読み込めてDrawingItemに変換できる`() {
        val json = """
            [{"drawing_id": 9, "drawing_number": "561-88-86114", "drawing_name": "BRACKET", "part_count": 3}]
        """.trimIndent()

        val dtos: List<DrawingListItemResponse> = gson.fromJson(json, listType)
        assertEquals(1, dtos.size)
        assertEquals("561-88-86114", dtos[0].drawingNumber)
        assertEquals(3, dtos[0].partCount)

        val items = toDrawingItems(dtos)
        assertEquals(1, items.size)
        assertEquals("561-88-86114", items[0].drawingNumber)
    }

    @Test
    fun `一覧が空の配列でも空のリストになる`() {
        val dtos: List<DrawingListItemResponse> = gson.fromJson("[]", listType)
        assertTrue(toDrawingItems(dtos).isEmpty())
    }

    @Test
    fun `詳細のJSONがDTOに読み込めてRequiredPartに変換できる(index_noがindexになる)`() {
        val json = """
            {"drawing_id": 9, "drawing_number": "561-88-86114", "drawing_name": "BRACKET",
             "parts": [{"index_no": 1, "sym": "A", "part_name": "BOLT", "quantity": 2}]}
        """.trimIndent()

        val dto = gson.fromJson(json, DrawingDetailResponse::class.java)
        assertEquals("561-88-86114", dto.drawingNumber)
        assertEquals(1, dto.parts.size)

        val parts = toRequiredParts(dto.parts)
        assertEquals(1, parts.size)
        assertEquals(1, parts[0].index)
        assertEquals("A", parts[0].sym)
        assertEquals("BOLT", parts[0].partName)
        assertEquals(2, parts[0].quantity)
    }

    @Test
    fun `部品が0件の詳細でも空のリストになる`() {
        val json = """
            {"drawing_id": 9, "drawing_number": "561-88-86114", "drawing_name": "BRACKET", "parts": []}
        """.trimIndent()

        val dto = gson.fromJson(json, DrawingDetailResponse::class.java)
        assertTrue(toRequiredParts(dto.parts).isEmpty())
    }
}
