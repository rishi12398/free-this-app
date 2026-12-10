package com.freethisapp.expenses.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE deleted = 0 AND hidden = 0 ORDER BY date DESC, createdAt DESC")
    fun observeVisible(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun get(id: String): ExpenseEntity?

    @Query("SELECT * FROM expenses WHERE id IN (:ids)")
    suspend fun getAll(ids: List<String>): List<ExpenseEntity>

    /** Everything, including deleted and hidden rows; sync filters by user in Kotlin. */
    @Query("SELECT * FROM expenses")
    suspend fun everything(): List<ExpenseEntity>

    @Upsert suspend fun upsert(rows: List<ExpenseEntity>)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories") fun observe(): Flow<List<CategoryEntity>>
    @Query("SELECT * FROM categories WHERE id IN (:ids)") suspend fun get(ids: List<String>): List<CategoryEntity>
    @Query("SELECT COUNT(*) FROM categories") suspend fun count(): Int
    @Upsert suspend fun upsert(rows: List<CategoryEntity>)
}

@Dao
interface MemberDao {
    @Query("SELECT * FROM members ORDER BY isMe DESC, userName") fun observe(): Flow<List<MemberEntity>>
    @Query("SELECT * FROM members WHERE userName = :name") suspend fun get(name: String): MemberEntity?
    @Query("SELECT * FROM members WHERE deviceId = :deviceId") suspend fun byDevice(deviceId: String): MemberEntity?
    @Upsert suspend fun upsert(rows: List<MemberEntity>)
    @Query("DELETE FROM members WHERE userName = :name AND isMe = 0") suspend fun delete(name: String)
}

@Dao
interface RuleDao {
    @Query("SELECT * FROM rules ORDER BY createdAt") fun observe(): Flow<List<RuleEntity>>
    @Upsert suspend fun upsert(rows: List<RuleEntity>)
    @Query("DELETE FROM rules WHERE id = :id") suspend fun delete(id: String)
}

@Dao
interface GroupDao {
    @Query("SELECT * FROM saved_groups ORDER BY name") fun observe(): Flow<List<GroupEntity>>
    @Upsert suspend fun upsert(rows: List<GroupEntity>)
    @Query("DELETE FROM saved_groups WHERE id = :id") suspend fun delete(id: String)
}

@Database(
    entities = [ExpenseEntity::class, CategoryEntity::class, MemberEntity::class, RuleEntity::class, GroupEntity::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class ExpensesDatabase : RoomDatabase() {
    abstract fun expenses(): ExpenseDao
    abstract fun categories(): CategoryDao
    abstract fun members(): MemberDao
    abstract fun rules(): RuleDao
    abstract fun groups(): GroupDao

    companion object {
        fun create(context: Context): ExpensesDatabase =
            Room.databaseBuilder(context, ExpensesDatabase::class.java, "expenses.db").build()
    }
}
