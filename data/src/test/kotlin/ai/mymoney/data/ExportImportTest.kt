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
import kotlin.test.Test
import kotlin.test.assertEquals

class ExportImportTest {

    private fun sampleLedger() = Ledger(
        categories = listOf(
            Category("cat-food", "Еда", CategoryKind.SYSTEM, pinned = true),
            Category("cat-ozon", "Озон", CategoryKind.USER),
        ),
        operations = listOf(
            Operation(
                id = "op-1", type = OperationType.INCOME, amountCents = 10_000_000L,
                date = LocalDate.of(2026, 11, 5), categoryId = "cat-inc",
                categoryNameSnapshot = "Зарплата",
            ),
            Operation(
                id = "op-2", type = OperationType.EXPENSE, amountCents = 500_000L,
                date = LocalDate.of(2026, 11, 10), categoryId = "cat-food",
                categoryNameSnapshot = "Еда", note = "продукты",
            ),
        ),
        limits = listOf(
            Limit("lim-1", "cat-food", 1_500_000L, LocalDate.of(2026, 11, 1), endDate = null),
            Limit(
                "lim-2", "cat-ozon", 300_000L,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30),
                archived = true, returnedCents = 100_000L,
            ),
        ),
        pots = listOf(
            Pot(
                "pot-1", "Питер", goalCents = 60_000_000L,
                ops = listOf(PotOperation("po-1", 2_000_000L, LocalDate.of(2026, 10, 1))),
            ),
        ),
    )

    @Test
    fun `экспорт и импорт сохраняют состояние`() {
        val original = sampleLedger()
        val json = ExportImport.export(original)
        val restored = ExportImport.import(json)
        assertEquals(original, restored)
    }

    @Test
    fun `экспорт содержит ожидаемые поля`() {
        val json = ExportImport.export(sampleLedger())
        assert(json.contains("\"format\": \"mymoney\"")) { "нет поля format" }
        assert(json.contains("\"version\": 1")) { "нет версии" }
        assert(json.contains("\"categoryName\": \"Еда\"")) { "нет снимка названия категории" }
    }
}
