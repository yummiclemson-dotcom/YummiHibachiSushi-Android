package com.yummi.hibachisushi.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val source: String, // TABLE or CALL
    val tableNumber: Int? = null,
    val customerName: String? = null,
    val dailyOrderNumber: String? = null,
    val status: String = "OPEN", // OPEN or CLOSED
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "order_lines")
data class OrderLineEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val menu: String, // HIBACHI or SUSHI
    val productName: String,
    val quantity: Int,
    val unitPriceCents: Int,
    val modifiersJson: String = "[]",
    val instructions: String = "",
    val kitchenState: String = "PENDING", // PENDING, SENT, CANCELLED
    val createdAt: Long = System.currentTimeMillis(),
    val sushiGroupId: String? = null
)

@Entity(tableName = "kitchen_jobs")
data class KitchenJobEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val printerName: String,
    val jobType: String, // ORDER, MODIFICATION, CANCELLATION, TEST
    val payload: String,
    val state: String = "QUEUED",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "modifier_groups")
data class ModifierGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val enabled: Boolean = true,
    val specialInstructionsEnabled: Boolean = false
)

@Entity(tableName = "modifier_options")
data class ModifierOptionEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val name: String,
    val unitPriceCents: Int,
    val enabled: Boolean = true
)

@Entity(tableName = "product_modifier_assignments")
data class ProductModifierAssignmentEntity(
    @PrimaryKey val id: String,
    val menu: String,
    val productName: String,
    val groupId: String
)

@Entity(tableName = "quick_instructions")
data class QuickInstructionEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val text: String,
    val enabled: Boolean = true,
    val sortOrder: Int = 0
)
