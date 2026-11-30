package com.example.simple.network

import retrofit2.http.GET

interface WeightApiService {
    @GET("weights/latest")
    suspend fun getLatestWeights(): List<BoxWeightResponse>
}
