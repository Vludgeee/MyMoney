package ai.mymoney.data

import ai.mymoney.domain.CategoryKind
import ai.mymoney.domain.OperationType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LegacyImportTest {

    private val legacyJson = """
        {
          "schemaVersion": 1,
          "unit": "cents",
          "tx": [
            {"id":"a1","type":"income","amount":9600000,"date":"2026-11-05","cat":"Зарплата","note":"","lim":null,"one":0},
            {"id":"a3","type":"expense","amount":1240000,"date":"2026-11-10","cat":"Еда","note":"","lim":"l1","one":0},
            {"id":"a7","type":"expense","amount":700000,"date":"2026-11-22","cat":"Озон","note":"","lim":null,"one":0}
          ],
          "limits": [
            {"id":"l1","key":"2026-11","cat":"Еда","limit":1500000,"perm":true,"from":"2026-11","base":1500000,"over":{},"skip":{}},
            {"id":"l2","key":"2026-11","cat":"Транспорт","limit":500000,"perm":false,"from":"2026-11","base":500000,"over":{},"skip":{}}
          ],
          "sav": {"title":"Питер","ops":[{"date":"2026-10-01","amount":2000000,"title":"Питер"}]}
        }
    """.trimIndent()

    @Test
    fun `переносит операции, лимиты, копилку и категории`() {
        val result = ExportImport.importLegacy(legacyJson)

        assertEquals(3, result.operations)
        assertEquals(2, result.limits)
        assertEquals(1, result.pots)
        assertEquals(4, result.categories)
        assertEquals(0, result.skippedOperations)
    }

    @Test
    fun `постоянный лимит не имеет даты конца, срочный — последнее число месяца`() {
        val ledger = ExportImport.importLegacy(legacyJson).ledger
        val perm = ledger.limits.first { it.id == "l1" }
        val fixed = ledger.limits.first { it.id == "l2" }

        assertNull(perm.endDate)
        assertEquals("2026-11-01", perm.startDate.toString())
        assertEquals("2026-11-30", fixed.endDate.toString())
    }

    @Test
    fun `категории маркируются системными и своими`() {
        val ledger = ExportImport.importLegacy(legacyJson).ledger
        val byName = ledger.categories.associateBy { it.name }

        assertEquals(CategoryKind.SYSTEM, byName["Еда"]?.kind)
        assertEquals(CategoryKind.SYSTEM, byName["Транспорт"]?.kind)
        assertEquals(CategoryKind.USER, byName["Озон"]?.kind)
    }

    @Test
    fun `операции сохраняют тип, сумму и снимок названия`() {
        val ledger = ExportImport.importLegacy(legacyJson).ledger
        val ozon = ledger.operations.first { it.categoryNameSnapshot == "Озон" }

        assertEquals(OperationType.EXPENSE, ozon.type)
        assertEquals(700_000L, ozon.amountCents)
        assertEquals("2026-11-22", ozon.date.toString())
    }

    @Test
    fun `копилка переносится с балансом`() {
        val ledger = ExportImport.importLegacy(legacyJson).ledger
        val pot = ledger.pots.single()

        assertEquals("Питер", pot.name)
        assertEquals(2_000_000L, pot.balanceCents)
    }

    @Test
    fun `битые записи пропускаются и считаются`() {
        val json = """
            {"schemaVersion":1,"unit":"cents",
             "tx":[
               {"id":"x1","type":"income","amount":1000,"date":"2026-01-05","cat":"Зарплата","one":0},
               {"id":"x2","type":"expense","amount":500,"date":"not-a-date","cat":"Еда","one":0},
               {"id":"x3","type":"weird","amount":500,"date":"2026-01-06","cat":"Еда","one":0}
             ]}
        """.trimIndent()
        val result = ExportImport.importLegacy(json)

        assertEquals(1, result.operations)
        assertEquals(2, result.skippedOperations)
    }
}
