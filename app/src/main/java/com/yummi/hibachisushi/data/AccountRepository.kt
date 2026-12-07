package com.yummi.hibachisushi.data

import androidx.room.RoomDatabase
import java.util.UUID
import kotlinx.coroutines.flow.Flow

class AccountRepository(private val db: AppDatabase) {
    private val dao = db.accountDao()
    fun observeOpenAccounts(): Flow<List<AccountEntity>> {
        return dao.observeOpenAccounts()
    }

    suspend fun closeAccount(accountId: String): AccountEntity? {
        val account = dao.getAccount(accountId) ?: return null

        val closedAccount = account.copy(
            status = "CLOSED",
            updatedAt = System.currentTimeMillis()
        )

        dao.saveAccount(closedAccount)
        return closedAccount
    }

    suspend fun openOrGetTable(tableNumber: Int): AccountEntity {
        require(tableNumber in 1..16) { "Las mesas válidas son 1–16" }
        return dao.findOpenTable(tableNumber) ?: AccountEntity(
            id = UUID.randomUUID().toString(), source = "TABLE", tableNumber = tableNumber
        ).also { dao.saveAccount(it) }
    }

    suspend fun openOrGetCallSlot(number: Int): AccountEntity = openOrGetServiceSlot("CALL", number)

    suspend fun openOrGetToGoSlot(number: Int): AccountEntity = openOrGetServiceSlot("TOGO", number)

    private suspend fun openOrGetServiceSlot(source: String, number: Int): AccountEntity {
        require(number in 1..10) { "Los espacios válidos son 1–10" }
        return dao.findOpenServiceSlot(source, number) ?: AccountEntity(
            id = UUID.randomUUID().toString(), source = source, tableNumber = number
        ).also { dao.saveAccount(it) }
    }

    suspend fun updateCustomerName(accountId: String, customerName: String): AccountEntity? {
        val account = dao.getAccount(accountId) ?: return null
        val updated = account.copy(customerName = customerName.trim().ifBlank { null }, updatedAt = System.currentTimeMillis())
        dao.saveAccount(updated)
        return updated
    }

    suspend fun createCallDraft(): AccountEntity = AccountEntity(
        id = UUID.randomUUID().toString(), source = "CALL", status = "DRAFT"
    ).also { dao.saveAccount(it) }

    suspend fun addLine(
        accountId: String, menu: String, productName: String, quantity: Int,
        unitPriceCents: Int, modifiersJson: String = "[]", instructions: String = ""
    ): OrderLineEntity {
        require(menu == "HIBACHI" || menu == "SUSHI")
        require(quantity > 0 && unitPriceCents >= 0)
        val line = OrderLineEntity(UUID.randomUUID().toString(), accountId, menu,
            productName, quantity, unitPriceCents, modifiersJson, instructions)
        dao.saveOrIncrementPendingLine(line)
        return line
    }

    suspend fun incrementLine(lineId: String) {
        dao.incrementLineQuantity(lineId, 1)
    }

    suspend fun decrementLine(lineId: String) {
        val line = dao.getLine(lineId) ?: return
        if (line.quantity <= 1) dao.deleteLine(lineId) else dao.decrementLineQuantity(lineId)
    }

    suspend fun updateLineInstructions(lineId: String, instructions: String) {
        dao.updateLineInstructions(lineId, instructions)
    }

    suspend fun updateLineCustomization(
        lineId: String,
        modifiersJson: String,
        instructions: String,
        unitPriceCents: Int
    ) {
        dao.updateLineCustomization(lineId, modifiersJson, instructions, unitPriceCents)
    }

    suspend fun groupSushiLines(lineIds: List<String>) {
        require(lineIds.size >= 2) { "Selecciona al menos dos Sushi consecutivos." }
        dao.setSushiGroup(lineIds, UUID.randomUUID().toString())
    }

    suspend fun ungroupSushiLines(lineIds: List<String>) {
        if (lineIds.isNotEmpty()) dao.setSushiGroup(lineIds, null)
    }

    suspend fun queueKitchenJob(accountId: String, printerName: String, type: String, payload: String) {
        dao.saveKitchenJob(KitchenJobEntity(UUID.randomUUID().toString(), accountId, printerName, type, payload))
    }
}
