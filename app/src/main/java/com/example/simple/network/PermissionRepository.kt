package com.example.simple.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * POST /permission/ready を呼び出し、drawing_idの受信をサーバーへ通知する。
 */
suspend fun sendPermissionReady(drawingId: String): Result<PermissionReadyResponse> =
    withContext(Dispatchers.IO) {
        try {
            val response = ApiClient.permissionApiService.sendPermissionReady(
                PermissionReadyRequest(drawingId = drawingId)
            )
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
