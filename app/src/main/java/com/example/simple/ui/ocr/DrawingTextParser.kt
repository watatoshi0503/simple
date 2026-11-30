package com.example.simple.ui.ocr

import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.max
import kotlin.math.min

/**
 * OCR認識結果の1要素（テキストと元画像座標上のバウンディングボックス）
 */
data class OcrBox(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    val width: Float get() = (right - left).coerceAtLeast(1f)
    val height: Float get() = (bottom - top).coerceAtLeast(1f)
}

/** 部品表の標準列（左から順） */
enum class BomColumnType(val order: Int) {
    INDEX(0),
    SYM(1),
    PART_NAME(2),
    MATERIAL(3),
    QTY(4),
    MASS(5),
    REMARKS(6);

    val isBomExclusive: Boolean
        get() = this == INDEX || this == SYM
}

data class HeaderMatch(
    val column: BomColumnType,
    val box: OcrBox
)

data class HeaderLineAnchor(
    val matches: List<HeaderMatch>,
    val tiltAngleDeg: Float,
    val headerCenterY: Float,
    val headerHeight: Float,
    val leftBoundX: Float,
    val rightBoundX: Float
) {
    fun matchFor(type: BomColumnType): OcrBox? = matches.firstOrNull { it.column == type }?.box
}

data class ParsedBomRow(
    val index: String,
    val sym: String,
    val partName: String,
    val peaces: String,
    val material: String = ""
)

/**
 * 図面OCRテキストの解析・アンカー検出・正規化を行う純粋Kotlinロジック。
 */
object DrawingTextParser {

    /**
     * 画像全体から部品表のヘッダー行（INDEX / SYM. / PART NAME / MATERIAL / Q'TY/SET / MASS / REMARKS）を探す。
     * 表題欄の PART NAME や MASS(kg)、右端印鑑枠の MATERIAL と誤認しないよう、
     * INDEX / SYM. を含む水平な1行を選定する。
     */
    fun findHeaderLineAnchor(
        lines: List<OcrBox>,
        elements: List<OcrBox>,
        imageWidth: Int,
        imageHeight: Int
    ): HeaderLineAnchor? {
        val candidates = ArrayList<HeaderMatch>()

        for (el in elements) {
            val col = classifyHeaderToken(el.text, allowSinglePart = false) ?: continue
            candidates.add(HeaderMatch(col, el))
        }
        for (line in lines) {
            val col = classifyHeaderToken(line.text, allowSinglePart = true)
            if (col == BomColumnType.PART_NAME || col == BomColumnType.QTY || col == BomColumnType.MASS) {
                candidates.add(HeaderMatch(col, line))
            }
        }

        // "PART" と "NAME" が別要素で隣り合っている場合を結合
        val partEls = elements.filter { normalizeHeaderWord(it.text) == "PART" }
        val nameEls = elements.filter { normalizeHeaderWord(it.text) == "NAME" }
        for (p in partEls) {
            val matchedName = nameEls.firstOrNull { n ->
                n.left >= p.left &&
                    n.left - p.right <= p.height * 3.0f &&
                    abs(n.centerY - p.centerY) <= max(p.height, n.height) * 1.2f
            }
            if (matchedName != null) {
                candidates.add(
                    HeaderMatch(
                        BomColumnType.PART_NAME,
                        OcrBox(
                            text = "PART NAME",
                            left = min(p.left, matchedName.left),
                            top = min(p.top, matchedName.top),
                            right = max(p.right, matchedName.right),
                            bottom = max(p.bottom, matchedName.bottom)
                        )
                    )
                )
            }
        }

        if (candidates.isEmpty()) return null

        // 厳密な同一行バンド (高さ基準: 20〜35px程度)
        var bestCluster: List<HeaderMatch>? = null
        var bestScore = -1

        for (seed in candidates) {
            val bandY = max(18f, seed.box.height * 1.25f)
            val band = candidates.filter { abs(it.box.centerY - seed.box.centerY) <= bandY }
            val chosenByCol = pickMonotonicHeaderMatches(band)

            val exclusiveCount = chosenByCol.count { it.column.isBomExclusive }
            val totalCount = chosenByCol.size

            // INDEX または SYM. が含まれていることが最優先条件
            val hasExclusive = exclusiveCount >= 1
            val isValid = (hasExclusive && totalCount >= 2) || totalCount >= 4
            if (!isValid) continue

            val score = exclusiveCount * 50 + totalCount * 10
            if (score > bestScore) {
                bestScore = score
                bestCluster = chosenByCol
            }
        }

        val cluster = bestCluster ?: return null
        val sortedHeights = cluster.map { it.box.height }.sorted()
        val medianHeight = sortedHeights[sortedHeights.size / 2].coerceAtLeast(12f)
        val singleLineBoxes = cluster
            .filter { it.column != BomColumnType.MASS && it.box.height <= medianHeight * 1.45f }
            .map { it.box }
            .ifEmpty { cluster.map { it.box } }

        val angleDeg = estimateTiltAngleDeg(singleLineBoxes)
        val centerY = singleLineBoxes.map { it.centerY }.sorted().let { it[it.size / 2] }
        val leftX = cluster.minOf { it.box.left }
        val rightX = cluster.maxOf { it.box.right }

        return HeaderLineAnchor(
            matches = cluster,
            tiltAngleDeg = angleDeg,
            headerCenterY = centerY,
            headerHeight = medianHeight,
            leftBoundX = leftX,
            rightBoundX = rightX
        )
    }

