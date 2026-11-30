package com.example.simple.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface DrawingApiService {
    @POST("drawings")
    suspend fun register(@Body request: DrawingRegisterRequest): Response<DrawingRegisterResponse>

    @GET("drawings")
    suspend fun getDrawingList(): Response<List<DrawingListItemResponse>>

    @GET("drawings/{drawingNumber}")
    suspend fun getDrawingDetail(@Path("drawingNumber") drawingNumber: String): Response<DrawingDetailResponse>
}
