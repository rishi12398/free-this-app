package com.freethisapp.expenses.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.freethisapp.expenses.core.model.Category
import com.freethisapp.expenses.core.model.CategoryKind
import com.freethisapp.expenses.core.model.CategoryShare
import com.freethisapp.expenses.core.model.EntryType
import com.freethisapp.expenses.core.model.Expense
import com.freethisapp.expenses.core.model.Member
import com.freethisapp.expenses.core.model.Rule
import com.freethisapp.expenses.core.model.SavedGroup
import com.freethisapp.expenses.core.model.UserShare
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val type: String,
    val amount: Long,
    val date: Long,
    val merchant: String,
    val note: String,
    val categories: List<CategoryShare>,
    val paidBy: String,
    val shares: List<UserShare>,
    val tags: Set<String>,
    val refundOf: String?,
    val everInvolved: Set<String>,
    val createdAt: Long,
    val updatedAt: Long,
    val updatedBy: String,
    val deleted: Boolean,
    val receipt: String?,
    val hidden: Boolean,
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val icon: String,
    val color: Long,
    val kind: String,
    val updatedAt: Long,
    val deleted: Boolean,
)

@Entity(tableName = "members")
data class MemberEntity(
    @PrimaryKey val userName: String,
    val isMe: Boolean,
    val deviceId: String?,
    val publicKey: String?,
    val lastSyncAt: Long?,
)

@Entity(tableName = "rules")
data class RuleEntity(
    @PrimaryKey val id: String,
    val contains: String,
    val categoryId: String?,
    val tags: Set<String>,
    val createdAt: Long,
)

@Entity(tableName = "saved_groups")
data class GroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val categoryIds: Set<String>,
    val tags: Set<String>,
)

class Converters {
    private val json = Json { ignoreUnknownKeys = true }
    private val catList = ListSerializer(CategoryShare.serializer())
    private val userList = ListSerializer(UserShare.serializer())
    private val strSet = SetSerializer(String.serializer())

    @TypeConverter fun fromCats(v: List<CategoryShare>): String = json.encodeToString(catList, v)
    @TypeConverter fun toCats(v: String): List<CategoryShare> = json.decodeFromString(catList, v)
    @TypeConverter fun fromUsers(v: List<UserShare>): String = json.encodeToString(userList, v)
    @TypeConverter fun toUsers(v: String): List<UserShare> = json.decodeFromString(userList, v)
    @TypeConverter fun fromSet(v: Set<String>): String = json.encodeToString(strSet, v)
    @TypeConverter fun toSet(v: String): Set<String> = json.decodeFromString(strSet, v)
}

fun ExpenseEntity.toModel() = Expense(
    id, EntryType.valueOf(type), amount, date, merchant, note, categories, paidBy, shares, tags, refundOf,
    everInvolved, createdAt, updatedAt, updatedBy, deleted, receipt, hidden,
)

fun Expense.toEntity() = ExpenseEntity(
    id, type.name, amount, date, merchant, note, categories, paidBy, shares, tags, refundOf,
    everInvolved, createdAt, updatedAt, updatedBy, deleted, receipt, hidden,
)

fun CategoryEntity.toModel() = Category(id, name, icon, color, CategoryKind.valueOf(kind), updatedAt, deleted)
fun Category.toEntity() = CategoryEntity(id, name, icon, color, kind.name, updatedAt, deleted)
fun MemberEntity.toModel() = Member(userName, isMe, deviceId, publicKey, lastSyncAt)
fun Member.toEntity() = MemberEntity(userName, isMe, deviceId, publicKey, lastSyncAt)
fun RuleEntity.toModel() = Rule(id, contains, categoryId, tags, createdAt)
fun Rule.toEntity() = RuleEntity(id, contains, categoryId, tags, createdAt)
fun GroupEntity.toModel() = SavedGroup(id, name, categoryIds, tags)
fun SavedGroup.toEntity() = GroupEntity(id, name, categoryIds, tags)
