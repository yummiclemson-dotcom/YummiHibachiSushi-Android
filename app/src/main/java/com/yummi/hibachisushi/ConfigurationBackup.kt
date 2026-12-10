package com.yummi.hibachisushi

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.room.withTransaction
import com.yummi.hibachisushi.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private object ConfigurationBackup {
    private const val FORMAT = "yummi-hibachi-configuration"
    private const val VERSION = 1

    suspend fun write(context: Context, database: AppDatabase, uri: Uri) = withContext(Dispatchers.IO) {
        val catalog = database.catalogDao().getAllItems()
        val modifier = database.modifierDao()
        val groups = modifier.getAllGroups()
        val options = modifier.getAllOptions()
        val assignments = modifier.getAllAssignments()
        val instructions = modifier.getAllInstructions()

        val root = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("createdAt", System.currentTimeMillis())
            .put("catalog", JSONArray().apply { catalog.forEach { put(it.toJson()) } })
            .put("modifierGroups", JSONArray().apply { groups.forEach { put(it.toJson()) } })
            .put("modifierOptions", JSONArray().apply { options.forEach { put(it.toJson()) } })
            .put("assignments", JSONArray().apply { assignments.forEach { put(it.toJson()) } })
            .put("quickInstructions", JSONArray().apply { instructions.forEach { put(it.toJson()) } })
            .put("printerPreferences", preferencesToJson(context.getSharedPreferences("yummi_printer_settings", Context.MODE_PRIVATE)))
            .put("appPreferences", preferencesToJson(context.getSharedPreferences("yummi_app_settings", Context.MODE_PRIVATE)))

        context.contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter(Charsets.UTF_8).use {
            it.write(root.toString(2))
        }
    }

    suspend fun restore(context: Context, database: AppDatabase, uri: Uri) = withContext(Dispatchers.IO) {
        val json = context.contentResolver.openInputStream(uri)!!.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(json)
        require(root.optString("format") == FORMAT) { "Este archivo no es un respaldo de Yummi Hibachi." }
        require(root.optInt("version", -1) == VERSION) { "La versión de este respaldo no es compatible." }

        val catalog = root.getJSONArray("catalog").toObjects { it.toCatalogItem() }
        val groups = root.getJSONArray("modifierGroups").toObjects { it.toModifierGroup() }
        val options = root.getJSONArray("modifierOptions").toObjects { it.toModifierOption() }
        val assignments = root.getJSONArray("assignments").toObjects { it.toAssignment() }
        val instructions = root.getJSONArray("quickInstructions").toObjects { it.toQuickInstruction() }
        val printerPreferences = root.getJSONObject("printerPreferences")
        val appPreferences = root.getJSONObject("appPreferences")

        require(catalog.isNotEmpty()) { "El respaldo no contiene catálogo." }
        require(catalog.all { it.menu == "HIBACHI" || it.menu == "SUSHI" }) { "El respaldo contiene un menú desconocido." }
        require(groups.map { it.id }.distinct().size == groups.size) { "Hay grupos duplicados en el respaldo." }
        require(options.map { it.id }.distinct().size == options.size) { "Hay extras duplicados en el respaldo." }
        require(assignments.map { it.id }.distinct().size == assignments.size) { "Hay asignaciones duplicadas en el respaldo." }
        require(instructions.map { it.id }.distinct().size == instructions.size) { "Hay indicaciones duplicadas en el respaldo." }

        database.withTransaction {
            database.catalogDao().replaceAll(catalog)
            database.modifierDao().replaceConfiguration(groups, options, assignments, instructions)
        }

        restorePreferences(context.getSharedPreferences("yummi_printer_settings", Context.MODE_PRIVATE), printerPreferences)
        restorePreferences(context.getSharedPreferences("yummi_app_settings", Context.MODE_PRIVATE), appPreferences)
    }

    private fun preferencesToJson(preferences: android.content.SharedPreferences) = JSONObject().apply {
        preferences.all.forEach { (key, value) ->
            when (value) {
                is Boolean -> put(key, JSONObject().put("type", "boolean").put("value", value))
                is Int -> put(key, JSONObject().put("type", "int").put("value", value))
                is Long -> put(key, JSONObject().put("type", "long").put("value", value))
                is Float -> put(key, JSONObject().put("type", "float").put("value", value.toDouble()))
                is String -> put(key, JSONObject().put("type", "string").put("value", value))
            }
        }
    }

    private fun restorePreferences(preferences: android.content.SharedPreferences, json: JSONObject) {
        val editor = preferences.edit().clear()
        val keys = json.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val entry = json.getJSONObject(key)
            when (entry.getString("type")) {
                "boolean" -> editor.putBoolean(key, entry.getBoolean("value"))
                "int" -> editor.putInt(key, entry.getInt("value"))
                "long" -> editor.putLong(key, entry.getLong("value"))
                "float" -> editor.putFloat(key, entry.getDouble("value").toFloat())
                "string" -> editor.putString(key, entry.getString("value"))
            }
        }
        editor.apply()
    }

    private fun CatalogItemEntity.toJson() = JSONObject().put("id", id).put("menu", menu).put("category", category).put("code", code).put("name", name).put("priceCents", priceCents).put("enabled", enabled).put("sortOrder", sortOrder)
    private fun ModifierGroupEntity.toJson() = JSONObject().put("id", id).put("name", name).put("enabled", enabled).put("specialInstructionsEnabled", specialInstructionsEnabled)
    private fun ModifierOptionEntity.toJson() = JSONObject().put("id", id).put("groupId", groupId).put("name", name).put("unitPriceCents", unitPriceCents).put("enabled", enabled)
    private fun ProductModifierAssignmentEntity.toJson() = JSONObject().put("id", id).put("menu", menu).put("productName", productName).put("groupId", groupId)
    private fun QuickInstructionEntity.toJson() = JSONObject().put("id", id).put("groupId", groupId).put("text", text).put("enabled", enabled).put("sortOrder", sortOrder)

    private fun JSONObject.toCatalogItem() = CatalogItemEntity(getString("id"), getString("menu"), getString("category"), getString("code"), getString("name"), getInt("priceCents"), getBoolean("enabled"), getInt("sortOrder"))
    private fun JSONObject.toModifierGroup() = ModifierGroupEntity(getString("id"), getString("name"), getBoolean("enabled"), getBoolean("specialInstructionsEnabled"))
    private fun JSONObject.toModifierOption() = ModifierOptionEntity(getString("id"), getString("groupId"), getString("name"), getInt("unitPriceCents"), getBoolean("enabled"))
    private fun JSONObject.toAssignment() = ProductModifierAssignmentEntity(getString("id"), getString("menu"), getString("productName"), getString("groupId"))
    private fun JSONObject.toQuickInstruction() = QuickInstructionEntity(getString("id"), getString("groupId"), getString("text"), getBoolean("enabled"), getInt("sortOrder"))

    private inline fun <T> JSONArray.toObjects(convert: (JSONObject) -> T): List<T> =
        (0 until length()).map { convert(getJSONObject(it)) }
}

