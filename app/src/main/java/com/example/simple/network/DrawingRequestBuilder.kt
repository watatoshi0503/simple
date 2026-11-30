package com.example.simple.network

import com.example.simple.ui.ocr.DrawingDraft
import com.example.simple.ui.ocr.OcrPartRow

/**
 * DrawingDraft(OCR結果)を、送信前の入力チェックをしたうえでDrawingRegisterRequestに変換する。
 * 画面には依存しない純粋なKotlin(Androidの型を使わない)。
 */
object DrawingRequestBuilder {

    fun build(draft: DrawingDraft): Result<DrawingRegisterRequest> {
        val drawingNumber = draft.drawingNumber.trim()

        if (drawingNumber.isBlank()) {
            return Result.failure(IllegalArgumentException("図面番号が入力されていません。"))
        }
        if (draft.parts.isEmpty()) {
            return Result.failure(IllegalArgumentException("部品が1件もありません。"))
        }

        val seenIndexNos = HashSet<Int>()
        val parts = ArrayList<DrawingPartInput>(draft.parts.size)

        for ((position, part) in draft.parts.withIndex()) {
            val partResult = buildPart(position = position, part = part)
            val partInput = partResult.getOrElse { return Result.failure(it) }

            if (!seenIndexNos.add(partInput.indexNo)) {
                val rowLabel = "${position + 1}行目"
                return Result.failure(
                    IllegalArgumentException("$rowLabel: INDEX ${partInput.indexNo} が他の行と重複しています。")
                )
            }

            parts.add(partInput)
        }

        return Result.success(
            // サーバーはdrawing_nameを必須にしているため、図面名の代わりに図面番号を送る(サーバー・DB・docsは変更しない)
            DrawingRegisterRequest(drawingName = drawingNumber, drawingNumber = drawingNumber, parts = parts)
        )
    }

    private fun buildPart(position: Int, part: OcrPartRow): Result<DrawingPartInput> {
        val rowLabel = "${position + 1}行目"

        val indexNo = part.indexNo
            ?: return Result.failure(IllegalArgumentException("$rowLabel: INDEXが読み取れていません。"))

        val sym = part.sym.trim()
        if (sym.isBlank()) {
            return Result.failure(IllegalArgumentException("$rowLabel: SYMが入力されていません。"))
        }

        val partName = part.partName.trim()
        if (partName.isBlank()) {
            return Result.failure(IllegalArgumentException("$rowLabel: PART NAMEが入力されていません。"))
        }

        val quantity = part.quantity
        if (quantity == null || quantity < 1) {
            return Result.failure(IllegalArgumentException("$rowLabel: 個数が正しくありません。"))
        }

        return Result.success(
            DrawingPartInput(indexNo = indexNo, sym = sym, partName = partName, quantity = quantity)
        )
    }
}
