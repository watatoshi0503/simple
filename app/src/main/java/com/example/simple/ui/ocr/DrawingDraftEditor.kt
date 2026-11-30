package com.example.simple.ui.ocr

/** OcrPartRowのうち、どの項目を編集するかを表す */
enum class PartField { INDEX_NO, SYM, PART_NAME, QUANTITY }

/**
 * 確認・修正画面の状態更新を担う純粋関数群。
 * 画面(Compose/Android)には依存しない。
 *
 * 検証ルールはDrawingRequestBuilder(network側)とあえて重複させている。
 * network側がui.ocr側に依存する一方向の依存関係を保つため、ここからは
 * DrawingRequestBuilderを呼ばない。ルールを変えるときは両方を直すこと。
 */
object DrawingDraftEditor {

    fun withDrawingNumber(draft: DrawingDraft, value: String): DrawingDraft =
        draft.copy(drawingNumber = value)

    fun withPartField(draft: DrawingDraft, rowIndex: Int, field: PartField, value: String): DrawingDraft {
        if (rowIndex !in draft.parts.indices) return draft

        val row = draft.parts[rowIndex]
        val updatedRow = when (field) {
            PartField.INDEX_NO -> row.copy(indexNo = parseIntInput(value))
            PartField.SYM -> row.copy(sym = value)
            PartField.PART_NAME -> row.copy(partName = value)
            PartField.QUANTITY -> row.copy(quantity = parseIntInput(value))
        }

        return draft.copy(parts = draft.parts.toMutableList().also { it[rowIndex] = updatedRow })
    }

    fun addRow(draft: DrawingDraft): DrawingDraft =
        draft.copy(parts = draft.parts + OcrPartRow(indexNo = null, sym = "", partName = "", quantity = null))

    fun deleteRow(draft: DrawingDraft, rowIndex: Int): DrawingDraft {
        if (rowIndex !in draft.parts.indices) return draft
        return draft.copy(parts = draft.parts.filterIndexed { index, _ -> index != rowIndex })
    }

    fun parseQuantityInput(text: String): Int? = parseIntInput(text)

    private fun parseIntInput(text: String): Int? = text.trim().toIntOrNull()

    /** 送信前チェック(DrawingRequestBuilder)と同じルールで、問題点を全件集めて返す。 */
    fun warningsOf(draft: DrawingDraft): List<String> {
        val warnings = ArrayList<String>()

        if (draft.drawingNumber.isBlank()) {
            warnings.add("図面番号が入力されていません。")
        }
        if (draft.parts.isEmpty()) {
            warnings.add("部品が1件もありません。")
        }

        val seenIndexNos = HashSet<Int>()
        for ((position, row) in draft.parts.withIndex()) {
            val rowLabel = "${position + 1}行目"

            if (row.indexNo == null) {
                warnings.add("$rowLabel: INDEXが読み取れていません。")
            }
            if (row.sym.isBlank()) {
                warnings.add("$rowLabel: SYMが入力されていません。")
            }
            if (row.partName.isBlank()) {
                warnings.add("$rowLabel: PART NAMEが入力されていません。")
            }
            if (row.quantity == null || row.quantity < 1) {
                warnings.add("$rowLabel: 個数が正しくありません。")
            }

            if (row.indexNo != null && !seenIndexNos.add(row.indexNo)) {
                warnings.add("$rowLabel: INDEX ${row.indexNo} が他の行と重複しています。")
            }
        }

        return warnings
    }
}
