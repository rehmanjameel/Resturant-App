
package com.arconn.resturant

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.arconn.resturant.ui.theme.ResturantTheme
import kotlinx.coroutines.launch

import com.arconn.resturant.localdb.RestaurantDatabaseProvider
import com.arconn.resturant.localdb.RestaurantRepository

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ResturantTheme {
                RestaurantApp()
            }
        }
    }
}

@Composable
fun RestaurantApp() {
    val context = LocalContext.current

    val database = remember {
        RestaurantDatabaseProvider.getDatabase(context)
    }

    val repository = remember {
        RestaurantRepository(database)
    }

    val scope = rememberCoroutineScope()

    val floors by repository.observeFloors()
        .collectAsState(initial = emptyList())

    var selectedFloorId by remember {
        mutableLongStateOf(0L)
    }

    var selectedFloorName by remember {
        mutableStateOf("Hall 1")
    }

    var selectedTableId by remember {
        mutableLongStateOf(0L)
    }

    var selectedTableName by remember {
        mutableStateOf("1")
    }

    var currentScreen by remember {
        mutableStateOf("halls")
    }

    val tables by repository
        .observeTables(selectedFloorId)
        .collectAsState(initial = emptyList())

    LaunchedEffect(repository) {
        repository.initializeRestaurant()
//        repository.initializeMenuIfEmpty()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->

        when (currentScreen) {

            "halls" -> {
                HallScreen(
                    modifier = Modifier.padding(innerPadding),
                    halls = floors,
                    onHallClick = { floor ->
                        selectedFloorId = floor.id
                        selectedFloorName = floor.name
                        currentScreen = "tables"
                    },
                    onAddHall = {
                        scope.launch {
                            repository.addFloor()
                        }
                    }
                )
            }

            "tables" -> {
                TableScreen(
                    modifier = Modifier.padding(innerPadding),
                    hallName = selectedFloorName,
                    tables = tables,
                    onBack = {
                        currentScreen = "halls"
                    },
                    onAddTable = {
                        scope.launch {
                            repository.addTable(selectedFloorId)
                        }
                    },
                    onTableClick = { table ->
                        selectedTableId = table.id
                        selectedTableName = table.name
                        currentScreen = "orders"
                    }
                )
            }

            "orders" -> {
                OrdersScreen(
                    floorName = selectedFloorName,
                    tableName = selectedTableName,
                    tableId = selectedTableId,
                    repository = repository,
                    onBack = {
                        currentScreen = "tables"
                    }
                )
            }
        }
    }
}




