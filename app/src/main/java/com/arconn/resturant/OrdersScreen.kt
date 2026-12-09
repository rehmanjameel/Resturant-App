package com.arconn.resturant

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arconn.resturant.localdb.RestaurantRepository

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.arconn.resturant.localdb.entity.OrderItemEntity
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material.icons.filled.Print
import androidx.compose.ui.platform.LocalContext

import com.arconn.resturant.data.remote.RetrofitClient
import com.arconn.resturant.data.remote.dto.ProductDto
import com.arconn.resturant.data.remote.dto.CreateOrderRequest
import com.arconn.resturant.data.remote.dto.OrderItemRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

data class MenuFood(
    val id: Long,
    val name: String,
    val price: Double,
    val color: Color
)

@Composable
fun OrdersScreen(
    floorName: String,
    tableName: String,
    tableId: Long,
    repository: RestaurantRepository,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()

    // Get the existing open order, or create one.
    var orderId by remember(tableId) {
        mutableStateOf<Long?>(null)
    }

    var itemToDelete by remember {
        mutableStateOf<OrderItemEntity?>(null)
    }

    var showBill by remember {
        mutableStateOf(false)
    }

    var showPrintedMessage by remember {
        mutableStateOf(false)
    }

    LaunchedEffect(tableId) {
        orderId = repository.getOrCreateOpenOrder(tableId)
    }

    // Load menu products from Room.
    val products by repository.observeProducts()
        .collectAsState(initial = emptyList())

    // Menu colors
    val colors = listOf(
        Color(0xFF315BC5),
        Color(0xFFD92E25),
        Color(0xFF087E70),
        Color(0xFFC638A8),
        Color(0xFFE3C52B),
        Color(0xFF263747),
        Color(0xFF14C927),
        Color(0xFFD83EBC),
        Color(0xFF20BEB8),
        Color(0xFF168C79)
    )

// Build menu from Room products
    val menu = products.mapIndexed { index, product ->
        MenuFood(
            id = product.id,
            name = product.name,
            price = product.salePrice,
            color = colors[index % colors.size]
        )
    }

    // Observe saved order items.
    val itemsFlow = remember(orderId) {
        orderId?.let {
            repository.observeOrderItems(it)
        } ?: kotlinx.coroutines.flow.flowOf(
            emptyList<OrderItemEntity>()
        )
    }

    val orderItems by itemsFlow.collectAsState(
        initial = emptyList()
    )

    // api states
    var apiProducts by remember {
        mutableStateOf<List<ProductDto>>(emptyList())
    }

    var isLoadingProducts by remember {
        mutableStateOf(true)
    }

    var apiError by remember {
        mutableStateOf<String?>(null)
    }

    var lastMenuUpdated by remember {
        mutableStateOf<Long?>(null)
    }

    var isRefreshingMenu by remember {
        mutableStateOf(false)
    }

    var isSubmittingOrder by remember {
        mutableStateOf(false)
    }

    var apiOrderId by remember {
        mutableStateOf<Long?>(null)
    }

    var submissionMessage by remember {
        mutableStateOf<String?>(null)
    }

    var isPrintingBill by remember {
        mutableStateOf(false)
    }

    var menuSyncMessage by remember {
        mutableStateOf<String?>(null)
    }

    // will check for updates continuously

    LaunchedEffect(Unit) {

        while (isActive) {

            isRefreshingMenu = true

            try {

                // Fetch the latest complete menu from FastAPI.
                val latestProducts =
                    RetrofitClient.api.getProducts()

                // Synchronize the complete API menu with Room.
                repository.syncProductsFromApi(latestProducts)

                // API request and Room synchronization succeeded.
                apiError = null
                menuSyncMessage = "Menu synchronized"

                lastMenuUpdated = System.currentTimeMillis()

            } catch (e: Exception) {

                // Keep the existing Room menu if API is unavailable.
                menuSyncMessage = "Offline - showing saved menu"

                if (lastMenuUpdated == null) {
                    apiError = e.localizedMessage
                        ?: "Unable to synchronize menu"
                }

            } finally {

                isLoadingProducts = false
                isRefreshingMenu = false
            }

            // Synchronize again after 10 seconds.
            delay(10_000)
        }
    }


    // Total is calculated from saved order items.
    val grossTotal = orderItems.sumOf {
        it.total
    }

    fun printBillToApi() {

        if (orderItems.isEmpty()) {
            submissionMessage = "Please add items first."
            return
        }

        val currentOrderId = orderId ?: run {
            submissionMessage = "Order is not ready."
            return
        }

        if (isPrintingBill) return

        scope.launch {

            isPrintingBill = true
            submissionMessage = null

            try {

                // Check Room first for an existing server order ID.
                val savedServerId =
                    repository.getServerOrderId(currentOrderId)

                if (savedServerId != null) {

                    // Already submitted. Do not send another POST.
                    apiOrderId = savedServerId

                    submissionMessage =
                        "This order was already saved. Server Order ID: $savedServerId"

                } else {

                    // Submit only if this order has not been synced.
                    val request = CreateOrderRequest(
                        floorName = floorName,
                        tableName = tableName,
                        items = orderItems.map { item ->

                            val productId = requireNotNull(item.productId) {
                                "Invalid product ID: ${item.productName}"
                            }.toInt()

                            require(productId > 0) {
                                "Invalid product ID: ${item.productName}"
                            }

                            OrderItemRequest(
                                productId = productId,
                                quantity = item.quantity
                            )
                        }
                    )

                    val response =
                        RetrofitClient.api.createOrder(request)

                    val serverId = response.id.toLong()

                    // Save the server ID immediately in Room.
                    repository.markOrderSynced(
                        localOrderId = currentOrderId,
                        serverOrderId = serverId
                    )

                    apiOrderId = serverId

                    submissionMessage =
                        "Order saved successfully. Server Order ID: $serverId"
                }

                // Complete the local order.
                repository.completeOrder(currentOrderId)

                showBill = false
                showPrintedMessage = true

            } catch (e: Exception) {

                submissionMessage =
                    e.localizedMessage ?: "Unable to save order."

            } finally {
                isPrintingBill = false
            }
        }
    }

    itemToDelete?.let { item ->
        AlertDialog(
            onDismissRequest = {
                itemToDelete = null
            },
            title = {
                Text("Remove Item?")
            },
            text = {
                Text("Do you want to remove ${item.productName} from this order?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            repository.deleteOrderItem(item.id)
                            itemToDelete = null
                        }
                    }
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        itemToDelete = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // BILL PREVIEW
    if (showBill) {
        AlertDialog(
            onDismissRequest = {
                showBill = false
            },
            title = {
                Text("Customer Bill")
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "$floorName / Table $tableName",
                        fontWeight = FontWeight.Bold
                    )

                    HorizontalDivider()

                    orderItems.forEach { item ->
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(item.productName)
                                Text("Rs. ${item.total.toInt()}")
                            }

                            Text(
                                text = "${item.quantity} × Rs. ${item.unitPrice}",
                                fontSize = 12.sp,
                                color = Color.Gray
                            )
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Grand Total",
                            fontWeight = FontWeight.Bold
                        )

                        submissionMessage?.let { message ->
                            Text(
                                text = message,
                                color = Color.Red,
                                fontSize = 12.sp
                            )
                        }

                        Text(
                            "Rs. ${grossTotal.toInt()}",
                            fontWeight = FontWeight.Bold
                        )
                    }


                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        printBillToApi()
                    },
                    enabled = !isPrintingBill
                ) {
                    if (isPrintingBill) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .width(18.dp)
                                .height(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Print,
                            contentDescription = null
                        )

                        Spacer(Modifier.width(5.dp))

                        Text("Print Bill")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showBill = false
                    }
                ) {
                    Text("Close")
                }
            }
        )
    }


    val context = LocalContext.current

    val menuPreferences = remember {
        context.getSharedPreferences(
            "restaurant_menu_sync",
            android.content.Context.MODE_PRIVATE
        )
    }



    LaunchedEffect(Unit) {

        while (isActive) {

            isRefreshingMenu = true

            try {

                // Ask the server for its current menu version.
                val serverVersion =
                    RetrofitClient.api.getMenuVersion().version

                // Read the last successfully synchronized version.
                val localVersion =
                    menuPreferences.getString("menu_version", null)

                // Download products only if the version has changed.
                if (serverVersion != localVersion) {

                    val latestProducts =
                        RetrofitClient.api.getProducts()

                    // Save API products into Room.
                    repository.syncProductsFromApi(latestProducts)

                    // Save the version only after successful synchronization.
                    menuPreferences.edit()
                        .putString("menu_version", serverVersion)
                        .apply()

                    menuSyncMessage = "Menu updated"
                } else {
                    menuSyncMessage = "Menu is up to date"
                }

            } catch (e: Exception) {

                // Keep the existing Room menu if the API is unavailable.
                menuSyncMessage = "Offline - showing saved menu"

            } finally {

                isRefreshingMenu = false
            }

            // Check again after 15 seconds.
            delay(15_000)
        }
    }


