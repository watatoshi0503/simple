package com.example.simple.network

import com.example.simple.ui.model.DrawingItem
import com.example.simple.ui.model.RequiredPart
import com.example.simple.ui.ocr.DrawingDraft
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Response

data class DrawingRegisterResult(
    val drawingId: Int,
    val partCount: Int
)

/** 画面が種類を判定できるように、エラーを型で分ける。messageは日本語。 */
sealed class DrawingRegisterError {
    abstract val message: String

    /** 送信前の入力チェックで失敗(DrawingRequestBuilder由来) */
    data class Input(override val message: String) : DrawingRegisterError()

    /** 422: サーバー側の形式チェックで失敗 */
    data class InvalidFormat(val detail: String) : DrawingRegisterError() {
        override val message: String = detail
    }

    /** 409: 同じdrawing_numberが登録済み(サーバー側で確認済み。通信エラー後の再送で、すでに登録済みだった場合にも返る) */
    object AlreadyRegistered : DrawingRegisterError() {
        override val message: String = "この図面番号はすでに登録されています。"
    }

    /** 200だが、送った部品数とサーバー応答のpart_countが一致しない */
    data class PartCountMismatch(val sentCount: Int, val receivedCount: Int) : DrawingRegisterError() {
        override val message: String =
            "送った部品数($sentCount)と、サーバーに登録された部品数($receivedCount)が一致しません。"
    }

    /** 通信できない・応答が得られない(登録されたか不明) */
    data class Network(val cause: Throwable) : DrawingRegisterError() {
        override val message: String =
            "サーバーに接続できませんでした。登録されたかどうか不明です。もう一度送信してください。" +
                "すでに登録されている場合は、「この図面番号はすでに登録されています」と表示されます。"
    }

    /** 500: サーバー内部エラー(本文はJSONではないため読み取らない) */
    data class ServerError(val httpCode: Int) : DrawingRegisterError() {
        override val message: String =
            "サーバー内部でエラーが発生しました(HTTP $httpCode)。登録されたかどうか不明です。サーバー担当に確認してください。"
    }

    /** 上記以外のHTTPコード */
    data class Unexpected(val httpCode: Int) : DrawingRegisterError() {
        override val message: String = "予期しないエラーが発生しました(HTTP $httpCode)。"
    }
}

/** Result<T>の失敗側にDrawingRegisterErrorを載せて運ぶための例外 */
class DrawingRegisterException(val error: DrawingRegisterError) : Exception(error.message)

/**
 * DrawingDraftの入力チェック→POST /drawings呼び出し→part_count確認までを行う。
 */
suspend fun registerDrawing(draft: DrawingDraft): Result<DrawingRegisterResult> =
    withContext(Dispatchers.IO) {
        val requestResult = DrawingRequestBuilder.build(draft)
        val buildError = requestResult.exceptionOrNull()
        if (buildError != null) {
            return@withContext Result.failure(
                DrawingRegisterException(DrawingRegisterError.Input(buildError.message ?: "入力内容を確認してください。"))
            )
        }
        val request = requestResult.getOrThrow()

        try {
            val response = ApiClient.drawingApiService.register(request)
            val error = classifyResponse(response, sentPartCount = request.parts.size)
            if (error != null) {
                Result.failure(DrawingRegisterException(error))
            } else {
                val body = response.body()!!
                Result.success(DrawingRegisterResult(drawingId = body.drawingId, partCount = body.partCount))
            }
        } catch (e: Exception) {
            Result.failure(DrawingRegisterException(DrawingRegisterError.Network(e)))
        }
    }

/** レスポンス(成功・失敗)をDrawingRegisterErrorに分類する。成功かつ件数一致ならnull。 */
private fun classifyResponse(response: Response<DrawingRegisterResponse>, sentPartCount: Int): DrawingRegisterError? {
    if (!response.isSuccessful) {
        // 500番台は本文がJSONではないプレーンテキストのため、読み取らない(integration-guide.md (o)参照)
        val errorBody = if (response.code() in 500..599) null else response.errorBody()?.string()
        return classifyHttpError(response.code(), errorBody)
    }
    val body = response.body() ?: return DrawingRegisterError.Unexpected(response.code())
    return checkPartCountMatch(sentCount = sentPartCount, receivedCount = body.partCount)
}

/** HTTPコード(とエラー本文)からDrawingRegisterErrorを決める純粋な関数。単体テスト対象。 */
internal fun classifyHttpError(httpCode: Int, errorBody: String?): DrawingRegisterError {
    return when {
        httpCode == 409 -> DrawingRegisterError.AlreadyRegistered
        httpCode == 422 -> DrawingRegisterError.InvalidFormat(describeValidationError(errorBody))
        httpCode in 500..599 -> DrawingRegisterError.ServerError(httpCode)
        else -> DrawingRegisterError.Unexpected(httpCode)
    }
}

