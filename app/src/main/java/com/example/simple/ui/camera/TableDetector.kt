package com.example.simple.ui.camera

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import com.example.simple.ui.ocr.BomColumnType
import com.example.simple.ui.ocr.HeaderLineAnchor
import com.example.simple.ui.ocr.OcrBox
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** 表内の各行のYピクセル範囲 */
data class RowYBounds(
    val top: Int,
    val bottom: Int
)

/** 表内の各列のXピクセル範囲 */
data class ColXBounds(
    val type: BomColumnType,
    val left: Int,
    val right: Int
)

/** 検出・補正済みの部品表と行列グリッド情報 */
data class BomTableDetection(
    val tableBitmap: Bitmap,
    val dataRowBounds: List<RowYBounds>,
    val headerRowBounds: RowYBounds,
    val columns: List<ColXBounds>,
    val tableBottomYInSource: Int,
    val rowColumns: List<List<ColXBounds>> = emptyList()
) {
    fun columnsForRow(rowIndex: Int): List<ColXBounds> =
        rowColumns.getOrNull(rowIndex)?.takeIf { it.isNotEmpty() } ?: columns
}

/** 前処理済み画像とその座標変換パラメータ */
data class PreparedOcrImage(
    val bitmap: Bitmap,
    val scale: Float,
    val padding: Int
)

/**
 * 図面内の部品表・表題欄(PART NO.)を検出し、傾き補正・行列グリッド解析・OCR前処理を行う。
 */
object TableDetector {

    // コマツ図面 部品表の標準列幅比率 (INDEX, SYM., PART NAME, MATERIAL, Q'TY/SET, MASS, REMARKS)
    private val STD_COL_RATIOS = floatArrayOf(
        0.064f, // INDEX
        0.215f, // SYM.
        0.245f, // PART NAME
        0.130f, // MATERIAL
        0.068f, // Q'TY/SET
        0.090f, // MASS(kg)
        0.188f  // REMARKS
    )

    // 累積境界比率 (d0..d7)
    private val STD_BOUND_RATIOS = floatArrayOf(
        0.000f, 0.064f, 0.279f, 0.524f, 0.654f, 0.722f, 0.812f, 1.000f
    )

    /**
     * 画像を指定角度（度）だけ反時計回り補正（-angleDeg回転）し、周囲を白で埋める。
     */
    fun deskewBitmap(bitmap: Bitmap, tiltAngleDeg: Float): Bitmap {
        if (abs(tiltAngleDeg) < 0.35f) return bitmap

        val src = Mat()
        val dst = Mat()
        try {
            Utils.bitmapToMat(bitmap, src)
            val cx = src.cols() / 2.0
            val cy = src.rows() / 2.0
            val rotMat = Imgproc.getRotationMatrix2D(Point(cx, cy), tiltAngleDeg.toDouble(), 1.0)
            Imgproc.warpAffine(
                src, dst, rotMat,
                Size(src.cols().toDouble(), src.rows().toDouble()),
                Imgproc.INTER_CUBIC,
                Core.BORDER_CONSTANT,
                Scalar(255.0, 255.0, 255.0, 255.0)
            )
            rotMat.release()
            val out = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(dst, out)
            return out
        } finally {
            src.release()
            dst.release()
        }
    }

    /**
     * deskewBitmap と同じ中心回転で OcrBox 座標を変換する。
     */
    fun rotateOcrBox(box: OcrBox, width: Int, height: Int, tiltAngleDeg: Float): OcrBox {
        if (abs(tiltAngleDeg) < 0.35f) return box
        val rad = Math.toRadians(-tiltAngleDeg.toDouble())
        val cosA = cos(rad)
        val sinA = sin(rad)
        val cx = width / 2.0
        val cy = height / 2.0

        val corners = arrayOf(
            box.left to box.top,
            box.right to box.top,
            box.right to box.bottom,
            box.left to box.bottom
        )
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE

        for ((x, y) in corners) {
            val dx = x - cx
            val dy = y - cy
            val nx = (cx + dx * cosA - dy * sinA).toFloat()
            val ny = (cy + dx * sinA + dy * cosA).toFloat()
            minX = min(minX, nx)
            minY = min(minY, ny)
            maxX = max(maxX, nx)
            maxY = max(maxY, ny)
        }
        return OcrBox(box.text, minX, minY, maxX, maxY)
    }

    /**
     * 範囲逆転による IllegalArgumentException を絶対に起こさない安全な切り出し。
     */
    fun safeCropBitmap(src: Bitmap, left: Int, top: Int, right: Int, bottom: Int): Bitmap? {
        if (src.width <= 1 || src.height <= 1) return null
        val l = max(0, min(left, src.width - 1))
        val t = max(0, min(top, src.height - 1))
        val r = max(l + 1, min(right, src.width))
        val b = max(t + 1, min(bottom, src.height))
        val w = r - l
        val h = b - t
        if (w <= 0 || h <= 0 || l + w > src.width || t + h > src.height) return null
        return Bitmap.createBitmap(src, l, t, w, h)
    }

    private fun clampRange(value: Int, minVal: Int, maxVal: Int): Int =
        if (minVal >= maxVal) minVal else value.coerceIn(minVal, maxVal)

    fun rotateHeaderAnchor(anchor: HeaderLineAnchor, width: Int, height: Int): HeaderLineAnchor {
        if (abs(anchor.tiltAngleDeg) < 0.35f) return anchor
        val rotatedMatches = anchor.matches.map {
            it.copy(box = rotateOcrBox(it.box, width, height, anchor.tiltAngleDeg))
        }
        val heights = rotatedMatches.map { it.box.height }.sorted()
        val medianH = heights[heights.size / 2].coerceAtLeast(12f)
        val singleBoxes = rotatedMatches
            .filter { it.column != BomColumnType.MASS && it.box.height <= medianH * 1.45f }
            .map { it.box }
            .ifEmpty { rotatedMatches.map { it.box } }
        val centerY = singleBoxes.map { it.centerY }.sorted().let { it[it.size / 2] }
        return HeaderLineAnchor(
            matches = rotatedMatches,
            tiltAngleDeg = 0f,
            headerCenterY = centerY,
            headerHeight = medianH,
            leftBoundX = rotatedMatches.minOf { it.box.left },
            rightBoundX = rotatedMatches.maxOf { it.box.right }
        )
    }

    /**
     * ヘッダー行アンカーとOpenCV罫線解析を組み合わせ、部品表領域・行境界・列境界を自動検出する。
     */
    fun detectBomTableAndGrid(
        deskewedBitmap: Bitmap,
        headerAnchor: HeaderLineAnchor?
    ): BomTableDetection? {
        if (headerAnchor != null) {
            try {
                detectAnchoredBomTable(deskewedBitmap, headerAnchor)?.let { return it }
            } catch (t: Throwable) {
                Log.w("TableDetector", "Anchored BOM detection failed, falling back to OpenCV", t)
            }
        }
        // ヘッダーアンカーが取れなかった場合、またはアンカー周辺で罫線が取れなかった場合のOpenCVフォールバック
        val fallbackTable = try {
            detectAndCrop(deskewedBitmap)
        } catch (t: Throwable) {
            Log.w("TableDetector", "OpenCV fallback crop failed", t)
            null
        } ?: return null
        val rows = findRowYBounds(fallbackTable)
        if (rows.size < 2) return null
        val headerRow = rows.last()
        val dataRows = rows.dropLast(1)
        val cols = buildStandardColumns(fallbackTable.width)
        return BomTableDetection(
            tableBitmap = fallbackTable,
            dataRowBounds = dataRows,
            headerRowBounds = headerRow,
            columns = cols,
            tableBottomYInSource = deskewedBitmap.height
        )
    }

