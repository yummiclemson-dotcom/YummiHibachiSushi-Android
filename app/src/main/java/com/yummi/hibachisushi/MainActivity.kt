
package com.yummi.hibachisushi
import android.os.Bundle
import android.content.Context
import android.content.res.Configuration
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.room.Room
import com.yummi.hibachisushi.data.AccountEntity
import com.yummi.hibachisushi.data.AccountRepository
import com.yummi.hibachisushi.data.AppDatabase
import com.yummi.hibachisushi.data.OrderLineEntity
import com.yummi.hibachisushi.data.MIGRATION_1_2
import com.yummi.hibachisushi.data.MIGRATION_2_3
import com.yummi.hibachisushi.data.MIGRATION_3_4
import com.yummi.hibachisushi.data.MIGRATION_4_5
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.yummi.hibachisushi.StarPrinterService
import androidx.compose.ui.graphics.Color
import com.yummi.hibachisushi.data.CatalogItemEntity
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.widget.ImageView
import androidx.compose.ui.viewinterop.AndroidView
import com.epson.epos2.printer.Printer

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "yumi-local.db"
        ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build()

        setContent { YummiApp(database) }
    }
}

suspend fun loadInitialCatalog(database: AppDatabase) {
    val dao = database.catalogDao()

    if (dao.countItems() > 0) return

    val items = buildList {
        YummiCatalog.hibachi.forEachIndexed { index, product ->
            add(
                CatalogItemEntity(
                    id = "HIBACHI_$index",
                    menu = "HIBACHI",
                    category = product.category,
                    code = product.code,
                    name = product.name,
                    priceCents = (product.price * 100).roundToInt(),
                    sortOrder = index
                )
            )
        }

        YummiCatalog.sushi.forEachIndexed { index, product ->
            add(
                CatalogItemEntity(
                    id = "SUSHI_$index",
                    menu = "SUSHI",
                    category = product.category,
                    code = product.code,
                    name = product.name,
                    priceCents = (product.price * 100).roundToInt(),
                    sortOrder = index
                )
            )
        }
    }

    dao.insertInitialItems(items)
}

