package com.example.simple.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * GET /weights/latest を呼び出し、各部品箱の最新の重さを取得する。
 */
suspend fun fetchLatestWeights(): Result<List<BoxWeightResponse>> =
    withContext(Dispatchers.IO) {
        try {
            val response = ApiClient.weightApiService.getLatestWeights()
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