    private fun detectAnchoredBomTable(
        bitmap: Bitmap,
        anchor: HeaderLineAnchor
    ): BomTableDetection? {
        val imgW = bitmap.width
        val imgH = bitmap.height
        if (imgW < 100 || imgH < 100) return null

        val maxEstH = max(26f, imgH * 0.11f)
        val estHeaderH = (anchor.headerHeight * 2.2f).coerceIn(26f, maxEstH)
        val roiTop = 0
        val roiBottom = clampRange((anchor.headerCenterY + estHeaderH * 1.6f).toInt(), 40, imgH)
        val roiH = roiBottom - roiTop
        if (roiH < 40) return null

        val roiBitmap = safeCropBitmap(bitmap, 0, roiTop, imgW, roiBottom) ?: return null
        val src = Mat()
        val gray = Mat()
        val binary = Mat()

        try {
            Utils.bitmapToMat(roiBitmap, src)
            Imgproc.cvtColor(src, gray, Imgproc.COLOR_RGBA2GRAY)

            val blockSize = (max(19, imgW / 45) or 1) // 必ず奇数
            Imgproc.adaptiveThreshold(
                gray, binary, 255.0,
                Imgproc.ADAPTIVE_THRESH_MEAN_C,
                Imgproc.THRESH_BINARY_INV, blockSize, 9.0
            )

            // バイナリ配列を高速アクセス用に一括取得
            val binBytes = ByteArray(roiH * imgW)
            binary.get(0, 0, binBytes)

            fun isDark(y: Int, x: Int): Boolean {
                if (y !in 0 until roiH || x !in 0 until imgW) return false
                return (binBytes[y * imgW + x].toInt() and 0xFF) > 128
            }

            fun isDarkNearY(y: Int, x: Int): Boolean =
                isDark(y, x) || isDark(y - 1, x) || isDark(y + 1, x)

            fun isDarkNearX(y: Int, x: Int): Boolean =
                isDark(y, x) || isDark(y, x - 1) || isDark(y, x + 1)

            val spanLeft = clampRange(anchor.leftBoundX.toInt(), 0, max(0, imgW - 12))
            val spanRight = clampRange(anchor.rightBoundX.toInt(), spanLeft + 10, imgW - 1)
            val headerY = clampRange((anchor.headerCenterY - roiTop).toInt(), 6, max(6, roiH - 8))

            /**
             * 指定X範囲を複数の縦帯(セグメント)に分割して水平線スコアを算出する。
             * わずかな残差傾き・湾曲があっても各セグメント内の ±3px で水平線を拾えるため途中で途切れにくい。
             */
            fun computeSegmentedHorizScores(yStart: Int, yEnd: Int, x0: Int, x1: Int): FloatArray {
                val lenY = (yEnd - yStart + 1).coerceAtLeast(1)
                val segments = 6
                val span = (x1 - x0 + 1).coerceAtLeast(segments)
                val segRaw = Array(segments) { FloatArray(lenY) }

                for (s in 0 until segments) {
                    val sx0 = x0 + (span * s) / segments
                    val sx1 = (x0 + (span * (s + 1)) / segments - 1).coerceAtLeast(sx0)
                    val step = max(1, (sx1 - sx0) / 40)
                    for (yi in 0 until lenY) {
                        val y = yStart + yi
                        var hits = 0
                        var total = 0
                        var x = sx0
                        while (x <= sx1) {
                            if (isDarkNearY(y, x)) hits++
                            total++
                            x += step
                        }
                        segRaw[s][yi] = if (total == 0) 0f else hits.toFloat() / total
                    }
                }

                val out = FloatArray(lenY)
                val vals = FloatArray(segments)
                for (yi in 0 until lenY) {
                    for (s in 0 until segments) {
                        var maxSeg = 0f
                        val lo = max(0, yi - 3)
                        val hi = min(lenY - 1, yi + 3)
                        for (k in lo..hi) {
                            if (segRaw[s][k] > maxSeg) maxSeg = segRaw[s][k]
                        }
                        vals[s] = maxSeg
                    }
                    vals.sort()
                    // 6セグメント中4セグメント以上に乗っている水準（下から3番目＝インデックス2）
                    out[yi] = vals[2]
                }
                return out
            }

            // 1. ヘッダー行の上下罫線を探す（注記文下の太線に吸い寄せられないよう、headerYから最も近い最初の罫線ピークを選ぶ）
            val searchMinBelow = clampRange(headerY + max(4, (anchor.headerHeight * 0.25f).toInt()), 0, max(0, roiH - 2))
            val searchMaxBelow = clampRange(headerY + max(36, (estHeaderH * 1.15f).toInt()), searchMinBelow, roiH - 1)
            val belowScores = computeSegmentedHorizScores(searchMinBelow, searchMaxBelow, spanLeft, spanRight)

            var headerBottomY: Int
            var foundBelowStart = -1
            for (i in belowScores.indices) {
                if (belowScores[i] >= 0.48f) {
                    foundBelowStart = i
                    break
                }
            }
            if (foundBelowStart >= 0) {
                var bestIdx = foundBelowStart
                var bestVal = belowScores[foundBelowStart]
                val endScan = min(belowScores.size - 1, foundBelowStart + 8)
                for (i in (foundBelowStart + 1)..endScan) {
                    if (belowScores[i] >= bestVal) {
                        bestVal = belowScores[i]
                        bestIdx = i
                    }
                }
                headerBottomY = searchMinBelow + bestIdx
            } else {
                // 閾値未満でも最良のものを使う
                val bestIdx = belowScores.indices.maxByOrNull { belowScores[it] } ?: -1
                headerBottomY = if (bestIdx >= 0 && belowScores[bestIdx] >= 0.32f) {
                    searchMinBelow + bestIdx
                } else {
                    clampRange(headerY + (estHeaderH * 0.5f).toInt(), min(headerY + 6, roiH - 1), roiH - 1)
                }
            }

            val searchMaxAbove = clampRange(headerY - max(4, (anchor.headerHeight * 0.25f).toInt()), 0, max(0, headerBottomY - 8))
            val searchMinAbove = clampRange(headerY - max(36, (estHeaderH * 1.15f).toInt()), 0, searchMaxAbove)
            val aboveScores = computeSegmentedHorizScores(searchMinAbove, searchMaxAbove, spanLeft, spanRight)

            var headerTopY: Int
            var foundAboveStart = -1
            for (i in aboveScores.indices.reversed()) {
                if (aboveScores[i] >= 0.48f) {
                    foundAboveStart = i
                    break
                }
            }
            if (foundAboveStart >= 0) {
                var bestIdx = foundAboveStart
                var bestVal = aboveScores[foundAboveStart]
                val endScan = max(0, foundAboveStart - 8)
                for (i in (foundAboveStart - 1) downTo endScan) {
                    if (aboveScores[i] >= bestVal) {
                        bestVal = aboveScores[i]
                        bestIdx = i
                    }
                }
                headerTopY = searchMinAbove + bestIdx
            } else {
                val bestIdx = aboveScores.indices.maxByOrNull { aboveScores[it] } ?: -1
                headerTopY = if (bestIdx >= 0 && aboveScores[bestIdx] >= 0.32f) {
                    searchMinAbove + bestIdx
                } else {
                    clampRange(headerY - (estHeaderH * 0.5f).toInt(), 0, max(0, headerBottomY - 12))
                }
            }

            val headerH = (headerBottomY - headerTopY).coerceAtLeast(16)

            // 2. ヘッダー行＋直上1行の帯域から、縦罫線(X座標)をすべて抽出する
            val vBandTop = (headerTopY - headerH).coerceAtLeast(0)
            val vBandBottom = headerBottomY.coerceAtMost(roiH - 1)
            val vBandLen = (vBandBottom - vBandTop + 1).coerceAtLeast(10)

            val vScores = FloatArray(imgW)
            for (x in 0 until imgW) {
                var hits = 0
                for (y in vBandTop..vBandBottom) {
                    if (isDarkNearX(y, x)) hits++
                }
                vScores[x] = hits.toFloat() / vBandLen
            }

            val vPeaks = extractPeaks1D(vScores, threshold = 0.55f, minSpacing = max(6, imgW / 240))
            val relaxedVPeaks = extractPeaks1D(vScores, threshold = 0.36f, minSpacing = max(6, imgW / 240))

            // 3. ヘッダーアンカーと縦罫線を照合し、d0..d7 (8本の境界) を決定する
            val boundaries = resolveColumnBoundaries(
                anchor = anchor,
                vPeaks = vPeaks,
                relaxedVPeaks = relaxedVPeaks,
                imgW = imgW
            ) ?: return null

            val tableLeftX = clampRange(boundaries[0], 0, max(0, imgW - 50))
            val tableRightX = clampRange(boundaries[7], min(tableLeftX + 50, imgW), imgW)
            val qtyRightX = clampRange(boundaries[5], min(tableLeftX + 30, tableRightX), tableRightX)

            // 4. 上向きに走査してすべてのデータ行のY境界を抽出する
            val hRowScores = computeSegmentedHorizScores(0, headerTopY, tableLeftX, qtyRightX)

            // 文字高さ基準にすることで headerH が大きくてもデータ行を飛び越えないようにする
            val minRowGap = max(8, (anchor.headerHeight * 0.65f).toInt())
            val hPeaks = extractPeaks1D(hRowScores, threshold = 0.45f, minSpacing = minRowGap)
            val relaxedHPeaks = extractPeaks1D(hRowScores, threshold = 0.28f, minSpacing = minRowGap)
            val extraRelaxedHPeaks = extractPeaks1D(hRowScores, threshold = 0.18f, minSpacing = minRowGap)

            val curD = boundaries.copyOf()
            val searchTol = max(12, ((boundaries[7] - boundaries[0]) * 0.025f).roundToInt())

            /**
             * 指定行範囲 `topY..botY` にBOM表の縦罫線が存在するか検証し、台形歪み等に追従して curD を更新する。
             * 返り値: Pair(更新後の列境界IntArray?, 縦線が0本の完全な単一ボックス/注記か)
             */
            fun validateAndTrackDividers(topY: Int, botY: Int): Pair<IntArray?, Boolean> {
                val y0 = min(topY + 2, botY)
                val y1 = max(y0, botY - 2)
                val span = (y1 - y0 + 1).coerceAtLeast(1)

                val nextD = curD.copyOf()
                var internalValid = 0
                var mainValid = 0

                for (k in 0..7) {
                    val cx = curD[k]
                    val xLo = max(0, cx - searchTol)
                    val xHi = min(imgW - 1, cx + searchTol)
                    var bestX = cx
                    var bestRatio = 0f
                    for (x in xLo..xHi) {
                        var hits = 0
                        for (y in y0..y1) {
                            if (isDarkNearX(y, x)) hits++
                        }
                        val ratio = hits.toFloat() / span
                        if (ratio > bestRatio || (ratio == bestRatio && abs(x - cx) < abs(bestX - cx))) {
                            bestRatio = ratio
                            bestX = x
                        }
                    }
                    if (bestRatio >= 0.22f) {
                        if (k in 1..4) internalValid++
                        if (k in 0..5) mainValid++
                        if (bestRatio >= 0.30f) {
                            nextD[k] = bestX
                        }
                    }
                }

                val isSingleBoxOrText = internalValid == 0 && mainValid == 0

                // 内部縦線1本以上かつ主要縦線2本以上あればBOM表の行と判定
                if (internalValid < 1 && mainValid < 2) {
                    return Pair(null, isSingleBoxOrText)
                }

                // 単調増加の安全チェック
                for (k in 1..7) {
                    if (nextD[k] <= nextD[k - 1] + 5) {
                        nextD[k] = curD[k].coerceAtLeast(nextD[k - 1] + 6).coerceAtMost(imgW)
                    }
                }
                System.arraycopy(nextD, 0, curD, 0, 8)
                return Pair(nextD, false)
            }

            val dataRowsReversed = ArrayList<RowYBounds>()
            val rowBoundsReversed = ArrayList<IntArray>()
            var curBottom = headerTopY
            var estDataRowH = headerH.toFloat()
            var consecutiveFailures = 0

            while (curBottom > 12 && dataRowsReversed.size < 25) {
                val minAllowedH = if (dataRowsReversed.isEmpty()) {
                    max(10, min((anchor.headerHeight * 0.85f).toInt(), (headerH * 0.40f).toInt()))
                } else {
                    max(10, (estDataRowH * 0.55f).toInt())
                }
                val maxAllowedH = if (dataRowsReversed.isEmpty()) {
                    max(minAllowedH + 12, (headerH * 1.65f).toInt())
                } else {
                    max(minAllowedH + 12, (estDataRowH * 1.60f).toInt())
                }

                val loY = (curBottom - maxAllowedH).coerceAtLeast(0)
                val hiY = (curBottom - minAllowedH).coerceAtLeast(0)

                val candidateFromPeaks = if (hiY >= loY) {
                    hPeaks.filter { it in loY..hiY }.maxByOrNull { it }
                        ?: relaxedHPeaks.filter {
                            val rLo = (curBottom - (estDataRowH * 1.35f).toInt()).coerceAtLeast(0)
                            val rHi = (curBottom - (estDataRowH * 0.60f).toInt()).coerceAtLeast(rLo)
                            it in rLo..rHi
                        }.maxByOrNull { hRowScores[it] }
                        ?: extraRelaxedHPeaks.filter {
                            val rLo = (curBottom - (estDataRowH * 1.40f).toInt()).coerceAtLeast(0)
                            val rHi = (curBottom - (estDataRowH * 0.50f).toInt()).coerceAtLeast(rLo)
                            it in rLo..rHi
                        }.maxByOrNull { hRowScores[it] }
                } else null

                val estimatedCandidate = (curBottom - estDataRowH).roundToInt()
                val candidate = candidateFromPeaks ?: run {
                    val searchR = (estDataRowH * 0.35f).roundToInt().coerceAtLeast(3)
                    val searchLo = (estimatedCandidate - searchR).coerceAtLeast(0)
                    val searchHi = (estimatedCandidate + searchR).coerceAtLeast(searchLo).coerceAtMost(headerTopY - 1)
                    if (searchHi > searchLo && searchLo < curBottom - 6) {
                        (searchLo..searchHi).maxByOrNull { hRowScores.getOrElse(it) { 0f } }
                    } else null
                } ?: estimatedCandidate

                if (candidate >= curBottom - 4 || candidate < 0) {
                    break
                }

                val (trackedD, isSingleBox) = validateAndTrackDividers(candidate, curBottom)
                if (trackedD != null) {
                    consecutiveFailures = 0
                    dataRowsReversed.add(RowYBounds(candidate, curBottom))
                    rowBoundsReversed.add(trackedD)
                    if (dataRowsReversed.size == 1) {
                        estDataRowH = (curBottom - candidate).toFloat()
                    } else {
                        estDataRowH = estDataRowH * 0.6f + (curBottom - candidate) * 0.4f
                    }
                    curBottom = candidate
                } else {
                    if (isSingleBox) {
                        // 内部縦線が0本の完全な単一ボックス（図面5の「562-03-15810 1 ◎」など）に到達したら探査終了
                        break
                    }
                    consecutiveFailures++
                    if (consecutiveFailures <= 2 && candidate < curBottom - 8 && candidate > 8) {
                        dataRowsReversed.add(RowYBounds(candidate, curBottom))
                        rowBoundsReversed.add(curD.copyOf())
                        curBottom = candidate
                    } else {
                        break
                    }
                }
            }

            if (dataRowsReversed.isEmpty()) return null

            val dataRowsInRoi = dataRowsReversed.reversed()
            val rowBoundsInRoi = rowBoundsReversed.reversed()
            val tableTopY = dataRowsInRoi.first().top.coerceIn(0, headerTopY)

            // 切り出し左右端はすべての行のトラッキング結果を包含する範囲にする
            val allLeft = min(tableLeftX, rowBoundsInRoi.minOf { it[0] }).coerceIn(0, imgW - 20)
            val allRight = max(tableRightX, rowBoundsInRoi.maxOf { it[7] }).coerceIn(allLeft + 20, imgW)

            val tableBitmap = safeCropBitmap(roiBitmap, allLeft, tableTopY, allRight, headerBottomY)
                ?: return null
            val cropW = tableBitmap.width
            val cropH = tableBitmap.height

            val localDataRows = dataRowsInRoi.map {
                val t = clampRange(it.top - tableTopY, 0, max(0, cropH - 2))
                val b = clampRange(it.bottom - tableTopY, t + 1, cropH)
                RowYBounds(top = t, bottom = b)
            }
            val hTop = clampRange(headerTopY - tableTopY, 0, max(0, cropH - 2))
            val hBot = clampRange(headerBottomY - tableTopY, hTop + 1, cropH)
            val localHeaderRow = RowYBounds(top = hTop, bottom = hBot)

            fun toColList(b: IntArray): List<ColXBounds> {
                val types = BomColumnType.entries.sortedBy { it.order }
                return types.mapIndexed { idx, type ->
                    val l = clampRange(b[idx] - allLeft, 0, max(0, cropW - 2))
                    val r = clampRange(b[idx + 1] - allLeft, l + 1, cropW)
                    ColXBounds(type, l, r)
                }
            }

            val localRowColumns = rowBoundsInRoi.map { toColList(it) }
            val defaultCols = toColList(boundaries)

            return BomTableDetection(
                tableBitmap = tableBitmap,
                dataRowBounds = localDataRows,
                headerRowBounds = localHeaderRow,
                columns = defaultCols,
                tableBottomYInSource = roiTop + headerBottomY,
                rowColumns = localRowColumns
            )
        } finally {
            src.release()
            gray.release()
            binary.release()
        }
    }

