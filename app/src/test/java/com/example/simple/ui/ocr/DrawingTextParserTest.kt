package com.example.simple.ui.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingTextParserTest {

    // ---- extractPartNo: 6枚すべての図番 + スクリーンショット7のノイズ事例 ----

    @Test
    fun extractPartNo_allSixReferenceDrawings() {
        assertEquals("561-88-86114", DrawingTextParser.extractPartNo("PART NO.\n561-88-86114"))
        assertEquals("569-92-88152", DrawingTextParser.extractPartNo("PART NO.\n569-92-88152"))
        assertEquals("569-54-88243", DrawingTextParser.extractPartNo("PART NO.\n569-54-88243"))
        assertEquals("561-61-8A422", DrawingTextParser.extractPartNo("PART NO.\n561-61-8A422"))
        assertEquals("426-62-31352", DrawingTextParser.extractPartNo("PART NO.\n426-62-31352"))
        assertEquals("42C-46-12611", DrawingTextParser.extractPartNo("PART NO.\n42C-46-12611"))
    }

    @Test
    fun extractPartNo_handlesScreenshot7NoiseAndBorders() {
        val noisy = """
            1/1
            PART NO.
            H42C- 46-12611 A
        """.trimIndent()
        assertEquals("42C-46-12611", DrawingTextParser.extractPartNo(noisy))
    }

    @Test
    fun extractPartNo_ignoresDatesAndKesStandards() {
        val text = """
            DATE 2009-12-24
            KES 04.343
            PART NO.
            1/1 561-61-8A422 △
        """.trimIndent()
        assertEquals("561-61-8A422", DrawingTextParser.extractPartNo(text))
    }

    // ---- findHeaderLineAnchor: 部品表ヘッダー行の検出と表題欄誤認防止 ----

    @Test
    fun findHeaderLineAnchor_detectsBomHeaderAndIgnoresTitleBlock() {
        val lines = listOf(
            // 表題欄の偽ヘッダー候補（下部）
            OcrBox("MASS(kg)", 450f, 1200f, 560f, 1230f),
            OcrBox("PART NAME", 950f, 1300f, 1100f, 1330f),
            // 部品表の本当のヘッダー行（中央付近）
            OcrBox("PART NAME", 500f, 700f, 650f, 730f),
            OcrBox("Q'TY/SET", 860f, 700f, 940f, 730f),
            OcrBox("MASS(kg)", 960f, 700f, 1060f, 730f)
        )
        val elements = listOf(
            OcrBox("INDEX", 120f, 700f, 190f, 730f),
            OcrBox("SYM.", 280f, 700f, 340f, 730f),
            OcrBox("PART", 500f, 700f, 565f, 730f),
            OcrBox("NAME", 575f, 700f, 650f, 730f),
            OcrBox("MATERIAL", 710f, 700f, 830f, 730f),
            OcrBox("Q'TY/SET", 860f, 700f, 940f, 730f),
            OcrBox("MASS(kg)", 960f, 700f, 1060f, 730f),
            OcrBox("REMARKS", 1120f, 700f, 1250f, 730f),
            // 表題欄のノイズ
            OcrBox("PART", 950f, 1300f, 1015f, 1330f),
            OcrBox("NAME", 1025f, 1300f, 1100f, 1330f)
        )

        val anchor = DrawingTextParser.findHeaderLineAnchor(
            lines = lines,
            elements = elements,
            imageWidth = 1600,
            imageHeight = 1600
        )

        assertNotNull(anchor)
        anchor!!
        assertEquals(700f + 15f, anchor.headerCenterY, 5f)
        assertTrue(kotlin.math.abs(anchor.tiltAngleDeg) < 1.0f)
        assertNotNull(anchor.matchFor(BomColumnType.INDEX))
        assertNotNull(anchor.matchFor(BomColumnType.SYM))
        assertNotNull(anchor.matchFor(BomColumnType.PART_NAME))
        assertNotNull(anchor.matchFor(BomColumnType.MATERIAL))
        assertNotNull(anchor.matchFor(BomColumnType.QTY))
    }

    @Test
    fun findHeaderLineAnchor_estimatesTiltAngleForTiltedPhoto() {
        // 約5度右下がりに傾いたヘッダー行
        val elements = listOf(
            OcrBox("INDEX", 200f, 600f, 260f, 625f),
            OcrBox("SYM.", 380f, 616f, 440f, 641f),
            OcrBox("MATERIAL", 760f, 649f, 860f, 674f),
            OcrBox("Q'TY/SET", 900f, 661f, 970f, 686f),
            OcrBox("REMARKS", 1140f, 682f, 1240f, 707f)
        )

        val anchor = DrawingTextParser.findHeaderLineAnchor(
            lines = emptyList(),
            elements = elements,
            imageWidth = 1600,
            imageHeight = 1400
        )

        assertNotNull(anchor)
        anchor!!
        assertTrue("Expected positive tilt around 5 deg, got ${anchor.tiltAngleDeg}", anchor.tiltAngleDeg in 3.5f..6.5f)
    }

    @Test
    fun findPartNoLabelAnchor_findsSplitOrCombinedLabel() {
        val elements = listOf(
            OcrBox("PART", 1100f, 1280f, 1160f, 1305f),
            OcrBox("NO.", 1170f, 1280f, 1215f, 1305f)
        )
        val box = DrawingTextParser.findPartNoLabelAnchor(
            lines = emptyList(),
            elements = elements,
            minY = 800f,
            imageWidth = 1600,
            imageHeight = 1500
        )
        assertNotNull(box)
        assertEquals(1100f, box!!.left, 0.1f)
        assertEquals(1215f, box.right, 0.1f)

        // minY より上（部品表エリア）は無視する
        val ignored = DrawingTextParser.findPartNoLabelAnchor(
            lines = emptyList(),
            elements = elements,
            minY = 1400f,
            imageWidth = 1600,
            imageHeight = 1500
        )
        assertNull(ignored)
    }

    // ---- cleanSym / cleanPartName / cleanPositiveInt ----

    @Test
    fun cleanSym_preservesAlphanumericPartNumbers() {
        assertEquals("561-61-8A422-02", DrawingTextParser.cleanSym("561-61-8A422-02"))
        assertEquals("42C-46-12611-01", DrawingTextParser.cleanSym("42C - 46 - 12611 - 01"))
        assertEquals("195-979-7620", DrawingTextParser.cleanSym("|195-979-7620"))
        assertEquals("01571-01016", DrawingTextParser.cleanSym("01571-01016"))
        assertEquals("01580-01210", DrawingTextParser.cleanSym("D1580-01210"))
        assertEquals("01580-01210", DrawingTextParser.cleanSym("01580-0121D"))
        assertEquals("01572-21019", DrawingTextParser.cleanSym("O1572-21019"))
        assertEquals("08193-21010", DrawingTextParser.cleanSym("08193-2101D"))
    }

    @Test
    fun cleanPartName_fixesSafeTyposWithoutCorruptingOtherWords() {
        assertEquals("PLATE", DrawingTextParser.cleanPartName("PIATE"))
        assertEquals("SEAT", DrawingTextParser.cleanPartName("5EAT"))
        assertEquals("CLIP", DrawingTextParser.cleanPartName("CL1P"))
        assertEquals("SPACER", DrawingTextParser.cleanPartName("5PACER"))
        assertEquals("BRACKET", DrawingTextParser.cleanPartName("BRACKEI"))
        assertEquals("NUT", DrawingTextParser.cleanPartName("NUT"))

        // 旧実装の .contains("IP") / .contains("PL") / .contains("SE") のように他単語を破壊しないこと
        assertEquals("PIPE", DrawingTextParser.cleanPartName("PIPE"))
        assertEquals("COUPLING", DrawingTextParser.cleanPartName("COUPLING"))
        assertEquals("SENSOR", DrawingTextParser.cleanPartName("SENSOR"))
        assertEquals("CLAMP", DrawingTextParser.cleanPartName("CLAMP"))
    }

    @Test
    fun cleanPositiveInt_handlesCircledAndAnchoredDigits() {
        assertEquals("29", DrawingTextParser.cleanPositiveInt("(29)"))
        assertEquals("1", DrawingTextParser.cleanPositiveInt("QTY 1"))
        assertEquals("6", DrawingTextParser.cleanPositiveInt("6"))
        assertEquals("2", DrawingTextParser.cleanPositiveInt("Z", allowCharFallback = true))
        assertEquals("", DrawingTextParser.cleanPositiveInt("Z", allowCharFallback = false))
        assertEquals("", DrawingTextParser.cleanPositiveInt("0", allowCharFallback = true))
    }

    // ---- finalizeBomRows: PLATE除外とINDEX連番補正 ----

    @Test
    fun finalizeBomRows_excludesPlateAndRepairsMissingSequentialIndex() {
        val raw = listOf(
            ParsedBomRow(index = "4", sym = "42C-46-12611-01", partName = "PIATE", peaces = "1", material = "SPHC"),
            ParsedBomRow(index = "3", sym = "195-979-7620", partName = "SEAT", peaces = "2", material = "(SS41B)"),
            ParsedBomRow(index = "2", sym = "01571-01218", partName = "SEAT", peaces = "4", material = "STD"),
            ParsedBomRow(index = "", sym = "01571-01016", partName = "SEAT", peaces = "29", material = "STD")
        )

        val finalized = DrawingTextParser.finalizeBomRows(raw)

        assertEquals(3, finalized.size)
        assertEquals("3", finalized[0].index)
        assertEquals("195-979-7620", finalized[0].sym)
        assertEquals("2", finalized[0].peaces)

        assertEquals("2", finalized[1].index)
        assertEquals("01571-01218", finalized[1].sym)
        assertEquals("4", finalized[1].peaces)

        assertEquals("1", finalized[2].index)
        assertEquals("01571-01016", finalized[2].sym)
        assertEquals("29", finalized[2].peaces)
    }

    @Test
    fun finalizeBomRows_drawing4WithPlatesExcluded() {
        val raw = listOf(
            ParsedBomRow("8", "561-61-8A422-03", "PLATE", "1"),
            ParsedBomRow("7", "561-61-8A422-02", "SPACER", "3"),
            ParsedBomRow("6", "561-61-8A422-01", "PLATE", "1"),
            ParsedBomRow("5", "08193-21012", "CLIP", "1"),
            ParsedBomRow("4", "01580-01210", "NUT", "4"),
            ParsedBomRow("3", "01580-01008", "NUT", "3"),
            ParsedBomRow("", "01573-10206", "SEAT", "1"),
            ParsedBomRow("", "01572-21019", "SEAT", "2")
        )

        val finalized = DrawingTextParser.finalizeBomRows(raw)

        assertEquals(6, finalized.size)
        assertEquals(listOf("7", "5", "4", "3", "2", "1"), finalized.map { it.index })
        assertEquals(listOf("SPACER", "CLIP", "NUT", "NUT", "SEAT", "SEAT"), finalized.map { it.partName })
        assertEquals(listOf("3", "1", "4", "3", "1", "2"), finalized.map { it.peaces })
    }
}