    private fun pickMonotonicHeaderMatches(band: List<HeaderMatch>): List<HeaderMatch> {
        val sortedCols = BomColumnType.entries.sortedBy { it.order }
        val result = ArrayList<HeaderMatch>()
        var lastRightX = -Float.MAX_VALUE

        for (col in sortedCols) {
            val matching = band.filter { it.column == col && it.box.centerX > lastRightX - 10f }
            if (matching.isNotEmpty()) {
                val picked = matching.minByOrNull { it.box.width } ?: matching.first()
                result.add(picked)
                lastRightX = picked.box.centerX
            }
        }
        return result
    }

    /**
     * ペアごとの傾きの中央値(Theil-Sen推定)を用い、2行ボックスや外れ値1つに引きずられない角度を求める。
     */
    private fun estimateTiltAngleDeg(boxes: List<OcrBox>): Float {
        if (boxes.size < 2) return 0f
        val slopes = ArrayList<Double>()
        for (i in 0 until boxes.size) {
            for (j in i + 1 until boxes.size) {
                val dx = (boxes[j].centerX - boxes[i].centerX).toDouble()
                if (abs(dx) < 60.0) continue
                val dy = (boxes[j].centerY - boxes[i].centerY).toDouble()
                val deg = Math.toDegrees(atan(dy / dx))
                if (abs(deg) <= 18.0) {
                    slopes.add(deg)
                }
            }
        }
        if (slopes.isNotEmpty()) {
            slopes.sort()
            return slopes[slopes.size / 2].toFloat().coerceIn(-15f, 15f)
        }
        val meanX = boxes.map { it.centerX }.average()
        val meanY = boxes.map { it.centerY }.average()
        var num = 0.0
        var den = 0.0
        for (b in boxes) {
            val dx = b.centerX - meanX
            val dy = b.centerY - meanY
            num += dx * dy
            den += dx * dx
        }
        if (den < 100.0) return 0f
        val rad = atan(num / den)
        return Math.toDegrees(rad).toFloat().coerceIn(-15f, 15f)
    }

    private fun normalizeHeaderWord(raw: String): String =
        raw.uppercase()
            .replace("’", "'")
            .replace("`", "'")
            .replace(" ", "")
            .trim('.', ',', ':', ';', '|', '[', ']')

    internal fun classifyHeaderToken(raw: String, allowSinglePart: Boolean): BomColumnType? {
        val norm = normalizeHeaderWord(raw)
        if (norm.isEmpty()) return null

        return when {
            norm == "INDEX" || norm == "NDEX" || norm == "INDE" || norm == "1NDEX" || norm == "IHDEX" ->
                BomColumnType.INDEX
            norm == "SYM" || norm == "5YM" || norm == "SY" && raw.trim().endsWith(".") ->
                BomColumnType.SYM
            norm == "PARTNAME" ->
                BomColumnType.PART_NAME
            allowSinglePart && norm.contains("PARTNAME") && norm.length <= 12 ->
                BomColumnType.PART_NAME
            norm == "MATERIAL" || norm == "MATERIA" || norm == "MATER" || norm == "MATERLAL" ->
                BomColumnType.MATERIAL
            norm.contains("QTY") || norm.contains("Q'TY") || norm == "O'TY/SET" || norm == "TY/SET" || norm == "Q'TY/S" ->
                BomColumnType.QTY
            norm == "MASS" || norm == "MASS(KG)" || norm.startsWith("MASS(") ->
                BomColumnType.MASS
            norm == "REMARKS" || norm == "REMARK" ->
                BomColumnType.REMARKS
            else -> null
        }
    }