/** 送った部品数とサーバー応答の件数を比べる純粋な関数。単体テスト対象。 */
internal fun checkPartCountMatch(sentCount: Int, receivedCount: Int): DrawingRegisterError? =
    if (sentCount != receivedCount) {
        DrawingRegisterError.PartCountMismatch(sentCount = sentCount, receivedCount = receivedCount)
    } else {
        null
    }

/** 取得系(GET /drawings, GET /drawings/{drawingNumber})のエラー。messageは日本語。 */
sealed class DrawingFetchError {
    abstract val message: String

    /** 404: 指定したdrawing_numberの図面が存在しない */
    object NotFound : DrawingFetchError() {
        override val message: String = "図面が見つかりません。"
    }

    /** 通信できない・応答が得られない */
    data class Network(val cause: Throwable) : DrawingFetchError() {
        override val message: String = "サーバーに接続できませんでした。"
    }

    /** 500: サーバー内部エラー */
    data class ServerError(val httpCode: Int) : DrawingFetchError() {
        override val message: String =
            "サーバー内部でエラーが発生しました(HTTP $httpCode)。サーバー担当に確認してください。"
    }

    /** 上記以外のHTTPコード */
    data class Unexpected(val httpCode: Int) : DrawingFetchError() {
        override val message: String = "予期しないエラーが発生しました(HTTP $httpCode)。"
    }
}

/** Result<T>の失敗側にDrawingFetchErrorを載せて運ぶための例外 */
class DrawingFetchException(val error: DrawingFetchError) : Exception(error.message)

/**
 * GET /drawingsを呼び出し、図面一覧を取得する。
 */
suspend fun fetchDrawingList(): Result<List<DrawingItem>> =
    withContext(Dispatchers.IO) {
        try {
            val response = ApiClient.drawingApiService.getDrawingList()
            if (!response.isSuccessful) {
                return@withContext Result.failure(DrawingFetchException(classifyFetchHttpError(response.code())))
            }
            Result.success(toDrawingItems(response.body().orEmpty()))
        } catch (e: Exception) {
            Result.failure(DrawingFetchException(DrawingFetchError.Network(e)))
        }
    }

/**
 * GET /drawings/{drawingNumber}を呼び出し、その図面に必要な部品一覧を取得する。
 */
suspend fun fetchDrawingDetail(drawingNumber: String): Result<List<RequiredPart>> =
    withContext(Dispatchers.IO) {
        try {
            val response = ApiClient.drawingApiService.getDrawingDetail(drawingNumber)
            if (!response.isSuccessful) {
                return@withContext Result.failure(DrawingFetchException(classifyFetchHttpError(response.code())))
            }
            val body = response.body()
                ?: return@withContext Result.failure(DrawingFetchException(DrawingFetchError.Unexpected(response.code())))
            Result.success(toRequiredParts(body.parts))
        } catch (e: Exception) {
            Result.failure(DrawingFetchException(DrawingFetchError.Network(e)))
        }
    }

/** HTTPコードからDrawingFetchErrorを決める純粋な関数。単体テスト対象。 */
internal fun classifyFetchHttpError(httpCode: Int): DrawingFetchError =
    when {
        httpCode == 404 -> DrawingFetchError.NotFound
        httpCode in 500..599 -> DrawingFetchError.ServerError(httpCode)
        else -> DrawingFetchError.Unexpected(httpCode)
    }

/** 一覧DTOをUIモデルに変換する純粋な関数。単体テスト対象。 */
internal fun toDrawingItems(items: List<DrawingListItemResponse>): List<DrawingItem> =
    items.map { DrawingItem(drawingNumber = it.drawingNumber) }

/** 詳細DTOの部品一覧をUIモデルに変換する純粋な関数。単体テスト対象。(index_no → index) */
internal fun toRequiredParts(parts: List<DrawingDetailPartResponse>): List<RequiredPart> =
    parts.map {
        RequiredPart(
            index = it.indexNo,
            sym = it.sym,
            partName = it.partName,
            quantity = it.quantity
        )
    }

private data class ValidationErrorEntry(
    @SerializedName("loc") val loc: List<Any>?,
    @SerializedName("msg") val msg: String?
)

private data class ValidationErrorBody(
    @SerializedName("detail") val detail: List<ValidationErrorEntry>?
)

/** 422のdetail JSONを、人が読める日本語の文にする。解析できなければ一般的な文言にする。 */
internal fun describeValidationError(errorBody: String?): String {
    if (errorBody.isNullOrBlank()) return "入力の形式に誤りがあります。"
    return try {
        val details = Gson().fromJson(errorBody, ValidationErrorBody::class.java)?.detail
        if (details.isNullOrEmpty()) {
            "入力の形式に誤りがあります。"
        } else {
            val summary = details.joinToString("、") { entry ->
                val loc = entry.loc?.joinToString(".") { it.toString() } ?: "?"
                "$loc: ${entry.msg ?: "不明なエラー"}"
            }
            "入力の形式に誤りがあります($summary)。"
        }
    } catch (e: Exception) {
        "入力の形式に誤りがあります。"
    }
}
