package com.example.simple.network

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface PermissionApiService {
    @POST("permission/ready")
    suspend fun sendPermissionReady(@Body request: PermissionReadyRequest): PermissionReadyResponse

    @GET("health")
    suspend fun checkHealth(): Response<ResponseBody>
}
