
package com.yummi.hibachisushi

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yummi.hibachisushi.data.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.text.NumberFormat
import java.util.Locale

private val modifierCategories = listOf(
    "Sushi",
    "Entrees",
    "Combinations",
    "Yummi Special",
    "Kids Meals",
    "Side Orders",
    "Soba Noodles",
    "Appetizers",
    "Desserts",
    "Salads",
    "Beverages"
)

private fun categoryGroupId(category: String): String {
    return if (category == "Sushi") {
        "yummi-sushi-modifiers"
    } else {
        "yummi-category-" +
                category.lowercase(Locale.US).replace(" ", "-")
    }
}

@Composable
fun ModifierManagerScreen(
    database: AppDatabase,
    focusSection: String = "EXTRAS"
) {
    val dao = database.modifierDao()
    val scope = rememberCoroutineScope()

    val groups by dao.observeGroups().collectAsState(initial = emptyList())

    var selectedCategory by remember { mutableStateOf("Sushi") }
    var categoryExpanded by remember { mutableStateOf(false) }
    var copySourceCategory by remember {
        mutableStateOf("Combinations")
    }
    var copySourceExpanded by remember { mutableStateOf(false) }
    var copyExtras by remember { mutableStateOf(true) }
    var copyInstructions by remember { mutableStateOf(true) }

    val groupId = categoryGroupId(selectedCategory)
    val selected = groups.firstOrNull { it.id == groupId }

    val options by (
            selected?.let { dao.observeOptions(it.id) }
                ?: kotlinx.coroutines.flow.flowOf(emptyList())
            ).collectAsState(initial = emptyList())

    val instructions by (
            selected?.let { dao.observeInstructions(it.id) }
                ?: kotlinx.coroutines.flow.flowOf(emptyList())
            ).collectAsState(initial = emptyList())

    var optionName by remember { mutableStateOf("") }
    var optionPrice by remember { mutableStateOf("0.00") }
    var quickText by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }

    var editingOption by remember {
        mutableStateOf<ModifierOptionEntity?>(null)
    }
    var editOptionName by remember { mutableStateOf("") }
    var editOptionPrice by remember { mutableStateOf("") }

    var editingInstruction by remember {
        mutableStateOf<QuickInstructionEntity?>(null)
    }
    var editInstructionText by remember { mutableStateOf("") }

    // Crear grupos independientes y conservar los modificadores existentes.
    LaunchedEffect(database) {
        val foodCategories = modifierCategories.filter { it != "Sushi" }

        val legacyFoodId = "yummi-food-modifiers"
        val legacyFood = dao.getGroup(legacyFoodId)

        val legacyOptions = dao.observeOptions(legacyFoodId).first()
        val legacyInstructions = dao.observeInstructions(legacyFoodId).first()

        // Se comprueba cuáles son categorías nuevas antes de crearlas.
        val missingCategories = foodCategories.filter { category ->
            dao.getGroup(categoryGroupId(category)) == null
        }.toSet()

        foodCategories.forEach { category ->
            val id = categoryGroupId(category)
            val existing = dao.getGroup(id)

            val group = existing ?: ModifierGroupEntity(
                id = id,
                name = category,
                enabled = legacyFood?.enabled ?: true,
                specialInstructionsEnabled =
                    legacyFood?.specialInstructionsEnabled ?: false
            )

            dao.saveGroup(group)

            // Copiar los elementos del grupo anterior solamente
            // cuando se crea por primera vez la categoría.
            if (category in missingCategories) {
                legacyOptions.forEach { option ->
                    dao.saveOption(
                        option.copy(
                            id = "$id-${option.id}",
                            groupId = id
                        )
                    )
                }

                legacyInstructions.forEach { instruction ->
                    dao.saveInstruction(
                        instruction.copy(
                            id = "$id-${instruction.id}",
                            groupId = id
                        )
                    )
                }
            }

            dao.deleteAssignment(
                "HIBACHI",
                "@CATEGORY:$category"
            )

            dao.saveAssignment(
                ProductModifierAssignmentEntity(
                    id = "yummi-category-assignment-$id",
                    menu = "HIBACHI",
                    productName = "@CATEGORY:$category",
                    groupId = id
                )
            )
        }

        // Sushi conserva su grupo y sus elementos actuales.
        val sushiId = categoryGroupId("Sushi")
        val sushiGroup = dao.getGroup(sushiId)
            ?: ModifierGroupEntity(
                id = sushiId,
                name = "Sushi"
            )

        dao.saveGroup(sushiGroup)

        dao.deleteAssignment(
            "SUSHI",
            "@CATEGORY:Sushi"
        )

        dao.saveAssignment(
            ProductModifierAssignmentEntity(
                id = "yummi-sushi-category",
                menu = "SUSHI",
                productName = "@CATEGORY:Sushi",
                groupId = sushiId
            )
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "ADMINISTRAR EXTRAS",
            style = MaterialTheme.typography.headlineSmall
        )

        Text(
            "Selecciona una categoría para administrar sus extras e indicaciones.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Selector desplegable de categorías.
        Box {
            OutlinedButton(
                onClick = { categoryExpanded = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(selectedCategory.uppercase(Locale.US))
                Spacer(Modifier.weight(1f))
                Text("▼")
            }

            DropdownMenu(
                expanded = categoryExpanded,
                onDismissRequest = { categoryExpanded = false },
                modifier = Modifier.fillMaxWidth()
            ) {
                modifierCategories.forEach { category ->
                    DropdownMenuItem(
                        text = {
                            Text(category.uppercase(Locale.US))
                        },
                        onClick = {
                            selectedCategory = category
                            categoryExpanded = false
                            optionName = ""
                            optionPrice = "0.00"
                            quickText = ""
                            message = null
                        }
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "COPIAR DE OTRA CATEGORÍA",
                    style = MaterialTheme.typography.titleMedium
                )

                Text(
                    "Destino: ${selectedCategory.uppercase(Locale.US)}",
                    color = MaterialTheme.colorScheme.primary
                )

                Box {
                    OutlinedButton(
                        onClick = { copySourceExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Origen: ${copySourceCategory.uppercase(Locale.US)}")
                        Spacer(Modifier.weight(1f))
                        Text("▼")
                    }

                    DropdownMenu(
                        expanded = copySourceExpanded,
                        onDismissRequest = { copySourceExpanded = false }
                    ) {
                        modifierCategories
                            .filter { it != selectedCategory }
                            .forEach { category ->
                                DropdownMenuItem(
                                    text = { Text(category) },
                                    onClick = {
                                        copySourceCategory = category
                                        copySourceExpanded = false
                                    }
                                )
                            }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = copyExtras,
                        onCheckedChange = { copyExtras = it }
                    )
                    Text("Copiar extras")
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = copyInstructions,
                        onCheckedChange = { copyInstructions = it }
                    )
                    Text("Copiar instrucciones rápidas")
                }

                Button(
                    onClick = {
                        scope.launch {
                            if (!copyExtras && !copyInstructions) {
                                message = "Selecciona qué deseas copiar."
                                return@launch
                            }

                            val sourceId = categoryGroupId(copySourceCategory)
                            val destinationId = categoryGroupId(selectedCategory)

                            val sourceGroup = dao.getGroup(sourceId)
                            val destinationGroup = dao.getGroup(destinationId)

                            if (sourceGroup == null || destinationGroup == null) {
                                message = "No se encontraron las categorías."
                                return@launch
                            }

                            var extrasAdded = 0
                            var instructionsAdded = 0

                            if (copyExtras) {
                                val sourceOptions =
                                    dao.observeOptions(sourceId).first()

                                val destinationOptions =
                                    dao.observeOptions(destinationId).first()

                                sourceOptions.forEach { sourceOption ->
                                    val alreadyExists =
                                        destinationOptions.any {
                                            it.name.trim().equals(
                                                sourceOption.name.trim(),
                                                ignoreCase = true
                                            )
                                        }

                                    if (!alreadyExists) {
                                        dao.saveOption(
                                            sourceOption.copy(
                                                id = UUID.randomUUID().toString(),
                                                groupId = destinationId
                                            )
                                        )
                                        extrasAdded++
                                    }
                                }
                            }

                            if (copyInstructions) {
                                val sourceInstructions =
                                    dao.observeInstructions(sourceId).first()

                                val destinationInstructions =
                                    dao.observeInstructions(destinationId).first()

                                var nextInstructionOrder = (destinationInstructions.maxOfOrNull { it.sortOrder } ?: -1) + 1
                                sourceInstructions.forEach { sourceInstruction ->
                                    val alreadyExists =
                                        destinationInstructions.any {
                                            it.text.trim().equals(
                                                sourceInstruction.text.trim(),
                                                ignoreCase = true
                                            )
                                        }

                                    if (!alreadyExists) {
                                        dao.saveInstruction(
                                            sourceInstruction.copy(
                                                id = UUID.randomUUID().toString(),
                                                groupId = destinationId,
                                                sortOrder = nextInstructionOrder++
                                            )
                                        )
                                        instructionsAdded++
                                    }
                                }
                            }

                            message =
                                "Copia completada: $extrasAdded extras y " +
                                        "$instructionsAdded instrucciones agregadas."
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = selected != null &&
                            copySourceCategory != selectedCategory
                ) {
                    Text("COPIAR A ESTA CATEGORÍA")
                }

                Text(
                    "Se agregan los elementos que faltan. Los existentes no se borran ni se modifican.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (selected != null) {
            HorizontalDivider()

            Text(
                "CATEGORÍA: ${selectedCategory.uppercase(Locale.US)}",
                style = MaterialTheme.typography.titleLarge
            )

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Categoría activa")
                Switch(
                    checked = selected.enabled,
                    onCheckedChange = { value ->
                        scope.launch {
                            dao.saveGroup(selected.copy(enabled = value))
                        }
                    }
                )
            }

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Permitir instrucciones especiales")
                Switch(
                    checked = selected.specialInstructionsEnabled,
                    onCheckedChange = { value ->
                        scope.launch {
                            dao.saveGroup(
                                selected.copy(
                                    specialInstructionsEnabled = value
                                )
                            )
                        }
                    }
                )
            }

            HorizontalDivider()

            // EXTRAS
            Text(
                "EXTRAS",
                style = MaterialTheme.typography.titleMedium
            )

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = optionName,
                    onValueChange = { optionName = it },
                    modifier = Modifier.weight(1f),
                    label = { Text("Nombre del extra") },
                    singleLine = true
                )

                OutlinedTextField(
                    value = optionPrice,
                    onValueChange = { optionPrice = it },
                    modifier = Modifier.width(105.dp),
                    label = { Text("Precio ($)") },
                    singleLine = true
                )
            }

            Button(
                onClick = {
                    val cents = optionPrice
                        .toBigDecimalOrNull()
                        ?.movePointRight(2)
                        ?.toInt()

                    if (optionName.isNotBlank() &&
                        cents != null &&
                        cents >= 0
                    ) {
                        scope.launch {
                            dao.saveOption(
                                ModifierOptionEntity(
                                    id = UUID.randomUUID().toString(),
                                    groupId = selected.id,
                                    name = optionName.trim(),
                                    unitPriceCents = cents
                                )
                            )

                            optionName = ""
                            optionPrice = "0.00"
                            message = "Extra guardado"
                        }
                    } else {
                        message = "Revisa el nombre y el precio."
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("AGREGAR EXTRA")
            }

            if (options.isEmpty()) {
                Text(
                    "No hay extras en esta categoría.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            options.forEach { option ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(option.name)
                        Text(
                            NumberFormat.getCurrencyInstance(Locale.US)
                                .format(option.unitPriceCents / 100.0),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Switch(
                        checked = option.enabled,
                        onCheckedChange = { value ->
                            scope.launch {
                                dao.saveOption(option.copy(enabled = value))
                            }
                        }
                    )

                    TextButton(
                        onClick = {
                            editOptionName = option.name
                            editOptionPrice =
                                String.format(
                                    Locale.US,
                                    "%.2f",
                                    option.unitPriceCents / 100.0
                                )
                            editingOption = option
                        }
                    ) {
                        Text("Editar")
                    }

                    TextButton(
                        onClick = {
                            scope.launch {
                                dao.deleteOption(option.id)
                                message = "Extra eliminado"
                            }
                        }
                    ) {
                        Text("Quitar")
                    }
                }

                HorizontalDivider()
            }

            HorizontalDivider()

            // INSTRUCCIONES RÁPIDAS
            Text(
                "INSTRUCCIONES RÁPIDAS",
                style = MaterialTheme.typography.titleMedium
            )

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = quickText,
                    onValueChange = { quickText = it },
                    modifier = Modifier.weight(1f),
                    label = { Text("Ej. SIN CEBOLLA") },
                    singleLine = true
                )

                Button(
                    onClick = {
                        if (quickText.isNotBlank()) {
                            scope.launch {
                                dao.saveInstruction(
                                    QuickInstructionEntity(
                                        id = UUID.randomUUID().toString(),
                                        groupId = selected.id,
                                        text = quickText.trim(),
                                        sortOrder = (instructions.maxOfOrNull { it.sortOrder } ?: -1) + 1
                                    )
                                )
                                quickText = ""
                                message = "Indicación guardada"
                            }
                        }
                    }
                ) {
                    Text("Añadir")
                }
            }

            if (instructions.isEmpty()) {
                Text(
                    "No hay indicaciones en esta categoría.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            instructions.forEachIndexed { index, instruction ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Column {
                        TextButton(
                            enabled = index > 0,
                            onClick = {
                                scope.launch {
                                    val previous = instructions[index - 1]
                                    dao.updateInstructionSortOrder(instruction.id, previous.sortOrder)
                                    dao.updateInstructionSortOrder(previous.id, instruction.sortOrder)
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp)
                        ) { Text("↑") }
                        TextButton(
                            enabled = index < instructions.lastIndex,
                            onClick = {
                                scope.launch {
                                    val next = instructions[index + 1]
                                    dao.updateInstructionSortOrder(instruction.id, next.sortOrder)
                                    dao.updateInstructionSortOrder(next.id, instruction.sortOrder)
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp)
                        ) { Text("↓") }
                    }
                    Text(
                        instruction.text,
                        modifier = Modifier.weight(1f)
                    )

                    Switch(
                        checked = instruction.enabled,
                        onCheckedChange = { value ->
                            scope.launch {
                                dao.saveInstruction(
                                    instruction.copy(enabled = value)
                                )
                            }
                        }
                    )

                    TextButton(
                        onClick = {
                            editInstructionText = instruction.text
                            editingInstruction = instruction
                        }
                    ) {
                        Text("Editar")
                    }

                    TextButton(
                        onClick = {
                            scope.launch {
                                dao.deleteInstruction(instruction.id)
                                message = "Indicación eliminada"
                            }
                        }
                    ) {
                        Text("Quitar")
                    }
                }

                HorizontalDivider()
            }
        } else {
            CircularProgressIndicator()
        }

        message?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }

    // Ventana para editar un extra.
    editingOption?.let { option ->
        AlertDialog(
            onDismissRequest = { editingOption = null },
            title = { Text("EDITAR EXTRA") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = editOptionName,
                        onValueChange = { editOptionName = it },
                        label = { Text("Nombre") },
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = editOptionPrice,
                        onValueChange = { editOptionPrice = it },
                        label = { Text("Precio ($)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cents = editOptionPrice
                            .toBigDecimalOrNull()
                            ?.movePointRight(2)
                            ?.toInt()

                        if (editOptionName.isNotBlank() &&
                            cents != null &&
                            cents >= 0
                        ) {
                            scope.launch {
                                dao.saveOption(
                                    option.copy(
                                        name = editOptionName.trim(),
                                        unitPriceCents = cents
                                    )
                                )
                                editingOption = null
                                message = "Extra actualizado"
                            }
                        }
                    }
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingOption = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Ventana para editar una indicación.
    editingInstruction?.let { instruction ->
        AlertDialog(
            onDismissRequest = { editingInstruction = null },
            title = { Text("EDITAR INDICACIÓN") },
            text = {
                OutlinedTextField(
                    value = editInstructionText,
                    onValueChange = { editInstructionText = it },
                    label = { Text("Indicación") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editInstructionText.isNotBlank()) {
                            scope.launch {
                                dao.saveInstruction(
                                    instruction.copy(
                                        text = editInstructionText.trim()
                                    )
                                )
                                editingInstruction = null
                                message = "Indicación actualizada"
                            }
                        }
                    }
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { editingInstruction = null }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}

data class ChosenExtra(
    val option: ModifierOptionEntity,
    val quantity: Int
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductModifierDialog(
    productName: String,
    options: List<ModifierOptionEntity>,
    quickInstructions: List<QuickInstructionEntity>,
    specialEnabled: Boolean,
    initialModifiersJson: String = "[]",
    initialInstructionsText: String = "",
    initialFreeComment: String = "",
    onDismiss: () -> Unit,
    onAdd: (List<ChosenExtra>, String, String) -> Unit
) {
    val quantities = remember(options, initialModifiersJson) {
        mutableStateMapOf<String, Int>().apply {
            runCatching {
                val array = JSONArray(initialModifiersJson)
                for (index in 0 until array.length()) {
                    val item = array.getJSONObject(index)
                    val name = item.optString("name")
                    val quantity = item.optInt("quantity", 0)
                    val option = options.firstOrNull { it.name.equals(name, true) }
                    if (option != null && quantity > 0) put(option.id, quantity)
                }
            }
        }
    }

    val parsedInstructions = remember(initialInstructionsText) {
        initialInstructionsText.replace('\n', ';').split(';').map { it.trim() }.filter { it.isNotBlank() }
    }
    val selectedInstructions = remember(initialInstructionsText) {
        mutableStateListOf<String>().apply {
            addAll(parsedInstructions.filterNot {
                it.equals("Junto", true) || it.startsWith("Instrucciones especiales:", true)
            })
        }
    }

    var specialSelected by remember(initialInstructionsText) {
        mutableStateOf(parsedInstructions.any { it.startsWith("Instrucciones especiales:", true) })
    }
    var specialText by remember(initialInstructionsText) {
        mutableStateOf(parsedInstructions.firstOrNull { it.startsWith("Instrucciones especiales:", true) }?.substringAfter(':')?.trim() ?: "")
    }

    val money = NumberFormat.getCurrencyInstance(Locale.US)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Personalizar · $productName") },
        text = {
            Column(
                Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (options.isNotEmpty()) {
                    Text(
                        "EXTRAS",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                options.filter { it.enabled }.forEach { option ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(option.name)
                            Text(
                                "${money.format(option.unitPriceCents / 100.0)} c/u",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Row {
                            TextButton(
                                onClick = {
                                    val n = (quantities[option.id] ?: 0) - 1
                                    if (n <= 0) {
                                        quantities.remove(option.id)
                                    } else {
                                        quantities[option.id] = n
                                    }
                                }
                            ) {
                                Text("−")
                            }

                            Text(
                                "${quantities[option.id] ?: 0}",
                                modifier = Modifier.padding(top = 12.dp)
                            )

                            TextButton(
                                onClick = {
                                    quantities[option.id] =
                                        (quantities[option.id] ?: 0) + 1
                                }
                            ) {
                                Text("+")
                            }
                        }
                    }
                }

                val activeInstructions =
                    quickInstructions.filter { it.enabled }

                if (activeInstructions.isNotEmpty()) {
                    HorizontalDivider()

                    Text(
                        "INSTRUCCIONES",
                        style = MaterialTheme.typography.titleMedium
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeInstructions.forEach { item ->
                            val checked = item.text in selectedInstructions

                            if (checked) {
                                Button(
                                    onClick = {
                                        selectedInstructions.remove(item.text)
                                    },
                                    contentPadding = PaddingValues(
                                        horizontal = 14.dp,
                                        vertical = 8.dp
                                    )
                                ) {
                                    Text(item.text)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        selectedInstructions.add(item.text)
                                    },
                                    contentPadding = PaddingValues(
                                        horizontal = 14.dp,
                                        vertical = 8.dp
                                    )
                                ) {
                                    Text(item.text)
                                }
                            }
                        }
                    }
                }

                if (specialEnabled) {
                    HorizontalDivider()

                    Row(Modifier.fillMaxWidth()) {
                        Checkbox(
                            specialSelected,
                            onCheckedChange = { specialSelected = it }
                        )

                        Text(
                            "Instrucciones especiales",
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }

                    if (specialSelected) {
                        OutlinedTextField(
                            value = specialText,
                            onValueChange = { specialText = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Detalle de instrucciones especiales") },
                            minLines = 2
                        )
                    }
                }

                HorizontalDivider()
                var freeComment by remember(initialFreeComment) {
                    mutableStateOf(initialFreeComment)
                }
                Text(
                    "COMENTARIO PARA COCINA",
                    style = MaterialTheme.typography.titleMedium
                )
                OutlinedTextField(
                    value = freeComment,
                    onValueChange = { freeComment = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Escribe aquí un comentario") },
                    placeholder = { Text("Ej. Empacar por separado...") },
                    minLines = 2,
                    maxLines = 4
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val extras = options.mapNotNull { option ->
                        quantities[option.id]
                            ?.takeIf { it > 0 }
                            ?.let { ChosenExtra(option, it) }
                    }

                    val notes = buildList {
                        addAll(selectedInstructions)

                        if (specialSelected && specialText.isNotBlank()) {
                            add(
                                "Instrucciones especiales: ${specialText.trim()}"
                            )
                        }
                    }.joinToString("; ")

                    onAdd(extras, notes, freeComment.trim())
                }
            ) {
                Text("Agregar a la cuenta")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

fun extrasToJson(extras: List<ChosenExtra>): String =
    JSONArray().apply {
        extras.forEach { extra ->
            put(
                JSONObject()
                    .put("name", extra.option.name)
                    .put("quantity", extra.quantity)
                    .put(
                        "unitPriceCents",
                        extra.option.unitPriceCents
                    )
            )
        }
    }.toString()
