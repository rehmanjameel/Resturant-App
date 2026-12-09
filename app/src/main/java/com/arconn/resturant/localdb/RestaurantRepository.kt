
package com.arconn.resturant.localdb

import androidx.room.withTransaction
import com.arconn.resturant.data.remote.dto.ProductDto
import com.arconn.resturant.localdb.entity.FloorEntity
import com.arconn.resturant.localdb.entity.RestaurantTableEntity
import com.arconn.resturant.localdb.entity.RestaurantOrderEntity
import com.arconn.resturant.localdb.entity.OrderItemEntity
import com.arconn.resturant.localdb.entity.ProductEntity
import kotlinx.coroutines.flow.Flow

class RestaurantRepository(
    private val database: RestaurantDatabase
) {

    private val floorDao = database.floorDao()
    private val tableDao = database.restaurantTableDao()
    private val productDao = database.productDao()
    private val orderDao = database.orderDao()
    private val orderItemDao = database.orderItemDao()


    // --------------------------------------------------
    // FLOORS
    // --------------------------------------------------

    fun observeFloors(): Flow<List<FloorEntity>> =
        floorDao.getActiveFloors()

    suspend fun addFloor(): Long =
        database.withTransaction {

            val next = floorDao.getNextSortOrder()

            floorDao.insert(
                FloorEntity(
                    name = "Hall $next",
                    sortOrder = next
                )
            )
        }


    // --------------------------------------------------
    // TABLES
    // --------------------------------------------------

    fun observeTables(
        floorId: Long
    ): Flow<List<RestaurantTableEntity>> =
        tableDao.getTablesByFloor(floorId)

    suspend fun addTable(floorId: Long): Long =
        database.withTransaction {

            val next = tableDao.getNextSortOrder(floorId)

            tableDao.insert(
                RestaurantTableEntity(
                    name = next.toString(),
                    floorId = floorId,
                    sortOrder = next
                )
            )
        }


    // --------------------------------------------------
    // INITIAL DATA
    // --------------------------------------------------

    suspend fun initializeRestaurant() {

        database.withTransaction {

            if (floorDao.getFloorCount() == 0) {

                repeat(4) { index ->

                    val number = index + 1

                    floorDao.insert(
                        FloorEntity(
                            name = "Hall $number",
                            sortOrder = number
                        )
                    )
                }
            }

            floorDao.getAllFloorsOnce().forEach { floor ->

                if (tableDao.getTableCountByFloor(floor.id) == 0) {

                    repeat(4) { index ->

                        val number = index + 1

                        tableDao.insert(
                            RestaurantTableEntity(
                                name = number.toString(),
                                floorId = floor.id,
                                sortOrder = number
                            )
                        )
                    }
                }
            }
        }
    }


    // --------------------------------------------------
    // PRODUCTS
    // --------------------------------------------------

    fun observeProducts(): Flow<List<ProductEntity>> =
        productDao.getAvailableProducts()


    /**
     * Synchronizes the complete Room menu with the API.
     *
     * New API products       -> INSERT
     * Existing API products  -> UPDATE
     * Missing API products   -> DELETE
     * Old static products    -> DELETE
     *
     * All operations run inside one Room transaction.
     */
    suspend fun syncProductsFromApi(
        apiProducts: List<ProductDto>
    ) {

        // Protect the existing menu if the API unexpectedly
        // returns an empty list.
        // Remove this guard only if an empty API menu should
        // intentionally clear every product.
        if (apiProducts.isEmpty()) {
            return
        }

        database.withTransaction {

            val existingProducts =
                productDao.getAllProductsOnce()

            val apiServerIds = apiProducts
                .map { it.id.toLong() }
                .toSet()

            require(apiServerIds.size == apiProducts.size) {
                "API returned duplicate product IDs"
            }

            // Room IDs retained during synchronization.
            val retainedRoomIds = mutableSetOf<Long>()

            // INSERT new products / UPDATE existing products.
            apiProducts.forEachIndexed { index, apiProduct ->

                val serverId = apiProduct.id.toLong()

                val existingProduct =
                    productDao.getProductByServerId(serverId)

                if (existingProduct != null) {

                    // IMPORTANT:
                    // Use UPDATE, not INSERT(REPLACE).
                    // This preserves the existing Room primary key
                    // and its order-item foreign-key references.

                    val updatedProduct = existingProduct.copy(
                        serverId = serverId,
                        name = apiProduct.name,
                        salePrice = apiProduct.price,
                        isAvailable = apiProduct.isActive,
                        sortOrder = index + 1
                    )

                    productDao.update(updatedProduct)

                    retainedRoomIds.add(existingProduct.id)

                } else {

                    // New product from SQL Server.

                    val newProduct = ProductEntity(
                        serverId = serverId,
                        categoryId = null,
                        name = apiProduct.name,
                        description = null,
                        salePrice = apiProduct.price,
                        imageUrl = null,
                        isAvailable = apiProduct.isActive,
                        sortOrder = index + 1
                    )

                    val newRoomId =
                        productDao.insert(newProduct)

                    retainedRoomIds.add(newRoomId)
                }
            }

            // DELETE obsolete products and old static products.
            existingProducts.forEach { existingProduct ->

                if (existingProduct.id !in retainedRoomIds) {

                    productDao.delete(existingProduct)
                }
            }
        }
    }


    /**
     * Converts a local Room product ID into its SQL Server ID.
     * Needed when submitting orders to the API.
     */
    suspend fun getServerProductId(
        localProductId: Long
    ): Long? {

        return productDao
            .getProductById(localProductId)
            ?.serverId
    }


    // --------------------------------------------------
    // ORDERS
    // --------------------------------------------------

    suspend fun getOrCreateOpenOrder(
        tableId: Long
    ): Long {

        return database.withTransaction {

            val existing =
                orderDao.findActiveOrderByTable(tableId)

            existing?.id ?: orderDao.insert(
                RestaurantOrderEntity(
                    orderNumber = "ORD-${System.currentTimeMillis()}",
                    tableId = tableId
                )
            )
        }
    }

    fun observeOrderItems(
        orderId: Long
    ): Flow<List<OrderItemEntity>> =
        orderItemDao.getItemsByOrder(orderId)


    // --------------------------------------------------
    // ADD ORDER ITEM
    // --------------------------------------------------

    suspend fun addOrderItem(
        orderId: Long,
        productId: Long,
        productName: String,
        quantity: Double,
        unitPrice: Double
    ) {

        require(quantity > 0)

        database.withTransaction {

            orderItemDao.insert(
                OrderItemEntity(
                    orderId = orderId,
                    productId = productId,
                    productName = productName,
                    quantity = quantity,
                    unitPrice = unitPrice,
                    total = quantity * unitPrice
                )
            )

            recalculateOrderTotal(orderId)
        }
    }


    // --------------------------------------------------
    // UPDATE ORDER ITEM QUANTITY
    // --------------------------------------------------

    suspend fun updateOrderItemQuantity(
        itemId: Long,
        change: Double
    ) {

        database.withTransaction {

            val item = orderItemDao.getItemById(itemId)
                ?: return@withTransaction

            val newQuantity = item.quantity + change

            if (newQuantity <= 0.0) {

                orderItemDao.deleteItemById(itemId)

            } else {

                orderItemDao.update(
                    item.copy(
                        quantity = newQuantity,
                        total = newQuantity * item.unitPrice
                    )
                )
            }

            recalculateOrderTotal(item.orderId)
        }
    }


    // --------------------------------------------------
    // DELETE ORDER ITEM
    // --------------------------------------------------

    suspend fun deleteOrderItem(itemId: Long) {

        database.withTransaction {

            val item = orderItemDao.getItemById(itemId)
                ?: return@withTransaction

            orderItemDao.deleteItemById(itemId)

            recalculateOrderTotal(item.orderId)
        }
    }


    // --------------------------------------------------
    // RECALCULATE ORDER TOTAL
    // --------------------------------------------------

    private suspend fun recalculateOrderTotal(
        orderId: Long
    ) {

        val order = orderDao.getOrderById(orderId)
            ?: return

        val items =
            orderItemDao.getItemsByOrderOnce(orderId)

        val subtotal = items.sumOf { it.total }

        val grandTotal =
            subtotal - order.discount + order.tax

        orderDao.update(
            order.copy(
                subtotal = subtotal,
                grandTotal = grandTotal,
                remainingAmount = grandTotal - order.paidAmount,
                updatedAt = System.currentTimeMillis()
            )
        )
    }


    // --------------------------------------------------
    // COMPLETE ORDER
    // --------------------------------------------------

    suspend fun completeOrder(orderId: Long) {

        database.withTransaction {

            orderDao.updateOrderStatus(
                orderId = orderId,
                status = "COMPLETED"
            )
        }
    }


    // --------------------------------------------------
    // SERVER ORDER SYNCHRONIZATION
    // --------------------------------------------------

    suspend fun getServerOrderId(
        localOrderId: Long
    ): Long? {

        return orderDao.getOrderById(localOrderId)?.serverId
    }

    suspend fun markOrderSynced(
        localOrderId: Long,
        serverOrderId: Long
    ) {

        orderDao.markOrderSynced(
            orderId = localOrderId,
            serverId = serverOrderId
        )
    }
}