    /**
     * ヘッダーアンカーのテキスト位置と検出した縦罫線群から、8本の列境界 X 座標(d0..d7)を決定する。
     */
    private fun resolveColumnBoundaries(
        anchor: HeaderLineAnchor,
        vPeaks: List<Int>,
        relaxedVPeaks: List<Int>,
        imgW: Int
    ): IntArray? {
        val matches = anchor.matches.sortedBy { it.column.order }
        if (matches.isEmpty()) return null

        // アンカー同士の距離から全体の推定表幅を算出
        val colCenterRatio = floatArrayOf(
            0.032f, 0.1715f, 0.4015f, 0.589f, 0.688f, 0.767f, 0.906f
        )

        var estTableWidth = 0f
        var estTableOriginX = 0f
        if (matches.size >= 2) {
            val first = matches.first()
            val last = matches.last()
            val ratioSpan = colCenterRatio[last.column.order] - colCenterRatio[first.column.order]
            if (ratioSpan > 0.05f) {
                estTableWidth = (last.box.centerX - first.box.centerX) / ratioSpan
                estTableOriginX = first.box.centerX - colCenterRatio[first.column.order] * estTableWidth
            }
        }
        if (estTableWidth <= 100f) {
            // 単一アンカーなどの非常用フォールバック
            estTableWidth = (imgW * 0.76f)
            val m = matches.first()
            estTableOriginX = m.box.centerX - colCenterRatio[m.column.order] * estTableWidth
        }

        val d = IntArray(8)
        val matchMap = matches.associate { it.column.order to it.box }

        fun findClosestPeak(targetX: Float, tol: Float, minX: Int, maxX: Int): Int? {
            val strict = vPeaks.filter { it in minX..maxX && abs(it - targetX) <= tol }
                .minByOrNull { abs(it - targetX) }
            if (strict != null) return strict
            return relaxedVPeaks.filter { it in minX..maxX && abs(it - targetX) <= tol }
                .minByOrNull { abs(it - targetX) }
        }

        // 内部境界 d1..d6 を決定
        for (i in 1..6) {
            val leftBox = matchMap[i - 1]
            val rightBox = matchMap[i]
            val estX = estTableOriginX + STD_BOUND_RATIOS[i] * estTableWidth
            val tol = estTableWidth * 0.065f

            val picked: Int? = if (leftBox != null && rightBox != null) {
                val lo = (leftBox.centerX + 4f).toInt()
                val hi = (rightBox.centerX - 4f).toInt()
                val innerLo = (leftBox.right - 6f).toInt()
                val innerHi = (rightBox.left + 6f).toInt()
                val strictInner = vPeaks.filter { it in innerLo..innerHi }.minByOrNull { abs(it - estX) }
                strictInner
                    ?: vPeaks.filter { it in lo..hi }.minByOrNull { abs(it - estX) }
                    ?: relaxedVPeaks.filter { it in lo..hi }.minByOrNull { abs(it - estX) }
            } else if (leftBox != null) {
                val lo = (leftBox.right - 6f).toInt()
                val hi = (estX + tol).toInt()
                findClosestPeak(estX, tol, lo, hi)
            } else if (rightBox != null) {
                val lo = (estX - tol).toInt()
                val hi = (rightBox.left + 6f).toInt()
                findClosestPeak(estX, tol, lo, hi)
            } else {
                findClosestPeak(estX, tol, (estX - tol).toInt(), (estX + tol).toInt())
            }

            d[i] = (picked ?: estX.roundToInt()).coerceIn(1, imgW - 2)
        }

        // 左端 d0 (INDEXの左罫線)
        val indexBox = matchMap[0]
        val estD0 = (d[1] - STD_COL_RATIOS[0] * estTableWidth)
        val d0Max = ((indexBox?.left ?: d[1].toFloat()) + 4f).toInt().coerceAtMost(d[1] - 8).coerceAtLeast(0)
        val d0Min = (estD0 - estTableWidth * 0.06f).toInt().coerceIn(0, d0Max)
        d[0] = clampRange(findClosestPeak(estD0, estTableWidth * 0.06f, d0Min, d0Max) ?: estD0.roundToInt(), 0, d0Max)

        // スケール再補正（確定した d0..d5 から実測表幅を更新すると右端の精度がさらに上がる）
        val measuredSpan1to5 = (d[5] - d[0]).toFloat()
        if (measuredSpan1to5 > 80f) {
            estTableWidth = measuredSpan1to5 / STD_BOUND_RATIOS[5]
            estTableOriginX = d[0].toFloat()
        }

        // 右端 d7 (REMARKSの右罫線)
        val remarksBox = matchMap[6]
        val estD7 = estTableOriginX + estTableWidth
        val d7Min = clampRange(((remarksBox?.right ?: d[6].toFloat()) - 4f).toInt(), min(d[6] + 10, imgW), imgW)
        val d7Max = clampRange((estD7 + estTableWidth * 0.08f).toInt(), d7Min, imgW)
        d[7] = clampRange(findClosestPeak(estD7, estTableWidth * 0.08f, d7Min, d7Max) ?: estD7.roundToInt(), d7Min, imgW)

        // 単調増加を保証
        for (i in 1..7) {
            if (d[i] <= d[i - 1] + 5) {
                d[i] = (d[i - 1] + 10).coerceAtMost(imgW)
            }
        }
        return d
    }