    /**
     * 表題欄の「PART NO.」ラベルを検出する。
     */
    fun findPartNoLabelAnchor(
        lines: List<OcrBox>,
        elements: List<OcrBox>,
        minY: Float,
        imageWidth: Int,
        imageHeight: Int
    ): OcrBox? {
        val effectiveMinY = if (minY > 0f) minY else imageHeight * 0.45f
        val minX = imageWidth * 0.30f

        for (line in lines) {
            if (line.centerY < effectiveMinY || line.centerX < minX) continue
            val compact = line.text.uppercase().replace(" ", "").replace(".", "")
            if (compact.contains("PARTNO") && !compact.contains("NAME")) {
                return line
            }
        }

        // "PART" と "NO." が別要素に分かれた場合
        val partEls = elements.filter {
            it.centerY >= effectiveMinY && it.centerX >= minX &&
                it.text.uppercase().trim('.', ' ') == "PART"
        }
        val noEls = elements.filter {
            it.centerY >= effectiveMinY && it.centerX >= minX &&
                it.text.uppercase().trim('.', ' ') in setOf("NO", "NO.", "N0")
        }
        for (p in partEls) {
            val n = noEls.firstOrNull { noBox ->
                noBox.left >= p.left &&
                    noBox.left - p.right <= p.height * 2.5f &&
                    abs(noBox.centerY - p.centerY) <= max(p.height, noBox.height) * 1.2f
            }
            if (n != null) {
                return OcrBox(
                    text = "PART NO.",
                    left = min(p.left, n.left),
                    top = min(p.top, n.top),
                    right = max(p.right, n.right),
                    bottom = max(p.bottom, n.bottom)
                )
            }
        }
        return null
    }

