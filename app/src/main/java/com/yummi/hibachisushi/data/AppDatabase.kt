package com.yummi.hibachisushi.data

import androidx.room.Database
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import androidx.room.Index
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(
    tableName = "catalog_items",
    indices = [Index(value = ["menu", "category"])]
)
data class CatalogItemEntity(
    @PrimaryKey val id: String,
    val menu: String,
    val category: String,
    val code: String,
    val name: String,
    val priceCents: Int,
    val enabled: Boolean = true,
    val sortOrder: Int = 0
)
@Dao
interface AccountDao {
    @Query("""
    SELECT accounts.*
    FROM accounts
    WHERE accounts.status = 'OPEN'
    AND EXISTS (
        SELECT 1
        FROM order_lines
        WHERE order_lines.accountId = accounts.id
    )
    ORDER BY accounts.source, accounts.tableNumber
""")
    fun observeOpenAccounts(): Flow<List<AccountEntity>>
    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1") suspend fun getAccount(id: String): AccountEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveAccount(account: AccountEntity)
    @Query("SELECT * FROM order_lines WHERE accountId = :accountId ORDER BY createdAt") fun observeLines(accountId: String): Flow<List<OrderLineEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveLine(line: OrderLineEntity)
    @Query("SELECT * FROM order_lines WHERE accountId = :accountId AND menu = :menu AND productName = :productName AND unitPriceCents = :unitPriceCents AND modifiersJson = :modifiersJson AND instructions = :instructions AND kitchenState = 'PENDING' ORDER BY createdAt LIMIT 1")
    suspend fun findMatchingPendingLine(accountId: String, menu: String, productName: String, unitPriceCents: Int, modifiersJson: String, instructions: String): OrderLineEntity?
    @Query("UPDATE order_lines SET quantity = quantity + :quantity WHERE id = :lineId")
    suspend fun incrementLineQuantity(lineId: String, quantity: Int)
    @Query("SELECT * FROM order_lines WHERE id = :lineId LIMIT 1")
    suspend fun getLine(lineId: String): OrderLineEntity?
    @Query("UPDATE order_lines SET quantity = quantity - 1 WHERE id = :lineId AND quantity > 1")
    suspend fun decrementLineQuantity(lineId: String)
    @Query("DELETE FROM order_lines WHERE id = :lineId")
    suspend fun deleteLine(lineId: String)
    @Query("UPDATE order_lines SET instructions = :instructions WHERE id = :lineId")
    suspend fun updateLineInstructions(lineId: String, instructions: String)
    @Query("UPDATE order_lines SET modifiersJson = :modifiersJson, instructions = :instructions, unitPriceCents = :unitPriceCents WHERE id = :lineId")
    suspend fun updateLineCustomization(lineId: String, modifiersJson: String, instructions: String, unitPriceCents: Int)
    @Query("UPDATE order_lines SET sushiGroupId = :groupId WHERE id IN (:lineIds)")
    suspend fun setSushiGroup(lineIds: List<String>, groupId: String?)
    @Transaction
    suspend fun saveOrIncrementPendingLine(line: OrderLineEntity) {
        if (line.menu == "SUSHI") {
            // Sushi: cada agregado permanece como una línea independiente.
            saveLine(line)
        } else {
            // Hibachi y demás menús conservan el agrupamiento actual.
            val existing = findMatchingPendingLine(line.accountId, line.menu, line.productName, line.unitPriceCents, line.modifiersJson, line.instructions)
            if (existing == null) saveLine(line) else incrementLineQuantity(existing.id, line.quantity)
        }
    }
    @Query("UPDATE order_lines SET kitchenState = :state WHERE id = :lineId") suspend fun setLineState(lineId: String, state: String)
    @Query("SELECT * FROM kitchen_jobs WHERE state IN ('QUEUED','RETRY','UNCERTAIN') ORDER BY createdAt") fun observePendingKitchenJobs(): Flow<List<KitchenJobEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveKitchenJob(job: KitchenJobEntity)
    @Query("SELECT * FROM accounts WHERE source='TABLE' AND tableNumber=:number AND status='OPEN' LIMIT 1") suspend fun findOpenTable(number: Int): AccountEntity?
    @Query("SELECT * FROM accounts WHERE source=:source AND tableNumber=:number AND status='OPEN' LIMIT 1") suspend fun findOpenServiceSlot(source: String, number: Int): AccountEntity?
}
@Dao
interface CatalogDao {

    @Query("SELECT * FROM catalog_items WHERE menu = :menu AND enabled = 1 ORDER BY sortOrder, name")
    fun observeItems(menu: String): Flow<List<CatalogItemEntity>>

    @Query("SELECT * FROM catalog_items WHERE menu = :menu AND category = :category AND enabled = 1 ORDER BY sortOrder, name")
    fun observeCategoryItems(menu: String, category: String): Flow<List<CatalogItemEntity>>

    @Query("SELECT * FROM catalog_items")
    suspend fun getAllItems(): List<CatalogItemEntity>

