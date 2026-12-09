
package com.arconn.resturant.data.remote.dto

import com.google.gson.annotations.SerializedName

data class ProductDto(
    val id: Int,
    val name: String,
    val price: Double,

    @SerializedName("is_active")
    val isActive: Boolean = true
)