    private fun extractPeaks1D(scores: FloatArray, threshold: Float, minSpacing: Int): List<Int> {
        val peaks = ArrayList<Int>()
        var i = 0
        while (i < scores.size) {
            if (scores[i] >= threshold) {
                var bestIdx = i
                var bestVal = scores[i]
                var j = i + 1
                while (j < scores.size && j < i + minSpacing && scores[j] >= threshold * 0.8f) {
                    if (scores[j] > bestVal) {
                        bestVal = scores[j]
                        bestIdx = j
                    }
                    j++
                }
                peaks.add(bestIdx)
                i = bestIdx + minSpacing
            } else {
                i++
            }
        }
        return peaks
    }

    private fun buildStandardColumns(width: Int): List<ColXBounds> {
        val types = BomColumnType.entries.sortedBy { it.order }
        return types.mapIndexed { idx, type ->
            ColXBounds(
                type = type,
                left = (width * STD_BOUND_RATIOS[idx]).roundToInt().coerceIn(0, width - 1),
                right = (width * STD_BOUND_RATIOS[idx + 1]).roundToInt().coerceIn(1, width)
            )
        }
    }

    /**
     * 表題欄の PART NO. ラベル位置と罫線をもとに、PART NO. 本体ボックスを切り出す。
     * 左右の仕切り線や右隣の三角記号(△)を除外することで誤認識を防ぐ。
     */
    fun cropPartNoCandidates(
        deskewedBitmap: Bitmap,
        partNoLabel: OcrBox?,
        tableBottomY: Int
    ): List<Bitmap> {
        val crops = ArrayList<Bitmap>(2)
        val imgW = deskewedBitmap.width
        val imgH = deskewedBitmap.height

        if (partNoLabel != null) {
            val lh = partNoLabel.height.coerceAtLeast(12f)
            val lw = partNoLabel.width.coerceAtLeast(40f)
            val winLeft = clampRange((partNoLabel.centerX - lw * 3.0f).toInt(), 0, max(0, imgW - 24))
            val winRight = clampRange((partNoLabel.centerX + lw * 4.2f).toInt(), min(winLeft + 24, imgW), imgW)
            val winTop = clampRange((partNoLabel.top - lh * 0.5f).toInt(), 0, max(0, imgH - 24))
            val winBottom = clampRange((partNoLabel.bottom + lh * 5.2f).toInt(), min(winTop + 24, imgH), imgH)

            val roi = safeCropBitmap(deskewedBitmap, winLeft, winTop, winRight, winBottom)
            if (roi != null) {
                // ROI内の縦罫線・下罫線を検出して、PART NO. 枠の厳密な内側を切り出す
                val tightBox = findPartNoInnerBox(
                    roi = roi,
                    labelLocalLeft = (partNoLabel.left - winLeft).toInt(),
                    labelLocalRight = (partNoLabel.right - winLeft).toInt(),
                    labelLocalCenterX = (partNoLabel.centerX - winLeft).toInt(),
                    labelLocalBottom = (partNoLabel.bottom - winTop).toInt(),
                    labelH = lh.toInt()
                )
                crops.add(prepareTitleCropForOcr(tightBox))
            }
        }

        // フォールバック用：右下表題欄エリア
        val fbLeft = clampRange((imgW * 0.42f).toInt(), 0, max(0, imgW - 24))
        val fbTop = clampRange(max((imgH * 0.62f).toInt(), min(tableBottomY, (imgH * 0.85f).toInt())), 0, max(0, imgH - 24))
        val fbBottom = clampRange((imgH * 0.98f).toInt(), min(fbTop + 24, imgH), imgH)
        safeCropBitmap(deskewedBitmap, fbLeft, fbTop, imgW, fbBottom)?.let { fallbackCrop ->
            crops.add(prepareTitleCropForOcr(fallbackCrop))
        }

        return crops
    }

