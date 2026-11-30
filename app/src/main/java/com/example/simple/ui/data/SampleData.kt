package com.example.simple.ui.data

import com.example.simple.ui.model.DrawingItem
import com.example.simple.ui.model.ProductionHistoryItem
import com.example.simple.ui.model.RequiredPart

object SampleData {
    private val registeredPartsMap = mutableMapOf<String, List<RequiredPart>>()

    fun registerDrawingParts(drawingNumber: String, parts: List<RequiredPart>) {
        registeredPartsMap[drawingNumber] = parts
    }

    val drawings = listOf(
        DrawingItem(drawingNumber = "DWG-001"),
        DrawingItem(drawingNumber = "DWG-002"),
        DrawingItem(drawingNumber = "DWG-003"),
        DrawingItem(drawingNumber = "DWG-004"),
        DrawingItem(drawingNumber = "DWG-005")
    )

    fun partsForDrawing(drawingNumber: String): List<RequiredPart> {
        registeredPartsMap[drawingNumber]?.let { return it }

        return when (drawingNumber) {
            "DWG-001" -> listOf(
                RequiredPart(1, "A", "角パイプA", 2),
                RequiredPart(2, "B", "プレートA", 2),
                RequiredPart(3, "C", "補強板A", 4),
                RequiredPart(4, "D", "取付金具A", 2)
            )

            "DWG-002" -> listOf(
                RequiredPart(1, "A", "角パイプB", 4),
                RequiredPart(2, "B", "プレートB", 2),
                RequiredPart(3, "C", "補強板B", 4),
                RequiredPart(4, "D", "取付金具B", 2),
                RequiredPart(5, "E", "支持金具B", 2),
                RequiredPart(6, "F", "固定板B", 1)
            )

            "DWG-003" -> listOf(
                RequiredPart(1, "A", "ブラケット本体", 1),
                RequiredPart(2, "B", "補強プレート", 2),
                RequiredPart(3, "C", "固定金具", 2)
            )

            "DWG-004" -> listOf(
                RequiredPart(1, "A", "ベースプレート", 1),
                RequiredPart(2, "B", "固定金具", 4),
                RequiredPart(3, "C", "補強板", 2),
                RequiredPart(4, "D", "取付板", 2),
                RequiredPart(5, "E", "位置決め金具", 2)
            )

            else -> listOf(
                RequiredPart(1, "A", "支持部品", 2),
                RequiredPart(2, "B", "固定プレート", 2),
                RequiredPart(3, "C", "補強金具", 4),
                RequiredPart(4, "D", "取付金具", 2)
            )
        }
    }

    val productionHistory = listOf(
        ProductionHistoryItem(
            id = 1,
            dateTime = "2026/07/19 10:35",
            drawingNumber = "DWG-001",
            productName = "溶接フレームA",
            pickupCount = 2,
            result = "正常完了",
            operatorName = "作業者A",
            note = "すべての部品を正常に供給"
        ),
        ProductionHistoryItem(
            id = 2,
            dateTime = "2026/07/19 09:42",
            drawingNumber = "DWG-003",
            productName = "支持ブラケットA",
            pickupCount = 1,
            result = "正常完了",
            operatorName = "作業者B",
            note = "異常なし"
        ),
        ProductionHistoryItem(
            id = 3,
            dateTime = "2026/07/18 15:18",
            drawingNumber = "DWG-002",
            productName = "溶接フレームB",
            pickupCount = 3,
            result = "正常完了",
            operatorName = "作業者A",
            note = "3回連続で正常完了"
        ),
        ProductionHistoryItem(
            id = 4,
            dateTime = "2026/07/18 13:05",
            drawingNumber = "DWG-004",
            productName = "ベースプレートA",
            pickupCount = 1,
            result = "中断",
            operatorName = "作業者C",
            note = "設備準備未完了のため中断"
        ),
        ProductionHistoryItem(
            id = 5,
            dateTime = "2026/07/18 11:20",
            drawingNumber = "DWG-005",
            productName = "配管支持部品A",
            pickupCount = 2,
            result = "正常完了",
            operatorName = "作業者B",
            note = "異常なし"
        )
    )
}
