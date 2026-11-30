package ai.mymoney.data

import kotlinx.serialization.Serializable

// ==== Новый канонический формат экспорта ====

@Serializable
data class ExportDto(
    val format: String = "mymoney",
    val version: Int = 1,
    val categories: List<CategoryDto> = emptyList(),
    val operations: List<OperationDto> = emptyList(),
    val limits: List<LimitDto> = emptyList(),
    val pots: List<PotDto> = emptyList(),
)

@Serializable
data class CategoryDto(
    val id: String,
    val name: String,
    val kind: String,               // SYSTEM | USER
    val icon: String? = null,
    val color: String? = null,
    val pinned: Boolean = false,
)

@Serializable
data class OperationDto(
    val id: String,
    val type: String,               // INCOME | EXPENSE
    val amountCents: Long,
    val date: String,               // ISO-8601
    val categoryId: String,
    val categoryName: String,
    val note: String = "",
    val isOneOff: Boolean = false,
)

@Serializable
data class LimitDto(
    val id: String,
    val categoryId: String,
    val amountCents: Long,
    val startDate: String,
    val endDate: String? = null,    // null = постоянный
    val archived: Boolean = false,
    val returnedCents: Long = 0,
)

@Serializable
data class PotDto(
    val id: String,
    val name: String,
    val goalCents: Long? = null,
    val ops: List<PotOperationDto> = emptyList(),
)

@Serializable
data class PotOperationDto(
    val id: String,
    val amountCents: Long,
    val date: String,
)

// ==== Старый формат SeaVerse (импорт) ====

@Serializable
data class LegacyExport(
    val schemaVersion: Int = 1,
    val unit: String = "cents",
    val tx: List<LegacyTx> = emptyList(),
    val limits: List<LegacyLimit> = emptyList(),
    val sav: LegacySav? = null,
)

@Serializable
data class LegacyTx(
    val id: String? = null,
    val type: String? = null,
    val amount: Long = 0,
    val date: String? = null,
    val cat: String? = null,
    val note: String? = null,
    val lim: String? = null,
    val one: Int = 0,
)

@Serializable
data class LegacyLimit(
    val id: String? = null,
    val key: String? = null,
    val cat: String? = null,
    val limit: Long = 0,
    val perm: Boolean = false,
    val from: String? = null,
    val base: Long = 0,
    val over: Map<String, Long> = emptyMap(),
    val skip: Map<String, Boolean> = emptyMap(),
)

@Serializable
data class LegacySav(
    val title: String? = null,
    val ops: List<LegacySavOp> = emptyList(),
)

@Serializable
data class LegacySavOp(
    val date: String? = null,
    val amount: Long = 0,
    val title: String? = null,
)
