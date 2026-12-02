package com.arconn.resturant.localdb

import androidx.room.withTransaction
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

    // FLOORS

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

    // TABLES

    fun observeTables(floorId: Long): Flow<List<RestaurantTableEntity>> =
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

    // INITIAL DATA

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

    // PRODUCTS

    fun observeProducts() = productDao.getAvailableProducts()

    // ORDERS

    suspend fun getOrCreateOpenOrder(tableId: Long): Long {
        return database.withTransaction {
            val existing = orderDao.findActiveOrderByTable(tableId)

            existing?.id ?: orderDao.insert(
                RestaurantOrderEntity(
                    orderNumber = "ORD-${System.currentTimeMillis()}",
                    tableId = tableId
                )
            )
        }
    }

    fun observeOrderItems(orderId: Long): Flow<List<OrderItemEntity>> =
        orderItemDao.getItemsByOrder(orderId)

    suspend fun addOrderItem(
        orderId: Long,
        productId: Long,
        productName: String,
        quantity: Double,
        unitPrice: Double
    ) {
        require(quantity > 0)

        database.withTransaction {
            // Each selection is a separate ordering round.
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

    suspend fun updateOrderItemQuantity(
        itemId: Long,
        change: Double
    ) {
        database.withTransaction {
            val item = orderItemDao.getItemById(itemId) ?: return@withTransaction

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

    suspend fun deleteOrderItem(itemId: Long) {
        database.withTransaction {
            val item = orderItemDao.getItemById(itemId)
                ?: return@withTransaction

            orderItemDao.deleteItemById(itemId)
            recalculateOrderTotal(item.orderId)
        }
    }

    private suspend fun recalculateOrderTotal(orderId: Long) {
        val order = orderDao.getOrderById(orderId) ?: return
        val items = orderItemDao.getItemsByOrderOnce(orderId)

        val subtotal = items.sumOf { it.total }
        val grandTotal = subtotal - order.discount + order.tax

        orderDao.update(
            order.copy(
                subtotal = subtotal,
                grandTotal = grandTotal,
                remainingAmount = grandTotal - order.paidAmount,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun completeOrder(orderId: Long) {
        database.withTransaction {
            orderDao.updateOrderStatus(
                orderId = orderId,
                status = "COMPLETED"
            )
        }
    }

    suspend fun getServerOrderId(localOrderId: Long): Long? {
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

    // using for the local test db
    suspend fun initializeMenuIfEmpty() {
        database.withTransaction {
            if (productDao.getProductCount() == 0) {
                val defaultProducts = listOf(
                    ProductEntity(name = "چکن کباب", salePrice = 80.0, sortOrder = 1),
                    ProductEntity(name = "اسپیشل چکن", salePrice = 200.0, sortOrder = 2),
                    ProductEntity(name = "چکن چلی", salePrice = 80.0, sortOrder = 3),
                    ProductEntity(name = "چائنیز فل پلیٹ", salePrice = 250.0, sortOrder = 4),
                    ProductEntity(name = "چائنیز ہاف", salePrice = 150.0, sortOrder = 5),
                    ProductEntity(name = "چائنیز مکس", salePrice = 300.0, sortOrder = 6),
                    ProductEntity(name = "خمیری روٹی", salePrice = 25.0, sortOrder = 7),
                    ProductEntity(name = "سادہ روٹی", salePrice = 20.0, sortOrder = 8),
                    ProductEntity(name = "چپاتی روٹی", salePrice = 20.0, sortOrder = 9),
                    ProductEntity(name = "رائتہ", salePrice = 30.0, sortOrder = 10)
                )

                productDao.insertAll(defaultProducts)
            }
        }
    }
}

