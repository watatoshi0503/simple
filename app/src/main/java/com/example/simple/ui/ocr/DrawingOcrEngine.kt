package com.example.simple.ui.ocr

import android.graphics.Bitmap
import android.util.Log
import com.example.simple.ui.camera.BomTableDetection
import com.example.simple.ui.camera.ColXBounds
import com.example.simple.ui.camera.RowYBounds
import com.example.simple.ui.camera.TableDetector
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class DrawingOcrResult(
    val partNo: String,
    val rows: List<ParsedBomRow>,
    val debugBitmap: Bitmap
)

/**
 * 図面1枚に対する多段階OCRパイプライン：
 * 1) 全体スキャンで部品表ヘッダー行・傾き・PART NO.位置を検出
 * 2) 傾き補正後にOpenCVで部品表グリッド（行・列境界）を抽出
 * 3) 行ストリップOCR＋個別セルOCR（丸印除去・アンカー付加レスキュー含む）で高精度認識
 */
object DrawingOcrEngine {

    private suspend fun <T> Task<T>.awaitResult(): T =
        suspendCancellableCoroutine { cont ->
            addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result)
            }
            addOnFailureListener { ex ->
                if (cont.isActive) cont.resumeWithException(ex)
            }
        }

    suspend fun recognizeDrawing(
        originalBitmap: Bitmap,
        recognizer: TextRecognizer
    ): DrawingOcrResult = withContext(Dispatchers.Default) {
        // 0. 巨大カメラ画像(4000px等)によるメモリ圧迫・OpenCV不安定を防ぐため長辺2400px以内に正規化
        val maxOrigDim = max(originalBitmap.width, originalBitmap.height)
        val workingBitmap = if (maxOrigDim > 2400) {
            val scale = 2400f / maxOrigDim.toFloat()
            Bitmap.createScaledBitmap(
                originalBitmap,
                (originalBitmap.width * scale).roundToInt().coerceAtLeast(1),
                (originalBitmap.height * scale).roundToInt().coerceAtLeast(1),
                true
            )
        } else {
            originalBitmap
        }

        // 1. 全体スキャン（長辺1800px以内にリサイズして高速かつ高精度にアンカー検出）
        val maxDim = max(workingBitmap.width, workingBitmap.height)
        val pass1Scale = if (maxDim > 1800) 1800f / maxDim.toFloat() else 1f
        val pass1Bitmap = if (pass1Scale < 1f) {
            Bitmap.createScaledBitmap(
                workingBitmap,
                (workingBitmap.width * pass1Scale).roundToInt().coerceAtLeast(1),
                (workingBitmap.height * pass1Scale).roundToInt().coerceAtLeast(1),
                true
            )
        } else {
            workingBitmap
        }

        val fullText = recognizer.process(InputImage.fromBitmap(pass1Bitmap, 0)).awaitResult()
        val (fullLines, fullElements) = extractBoxes(fullText, invScale = 1f / pass1Scale)

        val rawHeaderAnchor = DrawingTextParser.findHeaderLineAnchor(
            lines = fullLines,
            elements = fullElements,
            imageWidth = workingBitmap.width,
            imageHeight = workingBitmap.height
        )
        val rawPartNoLabel = DrawingTextParser.findPartNoLabelAnchor(
            lines = fullLines,
            elements = fullElements,
            minY = rawHeaderAnchor?.headerCenterY ?: (workingBitmap.height * 0.45f),
            imageWidth = workingBitmap.width,
            imageHeight = workingBitmap.height
        )

        // 2. 傾き補正
        val tiltAngle = rawHeaderAnchor?.tiltAngleDeg ?: 0f
        val deskewedBitmap = try {
            TableDetector.deskewBitmap(workingBitmap, tiltAngle)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.w("DrawingOcrEngine", "deskewBitmap failed, using workingBitmap", t)
            workingBitmap
        }
        val headerAnchor = rawHeaderAnchor?.let {
            if (deskewedBitmap === workingBitmap) it
            else TableDetector.rotateHeaderAnchor(it, workingBitmap.width, workingBitmap.height)
        }
        val partNoLabel = rawPartNoLabel?.let {
            if (deskewedBitmap === workingBitmap) it
            else TableDetector.rotateOcrBox(it, workingBitmap.width, workingBitmap.height, tiltAngle)
        }

        // 3. 部品表グリッド抽出
        val detection = try {
            TableDetector.detectBomTableAndGrid(deskewedBitmap, headerAnchor)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.w("DrawingOcrEngine", "detectBomTableAndGrid failed", t)
            null
        }

        val finalizedRows: List<ParsedBomRow>
        val debugBitmap: Bitmap
        val tableBottomY: Int

        if (detection != null) {
            tableBottomY = detection.tableBottomYInSource
            val refinedDetection = try {
                refineColumnsFromHeaderIfNeeded(
                    detection = detection,
                    hadHeaderAnchor = headerAnchor != null,
                    recognizer = recognizer
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.w("DrawingOcrEngine", "refineColumnsFromHeaderIfNeeded failed", t)
                detection
            }
            val rawRows = try {
                recognizeTableRows(refinedDetection, recognizer)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.w("DrawingOcrEngine", "recognizeTableRows failed", t)
                emptyList()
            }
            finalizedRows = DrawingTextParser.finalizeBomRows(rawRows)
            debugBitmap = try {
                TableDetector.drawDebugTableOverlay(
                    tableBitmap = refinedDetection.tableBitmap,
                    dataRowBounds = refinedDetection.dataRowBounds,
                    columns = refinedDetection.columns,
                    rowColumns = refinedDetection.rowColumns
                )
            } catch (t: Throwable) {
                Log.w("DrawingOcrEngine", "drawDebugTableOverlay failed", t)
                refinedDetection.tableBitmap
            }
        } else {
            tableBottomY = (deskewedBitmap.height * 0.65f).toInt()
            finalizedRows = emptyList()
            debugBitmap = deskewedBitmap
        }

        // 4. PART NO. 抽出
        val partNo = try {
            recognizePartNo(
                deskewedBitmap = deskewedBitmap,
                partNoLabel = partNoLabel,
                tableBottomY = tableBottomY,
                fallbackFullLines = fullLines,
                recognizer = recognizer
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.w("DrawingOcrEngine", "recognizePartNo failed", t)
            "未検出"
        }

        DrawingOcrResult(
            partNo = partNo,
            rows = finalizedRows,
            debugBitmap = debugBitmap
        )
    }

    private fun extractBoxes(text: Text, invScale: Float): Pair<List<OcrBox>, List<OcrBox>> {
        val lines = ArrayList<OcrBox>()
        val elements = ArrayList<OcrBox>()
        for (block in text.textBlocks) {
            for (line in block.lines) {
                line.boundingBox?.let { r ->
                    lines.add(
                        OcrBox(
                            text = line.text,
                            left = r.left * invScale,
                            top = r.top * invScale,
                            right = r.right * invScale,
                            bottom = r.bottom * invScale
                        )
                    )
                }
                for (el in line.elements) {
                    el.boundingBox?.let { r ->
                        elements.add(
                            OcrBox(
                                text = el.text,
                                left = r.left * invScale,
                                top = r.top * invScale,
                                right = r.right * invScale,
                                bottom = r.bottom * invScale
                            )
                        )
                    }
                }
            }
        }
        return Pair(lines, elements)
    }

    /**
     * Pass 1 でヘッダーアンカーが取れずOpenCVフォールバックになった場合、
     * 切り出した表のヘッダー行をOCRして列境界を更新する。
     */
    private suspend fun refineColumnsFromHeaderIfNeeded(
        detection: BomTableDetection,
        hadHeaderAnchor: Boolean,
        recognizer: TextRecognizer
    ): BomTableDetection {
        if (hadHeaderAnchor) return detection

        val headerCrop = TableDetector.safeCropBitmap(
            detection.tableBitmap,
            0,
            detection.headerRowBounds.top,
            detection.tableBitmap.width,
            detection.headerRowBounds.bottom
        ) ?: return detection
        val prep = TableDetector.prepareRowStripForOcr(headerCrop)
        val headerText = recognizer.process(InputImage.fromBitmap(prep.bitmap, 0)).awaitResult()
        val (hLines, hEls) = extractBoxes(headerText, invScale = 1f)
        val mappedLines = hLines.map { shiftAndScaleBox(it, 0, prep.padding, prep.scale) }
        val mappedEls = hEls.map { shiftAndScaleBox(it, 0, prep.padding, prep.scale) }

        val localAnchor = DrawingTextParser.findHeaderLineAnchor(
            lines = mappedLines,
            elements = mappedEls,
            imageWidth = detection.tableBitmap.width,
            imageHeight = detection.tableBitmap.height
        ) ?: return detection

        // ヘッダー各要素のX座標から列境界を補正
        val colByOrder = detection.columns.associateBy { it.type.order }.toMutableMap()
        val anchors = localAnchor.matches.sortedBy { it.column.order }
        if (anchors.size >= 2) {
            // 連続するアンカー同士の中間（かつ既存列を壊さない範囲）を確認
            for (i in 0 until anchors.size - 1) {
                val a = anchors[i]
                val b = anchors[i + 1]
                if (b.column.order == a.column.order + 1) {
                    val existingA = colByOrder[a.column.order] ?: continue
                    val existingB = colByOrder[b.column.order] ?: continue
                    val mid = ((a.box.right + b.box.left) / 2f).roundToInt()
                    if (mid > a.box.centerX && mid < b.box.centerX) {
                        colByOrder[a.column.order] = existingA.copy(right = mid)
                        colByOrder[b.column.order] = existingB.copy(left = mid)
                    }
                }
            }
        }
        return detection.copy(columns = colByOrder.values.sortedBy { it.type.order })
    }

    private fun shiftAndScaleBox(box: OcrBox, xOffset: Int, padding: Int, scale: Float): OcrBox =
        OcrBox(
            text = box.text,
            left = xOffset + (box.left - padding) / scale,
            top = (box.top - padding) / scale,
            right = xOffset + (box.right - padding) / scale,
            bottom = (box.bottom - padding) / scale
        )

    private suspend fun recognizeTableRows(
        detection: BomTableDetection,
        recognizer: TextRecognizer
    ): List<ParsedBomRow> {
        val table = detection.tableBitmap
        val rows = ArrayList<ParsedBomRow>(detection.dataRowBounds.size)

        detection.dataRowBounds.forEachIndexed { rowIdx, rowBounds ->
            val colsByType = detection.columnsForRow(rowIdx).associateBy { it.type }
            val indexCol = colsByType[BomColumnType.INDEX] ?: return@forEachIndexed
            val symCol = colsByType[BomColumnType.SYM] ?: return@forEachIndexed
            val partNameCol = colsByType[BomColumnType.PART_NAME] ?: return@forEachIndexed
            val materialCol = colsByType[BomColumnType.MATERIAL]
            val qtyCol = colsByType[BomColumnType.QTY] ?: return@forEachIndexed

            val targetCols = listOfNotNull(indexCol, symCol, partNameCol, materialCol, qtyCol)
            val stripLeft = max(0, min(indexCol.left, table.width - 2))
            val stripRight = max(stripLeft + 1, min(qtyCol.right, table.width))

            // --- Pass A: 1行ストリップOCR ---
            val stripMap = mutableMapOf<BomColumnType, MutableList<String>>()
            try {
                val rawStrip = TableDetector.safeCropBitmap(
                    table, stripLeft, rowBounds.top, stripRight, rowBounds.bottom
                )
                if (rawStrip != null) {
                    val prep = TableDetector.prepareRowStripForOcr(rawStrip)
                    val stripText = recognizer.process(InputImage.fromBitmap(prep.bitmap, 0)).awaitResult()
                    for (block in stripText.textBlocks) {
                        for (line in block.lines) {
                            for (el in line.elements) {
                                val r = el.boundingBox ?: continue
                                val elCenterXInTable = stripLeft + (r.centerX() - prep.padding) / prep.scale
                                val matchedCol = targetCols.firstOrNull {
                                    elCenterXInTable >= it.left - 3f && elCenterXInTable <= it.right + 3f
                                } ?: targetCols.minByOrNull {
                                    abs(elCenterXInTable - (it.left + it.right) / 2f)
                                }
                                if (matchedCol != null) {
                                    stripMap.getOrPut(matchedCol.type) { ArrayList() }.add(el.text)
                                }
                            }
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                // 個別セルOCRへ継続
            }

            val stripIndexRaw = stripMap[BomColumnType.INDEX]?.joinToString(" ").orEmpty()
            val stripSymRaw = stripMap[BomColumnType.SYM]?.joinToString("").orEmpty()
            val stripPartNameRaw = stripMap[BomColumnType.PART_NAME]?.joinToString(" ").orEmpty()
            val stripMaterialRaw = stripMap[BomColumnType.MATERIAL]?.joinToString(" ").orEmpty()
            val stripQtyRaw = stripMap[BomColumnType.QTY]?.joinToString(" ").orEmpty()

            // --- Pass B: 個別セルOCR（数字列は必ず検証、文字列は不備時に補完） ---
            val indexCellRaw = cropAndRecognizeCell(table, rowBounds, indexCol, isDigitCell = true, recognizer = recognizer)
            val qtyCellRaw = cropAndRecognizeCell(table, rowBounds, qtyCol, isDigitCell = true, recognizer = recognizer)

            val resolvedIndex = resolveDigitValue(
                table = table,
                rowBounds = rowBounds,
                col = indexCol,
                cellRaw = indexCellRaw,
                stripRaw = stripIndexRaw,
                recognizer = recognizer
            )
            val resolvedQty = resolveDigitValue(
                table = table,
                rowBounds = rowBounds,
                col = qtyCol,
                cellRaw = qtyCellRaw,
                stripRaw = stripQtyRaw,
                recognizer = recognizer
            )

            val stripSymClean = DrawingTextParser.cleanSym(stripSymRaw)
            val resolvedSym = if (stripSymClean.contains("-") && stripSymClean.length >= 7) {
                stripSymClean
            } else {
                val cellSymRaw = cropAndRecognizeCell(table, rowBounds, symCol, isDigitCell = false, recognizer = recognizer)
                val cellSymClean = DrawingTextParser.cleanSym(cellSymRaw)
                if (cellSymClean.length >= stripSymClean.length) cellSymClean else stripSymClean
            }

            val stripNameClean = DrawingTextParser.cleanPartName(stripPartNameRaw)
            val resolvedName = if (stripNameClean.length >= 3 && stripNameClean.all { it.isLetter() || it == ' ' }) {
                stripNameClean
            } else {
                val cellNameRaw = cropAndRecognizeCell(table, rowBounds, partNameCol, isDigitCell = false, recognizer = recognizer)
                val cellNameClean = DrawingTextParser.cleanPartName(cellNameRaw)
                if (cellNameClean.isNotBlank()) cellNameClean else stripNameClean
            }

            rows.add(
                ParsedBomRow(
                    index = resolvedIndex,
                    sym = resolvedSym,
                    partName = resolvedName,
                    peaces = resolvedQty,
                    material = stripMaterialRaw
                )
            )
        }
        return rows
    }

    private suspend fun cropAndRecognizeCell(
        table: Bitmap,
        row: RowYBounds,
        col: ColXBounds,
        isDigitCell: Boolean,
        recognizer: TextRecognizer
    ): String {
        val rawCell = cropCellBitmap(table, row, col) ?: return ""
        val prepared = TableDetector.prepareCellForOcr(rawCell, isDigitCell = isDigitCell)
        val text = recognizer.process(InputImage.fromBitmap(prepared, 0)).awaitResult()
        return text.text.replace('\n', ' ').replace('\r', ' ').trim()
    }

    private fun cropCellBitmap(table: Bitmap, row: RowYBounds, col: ColXBounds): Bitmap? {
        val cellW = col.right - col.left
        val cellH = row.bottom - row.top
        if (cellW < 4 || cellH < 4) return null

        val insetX = max(2, (cellW * 0.03f).toInt())
        val insetY = max(2, (cellH * 0.05f).toInt())
        val left = col.left + insetX
        val top = row.top + insetY
        val right = col.right - insetX
        val bottom = row.bottom - insetY
        if (right <= left + 1 || bottom <= top + 1) {
            return TableDetector.safeCropBitmap(table, col.left, row.top, col.right, row.bottom)
        }
        return TableDetector.safeCropBitmap(table, left, top, right, bottom)
    }

    /**
     * INDEX / Q'TY/SET 用の数字解決。
     * 1) 個別セルOCRと行ストリップOCRのクリーン結果を評価
     * 2) 取れない/0/不一致時は丸印除去レスキューを実行
     * 3) なお空なら "QTY " アンカー付加レスキューを実行
     */
    private suspend fun resolveDigitValue(
        table: Bitmap,
        rowBounds: RowYBounds,
        col: ColXBounds,
        cellRaw: String,
        stripRaw: String,
        recognizer: TextRecognizer
    ): String {
        val cellDigits = DrawingTextParser.cleanPositiveInt(cellRaw, allowCharFallback = false)
        val stripDigits = DrawingTextParser.cleanPositiveInt(stripRaw, allowCharFallback = false)

        // 両方が同じ有効数字なら確定
        if (cellDigits.isNotEmpty() && cellDigits == stripDigits) {
            return cellDigits
        }
        // 個別セルで純粋に数字が取れており、行ストリップが空だった場合も信頼性が高い
        if (cellDigits.isNotEmpty() && stripDigits.isEmpty()) {
            return cellDigits
        }

        // 手書きの丸印（Drawing 4 の 1,2 や Drawing 6 の 29）があると、
        // 外側の輪が邪魔をして一方が欠けたり空になることがある -> 丸印除去を試す
        val rawCell = cropCellBitmap(table, rowBounds, col)
        if (rawCell != null) {
            val circleRemoved = TableDetector.removeOuterCircleForDigitCell(rawCell)
            if (circleRemoved != null) {
                val res = recognizer.process(InputImage.fromBitmap(circleRemoved, 0)).awaitResult()
                val cleaned = DrawingTextParser.cleanPositiveInt(res.text, allowCharFallback = true)
                if (cleaned.isNotEmpty()) {
                    return cleaned
                }
            }
        }

        if (cellDigits.isNotEmpty()) return cellDigits
        if (stripDigits.isNotEmpty()) return stripDigits

        // 孤立1文字で ML Kit が空を返した場合の "QTY " アンカー付加レスキュー
        if (rawCell != null) {
            val padded = TableDetector.prepareCellForOcr(rawCell, isDigitCell = true)
            val anchored = TableDetector.prependAnchorPrefix(padded, "QTY")
            val res = recognizer.process(InputImage.fromBitmap(anchored, 0)).awaitResult()
            val cleaned = DrawingTextParser.cleanPositiveInt(res.text, allowCharFallback = true)
            if (cleaned.isNotEmpty()) {
                return cleaned
            }
        }

        // 最終フォールバック：文字→数字マップあり
        val cellFallback = DrawingTextParser.cleanPositiveInt(cellRaw, allowCharFallback = true)
        if (cellFallback.isNotEmpty()) return cellFallback
        return DrawingTextParser.cleanPositiveInt(stripRaw, allowCharFallback = true)
    }

    private suspend fun recognizePartNo(
        deskewedBitmap: Bitmap,
        partNoLabel: OcrBox?,
        tableBottomY: Int,
        fallbackFullLines: List<OcrBox>,
        recognizer: TextRecognizer
    ): String {
        val crops = TableDetector.cropPartNoCandidates(deskewedBitmap, partNoLabel, tableBottomY)
        for (crop in crops) {
            try {
                val text = recognizer.process(InputImage.fromBitmap(crop, 0)).awaitResult()
                val extracted = DrawingTextParser.extractPartNo(text.text)
                if (extracted != "未検出") {
                    return extracted
                }
            } catch (_: Exception) {
                // 次の候補へ
            }
        }

        // 全体スキャンの右下領域テキストからも一応チェック
        val bottomRightText = fallbackFullLines
            .filter { it.centerY >= deskewedBitmap.height * 0.65f && it.centerX >= deskewedBitmap.width * 0.40f }
            .joinToString("\n") { it.text }
        return DrawingTextParser.extractPartNo(bottomRightText)
    }
}
