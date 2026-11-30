package com.example.simple.network

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoxWeightResponseTest {

    private val gson = Gson()
    private val listType = object : TypeToken<List<BoxWeightResponse>>() {}.type

    @Test
    fun `通常の2件が正しく読める`() {
        val json = """
            [
                {"box_id":"BOX-01","part_number":"01573-12307","weight_g":1234.5,"age_seconds":2.3},
                {"box_id":"BOX-02","part_number":"01573-12308","weight_g":987.6,"age_seconds":5.1}
            ]
        """.trimIndent()

        val result: List<BoxWeightResponse> = gson.fromJson(json, listType)

        assertEquals(2, result.size)
        assertEquals("BOX-01", result[0].boxId)
        assertEquals("01573-12307", result[0].partNumber)
        assertEquals(1234.5, result[0].weightG, 0.0)
        assertEquals(2.3, result[0].ageSeconds, 0.0)
        assertEquals("BOX-02", result[1].boxId)
        assertEquals("01573-12308", result[1].partNumber)
        assertEquals(987.6, result[1].weightG, 0.0)
        assertEquals(5.1, result[1].ageSeconds, 0.0)
    }

    @Test
    fun `part_numberがnullでも読める`() {
        val json = """
            [{"box_id":"BOX-01","part_number":null,"weight_g":0.0,"age_seconds":1.0}]
        """.trimIndent()

        val result: List<BoxWeightResponse> = gson.fromJson(json, listType)

        assertEquals(1, result.size)
        assertNull(result[0].partNumber)
    }

    @Test
    fun `空の配列が空のリストになる`() {
        val json = "[]"

        val result: List<BoxWeightResponse> = gson.fromJson(json, listType)

        assertEquals(0, result.size)
    }

    @Test
    fun `weight_gが0とマイナスの値でもそのまま読める`() {
        val json = """
            [
                {"box_id":"BOX-01","part_number":"01573-12307","weight_g":0.0,"age_seconds":1.0},
                {"box_id":"BOX-02","part_number":"01573-12308","weight_g":-3.2,"age_seconds":1.0}
            ]
        """.trimIndent()

        val result: List<BoxWeightResponse> = gson.fromJson(json, listType)

        assertEquals(0.0, result[0].weightG, 0.0)
        assertEquals(-3.2, result[1].weightG, 0.0)
    }
}
