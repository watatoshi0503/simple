package com.example.simple.network

import com.google.gson.annotations.SerializedName

data class PermissionReadyRequest(
    @SerializedName("drawing_id") val drawingId: String
)

data class PermissionReadyResponse(
    @SerializedName("status") val status: String,
    @SerializedName("drawing_id") val drawingId: String
)

data class BoxWeightResponse(
    @SerializedName("box_id") val boxId: String,
    @SerializedName("part_number") val partNumber: String?,
    @SerializedName("weight_g") val weightG: Double,
    @SerializedName("age_seconds") val ageSeconds: Double,
    @SerializedName("net_weight_g") val netWeightG: Double? = null,
    @SerializedName("percent") val percent: Int? = null,
    @SerializedName("low_stock") val lowStock: Boolean? = null
)