    private fun findPartNoInnerBox(
        roi: Bitmap,
        labelLocalLeft: Int,
        labelLocalRight: Int,
        labelLocalCenterX: Int,
        labelLocalBottom: Int,
        labelH: Int
    ): Bitmap {
        val w = roi.width
        val h = roi.height
        val src = Mat()
        val gray = Mat()
        val binary = Mat()
        try {
            Utils.bitmapToMat(roi, src)
            Imgproc.cvtColor(src, gray, Imgproc.COLOR_RGBA2GRAY)
            val block = (max(15, w / 25) or 1)
            Imgproc.adaptiveThreshold(
                gray, binary, 255.0,
                Imgproc.ADAPTIVE_THRESH_MEAN_C,
                Imgproc.THRESH_BINARY_INV, block, 10.0
            )

            val binBytes = ByteArray(w * h)
            binary.get(0, 0, binBytes)
            fun isDark(y: Int, x: Int): Boolean {
                if (y !in 0 until h || x !in 0 until w) return false
                return (binBytes[y * w + x].toInt() and 0xFF) > 128
            }

            val scanTop = labelLocalBottom.coerceIn(0, h - 1)
            val scanBot = min(h - 1, labelLocalBottom + labelH * 4)
            val scanLen = (scanBot - scanTop + 1).coerceAtLeast(10)

            val vScore = FloatArray(w)
            for (x in 0 until w) {
                var hits = 0
                for (y in scanTop..scanBot) {
                    if (isDark(y, x) || isDark(y, x - 1) || isDark(y, x + 1)) hits++
                }
                vScore[x] = hits.toFloat() / scanLen
            }
            val vPeaks = extractPeaks1D(vScore, threshold = 0.55f, minSpacing = 6)

            // ラベル左側の縦罫線（1/1 枠との境目）
            val leftWall = vPeaks.filter { it < labelLocalLeft - 4 }.maxOrNull() ?: 0
            // ラベル右側の縦罫線（△ 枠との境目）
            val rightWall = vPeaks.filter { it > labelLocalRight + 20 }.minOrNull() ?: w

            // 下側罫線
            val hSpanL = clampRange(leftWall + 6, 0, max(0, w - 10))
            val hSpanR = clampRange(rightWall - 6, min(hSpanL + 8, w - 1), w - 1)
            val hSpanW = (hSpanR - hSpanL + 1).coerceAtLeast(8)
            var bottomWall = h
            val yScanStart = clampRange(labelLocalBottom + labelH, 0, h - 1)
            for (y in yScanStart until h) {
                var hits = 0
                for (x in hSpanL..hSpanR) {
                    if (isDark(y, x) || isDark(y - 1, x) || isDark(y + 1, x)) hits++
                }
                if (hits.toFloat() / hSpanW >= 0.55f) {
                    bottomWall = y
                    break
                }
            }

            val marginX = max(4, (rightWall - leftWall) / 45)
            val cropL = clampRange(leftWall + marginX, 0, max(0, w - 12))
            val cropR = clampRange(rightWall - marginX, min(cropL + 10, w), w)
            val cropT = clampRange(labelLocalBottom - 2, 0, max(0, h - 12))
            val cropB = clampRange(bottomWall - 3, min(cropT + 10, h), h)

            // もし極端に狭いボックスになった場合は安全側でラベル中心周辺を使う
            if (cropR - cropL < max(40f, (labelLocalRight - labelLocalLeft) * 1.4f)) {
                val safeL = clampRange((labelLocalCenterX - (labelLocalRight - labelLocalLeft) * 1.6f).toInt(), 0, max(0, w - 12))
                val safeR = clampRange((labelLocalCenterX + (labelLocalRight - labelLocalLeft) * 2.2f).toInt(), min(safeL + 10, w), w)
                return safeCropBitmap(roi, safeL, cropT, safeR, cropB) ?: roi
            }

            return safeCropBitmap(roi, cropL, cropT, cropR, cropB) ?: roi
        } finally {
            src.release()
            gray.release()
            binary.release()
        }
    }

