package com.example.simple.ui.screens

import com.example.simple.ui.ocr.DrawingDraft
import com.example.simple.ui.ocr.OcrPartRow

/** CameraScreenのEditablePartRow(private)に対応する、文字列だけの行データ。変換用。 */
internal data class RawPartRow(
    val index: String,
    val sym: String,
    val partName: String,
    val quantity: String
)

/**
 * OCR結果(文字列)から、確認・登録画面(DrawingConfirmScreen)に渡すDrawingDraftを作る。
 * index・quantityの数値化は、DrawingDraftEditor.parseIntInputと挙動を揃えるためtrim()してからtoIntOrNull()する。
 */
internal fun toDrawingDraft(partNo: String, rows: List<RawPartRow>): DrawingDraft =
    DrawingDraft(
        drawingNumber = partNo,
        parts = rows.map { row ->
            OcrPartRow(
                indexNo = row.index.trim().toIntOrNull(),
                sym = row.sym,
                partName = row.partName,
                quantity = row.quantity.trim().toIntOrNull()
            )
        }
    )
