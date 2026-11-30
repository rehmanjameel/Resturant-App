package com.arconn.resturant.data.remote.dto

import com.google.gson.annotations.SerializedName

data class OrderItemRequest(
    @SerializedName("product_id")
    val productId: Int,
    val quantity: Double
)

data class CreateOrderRequest(
    @SerializedName("floor_name")
    val floorName: String,

    @SerializedName("table_name")
    val tableName: String,

    val items: List<OrderItemRequest>
)

data class OrderItemResponse(
    val id: Int,

    @SerializedName("product_id")
    val productId: Int,

    @SerializedName("product_name")
    val productName: String,

    val quantity: String,

    @SerializedName("unit_price")
    val unitPrice: String,

    val total: String
)

data class OrderResponse(
    val id: Int,

    @SerializedName("floor_name")
    val floorName: String,

    @SerializedName("table_name")
    val tableName: String,

    val total: String,
    val status: String,

    @SerializedName("created_at")
    val createdAt: String,

    val items: List<OrderItemResponse>
)