@Composable
fun ConfigurationBackupScreen(database: AppDatabase, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("Guarda la configuración para transferirla a otra tablet.") }
    var busy by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val createBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) scope.launch {
            busy = true
            message = "Creando respaldo..."
            runCatching { ConfigurationBackup.write(context, database, uri) }
                .onSuccess { message = "Respaldo creado correctamente." }
                .onFailure { message = "No se pudo crear el respaldo: ${it.localizedMessage ?: "Error"}" }
            busy = false
        }
    }

    val openBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> pendingRestoreUri = uri }

    pendingRestoreUri?.let { uri ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text("¿Restaurar configuración?") },
            text = { Text("Se reemplazarán el catálogo, extras, indicaciones y preferencias actuales. Las cuentas y órdenes permanecerán intactas. ¿Deseas continuar?") },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        pendingRestoreUri = null
                        scope.launch {
                            busy = true
                            message = "Validando y restaurando configuración..."
                            runCatching { ConfigurationBackup.restore(context, database, uri) }
                                .onSuccess { message = "Configuración restaurada. Cierra y vuelve a abrir la aplicación para actualizar todas las pantallas." }
                                .onFailure { message = "No se restauró la configuración: ${it.localizedMessage ?: "Archivo inválido"}" }
                            busy = false
                        }
                    }
                ) { Text("Restaurar") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { pendingRestoreUri = null }) { Text("Cancelar") }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("COPIAS DE SEGURIDAD", style = MaterialTheme.typography.headlineSmall)
        Text("El respaldo incluye catálogo Hibachi y Sushi, precios, extras, asignaciones, indicaciones rápidas, direcciones de impresoras y tema de la aplicación.")
        Text("No incluye cuentas, órdenes ni historial.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(
            onClick = {
                val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())
                createBackup.launch("yummi-hibachi-backup-$stamp.json")
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Crear respaldo") }
        OutlinedButton(
            onClick = { openBackup.launch(arrayOf("application/json", "text/json", "*/*")) },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Restaurar respaldo") }
        Text(
            "Al restaurar, se reemplazarán los catálogos y ajustes actuales de esta tablet. Las cuentas y órdenes no se modificarán.",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall
        )
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = onBack, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Volver a Administración") }
    }
}