// DEMO PRINT SUCCESS
    if (showPrintedMessage) {
        AlertDialog(
            onDismissRequest = {
                showPrintedMessage = false
                onBack()
            },
            title = {
                Text("Success")
            },
            text = {
                Text(
                    "Order saved successfully!\n" +
                            "Server Order ID: $apiOrderId\n\n" +
                            "Physical printer integration is not connected yet."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPrintedMessage = false
                        onBack()
                    }
                ) {
                    Text("OK")
                }
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFFF2EEDC))
                .padding(8.dp)
        ) {

            val compact = maxWidth < 600.dp

            Column(
                modifier = Modifier.fillMaxSize()
            ) {

                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector =
                                Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }

                    Text(
                        text = "$floorName / Table $tableName",
                        modifier = Modifier.weight(1f),
                        fontSize = if (compact) 16.sp else 20.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "Rs. ${grossTotal.toInt()}",
                        fontSize = if (compact) 16.sp else 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Save & return. Items are already saved in Room.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onBack,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Save & Back")
                    }

                    Button(
                        onClick = {
                            if (orderItems.isNotEmpty()) {
                                showBill = true
                            }
                        },
                        enabled = orderItems.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF087E70)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Receipt,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Show Bill")
                    }
                }


                if (orderId == null || isLoadingProducts) {

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }

                } else if (apiError != null) {

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Unable to load menu")
                            Text(apiError ?: "")
                            Button(
                                onClick = {
                                    scope.launch {
                                        isLoadingProducts = true
                                        apiError = null

                                        try {
                                            val latestProducts = RetrofitClient.api.getProducts()
                                            apiProducts = latestProducts
                                            lastMenuUpdated = System.currentTimeMillis()
                                            apiError = null
                                        } catch (e: Exception) {
                                            apiError = e.localizedMessage
                                                ?: "Unable to load products"
                                        } finally {
                                            isLoadingProducts = false
                                        }
                                    }
                                }
                            ) {
                                Text("Retry")
                            }
                        }
                    }

                } else if (menu.isEmpty()) {

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No available menu products found.")
                    }

                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {

                        // ORDER SUMMARY
                        item {
                            Text(
                                text = "Current Order",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF6E174F),
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }

                        if (orderItems.isEmpty()) {
                            item {
                                Text(
                                    text = "No items added yet.",
                                    color = Color.Gray,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                            }
                        } else {
                            items(
                                items = orderItems,
                                key = { "order_${it.id}" }
                            ) { orderItem ->

                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = Color.White
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = orderItem.productName,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF6E174F)
                                            )

                                            Text(
                                                text = "Added at: ${
                                                    if (orderItem.createdAt > 0L) {
                                                        SimpleDateFormat(
                                                            "hh:mm a",
                                                            Locale.getDefault()
                                                        ).format(Date(orderItem.createdAt))
                                                    } else {
                                                        "Previous order"
                                                    }
                                                }",
                                                fontSize = 11.sp,
                                                color = Color.Gray
                                            )

                                            Text(
                                                text = "Rs. ${orderItem.unitPrice} each",
                                                fontSize = 12.sp,
                                                color = Color.Gray
                                            )

                                            Text(
                                                text = "Total: Rs. ${orderItem.total.toInt()}",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        IconButton(
                                            onClick = {
                                                scope.launch {
                                                    repository.updateOrderItemQuantity(
                                                        itemId = orderItem.id,
                                                        change = -1.0
                                                    )
                                                }
                                            }
                                        ) {
                                            Text(
                                                text = "−",
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        Text(
                                            text = orderItem.quantity.toString()
                                                .removeSuffix(".0"),
                                            fontWeight = FontWeight.Bold
                                        )

                                        IconButton(
                                            onClick = {
                                                scope.launch {
                                                    repository.updateOrderItemQuantity(
                                                        itemId = orderItem.id,
                                                        change = 1.0
                                                    )
                                                }
                                            }
                                        ) {
                                            Text(
                                                text = "+",
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        IconButton(
                                            onClick = {
                                                itemToDelete = orderItem
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Remove item",
                                                tint = Color.Red
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // MENU SECTION WITH AUTO-REFRESH INDICATOR
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {

                                Text(
                                    text = "Menu",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF6E174F)
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {

                                    if (isRefreshingMenu) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(12.dp),
                                            strokeWidth = 2.dp
                                        )
                                    }

                                    Text(
                                        text = lastMenuUpdated?.let {
                                            "Updated ${
                                                SimpleDateFormat(
                                                    "hh:mm:ss a",
                                                    Locale.getDefault()
                                                ).format(Date(it))
                                            }"
                                        } ?: "Loading menu...",
                                        fontSize = 10.sp,
                                        color = Color.Gray
                                    )
                                }
                            }
                        }

                        if (menu.isEmpty()) {
                            item {
                                Text("No available menu products found.")
                            }
                        } else {
                            items(
                                items = menu,
                                key = { "menu_${it.id}" }
                            ) { food ->

                                val savedQuantity = orderItems
                                    .filter { it.productId == food.id }
                                    .sumOf { it.quantity }

                                if (compact) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                Color.White.copy(alpha = 0.45f),
                                                RoundedCornerShape(8.dp)
                                            )
                                            .padding(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = food.name,
                                                modifier = Modifier.weight(1f),
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF6E174F)
                                            )

                                            Text(
                                                text = "Rs. ${food.price}",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        if (savedQuantity > 0) {
                                            Text(
                                                text = "Added: ${savedQuantity.toInt()}",
                                                fontSize = 12.sp,
                                                color = Color(0xFF087E70)
                                            )
                                        }

                                        QuantityButtons(
                                            food = food,
                                            onQuantitySelected = { number ->
                                                scope.launch {
                                                    repository.addOrderItem(
                                                        orderId = orderId!!,
                                                        productId = food.id,
                                                        productName = food.name,
                                                        quantity = number.toDouble(),
                                                        unitPrice = food.price
                                                    )
                                                }
                                            }
                                        )
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.width(145.dp)
                                        ) {
                                            Text(
                                                text = food.name,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF6E174F)
                                            )

                                            if (savedQuantity > 0) {
                                                Text(
                                                    text = "Added: ${savedQuantity.toInt()}",
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }

                                        Text(
                                            text = "${food.price}",
                                            modifier = Modifier.width(65.dp),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )

                                        QuantityButtons(
                                            food = food,
                                            modifier = Modifier.weight(1f),
                                            onQuantitySelected = { number ->
                                                scope.launch {
                                                    repository.addOrderItem(
                                                        orderId = orderId!!,
                                                        productId = food.id,
                                                        productName = food.name,
                                                        quantity = number.toDouble(),
                                                        unitPrice = food.price
                                                    )
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}



