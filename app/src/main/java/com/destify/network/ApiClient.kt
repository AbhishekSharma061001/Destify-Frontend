package com.destify.network

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

data class SessionResponse(
    val sessionId: String,
    val hostName: String,
    val destName: String,
    val destLat: Double,
    val destLng: Double
)

data class RouteResponse(
    val coordinates: List<List<Double>>,
    val distanceKm: String,
    val durationMin: String
)

data class CreateSessionBody(
    val hostName: String,
    val destName: String,
    val destLat: Double,
    val destLng: Double
)

data class JoinSessionBody(
    val name: String
)

interface ApiService {
    @POST("api/session/create")
    suspend fun createSession(@Body body: CreateSessionBody): SessionResponse

    @POST("api/session/{code}/join")
    suspend fun joinSession(@Path("code") code: String, @Body body: JoinSessionBody): SessionResponse

    @GET("api/route")
    suspend fun getRoute(
        @Query("fromLat") fromLat: Double,
        @Query("fromLng") fromLng: Double,
        @Query("toLat") toLat: Double,
        @Query("toLng") toLng: Double
    ): RouteResponse
}

object ApiClient {
    const val BASE_URL = "http://10.0.2.2:3000/"

    val service: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}