    private fun prepareTitleCropForOcr(src: Bitmap): Bitmap {
        val targetH = 140
        val scale = if (src.height < targetH) (targetH.toFloat() / src.height).coerceIn(1f, 3.5f) else 1.5f
        val scaled = Bitmap.createScaledBitmap(
            src,
            (src.width * scale).roundToInt().coerceAtLeast(1),
            (src.height * scale).roundToInt().coerceAtLeast(1),
            true
        )
        val normalized = normalizeCellContrast(scaled, eraseBorderRuns = true)
        return addWhitePadding(normalized, padding = 32)
    }

    /**
     * 部品表の1行ストリップをOCR向けに整える（上下罫線を消し、余白・拡大を適用）。
     */
    fun prepareRowStripForOcr(rowBitmap: Bitmap): PreparedOcrImage {
        val targetH = 92f
        val scale = (targetH / rowBitmap.height.coerceAtLeast(1)).coerceIn(1.2f, 4.0f)
        val scaled = Bitmap.createScaledBitmap(
            rowBitmap,
            (rowBitmap.width * scale).roundToInt().coerceAtLeast(1),
            (rowBitmap.height * scale).roundToInt().coerceAtLeast(1),
            true
        )
        val padding = 32
        val cleaned = normalizeCellContrast(scaled, eraseBorderRuns = true)
        return PreparedOcrImage(addWhitePadding(cleaned, padding = padding), scale, padding)
    }

    /**
     * 個別セルをOCR向けに前処理する。固定閾値ではなく局所パーセンタイル正規化を行い、
     * 影や照明ムラがある図面でも文字の潰れや背景黒化を防ぐ。
     */
    fun prepareCellForOcr(cellBitmap: Bitmap, isDigitCell: Boolean): Bitmap {
        val targetH = if (isDigitCell) 80f else 72f
        val scale = (targetH / cellBitmap.height.coerceAtLeast(1)).coerceIn(1.5f, 5.0f)
        val scaled = Bitmap.createScaledBitmap(
            cellBitmap,
            (cellBitmap.width * scale).roundToInt().coerceAtLeast(1),
            (cellBitmap.height * scale).roundToInt().coerceAtLeast(1),
            true
        )
        val cleaned = normalizeCellContrast(scaled, eraseBorderRuns = true)
        return addWhitePadding(cleaned, padding = if (isDigitCell) 44 else 32)
    }

    /**
     * 手書きの丸印（Drawing 4 の INDEX 1,2 や Drawing 6 の 29 など）を除去して内側の数字のみ残すレスキュー前処理。
     */
    fun removeOuterCircleForDigitCell(cellBitmap: Bitmap): Bitmap? {
        val targetH = 96f
        val scale = (targetH / cellBitmap.height.coerceAtLeast(1)).coerceIn(1.5f, 5.0f)
        val scaled = Bitmap.createScaledBitmap(
            cellBitmap,
            (cellBitmap.width * scale).roundToInt().coerceAtLeast(1),
            (cellBitmap.height * scale).roundToInt().coerceAtLeast(1),
            true
        )
        val normalized = normalizeCellContrast(scaled, eraseBorderRuns = true)

        val src = Mat()
        val gray = Mat()
        val binInv = Mat()
        val labels = Mat()
        val stats = Mat()
        val centroids = Mat()
        try {
            Utils.bitmapToMat(normalized, src)
            Imgproc.cvtColor(src, gray, Imgproc.COLOR_RGBA2GRAY)
            val block = (max(15, min(gray.cols(), gray.rows()) / 3) or 1)
            Imgproc.adaptiveThreshold(
                gray, binInv, 255.0,
                Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
                Imgproc.THRESH_BINARY_INV, block, 12.0
            )

            val numLabels = Imgproc.connectedComponentsWithStats(binInv, labels, stats, centroids)
            if (numLabels <= 2) return null

            val w = binInv.cols()
            val h = binInv.rows()
            var removedAny = false

            for (lbl in 1 until numLabels) {
                val bx = stats.get(lbl, Imgproc.CC_STAT_LEFT)[0].toInt()
                val by = stats.get(lbl, Imgproc.CC_STAT_TOP)[0].toInt()
                val bw = stats.get(lbl, Imgproc.CC_STAT_WIDTH)[0].toInt()
                val bh = stats.get(lbl, Imgproc.CC_STAT_HEIGHT)[0].toInt()
                val area = stats.get(lbl, Imgproc.CC_STAT_AREA)[0]
                val bboxArea = (bw * bh).coerceAtLeast(1)

                val spansWide = bw > w * 0.62 && bh > h * 0.62
                val isHollowRing = area / bboxArea < 0.36
                val touchesEdge = bx <= 2 || by <= 2 || (bx + bw) >= w - 2 || (by + bh) >= h - 2

                if ((spansWide && isHollowRing) || (touchesEdge && bw > w * 0.75)) {
                    // このラベルの画素をゼロ(背景)にする
                    val mask = Mat()
                    Core.compare(labels, Scalar(lbl.toDouble()), mask, Core.CMP_EQ)
                    binInv.setTo(Scalar(0.0), mask)
                    mask.release()
                    removedAny = true
                }
            }

            if (!removedAny) return null

            // 黒文字・白背景へ反転
            val whiteBg = Mat()
            Core.bitwise_not(binInv, whiteBg)
            val rgba = Mat()
            Imgproc.cvtColor(whiteBg, rgba, Imgproc.COLOR_GRAY2RGBA)
            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(rgba, out)
            whiteBg.release()
            rgba.release()

            return addWhitePadding(out, padding = 44)
        } finally {
            src.release()
            gray.release()
            binInv.release()
            labels.release()
            stats.release()
            centroids.release()
        }
    }

