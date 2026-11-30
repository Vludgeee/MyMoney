package ai.mymoney.domain

import java.time.LocalDate

enum class OperationType { INCOME, EXPENSE }

enum class CategoryKind { SYSTEM, USER }

/**
 * Категория — самостоятельная сущность. Системная или своя.
 * Лимит привязывается к категории, но категория может жить без лимита.
 */
data class Category(
    val id: String,
    val name: String,
    val kind: CategoryKind = CategoryKind.SYSTEM,
    val icon: String? = null,
    val color: String? = null,
    val pinned: Boolean = false,
)

/**
 * Операция. Хранит id категории и снимок названия на момент создания:
 * переименование категории не меняет историю.
 */
data class Operation(
    val id: String,
    val type: OperationType,
    val amountCents: Long,          // всегда положительное
    val date: LocalDate,
    val categoryId: String,
    val categoryNameSnapshot: String,
    val note: String = "",
    val isOneOff: Boolean = false,  // разовая: не попадает в лимит
)

/**
 * Лимит — сумма и даты, привязанные к категории.
 * endDate == null означает «постоянный лимит».
 * archived + returnedCents — после закрытия/истечения.
 */
data class Limit(
    val id: String,
    val categoryId: String,
    val amountCents: Long,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val archived: Boolean = false,
    val returnedCents: Long = 0,
)

data class PotOperation(
    val id: String,
    val amountCents: Long,  // + пополнение, − снятие
    val date: LocalDate,
)

data class Pot(
    val id: String,
    val name: String,
    val goalCents: Long? = null,
    val ops: List<PotOperation> = emptyList(),
) {
    val balanceCents: Long get() = ops.sumOf { it.amountCents }
}

/**
 * Всё состояние приложения — неизменяемый срез, по которому считаются расчёты.
 */
data class Ledger(
    val categories: List<Category> = emptyList(),
    val operations: List<Operation> = emptyList(),
    val limits: List<Limit> = emptyList(),
    val pots: List<Pot> = emptyList(),
)

/** Действует ли лимит на дату today: начало включительно, конец исключительно. */
fun Limit.isActiveOn(today: LocalDate): Boolean =
    !archived && !today.isBefore(startDate) && (endDate == null || !today.isAfter(endDate))