    @Query("SELECT COUNT(*) FROM catalog_items")
    suspend fun countItems(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertInitialItems(items: List<CatalogItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveItem(item: CatalogItemEntity)

    @Query("UPDATE catalog_items SET enabled = 0 WHERE id = :id")
    suspend fun disableItem(id: String)

    @Query("DELETE FROM catalog_items")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CatalogItemEntity>)

    @Transaction
    suspend fun replaceAll(items: List<CatalogItemEntity>) {
        deleteAll()
        insertAll(items)
    }
}
@Dao
interface ModifierDao {
    @Query("SELECT * FROM modifier_groups ORDER BY name") fun observeGroups(): Flow<List<ModifierGroupEntity>>
    @Query("SELECT * FROM modifier_groups") suspend fun getAllGroups(): List<ModifierGroupEntity>
    @Query("SELECT * FROM modifier_options") suspend fun getAllOptions(): List<ModifierOptionEntity>
    @Query("SELECT * FROM product_modifier_assignments") suspend fun getAllAssignments(): List<ProductModifierAssignmentEntity>
    @Query("SELECT * FROM quick_instructions") suspend fun getAllInstructions(): List<QuickInstructionEntity>
    @Query("SELECT * FROM modifier_groups WHERE id=:id LIMIT 1") suspend fun getGroup(id: String): ModifierGroupEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveGroup(group: ModifierGroupEntity)
    @Query("SELECT * FROM modifier_options WHERE groupId=:groupId ORDER BY name") fun observeOptions(groupId: String): Flow<List<ModifierOptionEntity>>
    @Query("SELECT * FROM modifier_options WHERE groupId=:groupId AND enabled=1 ORDER BY name") suspend fun getEnabledOptions(groupId: String): List<ModifierOptionEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveOption(option: ModifierOptionEntity)
    @Query("DELETE FROM modifier_options WHERE id=:id") suspend fun deleteOption(id: String)
    @Query("SELECT * FROM product_modifier_assignments WHERE menu=:menu AND productName=:productName LIMIT 1") suspend fun getAssignment(menu: String, productName: String): ProductModifierAssignmentEntity?
    @Query("SELECT * FROM product_modifier_assignments WHERE menu=:menu AND productName=:categoryKey LIMIT 1") suspend fun getCategoryAssignment(menu: String, categoryKey: String): ProductModifierAssignmentEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAssignment(assignment: ProductModifierAssignmentEntity)
    @Query("DELETE FROM product_modifier_assignments WHERE menu=:menu AND productName=:productName") suspend fun deleteAssignment(menu: String, productName: String)
    @Query("SELECT * FROM quick_instructions WHERE groupId=:groupId ORDER BY sortOrder, rowid") fun observeInstructions(groupId: String): Flow<List<QuickInstructionEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveInstruction(instruction: QuickInstructionEntity)
    @Query("DELETE FROM quick_instructions WHERE id=:id") suspend fun deleteInstruction(id: String)
    @Query("UPDATE quick_instructions SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateInstructionSortOrder(id: String, sortOrder: Int)

    @Query("DELETE FROM quick_instructions") suspend fun deleteAllInstructions()
    @Query("DELETE FROM product_modifier_assignments") suspend fun deleteAllAssignments()
    @Query("DELETE FROM modifier_options") suspend fun deleteAllOptions()
    @Query("DELETE FROM modifier_groups") suspend fun deleteAllGroups()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(items: List<ModifierGroupEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOptions(items: List<ModifierOptionEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssignments(items: List<ProductModifierAssignmentEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInstructions(items: List<QuickInstructionEntity>)

    @Transaction
    suspend fun replaceConfiguration(
        groups: List<ModifierGroupEntity>,
        options: List<ModifierOptionEntity>,
        assignments: List<ProductModifierAssignmentEntity>,
        instructions: List<QuickInstructionEntity>
    ) {
        deleteAllInstructions()
        deleteAllAssignments()
        deleteAllOptions()
        deleteAllGroups()
        if (groups.isNotEmpty()) insertGroups(groups)
        if (options.isNotEmpty()) insertOptions(options)
        if (assignments.isNotEmpty()) insertAssignments(assignments)
        if (instructions.isNotEmpty()) insertInstructions(instructions)
    }
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS modifier_groups (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, enabled INTEGER NOT NULL, specialInstructionsEnabled INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS modifier_options (id TEXT NOT NULL PRIMARY KEY, groupId TEXT NOT NULL, name TEXT NOT NULL, unitPriceCents INTEGER NOT NULL, enabled INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS product_modifier_assignments (id TEXT NOT NULL PRIMARY KEY, menu TEXT NOT NULL, productName TEXT NOT NULL, groupId TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS quick_instructions (id TEXT NOT NULL PRIMARY KEY, groupId TEXT NOT NULL, text TEXT NOT NULL, enabled INTEGER NOT NULL)")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE order_lines ADD COLUMN sushiGroupId TEXT")
    }
}
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS catalog_items (
                id TEXT NOT NULL PRIMARY KEY,
                menu TEXT NOT NULL,
                category TEXT NOT NULL,
                code TEXT NOT NULL,
                name TEXT NOT NULL,
                priceCents INTEGER NOT NULL,
                enabled INTEGER NOT NULL,
                sortOrder INTEGER NOT NULL
            )
        """)
        db.execSQL("""
            CREATE INDEX IF NOT EXISTS index_catalog_items_menu_category
            ON catalog_items (menu, category)
        """)
    }
}
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE quick_instructions ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
        db.execSQL("""
            UPDATE quick_instructions
            SET sortOrder = (
                SELECT COUNT(*) - 1
                FROM quick_instructions AS earlier
                WHERE earlier.groupId = quick_instructions.groupId
                  AND earlier.rowid <= quick_instructions.rowid
            )
        """)
    }
}

@Database(
    entities = [
        AccountEntity::class,
        OrderLineEntity::class,
        KitchenJobEntity::class,
        ModifierGroupEntity::class,
        ModifierOptionEntity::class,
        ProductModifierAssignmentEntity::class,
        QuickInstructionEntity::class,
        CatalogItemEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao
    abstract fun accountDao(): AccountDao
    abstract fun modifierDao(): ModifierDao
}