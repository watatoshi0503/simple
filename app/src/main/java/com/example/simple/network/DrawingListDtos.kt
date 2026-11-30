package com.example.simple.network

import com.google.gson.annotations.SerializedName

/**
 * GET /drawings の応答(一覧)の1件。
 * drawing_id(DBの整数id)とdrawing_nameは、アプリでは使わないため受け取らない。
 */
data class DrawingListItemResponse(
    @SerializedName("drawing_number") val drawingNumber: String,
    @SerializedName("part_count") val partCount: Int
)

/**
 * GET /drawings/{drawingNumber} の応答(詳細)。
 * drawing_id・drawing_nameは、アプリでは使わないため受け取らない。
 */
data class DrawingDetailResponse(
    @SerializedName("drawing_number") val drawingNumber: String,
    @SerializedName("parts") val parts: List<DrawingDetailPartResponse>
)

data class DrawingDetailPartResponse(
    @SerializedName("index_no") val indexNo: Int,
    @SerializedName("sym") val sym: String,
    @SerializedName("part_name") val partName: String,
    @SerializedName("quantity") val quantity: Int
)
