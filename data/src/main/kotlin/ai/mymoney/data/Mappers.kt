package ai.mymoney.data

import ai.mymoney.domain.Category
import ai.mymoney.domain.CategoryKind
import ai.mymoney.domain.Ledger
import ai.mymoney.domain.Limit
import ai.mymoney.domain.Operation
import ai.mymoney.domain.OperationType
import ai.mymoney.domain.Pot
import ai.mymoney.domain.PotOperation
import java.time.LocalDate

private const val SYSTEM = "SYSTEM"
private const val USER = "USER"

fun toDto(ledger: Ledger): ExportDto = ExportDto(
    categories = ledger.categories.map { it.toDto() },
    operations = ledger.operations.map { it.toDto() },
    limits = ledger.limits.map { it.toDto() },
    pots = ledger.pots.map { it.toDto() },
)

fun ExportDto.toDomain(): Ledger = Ledger(
    categories = categories.map { it.toDomain() },
    operations = operations.map { it.toDomain() },
    limits = limits.map { it.toDomain() },
    pots = pots.map { it.toDomain() },
)

private fun Category.toDto() = CategoryDto(
    id = id, name = name,
    kind = if (kind == CategoryKind.SYSTEM) SYSTEM else USER,
    icon = icon, color = color, pinned = pinned,
)

private fun CategoryDto.toDomain() = Category(
    id = id, name = name,
    kind = if (kind == SYSTEM) CategoryKind.SYSTEM else CategoryKind.USER,
    icon = icon, color = color, pinned = pinned,
)

private fun Operation.toDto() = OperationDto(
    id = id, type = type.name, amountCents = amountCents,
    date = date.toString(), categoryId = categoryId, categoryName = categoryNameSnapshot,
    note = note, isOneOff = isOneOff,
)

private fun OperationDto.toDomain() = Operation(
    id = id, type = OperationType.valueOf(type), amountCents = amountCents,
    date = LocalDate.parse(date), categoryId = categoryId, categoryNameSnapshot = categoryName,
    note = note, isOneOff = isOneOff,
)

private fun Limit.toDto() = LimitDto(
    id = id, categoryId = categoryId, amountCents = amountCents,
    startDate = startDate.toString(), endDate = endDate?.toString(),
    archived = archived, returnedCents = returnedCents,
)

private fun LimitDto.toDomain() = Limit(
    id = id, categoryId = categoryId, amountCents = amountCents,
    startDate = LocalDate.parse(startDate), endDate = endDate?.let(LocalDate::parse),
    archived = archived, returnedCents = returnedCents,
)

private fun Pot.toDto() = PotDto(
    id = id, name = name, goalCents = goalCents,
    ops = ops.map { PotOperationDto(id = it.id, amountCents = it.amountCents, date = it.date.toString()) },
)

private fun PotDto.toDomain() = Pot(
    id = id, name = name, goalCents = goalCents,
    ops = ops.map { PotOperation(id = it.id, amountCents = it.amountCents, date = LocalDate.parse(it.date)) },
)
