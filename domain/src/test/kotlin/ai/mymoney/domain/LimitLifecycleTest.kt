package ai.mymoney.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LimitLifecycleTest {

    private val food = Category("cat-food", "Еда", CategoryKind.SYSTEM)
    private val salary = Category("cat-inc", "Зарплата", CategoryKind.SYSTEM)

    private fun income(amountCents: Long, date: LocalDate) = Operation(
        id = "i-${date.toEpochDay()}",
        type = OperationType.INCOME,
        amountCents = amountCents,
        date = date,
        categoryId = salary.id,
        categoryNameSnapshot = salary.name,
    )

    private fun expense(amountCents: Long, date: LocalDate, category: Category = food) = Operation(
        id = "e-${date.toEpochDay()}-$amountCents",
        type = OperationType.EXPENSE,
        amountCents = amountCents,
        date = date,
        categoryId = category.id,
        categoryNameSnapshot = category.name,
    )

    private fun ledger(vararg ops: Operation) = Ledger(
        categories = listOf(food, salary),
        operations = ops.toList(),
    )

    @Test
    fun `создание лимита сразу уменьшает свободные`() {
        val ledger = ledger(income(10_000_000L, LocalDate.of(2026, 11, 5)))
        val before = Calc.free(Calc.capital(ledger.operations), 0, Calc.reserve(ledger.limits, ledger.operations, LocalDate.of(2026, 11, 15)))
        assertEquals(10_000_000L, before)

        val limit = Limit("l1", food.id, 1_500_000L, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30))
        val after = LedgerOps.createLimit(ledger, limit)
        val freeAfter = Calc.free(
            Calc.capital(after.operations), 0,
            Calc.reserve(after.limits, after.operations, LocalDate.of(2026, 11, 15)),
        )
        assertEquals(8_500_000L, freeAfter)
    }

    @Test
    fun `истечение возвращает остаток в свободные`() {
        val limit = Limit("l1", food.id, 1_500_000L, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15))
        val ledger = ledger(
            income(10_000_000L, LocalDate.of(2026, 11, 5)),
            expense(500_000L, LocalDate.of(2026, 11, 10)),
        ).let { LedgerOps.createLimit(it, limit) }

        // До истечения: остаток 1 000 000 в резерве → свободно 9 500 000 − 1 000 000 = 8 500 000
        val onLastDay = LocalDate.of(2026, 11, 15)
        val freeBefore = Calc.free(
            Calc.capital(ledger.operations), 0,
            Calc.reserve(ledger.limits, ledger.operations, onLastDay),
        )
        assertEquals(8_500_000L, freeBefore)

        // После истечения: лимит не действует, остаток вернулся
        val result = LedgerOps.expireLimits(ledger, LocalDate.of(2026, 11, 16))
        assertEquals(1_000_000L, result.returnedCents)
        val freeAfter = Calc.free(
            Calc.capital(result.ledger.operations), 0,
            Calc.reserve(result.ledger.limits, result.ledger.operations, LocalDate.of(2026, 11, 16)),
        )
        assertEquals(9_500_000L, freeAfter)
        assertTrue(result.ledger.limits.single().archived)
    }

    @Test
    fun `постоянный лимит не истекает`() {
        val limit = Limit("l1", food.id, 1_500_000L, LocalDate.of(2026, 11, 1), endDate = null)
        val ledger = ledger(income(10_000_000L, LocalDate.of(2026, 11, 5))).let { LedgerOps.createLimit(it, limit) }

        val farFuture = LocalDate.of(2027, 1, 1)
        assertTrue(limit.isActiveOn(farFuture))

        val result = LedgerOps.expireLimits(ledger, farFuture)
        assertEquals(0L, result.returnedCents)
        assertFalse(result.ledger.limits.single().archived)
    }

    @Test
    fun `ручное закрытие постоянного лимита возвращает остаток`() {
        val limit = Limit("l1", food.id, 1_500_000L, LocalDate.of(2026, 11, 1), endDate = null)
        val ledger = ledger(
            income(10_000_000L, LocalDate.of(2026, 11, 5)),
            expense(500_000L, LocalDate.of(2026, 11, 10)),
        ).let { LedgerOps.createLimit(it, limit) }

        val result = LedgerOps.closeLimit(ledger, limit.id)
        assertEquals(1_000_000L, result.returnedCents)
        assertTrue(result.ledger.limits.single().archived)
    }

    @Test
    fun `переименование категории не трогает историю`() {
        val limit = Limit("l1", food.id, 1_500_000L, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30))
        val ledger = ledger(
            income(10_000_000L, LocalDate.of(2026, 11, 5)),
            expense(500_000L, LocalDate.of(2026, 11, 10)),
        ).let { LedgerOps.createLimit(it, limit) }

        val renamed = LedgerOps.renameCategory(ledger, food.id, "Продукты")

        // Операция сохранила старый снимок названия
        val oldOp = renamed.operations.single { it.type == OperationType.EXPENSE }
        assertEquals("Еда", oldOp.categoryNameSnapshot)

        // Категория переименована
        assertEquals("Продукты", renamed.categories.single { it.id == food.id }.name)

        // Списание в лимит не изменилось — идёт по category_id
        assertEquals(500_000L, Calc.spentOn(renamed.limits.single(), renamed.operations))
    }
}