@Composable
fun YummiApp(database: AppDatabase) {
    val repository = remember(database) { AccountRepository(database) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(database) {
        loadInitialCatalog(database)
    }

    val openAccounts by repository.observeOpenAccounts()
        .collectAsState(initial = emptyList())

    val context = LocalContext.current

    val printerService: StarPrinterService = remember {
        StarPrinterService(context)
    }

    var printerConnected by remember {
        mutableStateOf(false)
    }

    var printerStatus by remember {
        mutableStateOf("Conexión pendiente")
    }
    // Configuración persistente de las dos impresoras Epson
    val printerPreferences = remember {
        context.getSharedPreferences(
            "yummi_printer_settings",
            Context.MODE_PRIVATE
        )
    }

// Epson TM-m30III
    var epsonPrinterIp by remember {
        mutableStateOf(
            printerPreferences.getString(
                "epson_tm30iii_ip",
                EpsonPrinterService.PRINTER_IP
            ) ?: EpsonPrinterService.PRINTER_IP
        )
    }

    val epsonPrinterService: EpsonPrinterService = remember {
        EpsonPrinterService(context)
    }

    var epsonConnected by remember {
        mutableStateOf(false)
    }

    var epsonStatus by remember {
        mutableStateOf("Conexión pendiente")
    }

    var epsonConnecting by remember {
        mutableStateOf(false)
    }

// Epson TM-m30II-NT
    var secondEpsonPrinterIp by remember {
        mutableStateOf(
            printerPreferences.getString(
                "epson_tm30ii_ip",
                "192.168.1.100"
            ) ?: "192.168.1.100"
        )
    }

    val secondEpsonPrinterService = remember {
        EpsonPrinterService(context)
    }

    var secondEpsonConnected by remember {
        mutableStateOf(false)
    }

    var secondEpsonStatus by remember {
        mutableStateOf("Conexión pendiente")
    }

    var secondEpsonConnecting by remember {
        mutableStateOf(false)
    }

    var showPrintDestinationDialog by remember {
        mutableStateOf(false)
    }
    var pendingTicket by remember { mutableStateOf("") }
    var pendingJobName by remember { mutableStateOf("") }
    fun startPrinterConnection() {
        scope.launch {
            printerStatus = "Conectando con la impresora..."
            printerConnected = false

            val result = printerService.connect()

            result.onSuccess {
                printerConnected = true
                printerStatus = "Conectada correctamente"
            }.onFailure { error: Throwable ->
                printerConnected = false
                printerStatus = "Error de conexión: ${
                    error.localizedMessage ?: "Error desconocido"
                }"
            }
        }
    }

    fun startEpsonConnection() {
        if (epsonConnecting) return

        scope.launch {
            epsonConnecting = true
            epsonStatus = "Conectando con Epson TM-m30III en $epsonPrinterIp..."
            epsonConnected = false

            try {
                val result = epsonPrinterService.connect()

                result.onSuccess {
                    epsonConnected = true
                    epsonStatus = "Conectada correctamente · $epsonPrinterIp"
                    Toast.makeText(
                        context,
                        "Epson TM-m30III conectada.",
                        Toast.LENGTH_LONG
                    ).show()
                }.onFailure { error ->
                    epsonConnected = false
                    epsonStatus = "Error de conexión: ${
                        error.localizedMessage ?: "Error desconocido"
                    }"
                    Toast.makeText(
                        context,
                        epsonStatus,
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (error: Exception) {
                epsonConnected = false
                epsonStatus = "Error de conexión: ${
                    error.localizedMessage ?: "Error desconocido"
                }"
                Toast.makeText(
                    context,
                    epsonStatus,
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                epsonConnecting = false
            }
        }
    }

    fun startSecondEpsonConnection() {
        if (secondEpsonConnecting) return

        scope.launch {
            secondEpsonConnecting = true
            secondEpsonStatus = "Conectando con Epson TM-m30II-NT en $secondEpsonPrinterIp..."
            secondEpsonConnected = false

            try {
                val result = secondEpsonPrinterService.connect()

                result.onSuccess {
                    secondEpsonConnected = true
                    secondEpsonStatus = "Conectada correctamente · $secondEpsonPrinterIp"
                }.onFailure { error ->
                    secondEpsonConnected = false
                    secondEpsonStatus = "Error de conexión: ${
                        error.localizedMessage ?: "Error desconocido"
                    }"
                }
            } catch (error: Exception) {
                secondEpsonConnected = false
                secondEpsonStatus = "Error de conexión: ${
                    error.localizedMessage ?: "Error desconocido"
                }"
            } finally {
                secondEpsonConnecting = false
            }
        }
    }

    val bluetoothPermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                startPrinterConnection()
            } else {
                printerStatus = "Permiso Bluetooth denegado"
                printerConnected = false
            }
        }

    fun requestPrinterConnection() {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            bluetoothPermissionLauncher.launch(
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            startPrinterConnection()
        }
    }

    val themePreferences = remember {
        context.getSharedPreferences("yummi_app_settings", Context.MODE_PRIVATE)
    }
    var darkTheme by remember {
        mutableStateOf(themePreferences.getBoolean("dark_theme", false))
    }

    var page by remember { mutableStateOf("Inicio") }
    var modifierAdminFocus by remember { mutableStateOf("EXTRAS") }
    var selectedTable by remember { mutableIntStateOf(0) }
    var currentAccount by remember { mutableStateOf<AccountEntity?>(null) }
    var openingAccount by remember { mutableStateOf(false) }
    var accountError by remember { mutableStateOf<String?>(null) }
    var catalogMenu by remember { mutableStateOf("HIBACHI") }
    var catalogCategory by remember { mutableStateOf("Entrees") }
    var showAddCatalogItem by remember { mutableStateOf(false) }
    var newCatalogName by remember { mutableStateOf("") }
    var newCatalogPrice by remember { mutableStateOf("") }
    var newCatalogCode by remember { mutableStateOf("") }
    val catalogItemsFlow = remember(database, catalogMenu) {
        database.catalogDao().observeItems(catalogMenu)
    }

    val catalogItems by catalogItemsFlow.collectAsState(initial = emptyList())
    val editCategoryItemsFlow = remember(database, catalogMenu, catalogCategory) {
        database.catalogDao().observeCategoryItems(catalogMenu, catalogCategory)
    }
    val editCategoryItems by editCategoryItemsFlow.collectAsState(initial = emptyList())
    var catalogMessage by remember { mutableStateOf<String?>(null) }
    var selectedItemQuantity by remember { mutableIntStateOf(1) }
    var pendingAddQuantity by remember { mutableIntStateOf(1) }
    var modifierProduct by remember { mutableStateOf<CatalogProduct?>(null) }
    var modifierEditLine by remember { mutableStateOf<OrderLineEntity?>(null) }
    var modifierOptions by remember { mutableStateOf(emptyList<com.yummi.hibachisushi.data.ModifierOptionEntity>()) }
    var modifierInstructions by remember { mutableStateOf(emptyList<com.yummi.hibachisushi.data.QuickInstructionEntity>()) }
    var specialInstructionsEnabled by remember { mutableStateOf(false) }
    var modifierAddJunto by remember { mutableStateOf(false) }
    var drinkDialogProduct by remember { mutableStateOf<CatalogProduct?>(null) }
    var selectedDrinkFlavor by remember { mutableStateOf<String?>(null) }
    var selectedDrinkIce by remember { mutableStateOf<String?>(null) }
    var showKitchenPreview by remember { mutableStateOf(false) }
    var selectedSushiLineIds by remember { mutableStateOf(setOf<String>()) }
    LaunchedEffect(currentAccount?.id) { selectedSushiLineIds = emptySet() }


    fun requestAddProduct(product: CatalogProduct, junto: Boolean) {
        val account = currentAccount ?: return

        // Guardar la cantidad seleccionada para este producto.
        pendingAddQuantity = selectedItemQuantity.coerceIn(1, 10)

        if (catalogMenu == "HIBACHI") {
            if (
                product.name.equals("Medium soft drink", ignoreCase = true) ||
                product.name.equals("Large soft drink", ignoreCase = true) ||
                product.name.equals("Soda Bottle", ignoreCase = true)
            ) {
                drinkDialogProduct = product
                selectedDrinkFlavor = null
                selectedDrinkIce = null
                return
            }
        }

        scope.launch {
            try {
                val dao = database.modifierDao()
                val assignment = dao.getAssignment(catalogMenu, product.name)
                    ?: dao.getCategoryAssignment(
                        catalogMenu,
                        "@CATEGORY:${product.category}"
                    )

                val group = assignment?.let { dao.getGroup(it.groupId) }

                if (assignment != null && group != null && group.enabled) {
                    modifierProduct = product
                    modifierAddJunto = junto
                    modifierOptions = dao.getEnabledOptions(group.id)

                    modifierInstructions = dao.observeInstructions(group.id).let { flow ->
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            flow.first()
                        }
                    }.filter { it.enabled }

                    specialInstructionsEnabled = group.specialInstructionsEnabled

                } else {
                    repository.addLine(
                        account.id,
                        catalogMenu,
                        product.name,
                        pendingAddQuantity,
                        (product.price * 100).roundToInt(),
                        instructions = if (junto) "Junto" else ""
                    )

                    catalogMessage = if (junto) {
                        "Agregado: ${displayCatalogProductName(product, catalogMenu)} · Junto · Cantidad: $pendingAddQuantity"
                    } else {
                        "Agregado: ${displayCatalogProductName(product, catalogMenu)} · Cantidad: $pendingAddQuantity"
                    }

                    selectedItemQuantity = 1
                    pendingAddQuantity = 1
                }

            } catch (error: Exception) {
                catalogMessage = error.localizedMessage
                    ?: "No se pudo agregar el producto."
            }
        }
    }


    fun requestEditOrderLine(line: OrderLineEntity) {
        scope.launch {
            try {
                val item = database.catalogDao().getAllItems().firstOrNull {
                    it.menu.equals(line.menu, true) && it.name.equals(line.productName, true)
                }
                val product = item?.let {
                    CatalogProduct(it.category, it.code, it.name, it.priceCents / 100.0)
                } ?: (if (line.menu.equals("SUSHI", true)) YummiCatalog.sushi else YummiCatalog.hibachi)
                    .firstOrNull { it.name.equals(line.productName, true) }

                if (product == null) {
                    catalogMessage = "No se encontró el producto en el catálogo."
                    return@launch
                }

                catalogMenu = line.menu
                catalogCategory = product.category
                pendingAddQuantity = line.quantity
                modifierEditLine = line
                modifierAddJunto = line.instructions.substringBefore(FREE_COMMENT_MARKER)
                    .contains("Junto", ignoreCase = true)

                val dao = database.modifierDao()
                val assignment = dao.getAssignment(line.menu, line.productName)
                    ?: dao.getCategoryAssignment(line.menu, "@CATEGORY:" + product.category)
                val group = assignment?.let { dao.getGroup(it.groupId) }
                modifierOptions = if (group != null && group.enabled) dao.observeOptions(group.id).first() else emptyList()
                modifierInstructions = if (group != null && group.enabled) dao.observeInstructions(group.id).first() else emptyList()
                specialInstructionsEnabled = group?.specialInstructionsEnabled == true
                modifierProduct = product
            } catch (error: Exception) {
                catalogMessage = error.localizedMessage ?: "No se pudo abrir la personalización."
                modifierEditLine = null
            }
        }
    }

    val accountLines by produceState(
        initialValue = emptyList<OrderLineEntity>(),
        key1 = currentAccount?.id
    ) {
        val accountId = currentAccount?.id
        if (accountId != null) {
            database.accountDao().observeLines(accountId).collect { value = it }
        } else {
            value = emptyList()
        }
    }

    MaterialTheme(
        colorScheme = if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFF68C5A3),
                secondary = Color(0xFF68C5A3),
                background = Color(0xFF101512),
                surface = Color(0xFF171E1A)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF176B52),
                background = Color(0xFFF7F8F5)
            )
        }
    ) {
        Scaffold(
            bottomBar = {
                Surface(
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    NavigationBar(
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        windowInsets = WindowInsets(0.dp),
                        tonalElevation = 0.dp
                    ) {
                        listOf("Inicio", "Mesas", "CALL", "ToGo", "Más").forEach { item ->
                            NavigationBarItem(
                                selected = (page == item) || (page == "Cuenta" && item == when (currentAccount?.source) { "CALL" -> "CALL"; "TOGO" -> "ToGo"; else -> "Mesas" }),
                                onClick = { page = item },
                                icon = { },
                                label = { Text(item, fontSize = 11.sp, lineHeight = 12.sp, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp, vertical = 10.dp)
                    .then(if (page == "Impresoras") Modifier.verticalScroll(rememberScrollState()) else Modifier),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                when (page) {
                    "Mesas" -> {
                        Text("MESAS", style = MaterialTheme.typography.headlineSmall)
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            modifier = Modifier.weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items((1..16).toList()) { number ->
                                Button(
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (
                                            openAccounts.any {
                                                it.source == "TABLE" && it.tableNumber == number
                                            }
                                        ) Color(0xFFC62828) else MaterialTheme.colorScheme.primary
                                    ),
                                    onClick = {
                                        selectedTable = number
                                        openingAccount = true
                                        accountError = null
                                        scope.launch {
                                            try {
                                                currentAccount = repository.openOrGetTable(number)
                                                page = "Cuenta"
                                            } catch (error: Exception) {
                                                accountError = error.localizedMessage ?: "No se pudo abrir la cuenta."
                                            } finally {
                                                openingAccount = false
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                                    contentPadding = PaddingValues(2.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(
                                        number.toString(),
                                        fontSize = 24.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                        if (openingAccount) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text("Abriendo cuenta de Mesa $selectedTable…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        accountError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        Text(
                            "Toca una mesa para abrir su cuenta. Cada mesa conserva su propia cuenta abierta.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    "Cuenta" -> {
                        val account = currentAccount
                        if (account == null) {
                            Text("No hay una cuenta seleccionada.")
                            OutlinedButton(onClick = { page = "Mesas" }) { Text("Volver a Mesas") }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val accountSection = when (account.source) { "TABLE" -> "MESA"; "CALL" -> "CALL"; "TOGO" -> "TOGO"; else -> "CUENTA" }
                                Text("$accountSection ${account.tableNumber}", fontSize = 17.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
                                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(50)) {
                                    Text("ABIERTA", modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            try {
                                                repository.closeAccount(account.id)
                                                currentAccount = null
                                                page = when (account.source) {
                                                    "CALL" -> "CALL"
                                                    "TOGO" -> "ToGo"
                                                    else -> "Mesas"
                                                }
                                            } catch (error: Exception) {
                                                accountError = error.localizedMessage ?: "No se pudo liberar la cuenta."
                                            }
                                        }
                                    },
                                    modifier = Modifier.height(32.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) {
                                    Text("LIBERAR", fontSize = 10.sp, lineHeight = 12.sp)
                                }
                                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                                OutlinedButton(
                                    onClick = { page = when (account.source) { "CALL" -> "CALL"; "TOGO" -> "ToGo"; else -> "Mesas" } },
                                    modifier = Modifier.height(32.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                ) { Text("Volver a ${when (account.source) { "CALL" -> "CALL"; "TOGO" -> "ToGo"; else -> "Mesas" }}", fontSize = 9.sp, lineHeight = 11.sp) }
                            }
                            if (account.source == "CALL") {
                                var customerName by remember(account.id) { mutableStateOf(account.customerName.orEmpty()) }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = customerName,
                                        onValueChange = { customerName = it },
                                        modifier = Modifier.weight(1f),
                                        label = { Text("Nombre del cliente") },
                                        singleLine = true,
                                        placeholder = { Text("Escribe el nombre") }
                                    )
                                    Button(onClick = {
                                        scope.launch {
                                            val updated = repository.updateCustomerName(account.id, customerName)
                                            if (updated != null) currentAccount = updated
                                        }
                                    }) { Text("Guardar") }
                                }
                            }
                            HorizontalDivider()
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { catalogMenu = "HIBACHI"; catalogCategory = "Entrees"; catalogMessage = null; page = "Catalogo" }, modifier = Modifier.weight(1f)) { Text("Hibachi") }
                                Button(onClick = { catalogMenu = "SUSHI"; catalogCategory = "Sushi"; catalogMessage = null; page = "Catalogo" }, modifier = Modifier.weight(1f)) { Text("Sushi") }
                            }
                            if (accountLines.isNotEmpty()) {
                                OutlinedButton(onClick = { showKitchenPreview = true }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Vista previa del ticket de cocina")
                                }
                            }
                            val selectedIndexes = accountLines.indices.filter { accountLines[it].id in selectedSushiLineIds }
                            val selectedAreContiguous = selectedIndexes.size >= 2 && selectedIndexes.last() - selectedIndexes.first() + 1 == selectedIndexes.size
                            val selectedAreOnlySushi = selectedIndexes.isNotEmpty() && selectedIndexes.all { accountLines[it].menu.equals("SUSHI", true) }
                            val selectedGroupIds = accountLines.filter { it.id in selectedSushiLineIds }.mapNotNull { it.sushiGroupId }.toSet()
                            val canGroupSelection = selectedAreContiguous && selectedAreOnlySushi && selectedGroupIds.isEmpty()
                            val canUngroupSelection = selectedAreOnlySushi && selectedGroupIds.isNotEmpty()
                            if (selectedSushiLineIds.isNotEmpty()) {
                                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${selectedSushiLineIds.size} Sushi seleccionados", style = MaterialTheme.typography.bodySmall)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            scope.launch {
                                                repository.groupSushiLines(selectedIndexes.map { accountLines[it].id })
                                                selectedSushiLineIds = emptySet()
                                            }
                                        }, enabled = canGroupSelection, modifier = Modifier.weight(1f)) { Text("Agrupar seleccionados") }
                                        OutlinedButton(onClick = {
                                            scope.launch {
                                                repository.ungroupSushiLines(accountLines.filter { it.id in selectedSushiLineIds }.map { it.id })
                                                selectedSushiLineIds = emptySet()
                                            }
                                        }, enabled = canUngroupSelection, modifier = Modifier.weight(1f)) { Text("Desagrupar") }
                                    }
                                    if (!canGroupSelection && !canUngroupSelection) Text("Para agrupar, selecciona Sushi consecutivos y solamente Sushi.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text("PRODUCTOS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            androidx.compose.foundation.lazy.LazyColumn(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (accountLines.isEmpty()) {
                                    item {
                                        Text("Esta cuenta todavía no tiene productos.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                } else {
                                    items(accountLines, key = { it.id }) { line ->
                                        OrderLineRow(
                                            line = line,
                                            onDecrement = { scope.launch { repository.decrementLine(line.id) } },
                                            onIncrement = { scope.launch { repository.incrementLine(line.id) } },
                                            onSaveComment = { comment -> scope.launch { repository.updateLineInstructions(line.id, mergeFreeComment(line.instructions, comment)) } },
                                            onEdit = { requestEditOrderLine(line) },
                                            selectableSushi = line.menu.equals("SUSHI", true),
                                            selected = line.id in selectedSushiLineIds,
                                            onSelectionChange = { checked -> selectedSushiLineIds = if (checked) selectedSushiLineIds + line.id else selectedSushiLineIds - line.id }
                                        )
                                    }
                                }
                            }
                            val totalCents = accountLines.sumOf { it.quantity * it.unitPriceCents }
                            val productCount = accountLines.sumOf { it.quantity }
                            val money = NumberFormat.getCurrencyInstance(Locale.US).format(totalCents / 100.0)
                            Card(
                                Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                            ) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 9.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text("Productos seleccionados", fontSize = 8.5.sp, lineHeight = 10.sp)
                                        Text(productCount.toString(), fontSize = 15.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Subtotal", fontSize = 8.5.sp, lineHeight = 10.sp)
                                        Text(money, fontSize = 15.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    "Catalogo" -> {
                        val account = currentAccount
                        if (account == null) {
                            Text("Primero abre una cuenta.")
                            OutlinedButton(onClick = { page = "Mesas" }) { Text("Volver a Mesas") }
                        } else {
                            val categories = if (catalogMenu == "HIBACHI") YummiCatalog.hibachiCategories else listOf("Sushi")
                            val products = catalogItems.map { item ->
                                CatalogProduct(
                                    category = item.category,
                                    code = item.code,
                                    name = item.name,
                                    price = item.priceCents / 100.0
                                )
                            }
                            val screenConfiguration = LocalConfiguration.current
                            val screenOrientation = screenConfiguration.orientation
                            val categoryFontSize = if (screenConfiguration.screenWidthDp >= 500) 12.sp else 7.sp
                            if (screenOrientation == Configuration.ORIENTATION_PORTRAIT && categories.size > 1) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    categories.chunked(5).forEach { categoryRow ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            categoryRow.forEach { category ->
                                                FilterChip(
                                                    selected = catalogCategory == category,
                                                    onClick = { catalogCategory = category },
                                                    modifier = Modifier.weight(1f),
                                                    label = {
                                                        Text(
                                                            category,
                                                            fontSize = categoryFontSize,
                                                            lineHeight = if (categoryFontSize.value >= 12f) 14.sp else 8.sp,
                                                            textAlign = TextAlign.Center,
                                                            maxLines = if (categoryFontSize.value >= 12f) 2 else 1,
                                                            softWrap = categoryFontSize.value >= 12f,
                                                            overflow = TextOverflow.Clip
                                                        )
                                                    }
                                                )
                                            }
                                            repeat(5 - categoryRow.size) {
                                                Spacer(Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            } else {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(categories) { category ->
                                        FilterChip(
                                            selected = catalogCategory == category,
                                            onClick = { catalogCategory = category },
                                            label = { Text(category) }
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "QTY",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                (1..10).forEach { quantity ->
                                    if (selectedItemQuantity == quantity) {
                                        Button(
                                            onClick = { selectedItemQuantity = quantity },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(34.dp),
                                            contentPadding = PaddingValues(0.dp),
                                            shape = RoundedCornerShape(7.dp)
                                        ) {
                                            Text("$quantity", fontSize = 10.sp)
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = { selectedItemQuantity = quantity },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(34.dp),
                                            contentPadding = PaddingValues(0.dp),
                                            shape = RoundedCornerShape(7.dp)
                                        ) {
                                            Text("$quantity", fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                            Text("Cuenta · ${when (account.source) { "TABLE" -> "Mesa"; "CALL" -> "CALL"; "TOGO" -> "ToGo"; else -> "Cuenta" }} ${account.tableNumber}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(if (catalogMenu == "HIBACHI") 3 else 4),
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(products.filter { it.category == catalogCategory }) { product ->

                                    val productTitle =
                                        (if (product.code.isNotBlank()) {
                                            if (catalogMenu == "SUSHI") "#${product.code} " else "${product.code}. "
                                        } else "") + product.name

                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Button(
                                            onClick = { requestAddProduct(product, false) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(92.dp),
                                            contentPadding = PaddingValues(4.dp),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                BoxWithConstraints(
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    val productFontSize = when {
                                                        catalogMenu == "SUSHI" && maxWidth < 65.dp -> 11.sp
                                                        catalogMenu == "SUSHI" && maxWidth < 80.dp -> 12.sp
                                                        catalogMenu == "SUSHI" -> 13.sp
                                                        maxWidth < 80.dp -> 13.sp
                                                        else -> 15.sp
                                                    }

                                                    Text(
                                                        text = productTitle,
                                                        fontSize = productFontSize,
                                                        fontWeight = if (catalogMenu == "HIBACHI") FontWeight.Bold else FontWeight.Normal,
                                                        lineHeight = if (catalogMenu == "SUSHI") 15.sp else 17.sp,
                                                        textAlign = TextAlign.Center,
                                                        maxLines = 4,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                }

                                                Spacer(Modifier.height(4.dp))

                                                Text(
                                                    NumberFormat.getCurrencyInstance(Locale.US)
                                                        .format(product.price),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                    }
                                }
                            }
                            catalogMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                            OutlinedButton(onClick = { page = "Cuenta" }, modifier = Modifier.fillMaxWidth()) { Text("Volver a la cuenta") }
                        }
                    }

                    "Modificadores" -> {
                        ModifierManagerScreen(database, modifierAdminFocus)
                        OutlinedButton(onClick = { page = "Administración" }, modifier = Modifier.fillMaxWidth()) { Text("Volver a Administración") }
                    }


                    "Impresoras" -> {
                        Text(
                            "CONFIGURACIÓN DE IMPRESORAS",
                            style = MaterialTheme.typography.headlineSmall
                        )

                        Text(
                            "Configura la impresora que utilizará Yumi para los tickets de cocina.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Card(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "IMPRESORA PRINCIPAL",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Text(
                                    "Star TSP100-L0035",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )

                                Text("Bluetooth: 00:11:62:2C:A2:9A")

                                Text(
                                    "Estado: $printerStatus",
                                    color = if (printerConnected)
                                        MaterialTheme.colorScheme.primary
                                    else
                                        MaterialTheme.colorScheme.error
                                )

                                Button(
                                    onClick = { requestPrinterConnection() },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !printerConnected
                                ) {
                                    Text("CONECTAR STAR")
                                }

                                OutlinedButton(
                                    onClick = { requestPrinterConnection() },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("PROBAR CONEXIÓN")
                                }

                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            printerService.disconnect()
                                            printerConnected = false
                                            printerStatus = "Desconectada"
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = printerConnected
                                ) {
                                    Text("DESCONECTAR")
                                }
                            }
                        }

// EPSON TM-m30III
                        Card(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "EPSON TM-m30III",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )

                                Text("Conexión directa por Ethernet / Wi-Fi")

                                OutlinedTextField(
                                    value = epsonPrinterIp,
                                    onValueChange = {
                                        epsonPrinterIp = it.trim()
                                        printerPreferences.edit()
                                            .putString("epson_tm30iii_ip", it.trim())
                                            .apply()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Dirección IP de Epson") },
                                    placeholder = { Text(EpsonPrinterService.PRINTER_IP) },
                                    singleLine = true,
                                    enabled = !epsonConnected && !epsonConnecting
                                )

                                Text("Puerto de impresión: 9100")

                                Text(
                                    "Estado: $epsonStatus",
                                    color = if (epsonConnected)
                                        MaterialTheme.colorScheme.primary
                                    else
                                        MaterialTheme.colorScheme.error
                                )

                                Button(
                                    onClick = { startEpsonConnection() },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !epsonConnected && !epsonConnecting && epsonPrinterIp.isNotBlank()
                                ) {
                                    Text(if (epsonConnecting) "CONECTANDO..." else "CONECTAR EPSON TM-m30III")
                                }

                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val result = epsonPrinterService.printTicket(
                                                "YUMI\n\nPRUEBA DE IMPRESION\n\nEPSON TM-m30III\n\nCONEXION CORRECTA\n"
                                            )

                                            result.onSuccess {
                                                Toast.makeText(
                                                    context,
                                                    "Prueba enviada a Epson TM-m30III.",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }.onFailure { error ->
                                                epsonPrinterService.disconnect()
                                                epsonConnected = false
                                                epsonStatus = "Error de impresión: ${
                                                    error.localizedMessage ?: "Error desconocido"
                                                }"

                                                Toast.makeText(
                                                    context,
                                                    epsonStatus,
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = epsonConnected
                                ) {
                                    Text("PROBAR IMPRESIÓN")
                                }

                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            epsonPrinterService.disconnect()
                                            epsonConnected = false
                                            epsonStatus = "Desconectada"
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = epsonConnected
                                ) {
                                    Text("DESCONECTAR EPSON")
                                }
                            }
                        }

// EPSON TM-m30II-NT
                        Card(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "EPSON TM-m30II-NT",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )

                                Text("Conexión directa por Ethernet / Wi-Fi")

                                OutlinedTextField(
                                    value = secondEpsonPrinterIp,
                                    onValueChange = {
                                        secondEpsonPrinterIp = it.trim()
                                        printerPreferences.edit()
                                            .putString("epson_tm30ii_ip", it.trim())
                                            .apply()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Dirección IP de segunda Epson") },
                                    placeholder = { Text("192.168.1.101") },
                                    singleLine = true,
                                    enabled = !secondEpsonConnected && !secondEpsonConnecting
                                )

                                Text("Puerto de impresión: 9100")

                                Text(
                                    "Estado: $secondEpsonStatus",
                                    color = if (secondEpsonConnected)
                                        MaterialTheme.colorScheme.primary
                                    else
                                        MaterialTheme.colorScheme.error
                                )

                                Button(
                                    onClick = { startSecondEpsonConnection() },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !secondEpsonConnected && !secondEpsonConnecting &&
                                            secondEpsonPrinterIp.isNotBlank()
                                ) {
                                    Text(if (secondEpsonConnecting) "CONECTANDO..." else "CONECTAR SEGUNDA EPSON")
                                }

                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            val result = secondEpsonPrinterService.printTicket(
                                                "YUMI\n\nPRUEBA DE IMPRESION\n\nEPSON TM-m30II-NT\n\nCONEXION CORRECTA\n"
                                            )

                                            result.onSuccess {
                                                Toast.makeText(
                                                    context,
                                                    "Prueba enviada a Epson TM-m30II-NT.",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }.onFailure { error ->
                                                secondEpsonPrinterService.disconnect()
                                                secondEpsonConnected = false
                                                secondEpsonStatus = "Error de impresión: ${
                                                    error.localizedMessage ?: "Error desconocido"
                                                }"

                                                Toast.makeText(
                                                    context,
                                                    secondEpsonStatus,
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = secondEpsonConnected
                                ) {
                                    Text("PROBAR IMPRESIÓN")
                                }

                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            secondEpsonPrinterService.disconnect()
                                            secondEpsonConnected = false
                                            secondEpsonStatus = "Desconectada"
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = secondEpsonConnected
                                ) {
                                    Text("DESCONECTAR SEGUNDA EPSON")
                                }
                            }
                        }


                        Card(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "IMPRESIÓN ANDROID",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    "La Epson ET-2400 y otras impresoras instaladas seguirán disponibles mediante el diálogo de impresión de Android."
                                )
                            }
                        }

                        Card(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("COMPORTAMIENTO DE CONEXIÓN")
                                Text("• Intentar conectar manualmente.")
                                Text("• Si falla, mostrar el error y permitir reintentar.")
                                Text("• No cambiar de impresora automáticamente.")
                                Text("• No transferir trabajos entre impresoras.")
                            }
                        }

                        Spacer(Modifier.weight(1f, fill = false))

                        OutlinedButton(
                            onClick = { page = "Inicio" },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Volver al inicio")
                        }
                    }

                    "Editar Items" -> {
                        var itemToDelete by remember {
                            mutableStateOf<CatalogItemEntity?>(null)
                        }

                        Text(
                            "EDITAR ITEMS",
                            style = MaterialTheme.typography.headlineSmall
                        )

                        Text(
                            "Selecciona el menú y la categoría para administrar sus productos.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    catalogMenu = "HIBACHI"
                                    catalogCategory = "Entrees"
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Hibachi")
                            }

                            Button(
                                onClick = {
                                    catalogMenu = "SUSHI"
                                    catalogCategory = "Sushi"
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Sushi")
                            }
                        }

                        val editCategories = if (catalogMenu == "HIBACHI") {
                            YummiCatalog.hibachiCategories
                        } else {
                            listOf("Sushi")
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(editCategories) { category ->
                                FilterChip(
                                    selected = catalogCategory == category,
                                    onClick = { catalogCategory = category },
                                    label = { Text(category) }
                                )
                            }
                        }

                        Text(
                            "Categoría seleccionada: $catalogCategory",
                            fontWeight = FontWeight.SemiBold
                        )

                        Button(
                            onClick = {
                                newCatalogName = ""
                                newCatalogPrice = ""
                                newCatalogCode = ""
                                showAddCatalogItem = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("＋ Agregar Item")
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(editCategoryItems, key = { it.id }) { item ->
                                var editedName by remember(item.id) {
                                    mutableStateOf(item.name)
                                }

                                var editedPrice by remember(item.id) {
                                    mutableStateOf(
                                        String.format(
                                            Locale.US,
                                            "%.2f",
                                            item.priceCents / 100.0
                                        )
                                    )
                                }

                                Card(Modifier.fillMaxWidth()) {
                                    Column(
                                        Modifier.fillMaxWidth().padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            if (catalogMenu == "SUSHI") "#${item.code}"
                                            else "Código: ${item.code}",
                                            fontWeight = FontWeight.SemiBold
                                        )

                                        OutlinedTextField(
                                            value = editedName,
                                            onValueChange = { editedName = it },
                                            label = { Text("Nombre del producto") },
                                            modifier = Modifier.fillMaxWidth(),
                                            singleLine = true
                                        )

                                        OutlinedTextField(
                                            value = editedPrice,
                                            onValueChange = { editedPrice = it },
                                            label = { Text("Precio") },
                                            modifier = Modifier.fillMaxWidth(),
                                            singleLine = true
                                        )

                                        Button(
                                            onClick = {
                                                val newPrice = editedPrice
                                                    .replace(",", ".")
                                                    .toDoubleOrNull()

                                                if (
                                                    editedName.isNotBlank() &&
                                                    newPrice != null &&
                                                    newPrice >= 0
                                                ) {
                                                    scope.launch {
                                                        database.catalogDao().saveItem(
                                                            item.copy(
                                                                name = editedName.trim(),
                                                                priceCents = (newPrice * 100).roundToInt()
                                                            )
                                                        )
                                                        catalogMessage = "Producto actualizado."
                                                    }
                                                } else {
                                                    catalogMessage = "Revisa el nombre y el precio."
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Guardar cambios")
                                        }

                                        OutlinedButton(
                                            onClick = { itemToDelete = item },
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = MaterialTheme.colorScheme.error
                                            )
                                        ) {
                                            Text("Eliminar del menú")
                                        }
                                    }
                                }
                            }
                        }

                        catalogMessage?.let {
                            Text(it, color = MaterialTheme.colorScheme.primary)
                        }

                        OutlinedButton(
                            onClick = { page = "Administración" },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Volver a Administración")
                        }

                        if (showAddCatalogItem) {
                            AlertDialog(
                                onDismissRequest = {
                                    showAddCatalogItem = false
                                },
                                title = {
                                    Text("Agregar producto")
                                },
                                text = {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = newCatalogName,
                                            onValueChange = { newCatalogName = it },
                                            label = { Text("Nombre del producto") },
                                            singleLine = true
                                        )

                                        OutlinedTextField(
                                            value = newCatalogPrice,
                                            onValueChange = { newCatalogPrice = it },
                                            label = { Text("Precio") },
                                            singleLine = true
                                        )

                                        if (catalogMenu == "HIBACHI") {
                                            OutlinedTextField(
                                                value = newCatalogCode,
                                                onValueChange = { newCatalogCode = it },
                                                label = { Text("Código del producto") },
                                                singleLine = true
                                            )
                                        } else {
                                            Text("El código Sushi se asignará automáticamente.")
                                        }
                                    }
                                },
                                confirmButton = {
                                    TextButton(
                                        onClick = {
                                            val price = newCatalogPrice
                                                .replace(",", ".")
                                                .toDoubleOrNull()

                                            if (
                                                newCatalogName.isNotBlank() &&
                                                price != null &&
                                                price >= 0 &&
                                                (catalogMenu == "SUSHI" || newCatalogCode.isNotBlank())
                                            ) {
                                                scope.launch {
                                                    val allItems =
                                                        database.catalogDao().getAllItems()

                                                    val categoryItems = allItems.filter {
                                                        it.menu == catalogMenu &&
                                                                it.category == catalogCategory
                                                    }

                                                    val code = if (catalogMenu == "SUSHI") {
                                                        val usedCodes = allItems
                                                            .filter { it.menu == "SUSHI" }
                                                            .mapNotNull { it.code.toIntOrNull() }

                                                        ((usedCodes.maxOrNull() ?: 0) + 1).toString()
                                                    } else {
                                                        newCatalogCode.trim()
                                                    }

                                                    database.catalogDao().saveItem(
                                                        CatalogItemEntity(
                                                            id = "NEW_${catalogMenu}_${System.currentTimeMillis()}",
                                                            menu = catalogMenu,
                                                            category = catalogCategory,
                                                            code = code,
                                                            name = newCatalogName.trim(),
                                                            priceCents = (price * 100).roundToInt(),
                                                            enabled = true,
                                                            sortOrder = (categoryItems.maxOfOrNull {
                                                                it.sortOrder
                                                            } ?: -1) + 1
                                                        )
                                                    )

                                                    showAddCatalogItem = false
                                                    catalogMessage = "Producto agregado."
                                                }
                                            } else {
                                                catalogMessage = "Completa el nombre, el precio y el código requerido."
                                            }
                                        }
                                    ) {
                                        Text("Guardar")
                                    }
                                },
                                dismissButton = {
                                    TextButton(
                                        onClick = {
                                            showAddCatalogItem = false
                                        }
                                    ) {
                                        Text("Cancelar")
                                    }
                                }
                            )
                        }

                        itemToDelete?.let { item ->
                            AlertDialog(
                                onDismissRequest = {
                                    itemToDelete = null
                                },
                                title = {
                                    Text("Eliminar producto")
                                },
                                text = {
                                    Text(
                                        "¿Quieres quitar \"${item.name}\" del menú? " +
                                                "No aparecerá para pedidos nuevos, pero se conservará en el historial."
                                    )
                                },
                                confirmButton = {
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                database.catalogDao().disableItem(item.id)
                                                catalogMessage = "Producto eliminado del menú."
                                                itemToDelete = null
                                            }
                                        },
                                        colors = ButtonDefaults.textButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error
                                        )
                                    ) {
                                        Text("Eliminar")
                                    }
                                },
                                dismissButton = {
                                    TextButton(
                                        onClick = { itemToDelete = null }
                                    ) {
                                        Text("Cancelar")
                                    }
                                }
                            )
                        }
                    }
                    "Administración" -> {
                        Text("ADMINISTRACIÓN", style = MaterialTheme.typography.headlineSmall)
                        Button(
                            onClick = { page = "Editar Items" },
                            modifier = Modifier.fillMaxWidth().height(58.dp)
                        ) {
                            Text("Editar Items", style = MaterialTheme.typography.titleMedium)
                        }
                        Text("Configura los elementos que se pueden agregar a los productos y que aparecen en cocina.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = { modifierAdminFocus = "EXTRAS"; page = "Modificadores" }, modifier = Modifier.fillMaxWidth().height(58.dp)) {
                            Text("Administrar EXTRAS", style = MaterialTheme.typography.titleMedium)
                        }
                        Button(onClick = { modifierAdminFocus = "INDICACIONES"; page = "Modificadores" }, modifier = Modifier.fillMaxWidth().height(58.dp)) {
                            Text("Administrar INDICACIONES", style = MaterialTheme.typography.titleMedium)
                        }
                        Button(
                            onClick = { page = "Tema" },
                            modifier = Modifier.fillMaxWidth().height(58.dp)
                        ) {
                            Text("Tema", style = MaterialTheme.typography.titleMedium)
                        }
                        Button(
                            onClick = { page = "Copias de seguridad" },
                            modifier = Modifier.fillMaxWidth().height(58.dp)
                        ) {
                            Text("Copias de seguridad", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedButton(onClick = { page = "Más" }, modifier = Modifier.fillMaxWidth()) { Text("Volver") }
                    }

                    "Copias de seguridad" -> {
                        ConfigurationBackupScreen(database) {
                            page = "Administración"
                        }
                    }

                    "Tema" -> {
                        Text("TEMA", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Selecciona la apariencia de toda la aplicación.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Card(Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = !darkTheme,
                                    onClick = {
                                        darkTheme = false
                                        themePreferences.edit().putBoolean("dark_theme", false).apply()
                                    }
                                )
                                Column(Modifier.weight(1f)) {
                                    Text("Claro", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "Mantener el diseño claro actual.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }

                        Card(Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = darkTheme,
                                    onClick = {
                                        darkTheme = true
                                        themePreferences.edit().putBoolean("dark_theme", true).apply()
                                    }
                                )
                                Column(Modifier.weight(1f)) {
                                    Text("Oscuro", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "Usar fondos oscuros y texto claro en toda la aplicación.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { page = "Administración" },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Volver a Administración")
                        }
                    }

                    "CALL" -> {
                        Text("CALL", style = MaterialTheme.typography.headlineSmall)
                        Text("Selecciona un espacio para abrir su cuenta independiente.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            modifier = Modifier.weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items((1..10).toList()) { number ->
                                Button(
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (
                                            openAccounts.any {
                                                it.source == "CALL" && it.tableNumber == number
                                            }
                                        ) Color(0xFFC62828) else MaterialTheme.colorScheme.primary
                                    ),
                                    onClick = {
                                        selectedTable = number
                                        openingAccount = true
                                        accountError = null
                                        scope.launch {
                                            try {
                                                currentAccount = repository.openOrGetCallSlot(number)
                                                page = "Cuenta"
                                            } catch (error: Exception) {
                                                accountError = error.localizedMessage ?: "No se pudo abrir CALL $number."
                                            } finally { openingAccount = false }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                                    contentPadding = PaddingValues(2.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) { Text(number.toString(), fontSize = 24.sp) }
                            }
                        }
                        if (openingAccount) LinearProgressIndicator(Modifier.fillMaxWidth())
                        accountError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }

                    "ToGo" -> {
                        Text("TOGO", style = MaterialTheme.typography.headlineSmall)
                        Text("Selecciona un espacio para abrir su cuenta independiente.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            modifier = Modifier.weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items((1..10).toList()) { number ->
                                Button(
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (
                                            openAccounts.any {
                                                it.source == "TOGO" && it.tableNumber == number
                                            }
                                        ) Color(0xFFC62828) else MaterialTheme.colorScheme.primary
                                    ),
                                    onClick = {
                                        selectedTable = number
                                        openingAccount = true
                                        accountError = null
                                        scope.launch {
                                            try {
                                                currentAccount = repository.openOrGetToGoSlot(number)
                                                page = "Cuenta"
                                            } catch (error: Exception) {
                                                accountError = error.localizedMessage ?: "No se pudo abrir ToGo $number."
                                            } finally { openingAccount = false }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                                    contentPadding = PaddingValues(2.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) { Text(number.toString(), fontSize = 24.sp) }
                            }
                        }
                        if (openingAccount) LinearProgressIndicator(Modifier.fillMaxWidth())
                        accountError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                    "Más" -> {
                        listOf(
                            "Historial de cuentas",
                            "Cuentas cerradas",
                            "Cola de impresión",
                            "Modificadores",
                            "Administración",
                            "Impresoras",
                            "Copias de seguridad"
                        ).forEach { option ->
                            OutlinedButton(
                                onClick = {
                                    when (option) {
                                        "Modificadores" -> page = "Modificadores"
                                        "Administración" -> page = "Administración"
                                        "Impresoras" -> page = "Impresoras"
                                        "Copias de seguridad" -> page = "Copias de seguridad"
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(option)
                            }
                        }
                    }
                    else -> {

                        val isPortrait =
                            LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = if (isPortrait) {
                                Arrangement.Center
                            } else {
                                Arrangement.Top
                            }
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Panel Principal",
                                    style = MaterialTheme.typography.headlineSmall
                                )
                            }

                            Spacer(Modifier.height(16.dp))

                            listOf(
                                "Mesas",
                                "CALL",
                                "ToGo",
                                "Impresoras",
                                "Administración"
                            ).chunked(2).forEach { rowItems ->

                                if (rowItems.size == 2) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowItems.forEach { label ->
                                            Button(
                                                onClick = { page = label },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(78.dp),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                BoxWithConstraints {
                                                    val buttonFontSize = if (maxWidth < 150.dp) 13.sp else 16.sp
                                                    Text(
                                                        label,
                                                        fontSize = buttonFontSize,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Clip,
                                                        textAlign = TextAlign.Center
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Button(
                                            onClick = { page = rowItems[0] },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(78.dp),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                rowItems[0],
                                                fontSize = 16.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                            }

                            Spacer(Modifier.height(8.dp))

                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(modifier = Modifier.width(260.dp)) {
                                    PoweredByChatGPT()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

      if (showKitchenPreview) {
        val account = currentAccount
        val preview = if (account != null) buildKitchenOrderTicket(account, accountLines) else ""
        val context = LocalContext.current
        val section = when (account?.source) {
            "CALL" -> "CALL ${account.tableNumber ?: ""}"
            "TOGO" -> "ToGo ${account.tableNumber ?: ""}"
            "TABLE" -> "Mesa ${account.tableNumber ?: ""}"
            else -> "Ticket de cocina"
        }
        AlertDialog(
            onDismissRequest = { showKitchenPreview = false },
            title = { Text("Vista previa · $section") },
            text = {

                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        preview,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontSize = 14.sp,
                        lineHeight = 19.sp
                    )

                    Button(
                        onClick = {
                            pendingTicket = preview
                            pendingJobName = "Yummi - $section"
                            showKitchenPreview = false
                            showPrintDestinationDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("IMPRIMIR TICKET", fontWeight = FontWeight.Bold)
                    }
                }

            },
            confirmButton = {
                TextButton(onClick = { showKitchenPreview = false }) { Text("Cerrar") }
            }
        )
    }


    if (showPrintDestinationDialog) {
        AlertDialog(
            onDismissRequest = { showPrintDestinationDialog = false },
            title = { Text("SELECCIONAR IMPRESORA") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // IMPRESORA STAR BLUETOOTH
                    Button(
                        onClick = {
                            showPrintDestinationDialog = false

                            if (!printerConnected) {
                                Toast.makeText(
                                    context,
                                    "Primero conecta la impresora Star.",
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                scope.launch {
                                    val result = printerService.printTicket(pendingTicket)

                                    result.onSuccess {
                                        Toast.makeText(
                                            context,
                                            "Ticket enviado a la Star.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }.onFailure { error ->
                                        printerService.disconnect()
                                        printerConnected = false
                                        printerStatus = "Error al imprimir: ${
                                            error.localizedMessage ?: "Error desconocido"
                                        }"
                                        Toast.makeText(
                                            context,
                                            printerStatus,
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("STAR TSP100 - BLUETOOTH")
                    }

                    // IMPRESORA EPSON TM-m30III POR RED
                    OutlinedButton(
                        onClick = {
                            showPrintDestinationDialog = false

                            if (!epsonConnected) {
                                Toast.makeText(
                                    context,
                                    "Primero conecta la Epson TM-m30III.",
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                scope.launch {
                                    val result = epsonPrinterService.printTicket(
                                        pendingTicket
                                    )

                                    result.onSuccess {
                                        Toast.makeText(
                                            context,
                                            "Ticket enviado a Epson TM-m30III.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }.onFailure { error ->
                                        epsonPrinterService.disconnect()
                                        epsonConnected = false
                                        epsonStatus = "Error de impresión: ${
                                            error.localizedMessage ?: "Error desconocido"
                                        }"

                                        Toast.makeText(
                                            context,
                                            epsonStatus,
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("EPSON TM-m30III - RED")
                    }

                    // IMPRESORA EPSON TM-m30II-NT POR RED
                    OutlinedButton(
                        onClick = {
                            showPrintDestinationDialog = false

                            if (!secondEpsonConnected) {
                                Toast.makeText(
                                    context,
                                    "Primero conecta la Epson TM-m30II-NT.",
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                scope.launch {
                                    val result = secondEpsonPrinterService.printTicket(
                                        pendingTicket
                                    )

                                    result.onSuccess {
                                        Toast.makeText(
                                            context,
                                            "Ticket enviado a Epson TM-m30II-NT.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }.onFailure { error ->
                                        secondEpsonPrinterService.disconnect()
                                        secondEpsonConnected = false
                                        secondEpsonStatus = "Error de impresión: ${
                                            error.localizedMessage ?: "Error desconocido"
                                        }"

                                        Toast.makeText(
                                            context,
                                            secondEpsonStatus,
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("EPSON TM-m30II-NT - RED")
                    }

                    // IMPRESIÓN ANDROID: EPSON ET-2400 Y OTRAS
                    OutlinedButton(
                        onClick = {
                            showPrintDestinationDialog = false

                            sendTicketToAndroidPrintService(
                                context,
                                pendingTicket,
                                pendingJobName
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("IMPRESIÓN ANDROID - ET-2400 Y OTRAS")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showPrintDestinationDialog = false }
                ) {
                    Text("CANCELAR")
                }
            }
        )
    }



    drinkDialogProduct?.let { product ->
        val isSodaBottle = product.name.equals("Soda Bottle", ignoreCase = true)

        val drinkFlavors = if (isSodaBottle) {
            listOf("Coca Cola", "Diet Coke", "Sprite", "Dr. Pepper")
        } else {
            listOf(
                "Agua", "Coca Cola", "Diet Cola", "Coke Zero", "Fanta", "Sprite",
                "Dr. Pepper", "Lemonade", "Sweet Tea", "Unsweet Tea", "Arnold Palmer",
                "Half and Half Sweet Tea", "Lemonade and Unsweet Tea"
            )
        }

        val iceChoices = listOf("With Ice", "Little Ice", "No Ice")

        AlertDialog(
            onDismissRequest = {
                drinkDialogProduct = null
                selectedDrinkFlavor = null
                selectedDrinkIce = null
            },
            title = {
                Text(
                    if (selectedDrinkFlavor == null) {
                        "Selecciona la bebida"
                    } else if (isSodaBottle) {
                        "Confirmar bebida"
                    } else {
                        "Selecciona el hielo"
                    }
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (selectedDrinkFlavor == null) {
                        drinkFlavors.forEach { flavor ->
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = false,
                                    onClick = { selectedDrinkFlavor = flavor }
                                )
                                Text(flavor, modifier = Modifier.weight(1f))
                            }
                        }
                    } else if (isSodaBottle) {
                        Text(
                            selectedDrinkFlavor!!,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Text(
                            selectedDrinkFlavor!!,
                            fontWeight = FontWeight.SemiBold
                        )
                        iceChoices.forEach { ice ->
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedDrinkIce == ice,
                                    onClick = { selectedDrinkIce = ice }
                                )
                                Text(ice, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (selectedDrinkFlavor == null) {
                    TextButton(
                        onClick = {
                            drinkDialogProduct = null
                            selectedDrinkFlavor = null
                            selectedDrinkIce = null
                        }
                    ) {
                        Text("Cancelar")
                    }
                } else {
                    Button(
                        enabled = isSodaBottle || selectedDrinkIce != null,
                        onClick = {
                            val account = currentAccount
                            val flavor = selectedDrinkFlavor
                            val ice = selectedDrinkIce

                            if (account != null && flavor != null &&
                                (isSodaBottle || ice != null)
                            ) {
                                scope.launch {
                                    try {
                                        val instructions = if (isSodaBottle) {
                                            "Bebida: $flavor"
                                        } else {
                                            "Bebida: $flavor\nHielo: $ice"
                                        }

                                        repository.addLine(
                                            account.id,
                                            "HIBACHI",
                                            product.name,
                                            pendingAddQuantity,
                                            (product.price * 100).roundToInt(),
                                            instructions = instructions
                                        )

                                        catalogMessage = if (isSodaBottle) {
                                            "Agregado: ${product.name} · $flavor"
                                        } else {
                                            "Agregado: ${product.name} · $flavor · $ice"

                                        }
                                        selectedItemQuantity = 1
                                        pendingAddQuantity = 1
                                    } catch (error: Exception) {
                                        catalogMessage =
                                            error.localizedMessage
                                                ?: "No se pudo agregar la bebida."
                                    }

                                    drinkDialogProduct = null
                                    selectedDrinkFlavor = null
                                    selectedDrinkIce = null
                                }
                            }
                        }
                    ) {
                        Text("Agregar")
                    }
                }
            },
            dismissButton = {
                if (selectedDrinkFlavor != null) {
                    TextButton(
                        onClick = {
                            selectedDrinkFlavor = null
                            selectedDrinkIce = null
                        }
                    ) {
                        Text("Atrás")
                    }
                }
            }
        )
    }

    modifierProduct?.let { product ->
        ProductModifierDialog(
            productName = product.name,
            options = modifierOptions,
            quickInstructions = modifierInstructions,
            specialEnabled = specialInstructionsEnabled,
            initialModifiersJson = modifierEditLine?.modifiersJson ?: "[]",
            initialInstructionsText = modifierEditLine?.instructions?.substringBefore(FREE_COMMENT_MARKER) ?: "",
            initialFreeComment = modifierEditLine?.instructions?.let { freeComment(it) } ?: "",
            onDismiss = { modifierProduct = null; modifierAddJunto = false; modifierEditLine = null },

            onAdd = { extras, notes, comment ->
                val baseCents = (product.price * 100).roundToInt()
                val extrasCents = extras.sumOf {
                    it.option.unitPriceCents * it.quantity
                }

                scope.launch {
                    try {
                        val finalNotes = listOfNotNull(
                            if (modifierAddJunto) "Junto" else null,
                            notes.takeIf { it.isNotBlank() }
                        ).joinToString("\n")

                        val savedInstructions = mergeFreeComment(finalNotes, comment)

                        if (modifierEditLine != null) {
                            repository.updateLineCustomization(
                                modifierEditLine!!.id,
                                extrasToJson(extras),
                                savedInstructions,
                                baseCents + extrasCents
                            )
                        } else {
                            repository.addLine(
                                currentAccount!!.id,
                                catalogMenu,
                                product.name,
                                pendingAddQuantity,
                                baseCents + extrasCents,
                                extrasToJson(extras),
                                savedInstructions
                            )
                        }

                        catalogMessage = if (modifierEditLine != null) {
                            "Personalización actualizada: ${displayCatalogProductName(product, catalogMenu)}"
                        } else if (modifierAddJunto) {
                            "Agregado: ${displayCatalogProductName(product, catalogMenu)} · Junto · Cantidad: $pendingAddQuantity"
                        } else {
                            "Agregado: ${displayCatalogProductName(product, catalogMenu)} · Cantidad: $pendingAddQuantity"
                        }

                        selectedItemQuantity = 1
                        pendingAddQuantity = 1

                    } catch (error: Exception) {
                        catalogMessage = error.localizedMessage
                            ?: "No se pudo agregar el producto."
                    }

                    modifierProduct = null
                    modifierAddJunto = false
                    modifierEditLine = null
                }
            }

        )
    }
}

private const val FREE_COMMENT_MARKER = "\nComentario libre: "

/** Nombre visible del producto en el catálogo, conservando el nombre interno sin cambios. */
private fun displayCatalogProductName(product: CatalogProduct, menu: String): String {
    return if (menu.equals("SUSHI", ignoreCase = true) && product.code.isNotBlank()) {
        "#${product.code} ${product.name}"
    } else {
        product.name
    }
}

/** Añade el número oficial del catálogo a Sushi en la cuenta y en los tickets. */
private fun displayOrderProductName(line: OrderLineEntity): String {
    if (!line.menu.equals("SUSHI", ignoreCase = true)) return line.productName
    val code = YummiCatalog.sushi.firstOrNull {
        it.name.equals(line.productName, ignoreCase = true)
    }?.code ?: return line.productName
    return "#$code ${line.productName}"
}

/** Formats the approved 80 mm kitchen ticket. It intentionally never reads prices. */
private fun buildKitchenOrderTicket(account: AccountEntity, lines: List<OrderLineEntity>): String {
    // Bebidas permanecen en la cuenta, pero se excluyen por completo de la vista previa
    // y del contenido de cocina. La categoría se consulta desde el catálogo, no por precio.
    val kitchenLines = lines.filterNot { line ->
        line.menu.equals("HIBACHI", ignoreCase = true) &&
                YummiCatalog.hibachi.any { product ->
                    product.category.equals("Beverages", ignoreCase = true) &&
                            product.name.equals(line.productName, ignoreCase = true)
                }
    }
    val drinkCount = lines.filter { line ->
        line.menu.equals("HIBACHI", ignoreCase = true) &&
                YummiCatalog.hibachi.any { product ->
                    product.category.equals("Beverages", ignoreCase = true) &&
                            product.name.equals(line.productName, ignoreCase = true)
                }
    }.sumOf { it.quantity }

    if (kitchenLines.isEmpty() && drinkCount == 0) {
        return "NO HAY PRODUCTOS PARA COCINA EN ESTA CUENTA.\n"
    }

    val output = StringBuilder()
    fun rule() { output.append("\n-------------------------------\n") }
    output.append("Yummi Hibachi and Sushi\n\n")
    when (account.source) {
        "TABLE" -> output.append("MESA ${account.tableNumber ?: ""}\n")
        "CALL" -> output.append("*** CALL ***\n")
        "TOGO" -> output.append("*** TOGO ***\n")
        else -> output.append("ORDER\n")
    }
    if (account.source == "CALL") output.append("CALL ${account.tableNumber ?: ""}\n")
    if (account.source == "TOGO") output.append("TOGO ${account.tableNumber ?: ""}\n")
    output.append("\nORDER REQUEST\n")
    fun isJuntoSushi(line: OrderLineEntity): Boolean {
        if (!line.menu.equals("SUSHI", ignoreCase = true)) return false
        val baseInstructions = line.instructions.substringBefore(FREE_COMMENT_MARKER)
        return baseInstructions.split(';', '\n').any { it.trim().equals("Junto", ignoreCase = true) }
    }
    kitchenLines.forEachIndexed { index, line ->
        // Los Sushi marcados "Junto" se agrupan solo cuando son consecutivos.
        // Cualquier otro producto o Sushi sin "Junto" inicia un bloque nuevo.
        val previous = kitchenLines.getOrNull(index - 1)
        val continuesJuntoGroup = previous != null && isJuntoSushi(previous) && isJuntoSushi(line)
        val continuesManualGroup = previous != null && line.sushiGroupId != null && line.sushiGroupId == previous.sushiGroupId
        if (!continuesJuntoGroup && !continuesManualGroup) rule()
        output.append("\n${line.quantity} x ${displayOrderProductName(line).uppercase(Locale.US)}\n")
        if (line.sushiGroupId != null) output.append("  JUNTO\n")
        val extras = runCatching {
            org.json.JSONArray(line.modifiersJson).let { array ->
                (0 until array.length()).mapNotNull { index ->
                    runCatching {
                        array.getJSONObject(index).let { item ->
                            val name = item.optString("name").trim()
                            val quantity = item.optInt("quantity", 1)
                            if (name.isNotBlank() && quantity > 0) "$quantity x ${name.uppercase(Locale.US)}" else null
                        }
                    }.getOrNull()
                }
            }
        }.getOrDefault(emptyList())
        if (extras.isNotEmpty()) {
            output.append("EXTRAS:\n")
            extras.forEach { output.append("  $it\n") }
        }

        // Las instrucciones rápidas se almacenan separadas por punto y coma.
        // La opción especial lleva un prefijo explícito para poder distinguirla.
        val baseInstructions = line.instructions.substringBefore(FREE_COMMENT_MARKER).trim()
        val instructionItems = baseInstructions.split(';', '\n')
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val quickInstructions = instructionItems.filterNot {
            it.startsWith("Instrucciones especiales:", ignoreCase = true)
        }
        val specialInstructions = instructionItems.filter {
            it.startsWith("Instrucciones especiales:", ignoreCase = true)
        }.map {
            it.substringAfter(':').trim()
        }.filter { it.isNotBlank() }
        val freeComment = line.instructions.substringAfter(FREE_COMMENT_MARKER, "").trim()

        if (quickInstructions.isNotEmpty()) {
            output.append("Indications:\n")
            quickInstructions.forEach { output.append("  - ${it.uppercase(Locale.US)}\n") }
        }
        if (specialInstructions.isNotEmpty() || freeComment.isNotBlank()) {
            output.append("Special Instructions:\n")
            specialInstructions.forEach { output.append("  ${it.uppercase(Locale.US)}\n") }
            if (freeComment.isNotBlank()) output.append("  ${freeComment.uppercase(Locale.US)}\n")
        }
    }
    rule()
    if (account.source == "CALL" && !account.customerName.isNullOrBlank()) {
        output.append("\nCUSTOMER: ${account.customerName.uppercase(Locale.US)}\n")
    }
    if (drinkCount > 0) {
        output.append("\n$drinkCount ${if (drinkCount == 1) "Drink" else "Drinks"}\n")
    }
    output.append("\n*** END OF ORDER ***\n")
    if (account.source != "TABLE") {
        output.append("\nThank You for Choosing Yummi!\nWe appreciate your business!\n")
    }
    return output.toString()
}

/** Opens Android's print dialog with the kitchen ticket formatted for a narrow receipt. */

private fun sendTicketToAndroidPrintService(
    context: Context,
    ticket: String,
    jobName: String
) {
    try {
        val printManager =
            context.getSystemService(Context.PRINT_SERVICE) as PrintManager

        // Cargar el logotipo de Yumi
        val logoBitmap = android.graphics.BitmapFactory.decodeResource(
            context.resources,
            R.drawable.yummi_logo
        )

        if (logoBitmap == null) {
            Toast.makeText(
                context,
                "No se pudo cargar el logotipo de Yumi.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        // Convertir el logotipo a Base64 para incrustarlo en el HTML
        val outputStream = java.io.ByteArrayOutputStream()
        logoBitmap.compress(
            android.graphics.Bitmap.CompressFormat.PNG,
            100,
            outputStream
        )
        logoBitmap.recycle()

        val logoBase64 = android.util.Base64.encodeToString(
            outputStream.toByteArray(),
            android.util.Base64.NO_WRAP
        )

        val webView = WebView(context)

        webView.settings.javaScriptEnabled = false

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                val adapter = view.createPrintDocumentAdapter(jobName)

                printManager.print(
                    jobName,
                    adapter,
                    PrintAttributes.Builder().build()
                )
            }
        }

        val safeTicket = ticket
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

        val html = """
            <!doctype html>
            <html>
            <head>
                <meta charset="utf-8">
                <style>
                    @page {
                        margin: 3mm;
                    }

                    body {
                        margin: 0;
                        font-family: monospace;
                        font-size: 10pt;
                    }

                    .logo-container {
                        width: 100%;
                        text-align: center;
                        margin-bottom: 8px;
                    }

                    .logo {
                        width: 75%;
                        max-width: 100%;
                        max-height: 35mm;
                        height: auto;
                        object-fit: contain;
                    }

                    pre {
                        white-space: pre-wrap;
                        overflow-wrap: anywhere;
                    }
                </style>
            </head>
            <body>
                <div class="logo-container">
                    <img
                        class="logo"
                        src="data:image/png;base64,$logoBase64"
                    >
                </div>

                <pre>$safeTicket</pre>
            </body>
            </html>
        """.trimIndent()

        webView.loadDataWithBaseURL(
            null,
            html,
            "text/html",
            "UTF-8",
            null
        )

    } catch (error: Exception) {
        Toast.makeText(
            context,
            "No se pudo abrir la impresión: ${
                error.localizedMessage ?: "error desconocido"
            }",
            Toast.LENGTH_LONG
        ).show()
    }
}


private fun freeComment(instructions: String): String = instructions.substringAfter(FREE_COMMENT_MARKER, "")

private fun mergeFreeComment(instructions: String, comment: String): String {
    val base = instructions.substringBefore(FREE_COMMENT_MARKER).trimEnd()
    return if (comment.isBlank()) base else base + FREE_COMMENT_MARKER + comment.trim()
}

@Composable
private fun OrderLineRow(
    line: OrderLineEntity,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onSaveComment: (String) -> Unit,
    onEdit: () -> Unit,
    selectableSushi: Boolean = false,
    selected: Boolean = false,
    onSelectionChange: (Boolean) -> Unit = {}
) {
    var showCommentEditor by remember(line.id) { mutableStateOf(false) }
    var commentDraft by remember(line.id) { mutableStateOf(freeComment(line.instructions)) }
    Card(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (selectableSushi) Checkbox(checked = selected, onCheckedChange = onSelectionChange)
                Column(Modifier.weight(1f)) {
                    Text("${line.quantity} × ${displayOrderProductName(line)}", fontWeight = FontWeight.SemiBold)
                    if (line.sushiGroupId != null) Text("Junto", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = onDecrement, modifier = Modifier.size(34.dp), contentPadding = PaddingValues(0.dp), shape = RoundedCornerShape(9.dp)) { Text("−", fontSize = 19.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = onIncrement, modifier = Modifier.size(34.dp), contentPadding = PaddingValues(0.dp), shape = RoundedCornerShape(9.dp)) { Text("+", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                }
            }
            runCatching {
                val extras = org.json.JSONArray(line.modifiersJson)
                for (i in 0 until extras.length()) {
                    val item = extras.getJSONObject(i)
                    Text("${item.getInt("quantity")} × ${item.getString("name")}", style = MaterialTheme.typography.bodySmall)
                }
            }
            val baseInstructions = line.instructions.substringBefore(FREE_COMMENT_MARKER)
            if (baseInstructions.isNotBlank()) Text(baseInstructions, style = MaterialTheme.typography.bodySmall)
            if (freeComment(line.instructions).isNotBlank()) Text("Comentario: ${freeComment(line.instructions)}", style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { commentDraft = freeComment(line.instructions); showCommentEditor = true }, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)) {
                Text(if (freeComment(line.instructions).isBlank()) "+ Instrucciones especiales / comentarios" else "Editar instrucciones / comentarios", fontSize = 12.sp)
            }
        }
    }
    if (showCommentEditor) {
        AlertDialog(
            onDismissRequest = { showCommentEditor = false },
            title = { Text("Instrucciones de ${displayOrderProductName(line)}") },
            text = {
                Column {
                    Text("Añade indicaciones para este producto. No modifica su nombre ni elimina la opción «Junto».", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = commentDraft, onValueChange = { commentDraft = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Instrucciones especiales y comentarios") }, minLines = 3, maxLines = 6)
                }
            },
            confirmButton = { TextButton(onClick = { onSaveComment(commentDraft); showCommentEditor = false }) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { showCommentEditor = false }) { Text("Cancelar") } }
        )
    }

}
@Composable
private fun PoweredByChatGPT() {
    val context = LocalContext.current

    AndroidView(
        factory = { viewContext ->
            ImageView(viewContext).apply {
                adjustViewBounds = true
                scaleType = ImageView.ScaleType.FIT_CENTER

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(
                        resources,
                        R.raw.powered_by_chatgpt
                    )

                    val drawable = ImageDecoder.decodeDrawable(source)
                    setImageDrawable(drawable)

                    (drawable as? AnimatedImageDrawable)?.start()
                } else {
                    viewContext.assets.open("powered_by_chatgpt.gif").use {
                        setImageBitmap(BitmapFactory.decodeStream(it))
                    }
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
    )
}
