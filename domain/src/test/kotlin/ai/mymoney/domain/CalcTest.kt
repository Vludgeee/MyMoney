package ai.mymoney.domain

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class CalcTest {

    private val incomeCat = Category("cat-inc", "Зарплата", CategoryKind.SYSTEM)
    private val foodCat = Category("cat-food", "Еда", CategoryKind.SYSTEM)

    private fun op(
        id: String,
        type: OperationType,
        amountCents: Long,
        date: LocalDate,
        category: Category,
        isOneOff: Boolean = false,
    ) = Operation(
        id = id,
        type = type,
        amountCents = amountCents,
        date = date,
        categoryId = category.id,
        categoryNameSnapshot = category.name,
        isOneOff = isOneOff,
    )

    @Test
    fun `капитал это доходы минус расходы`() {
        val ops = listOf(
            op("i1", OperationType.INCOME, 10_000_000L, LocalDate.of(2026, 11, 5), incomeCat),
            op("e1", OperationType.EXPENSE, 500_000L, LocalDate.of(2026, 11, 10), foodCat),
        )
        assertEquals(9_500_000L, Calc.capital(ops))
    }

    @Test
    fun `рабочий пример из спецификации — свободные не меняются от траты в лимите`() {
        val ops = listOf(
            op("i1", OperationType.INCOME, 10_000_000L, LocalDate.of(2026, 11, 5), incomeCat),
            op("e1", OperationType.EXPENSE, 500_000L, LocalDate.of(2026, 11, 10), foodCat),
        )
        val pots = listOf(
            Pot("p1", "Питер", ops = listOf(PotOperation("po1", 2_000_000L, LocalDate.of(2026, 10, 1)))),
        )
        val limit = Limit("l1", "cat-food", 1_500_000L, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30))
        val today = LocalDate.of(2026, 11, 15)

        val capital = Calc.capital(ops)
        val potsTotal = Calc.potsTotal(pots)
        assertEquals(9_500_000L, capital)
        assertEquals(2_000_000L, potsTotal)
        assertEquals(500_000L, Calc.spentOn(limit, ops))
        assertEquals(1_000_000L, Calc.remaining(limit, ops))

        val reserve = Calc.reserve(listOf(limit), ops, today)
        assertEquals(1_000_000L, reserve)

        // Свободно = 9 500 000 − 2 000 000 − 1 000 000 = 6 500 000 (65 000 ₽)
        assertEquals(6_500_000L, Calc.free(capital, potsTotal, reserve))
    }

    @Test
    fun `трата внутри лимита не меняет свободные`() {
        val today = LocalDate.of(2026, 11, 15)
        val limit = Limit("l1", "cat-food", 1_500_000L, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30))

        val beforeOps = listOf(
            op("i1", OperationType.INCOME, 10_000_000L, LocalDate.of(2026, 11, 5), incomeCat),
        )
        val freeBefore = Calc.free(Calc.capital(beforeOps), 0, Calc.reserve(listOf(limit), beforeOps, today))
        assertEquals(8_500_000L, freeBefore) // 100 000 − 15 000

        val afterOps = beforeOps + op("e1", OperationType.EXPENSE, 500_000L, LocalDate.of(2026, 11, 10), foodCat)
        val freeAfter = Calc.free(Calc.capital(afterOps), 0, Calc.reserve(listOf(limit), afterOps, today))
        assertEquals(freeBefore, freeAfter)
    }

    @Test
    fun `перерасход не входит в резерв`() {
        val today = LocalDate.of(2026, 11, 15)
        val limit = Limit("l1", "cat-food", 1_500_000L, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11,30))
        val ops = listOf(
            op("i1", OperationType.INCOME, 10_000_000L, LocalDate.of(2026, 11, 5), incomeCat),
            op("e1", OperationType.EXPENSE, 2_000_000L, LocalDate.of(2026, 11, 10), foodCat),
        )
        assertEquals(-500_000L, Calc.remaining(limit, ops))
        assertEquals(0L, Calc.reserve(listOf(limit), ops, today))
    }

    @Test
    fun `разовая операция не списывается в лимит`() {
        val limit = Limit("l1", "cat-food", 1_500_000L, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30))
        val ops = listOf(
            op("e1", OperationType.EXPENSE, 500_000L, LocalDate.of(2026, 11, 10), foodCat, isOneOff = true),
        )
        assertEquals(0L, Calc.spentOn(limit, ops))
        assertEquals(1_500_000L, Calc.remaining(limit, ops))
    }

    @Test
    fun `границы дат лимита — начало и конец включительно`() {
        val limit = Limit("l1", "cat-food", 1_500_000L, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30))
        val onStart = op("e1", OperationType.EXPENSE, 100_000L, LocalDate.of(2026, 11, 1), foodCat)
        val onEnd = op("e2", OperationType.EXPENSE, 100_000L, LocalDate.of(2026, 11, 30), foodCat)
        val afterEnd = op("e3", OperationType.EXPENSE, 100_000L, LocalDate.of(2026, 12, 1), foodCat)
        assertEquals(100_000L, Calc.spentOn(limit, listOf(onStart)))
        assertEquals(100_000L, Calc.spentOn(limit, listOf(onEnd)))
        assertEquals(0L, Calc.spentOn(limit, listOf(afterEnd)))
    }

    @Test
    fun `дневная норма по плану`() {
        // план 100 000, потрачено 40 000, осталось 20 дней → 3 000 в день
        assertEquals(300_000L, Calc.dailyAllowance(10_000_000L, 4_000_000L, 20))
    }

    @Test
    fun `дневная норма не уходит в минус и нулевая без дней`() {
        assertEquals(0L, Calc.dailyAllowance(4_000_000L, 10_000_000L, 20))
        assertEquals(0L, Calc.dailyAllowance(10_000_000L, 4_000_000L, 0))
    }

    @Test
    fun `дневная норма по срочному лимиту`() {
        // остаток 1 000 000, с 15-го по 30-е включительно — 16 дней → 62 500
        val end = LocalDate.of(2026, 11, 30)
        val today = LocalDate.of(2026, 11, 15)
        assertEquals(62_500L, Calc.dailyAllowanceForLimit(1_000_000L, end, today))
    }

    @Test
    fun `дневная норма по лимиту нулевая после конца`() {
        val end = LocalDate.of(2026, 11, 15)
        val today = LocalDate.of(2026, 11, 16)
        assertEquals(0L, Calc.dailyAllowanceForLimit(1_000_000L, end, today))
    }
}
