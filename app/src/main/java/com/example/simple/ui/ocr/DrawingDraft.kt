package com.example.simple.ui.ocr

data class OcrPartRow(
    val indexNo: Int?,
    val sym: String,
    val partName: String,
    val quantity: Int?
)

data class DrawingDraft(
    val drawingNumber: String,
    val parts: List<OcrPartRow>
)