    /**
     * 図面右下（表題欄）のOCRテキストから図番（PART NO.）を抽出する。
     * 英数字混在（例: 561-61-8A422, 42C-46-12611）にも対応。
     */
    fun extractPartNo(text: String?): String {
        if (text.isNullOrBlank()) return "未検出"

        val normalized = text.uppercase()
            .replace('–', '-')
            .replace('—', '-')
            .replace('−', '-')
            .replace(Regex("""\s*-\s*"""), "-")

        val candidates = ArrayList<String>()

        // 1. 最優先: 3文字-2〜3文字-4〜5文字 の標準コマツ図番 (例: 561-88-86114, 561-61-8A422, 42C-46-12611, 569-92-88152, 569-54-88243, 426-62-31352)
        val primaryRegex = Regex("""\b([A-Z0-9]{3}-[A-Z0-9]{2,3}-[A-Z0-9]{4,5})\b""")
        for (m in primaryRegex.findAll(normalized)) {
            val v = m.groupValues[1]
            if (!isLikelyDateOrNoise(v)) {
                candidates.add(v)
            }
        }

        if (candidates.isNotEmpty()) {
            return candidates.first()
        }

        // ドット '.' がハイフンの代わりに誤読された場合 (例: 561.88.86114)
        val dotReplaced = normalized.replace('.', '-')
        for (m in primaryRegex.findAll(dotReplaced)) {
            val v = m.groupValues[1]
            if (!isLikelyDateOrNoise(v)) {
                candidates.add(v)
            }
        }
        if (candidates.isNotEmpty()) {
            return candidates.first()
        }

        // 2. 枠線が先頭に H / I / | としてくっついた場合や、区切り空白なしパターン (例: H42C-46-12611 -> 42C-46-12611)
        val broadRegex = Regex("""([A-Z0-9]{2,5}-[A-Z0-9]{2,3}-[A-Z0-9]{4,6})""")
        for (m in broadRegex.findAll(normalized)) {
            var v = m.groupValues[1]
            if (isLikelyDateOrNoise(v)) continue

            val segs = v.split("-")
            if (segs.size == 3 && segs[0].length == 4 && segs[0][0] in setOf('H', 'I', 'L', '|', '[')) {
                val trimmedFirst = segs[0].substring(1)
                if (trimmedFirst.any { it.isDigit() }) {
                    v = "$trimmedFirst-${segs[1]}-${segs[2]}"
                }
            }
            candidates.add(v)
        }

        if (candidates.isNotEmpty()) {
            return candidates.first()
        }

        // 3. フォールバック
        val lines = normalized.split('\n', '\r')
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.contains("PART") || trimmed.contains("KES") || trimmed.contains("SCALE")) continue
            val cleanToken = trimmed.replace(Regex("""[^A-Z0-9-]"""), "")
            if (cleanToken.count { it == '-' } >= 2 && cleanToken.length >= 9 && !isLikelyDateOrNoise(cleanToken)) {
                return cleanToken
            }
        }
        return "未検出"
    }

    private fun isLikelyDateOrNoise(token: String): Boolean {
        if (Regex("""^(19|20)\d{2}-\d{2}-\d{2}$""").matches(token)) return true
        if (token.startsWith("KES") || token.startsWith("A2-")) return true
        return false
    }

    /**
     * SYM. 列のテキストを正規化する。
     * 「0」が「D」や「O」「Q」と誤認された場合を「0」へ強力に補正する。
     */
    fun cleanSym(raw: String): String {
        val rawUpper = raw.uppercase()
            .replace('–', '-')
            .replace('—', '-')
            .replace('−', '-')
            .replace(Regex("""\s*-\s*"""), "-")
            .trim()
            .trim('|', '[', ']', '(', ')', '.', ',', ';', ':')

        if (rawUpper.isBlank()) return ""

        // D/O/Q などを 0 へ置換したテキストを生成
        val sb = StringBuilder()
        for (ch in rawUpper) {
            when (ch) {
                'D', 'O', 'Q' -> sb.append('0')
                'I', 'L', '|' -> sb.append('1')
                'Z' -> sb.append('2')
                'S' -> sb.append('5')
                'B' -> sb.append('8')
                else -> sb.append(ch)
            }
        }
        val converted = sb.toString()

        // 標準フォーマット (例: 561-88-86114-01 / 01571-01016 / 42C-46-12611-01 / 195-979-7620)
        val sym3or4 = Regex("""[A-Z0-9]{3,5}-[A-Z0-9]{2,5}(?:-[A-Z0-9]{2,5}){1,2}""")
        sym3or4.find(converted)?.let { return it.value }

        val sym2 = Regex("""[A-Z0-9]{4,6}-[A-Z0-9]{4,6}""")
        sym2.find(converted)?.let { return it.value }

        return converted.replace(Regex("""\s+"""), "")
    }

    /**
     * PART NAME 列のテキストを正規化する。危険な部分一致置換は使わず、明確な誤認識のみ補正する。
     */
    fun cleanPartName(raw: String): String {
        val cleaned = raw.uppercase()
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('|', '[', ']', '(', ')', '.', ',', ';', ':', '-', '_')
            .trim()

        if (cleaned.isBlank()) return ""

        val compact = cleaned.replace(" ", "")
        return when (compact) {
            "PLATE", "PIATE", "PL4TE", "PLATF", "RLATE", "PI4TE" -> "PLATE"
            "SEAT", "SFAT", "5EAT", "SE4T", "SEAI", "SCAT" -> "SEAT"
            "NUT", "NUI", "NVT", "HUT" -> "NUT"
            "CLIP", "CL1P", "GLIP", "CUIP", "OLIP" -> "CLIP"
            "SPACER", "5PACER", "SPACFR", "SPACCR" -> "SPACER"
            "BRACKET", "BRACKEI", "8RACKET", "BRACRET" -> "BRACKET"
            else -> cleaned
        }
    }

    /**
     * INDEX や Q'TY/SET (PEACES) 用の正の整数抽出。
     * 丸印やUnicode囲み数字、枠線由来の記号を除外し、数字が存在すれば数字列を取り出す。
     */
    fun cleanPositiveInt(raw: String, allowCharFallback: Boolean = true): String {
        if (raw.isBlank()) return ""

        // 1. Unicode 囲み数字・特殊全角数字を半角数字に変換
        val sbNorm = StringBuilder()
        for (ch in raw) {
            val converted = when (ch) {
                '①' -> "1"; '②' -> "2"; '③' -> "3"; '④' -> "4"; '⑤' -> "5"
                '⑥' -> "6"; '⑦' -> "7"; '⑧' -> "8"; '⑨' -> "9"; '⑩' -> "10"
                '⑪' -> "11"; '⑫' -> "12"; '⑬' -> "13"; '⑭' -> "14"; '⑮' -> "15"
                '⑯' -> "16"; '⑰' -> "17"; '⑱' -> "18"; '⑲' -> "19"; '⑳' -> "20"
                '❶' -> "1"; '❷' -> "2"; '❸' -> "3"; '❹' -> "4"; '❺' -> "5"
                '❻' -> "6"; '❼' -> "7"; '❽' -> "8"; '❾' -> "9"; '❿' -> "10"
                '㉙' -> "29"
                in '０'..'９' -> ('0' + (ch - '０')).toString()
                else -> ch.toString()
            }
            sbNorm.append(converted)
        }

        val normalized = sbNorm.toString()

        // 補助プレフィックス ("QTY " など) や丸囲み記号を除去
        val stripped = normalized.uppercase()
            .replace("QTY", "")
            .replace("N:", "")
            .trim()
            .trim('(', ')', '[', ']', '{', '}', '|', '○', '◎', '☆', '★', '▲', '△', '◇', '.', ',', ':', ';')

        // 2. 純粋な正の数字列があればそれを採用（"0" 単体は丸印誤認のため除外してレスキューへ回す）
        val digitMatches = Regex("""\d+""").findAll(stripped).map { it.value }.toList()
        if (digitMatches.isNotEmpty()) {
            val nonZero = digitMatches.firstOrNull { it.toIntOrNull()?.let { n -> n > 0 } == true }
            if (nonZero != null) {
                return nonZero.toIntOrNull()?.toString().orEmpty()
            }
        }

        if (!allowCharFallback) return ""

        // 3. 数字が1文字も取れなかった場合のみ、代表的な誤認識文字をマップ
        val map = mapOf(
            'I' to '1', 'l' to '1', '|' to '1', '!' to '1', 'i' to '1', ']' to '1', '[' to '1',
            'Z' to '2', 'z' to '2',
            'A' to '4',
            'S' to '5', 's' to '5',
            'G' to '6', 'b' to '6',
            'T' to '7',
            'B' to '8',
            'g' to '9', 'q' to '9',
            'O' to '0', 'o' to '0', 'D' to '0', 'Q' to '0'
        )
        val sb = StringBuilder()
        for (ch in stripped) {
            if (ch.isDigit()) {
                sb.append(ch)
            } else {
                map[ch]?.let { sb.append(it) }
            }
        }
        val mapped = sb.toString()
        val parsed = mapped.toIntOrNull()
        return if (parsed != null && parsed > 0) parsed.toString() else ""
    }

    /**
     * 部品表の行データに対し、INDEX連番整合性補正を適用する。
     * コマツ図面の部品表は上行が N、下行(ヘッダー直上)が 1 の降順連番になっているため、
     * 読み取り不能・0になった INDEX のみを安全に補完する。
     */
    fun finalizeBomRows(rawRows: List<ParsedBomRow>): List<ParsedBomRow> {
        if (rawRows.isEmpty()) return emptyList()

        val totalRows = rawRows.size
        val seqMatches = rawRows.withIndex().count { (i, row) ->
            row.index.toIntOrNull() == (totalRows - i)
        }
        val looksSequential = totalRows == 1 || seqMatches >= (totalRows + 1) / 2

        val result = ArrayList<ParsedBomRow>(totalRows)
        for ((i, row) in rawRows.withIndex()) {
            val expectedIdx = totalRows - i
            val parsedIdx = row.index.toIntOrNull()
            val fixedIndex = when {
                parsedIdx != null && parsedIdx > 0 && (!looksSequential || parsedIdx == expectedIdx) ->
                    parsedIdx.toString()
                looksSequential && (parsedIdx == null || parsedIdx <= 0 || abs(parsedIdx - expectedIdx) > 0) -> {
                    // 手書きの丸印等で "1" が "0" や空白や別文字に誤読されたケースを連番で補正
                    if (parsedIdx == null || parsedIdx <= 0) expectedIdx.toString()
                    else parsedIdx.toString()
                }
                else -> row.index
            }

            val cleanName = cleanPartName(row.partName)
            val cleanSymVal = cleanSym(row.sym)
            val isPlate = cleanName == "PLATE" || cleanSymVal == "PLATE"
            val hasAnyPart = cleanSymVal.isNotBlank() || cleanName.isNotBlank() || (fixedIndex.toIntOrNull() != null && fixedIndex.toInt() > 0)

            if (!hasAnyPart || isPlate) continue

            result.add(
                row.copy(
                    index = fixedIndex,
                    sym = cleanSymVal,
                    partName = cleanName
                )
            )
        }
        return result
    }
}
