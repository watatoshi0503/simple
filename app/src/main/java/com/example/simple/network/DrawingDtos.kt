package com.example.simple.network

import com.google.gson.annotations.SerializedName

data class DrawingRegisterRequest(
    @SerializedName("drawing_name") val drawingName: String,
    @SerializedName("drawing_number") val drawingNumber: String,
    @SerializedName("parts") val parts: List<DrawingPartInput>
)

data class DrawingPartInput(
    @SerializedName("index_no") val indexNo: Int,
    @SerializedName("sym") val sym: String,
    @SerializedName("part_name") val partName: String,
    @SerializedName("quantity") val quantity: Int
)

data class DrawingRegisterResponse(
    @SerializedName("status") val status: String,
    @SerializedName("drawing_id") val drawingId: Int,
    @SerializedName("part_count") val partCount: Int
)