    /**
     * 単独1文字の数字（例: "1", "4"）で ML Kit が空文字を返す場合のレスキュー用画像生成。
     * 左側にきれいな印字テキスト "QTY " を並べて行として認識させる。
     */
    fun prependAnchorPrefix(cellWithPadding: Bitmap, prefix: String = "QTY"): Bitmap {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = (cellWithPadding.height * 0.42f).coerceIn(28f, 64f)
            typeface = android.graphics.Typeface.MONOSPACE
        }
        val textWidth = paint.measureText("$prefix ").roundToInt()
        val outW = textWidth + cellWithPadding.width + 24
        val outH = cellWithPadding.height
        val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawColor(Color.WHITE)

        val fm = paint.fontMetrics
        val textY = (outH / 2f) - (fm.ascent + fm.descent) / 2f
        canvas.drawText(prefix, 20f, textY, paint)
        canvas.drawBitmap(cellWithPadding, (textWidth + 12).toFloat(), 0f, null)
        return result
    }

    /**
     * セル内部のパーセンタイル正規化＋端罫線消去。
     */
    private fun normalizeCellContrast(src: Bitmap, eraseBorderRuns: Boolean): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        val grays = IntArray(w * h)
        val hist = IntArray(256)
        for (i in pixels.indices) {
            val c = pixels[i]
            val g = (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
            grays[i] = g
            hist[g]++
        }

        val total = grays.size
        var acc = 0
        var lowP = 0
        var highP = 255
        var foundLow = false
        for (v in 0..255) {
            acc += hist[v]
            if (!foundLow && acc >= total * 0.05) {
                lowP = v
                foundLow = true
            }
            if (acc >= total * 0.85) {
                highP = v
                break
            }
        }

        val range = (highP - lowP).coerceAtLeast(32)
        for (i in grays.indices) {
            val norm = (((grays[i] - lowP) * 255f) / range).roundToInt().coerceIn(0, 255)
            // わずかに文字をくっきりさせるため白側(>=215)は255に張り付け
            val finalV = if (norm >= 210) 255 else norm
            pixels[i] = (0xFF shl 24) or (finalV shl 16) or (finalV shl 8) or finalV
        }

        if (eraseBorderRuns && w > 12 && h > 12) {
            val edgeBandY = max(3, min(8, h / 10))
            val edgeBandX = max(3, min(8, w / 10))

            // 上端・下端の長い水平罫線残りを白で消去
            for (y in (0 until edgeBandY) + ((h - edgeBandY) until h)) {
                var darkCount = 0
                for (x in 0 until w) {
                    if ((pixels[y * w + x] and 0xFF) < 170) darkCount++
                }
                if (darkCount > w * 0.45f) {
                    for (x in 0 until w) pixels[y * w + x] = Color.WHITE
                }
            }

            // 左端・右端の長い垂直罫線残りを白で消去
            for (x in (0 until edgeBandX) + ((w - edgeBandX) until w)) {
                var darkCount = 0
                for (y in 0 until h) {
                    if ((pixels[y * w + x] and 0xFF) < 170) darkCount++
                }
                if (darkCount > h * 0.45f) {
                    for (y in 0 until h) pixels[y * w + x] = Color.WHITE
                }
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    private fun addWhitePadding(src: Bitmap, padding: Int): Bitmap {
        val result = Bitmap.createBitmap(
            src.width + padding * 2,
            src.height + padding * 2,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(result)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(src, padding.toFloat(), padding.toFloat(), null)
        return result
    }

    /**
     * 検出した表と各列（青枠：INDEX/SYM/PART NAME、赤枠：PEACES）を可視化する。
     */
    fun drawDebugTableOverlay(
        tableBitmap: Bitmap,
        dataRowBounds: List<RowYBounds>,
        columns: List<ColXBounds>,
        rowColumns: List<List<ColXBounds>> = emptyList()
    ): Bitmap {
        val mutable = tableBitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(mutable)

        val redStroke = Paint().apply {
            color = Color.RED
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        val redFill = Paint().apply {
            color = Color.argb(55, 255, 0, 0)
            style = Paint.Style.FILL
        }
        val blueStroke = Paint().apply {
            color = Color.rgb(0, 102, 204)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }

        val targetTypes = setOf(
            BomColumnType.INDEX,
            BomColumnType.SYM,
            BomColumnType.PART_NAME,
            BomColumnType.QTY
        )

        dataRowBounds.forEachIndexed { rowIdx, row ->
            val cols = rowColumns.getOrNull(rowIdx)?.takeIf { it.isNotEmpty() } ?: columns
            for (col in cols) {
                if (col.type !in targetTypes) continue
                val rect = RectF(
                    col.left.toFloat() + 2f,
                    row.top.toFloat() + 2f,
                    col.right.toFloat() - 2f,
                    row.bottom.toFloat() - 2f
                )
                if (col.type == BomColumnType.QTY) {
                    canvas.drawRect(rect, redFill)
                    canvas.drawRect(rect, redStroke)
                } else {
                    canvas.drawRect(rect, blueStroke)
                }
            }
        }
        return mutable
    }

    // ---- 後方互換・OpenCV単独フォールバック ----

    fun cropTargetColumns(tableBitmap: Bitmap): Bitmap? {
        if (tableBitmap.width < 20 || tableBitmap.height < 20) return null
        val targetWidth = (tableBitmap.width * 0.80f).toInt().coerceIn(1, tableBitmap.width)
        return Bitmap.createBitmap(tableBitmap, 0, 0, targetWidth, tableBitmap.height)
    }

    fun findRowYBounds(tableBitmap: Bitmap): List<RowYBounds> {
        val src = Mat()
        Utils.bitmapToMat(tableBitmap, src)
        val gray = Mat()
        val binary = Mat()
        val horizontal = Mat()

        try {
            Imgproc.cvtColor(src, gray, Imgproc.COLOR_RGBA2GRAY)
            Imgproc.adaptiveThreshold(
                gray, binary, 255.0,
                Imgproc.ADAPTIVE_THRESH_MEAN_C,
                Imgproc.THRESH_BINARY_INV, 21, 10.0
            )

            val kernelWidth = max(30, src.cols() / 3)
            val horizontalKernel = Imgproc.getStructuringElement(
                Imgproc.MORPH_RECT, Size(kernelWidth.toDouble(), 1.0)
            )
            Imgproc.morphologyEx(binary, horizontal, Imgproc.MORPH_OPEN, horizontalKernel)

            val rowPixelCounts = IntArray(src.rows())
            for (y in 0 until src.rows()) {
                var count = 0
                for (x in 0 until src.cols() step 5) {
                    if (horizontal.get(y, x)[0] > 128) count++
                }
                rowPixelCounts[y] = count
            }

            val minLineSpacing = max(15, src.rows() / 25)
            val threshold = (src.cols() / 5) * 0.3
            val lineYList = ArrayList<Int>()

            var y = 0
            while (y < src.rows()) {
                if (rowPixelCounts[y] >= threshold) {
                    var maxVal = rowPixelCounts[y]
                    var maxY = y
                    var searchY = y
                    while (searchY < src.rows() && searchY < y + 10 && rowPixelCounts[searchY] >= threshold) {
                        if (rowPixelCounts[searchY] > maxVal) {
                            maxVal = rowPixelCounts[searchY]
                            maxY = searchY
                        }
                        searchY++
                    }
                    lineYList.add(maxY)
                    y = maxY + minLineSpacing
                } else {
                    y++
                }
            }

            if (lineYList.isEmpty() || lineYList.first() > minLineSpacing) lineYList.add(0, 0)
            if (lineYList.last() < src.rows() - minLineSpacing) lineYList.add(src.rows())

            if (lineYList.size >= 3) {
                val result = ArrayList<RowYBounds>()
                for (i in 0 until lineYList.size - 1) {
                    val topY = lineYList[i]
                    val bottomY = lineYList[i + 1]
                    if (bottomY - topY >= minLineSpacing) {
                        result.add(RowYBounds(topY, bottomY))
                    }
                }
                if (result.isNotEmpty()) return result
            }

            return listOf(RowYBounds(0, tableBitmap.height))
        } finally {
            src.release()
            gray.release()
            binary.release()
            horizontal.release()
        }
    }

    /**
     * アンカーなしのOpenCV単独フォールバック。
     * 外周図枠ではなく「内部に複数の縦横罫線を持つ部品表らしい矩形」をスコアリングして選ぶ。
     */
    fun detectAndCrop(bitmap: Bitmap): Bitmap? {
        val source = Mat()
        Utils.bitmapToMat(bitmap, source)

        val gray = Mat()
        val binary = Mat()
        val horizontal = Mat()
        val vertical = Mat()
        val combined = Mat()
        val hierarchy = Mat()
        val contours = ArrayList<MatOfPoint>()

        try {
            Imgproc.cvtColor(source, gray, Imgproc.COLOR_RGBA2GRAY)
            Imgproc.adaptiveThreshold(
                gray, binary, 255.0,
                Imgproc.ADAPTIVE_THRESH_MEAN_C,
                Imgproc.THRESH_BINARY_INV, 31, 12.0
            )

            val horizontalSize = max(25, binary.cols() / 22)
            val verticalSize = max(20, binary.rows() / 28)

            val horizontalKernel = Imgproc.getStructuringElement(
                Imgproc.MORPH_RECT, Size(horizontalSize.toDouble(), 1.0)
            )
            val verticalKernel = Imgproc.getStructuringElement(
                Imgproc.MORPH_RECT, Size(1.0, verticalSize.toDouble())
            )

            Imgproc.morphologyEx(binary, horizontal, Imgproc.MORPH_OPEN, horizontalKernel)
            Imgproc.morphologyEx(binary, vertical, Imgproc.MORPH_OPEN, verticalKernel)
            Core.bitwise_or(horizontal, vertical, combined)

            val joinKernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(3.0, 3.0))
            Imgproc.dilate(combined, combined, joinKernel)

            // RETR_LIST を使い、外周枠の中にネストした部品表も候補に含める
            Imgproc.findContours(
                combined, contours, hierarchy,
                Imgproc.RETR_LIST, Imgproc.CHAIN_APPROX_SIMPLE
            )

            val imageArea = source.cols().toDouble() * source.rows().toDouble()
            var bestPoints: Array<Point>? = null
            var bestScore = -1.0

            for (contour in contours) {
                val rect = Imgproc.boundingRect(contour)
                val rectArea = rect.width.toDouble() * rect.height.toDouble()
                // 図面全体(80%以上)や小さすぎる領域は除外
                if (rectArea < imageArea * 0.02 || rectArea > imageArea * 0.65) continue

                val ratio = rect.width.toDouble() / max(1, rect.height)
                if (ratio !in 1.2..6.5) continue

                val curve = MatOfPoint2f(*contour.toArray())
                val approx = MatOfPoint2f()
                val perimeter = Imgproc.arcLength(curve, true)
                Imgproc.approxPolyDP(curve, approx, perimeter * 0.02, true)
                val pts = approx.toArray()
                curve.release()
                approx.release()

                if (pts.size != 4) continue

                // 内部の縦線密度で「7列部品表らしさ」を評価
                val subVert = vertical.submat(rect)
                val colCounts = Mat()
                Core.reduce(subVert, colCounts, 0, Core.REDUCE_SUM, CvType.CV_32S)
                val vData = IntArray(rect.width)
                colCounts.get(0, 0, vData)
                var vertLineClusters = 0
                var inLine = false
                for (v in vData) {
                    val active = v > (rect.height * 255 * 0.35)
                    if (active && !inLine) {
                        vertLineClusters++
                        inLine = true
                    } else if (!active) {
                        inLine = false
                    }
                }
                colCounts.release()
                subVert.release()

                if (vertLineClusters < 4) continue

                val score = vertLineClusters * 1000.0 + rectArea / imageArea * 100.0
                if (score > bestScore) {
                    bestScore = score
                    bestPoints = pts
                }
            }

            val corners = bestPoints ?: return null
            val ordered = orderCorners(corners)
            val widthTop = distance(ordered[0], ordered[1])
            val widthBottom = distance(ordered[3], ordered[2])
            val heightLeft = distance(ordered[0], ordered[3])
            val heightRight = distance(ordered[1], ordered[2])

            val outputWidth = max(widthTop, widthBottom).toInt().coerceAtLeast(100)
            val outputHeight = max(heightLeft, heightRight).toInt().coerceAtLeast(80)

            val srcPoints = MatOfPoint2f(ordered[0], ordered[1], ordered[2], ordered[3])
            val dstPoints = MatOfPoint2f(
                Point(0.0, 0.0),
                Point((outputWidth - 1).toDouble(), 0.0),
                Point((outputWidth - 1).toDouble(), (outputHeight - 1).toDouble()),
                Point(0.0, (outputHeight - 1).toDouble())
            )
            val transform = Imgproc.getPerspectiveTransform(srcPoints, dstPoints)
            val warped = Mat(outputHeight, outputWidth, CvType.CV_8UC4)
            Imgproc.warpPerspective(
                source, warped, transform,
                Size(outputWidth.toDouble(), outputHeight.toDouble()),
                Imgproc.INTER_CUBIC
            )

            val result = Bitmap.createBitmap(outputWidth, outputHeight, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(warped, result)

            srcPoints.release()
            dstPoints.release()
            transform.release()
            warped.release()
            return result
        } finally {
            source.release()
            gray.release()
            binary.release()
            horizontal.release()
            vertical.release()
            combined.release()
            hierarchy.release()
            contours.forEach { it.release() }
        }
    }

    private fun orderCorners(points: Array<Point>): Array<Point> {
        val bySum = points.sortedBy { it.x + it.y }
        val topLeft = bySum.first()
        val bottomRight = bySum.last()

        val byDiff = points.sortedBy { it.y - it.x }
        val topRight = byDiff.first()
        val bottomLeft = byDiff.last()

        return arrayOf(topLeft, topRight, bottomRight, bottomLeft)
    }

    private fun distance(a: Point, b: Point): Double {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }
}
