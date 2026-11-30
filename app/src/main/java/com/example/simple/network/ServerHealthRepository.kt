package com.example.simple.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * GET /health を呼び出し、サーバーへの疎通を確認する。
 */
suspend fun checkServerHealth(): Result<Unit> =
    withContext(Dispatchers.IO) {
        try {
            val response = ApiClient.permissionApiService.checkHealth()
            response.body()?.close()
            if (response.isSuccessful) {
                Result.success(Unit)
            } else {
                Result.failure(IOException("サーバーがエラーを返しました(HTTP ${response.code()})"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
