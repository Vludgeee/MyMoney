package ai.mymoney.application

import ai.mymoney.data.InMemoryLedgerRepository
import ai.mymoney.domain.Category
import ai.mymoney.domain.CategoryKind
import ai.mymoney.domain.Ledger
import ai.mymoney.domain.Limit
import ai.mymoney.domain.Operation
import ai.mymoney.domain.OperationType
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppServiceTest {

    private val salary = Category("cat-inc", "Зарплата", CategoryKind.SYSTEM)
    private val food = Category("cat-food", "Еда", CategoryKind.SYSTEM)

    private fun income(amountCents: Long, date: LocalDate) = Operation(
        id = "i-$date", type = OperationType.INCOME, amountCents = amountCents, date = date,
        categoryId = salary.id, categoryNameSnapshot = salary.name,
    )

    private fun expense(amountCents: Long, date: LocalDate) = Operation(
        id = "e-$date", type = OperationType.EXPENSE, amountCents = amountCents, date = date,
        categoryId = food.id, categoryNameSnapshot = food.name,
    )

    private fun service(vararg ops: Operation) = AppService(
        InMemoryLedgerRepository(
            Ledger(categories = listOf(salary, food), operations = ops.toList()),
        ),
    )

    @Test
    fun `добавление операции сохраняется`() {
        val s = service()
        s.addOperation(income(10_000_000L, LocalDate.of(2026, 11, 5)))
        assertEquals(1, s.load().operations.size)
    }

    @Test
    fun `создание лимита уменьшает свободные и не требует подтверждения`() {
        val s = service(income(10_000_000L, LocalDate.of(2026, 11, 5)))
        val limit = Limit("l1", food.id, 1_500_000L, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30))

        val r = s.createLimit(limit, LocalDate.of(2026, 11, 15))
        assertEquals(10_000_000L, r.freeBeforeCents)
        assertEquals(8_500_000L, r.freeAfterCents)
        assertFalse(r.overAllocated)
        assertEquals(1, s.load().limits.size)
    }

    @Test
    fun `перерезервирование помечается с суммой перебора`() {
        val s = service(income(10_000_000L, LocalDate.of(2026, 11, 5)))
        val limit = Limit("l1", food.id, 20_000_000L, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30))

        val r = s.createLimit(limit, LocalDate.of(2026, 11, 15))
        assertTrue(r.overAllocated)
        assertEquals(10_000_000L, r.overByCents)
        assertEquals(-10_000_000L, r.freeAfterCents)
    }

    @Test
    fun `закрытие лимита возвращает остаток и архивирует`() {
        val s = service(
            income(10_000_000L, LocalDate.of(2026, 11, 5)),
            expense(500_000L, LocalDate.of(2026, 11, 10)),
        )
        val limit = Limit("l1", food.id, 1_500_000L, LocalDate.of(2026, 11, 1), endDate = null)
        s.createLimit(limit, LocalDate.of(2026, 11, 15))

        val r = s.closeLimit("l1")
        assertEquals(1_000_000L, r.returnedCents)
        assertTrue(s.load().limits.single().archived)
    }

    @Test
    fun `истечение срочного лимита возвращает остаток`() {
        val s = service(income(10_000_000L, LocalDate.of(2026, 11, 5)))
        val limit = Limit("l1", food.id, 1_500_000L, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15))
        s.createLimit(limit, LocalDate.of(2026, 11, 10))

        val r = s.expireLimits(LocalDate.of(2026, 11, 16))
        assertEquals(1_500_000L, r.returnedCents)
        assertTrue(s.load().limits.single().archived)
    }

    @Test
    fun `переименование категории сохраняется`() {
        val s = service(expense(500_000L, LocalDate.of(2026, 11, 10)))
        s.renameCategory(food.id, "Продукты")
        assertEquals("Продукты", s.load().categories.first { it.id == food.id }.name)
    }

    @Test
    fun `дашборд считает период и дневную норму по плану`() {
        val s = service(
            income(10_000_000L, LocalDate.of(2026, 11, 5)),
            expense(4_000_000L, LocalDate.of(2026, 11, 10)),
        )
        val window = LocalDate.of(2026, 11, 1)..LocalDate.of(2026, 11, 30)
        val today = LocalDate.of(2026, 11, 15)

        val d = s.dashboard(today, window, planIncomeCents = 10_000_000L)
        assertEquals(6_000_000L, d.capitalCents)
        assertEquals(10_000_000L, d.periodIncomeCents)
        assertEquals(4_000_000L, d.periodExpensesCents)
        assertEquals(16, d.daysLeft)
        assertEquals(375_000L, d.dailyAllowanceCents)
    }

    @Test
    fun `без плана дневная норма отсутствует`() {
        val s = service(income(10_000_000L, LocalDate.of(2026, 11, 5)))
        val window = LocalDate.of(2026, 11, 1)..LocalDate.of(2026, 11, 30)
        val d = s.dashboard(LocalDate.of(2026, 11, 15), window, planIncomeCents = null)
        assertNull(d.dailyAllowanceCents)
    }

    @Test
    fun `импорт старого формата сохраняет данные`() {
        val s = service()
        val legacy = """{"schemaVersion":1,"unit":"cents","tx":[
            {"id":"a1","type":"income","amount":10000000,"date":"2026-11-05","cat":"Зарплата","one":0}
          ]}"""
        val result = s.importLegacy(legacy)
        assertEquals(1, result.operations)
        assertEquals(1, s.load().operations.size)
    }
}
