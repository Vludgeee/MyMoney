package ai.mymoney.data

import ai.mymoney.domain.Category
import ai.mymoney.domain.CategoryKind
import ai.mymoney.domain.Ledger
import ai.mymoney.domain.Limit
import ai.mymoney.domain.Operation
import ai.mymoney.domain.OperationType
import ai.mymoney.domain.Pot
import ai.mymoney.domain.PotOperation
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.YearMonth

object ExportImport {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun export(ledger: Ledger): String = json.encodeToString(ExportDto.serializer(), toDto(ledger))

    fun import(text: String): Ledger = json.decodeFromString(ExportDto.serializer(), text).toDomain()

    /** Импорт старого формата SeaVerse. Возвращает результат и сводку. */
    fun importLegacy(text: String): MigrationResult {
        val legacy = json.decodeFromString(LegacyExport.serializer(), text)
        return migrateLegacy(legacy)
    }
}

data class MigrationResult(
    val ledger: Ledger,
    val operations: Int,
    val limits: Int,
    val pots: Int,
    val categories: Int,
    val skippedOperations: Int,
)

/** Системные категории, знакомые старой версии, — помечаем как SYSTEM. */
private val SYSTEM_NAMES = setOf(
    "Еда", "Транспорт", "Жилье", "Жильё", "Развлечения", "Здоровье", "Другое",
    "Аванс", "Зарплата", "Фриланс",
)

private fun migrateLegacy(legacy: LegacyExport): MigrationResult {
    val categories = LinkedHashMap<String, Category>()
    val operations = mutableListOf<Operation>()
    val limits = mutableListOf<Limit>()
    var skipped = 0

    fun categoryFor(name: String): Category =
        categories.getOrPut(name.trim()) {
            Category(
                id = "c-${categories.size + 1}",
                name = name.trim(),
                kind = if (name.trim() in SYSTEM_NAMES) CategoryKind.SYSTEM else CategoryKind.USER,
            )
        }

    for (tx in legacy.tx) {
        val type = when (tx.type) {
            "income" -> OperationType.INCOME
            "expense" -> OperationType.EXPENSE
            else -> null
        }
        val date = tx.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val cat = tx.cat?.trim().orEmpty()
        if (type == null || date == null || cat.isEmpty() || tx.amount <= 0) {
            skipped++
            continue
        }
        val category = categoryFor(cat)
        operations += Operation(
            id = tx.id ?: "m-${operations.size + 1}",
            type = type,
            amountCents = tx.amount,
            date = date,
            categoryId = category.id,
            categoryNameSnapshot = cat,
            note = tx.note.orEmpty(),
            isOneOff = tx.one == 1,
        )
    }

    for (l in legacy.limits) {
        val cat = l.cat?.trim().orEmpty()
        val month = l.key?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
        if (cat.isEmpty() || month == null || l.limit <= 0) {
            skipped++
            continue
        }
        val category = categoryFor(cat)
        val start = month.atDay(1)
        val end = if (l.perm) null else month.atEndOfMonth()
        limits += Limit(
            id = l.id ?: "lim-${limits.size + 1}",
            categoryId = category.id,
            amountCents = l.limit,
            startDate = start,
            endDate = end,
        )
    }

    val pot = legacy.sav?.let { sav ->
        var idx = 0
        val ops = sav.ops.mapNotNull { op ->
            val date = op.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (date == null) return@mapNotNull null
            PotOperation(
                id = "po-${++idx}",
                amountCents = op.amount,
                date = date,
            )
        }
        Pot(id = "pot-1", name = sav.title?.takeIf { it.isNotBlank() } ?: "Накопления", ops = ops)
    }

    val ledger = Ledger(
        categories = categories.values.toList(),
        operations = operations,
        limits = limits,
        pots = listOfNotNull(pot),
    )
    return MigrationResult(
        ledger = ledger,
        operations = operations.size,
        limits = limits.size,
        pots = if (pot != null) 1 else 0,
        categories = categories.size,
        skippedOperations = skipped,
    )
}
