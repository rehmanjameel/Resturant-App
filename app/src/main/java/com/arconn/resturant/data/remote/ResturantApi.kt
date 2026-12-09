package com.arconn.resturant.data.remote

import com.arconn.resturant.data.remote.dto.*
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface RestaurantApi {

    @GET("api/health")
    suspend fun checkHealth(): Map<String, Any>

    @GET("api/products")
    suspend fun getProducts(): List<ProductDto>

    @GET("api/products/{productId}")
    suspend fun getProduct(
        @Path("productId") productId: Int
    ): ProductDto

    @POST("api/orders")
    suspend fun createOrder(
        @Body request: CreateOrderRequest
    ): OrderResponse

    @GET("api/orders/{orderId}")
    suspend fun getOrder(
        @Path("orderId") orderId: Int
    ): OrderResponse

    @GET("api/orders/{orderId}/receipt")
    suspend fun getReceipt(
        @Path("orderId") orderId: Int
    ): Map<String, Any>
    

    @GET("api/menu-version")
    suspend fun getMenuVersion(): MenuVersionDto

}