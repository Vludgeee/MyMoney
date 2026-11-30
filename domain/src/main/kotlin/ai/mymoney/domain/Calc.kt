package ai.mymoney.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Чистые расчёты. Никакого состояния и побочных эффектов.
 */
object Calc {

    fun capital(ops: List<Operation>): Long =
        ops.sumOf { if (it.type == OperationType.INCOME) it.amountCents else -it.amountCents }

    fun potsTotal(pots: List<Pot>): Long = pots.sumOf { it.balanceCents }

    fun activeLimits(limits: List<Limit>, today: LocalDate): List<Limit> =
        limits.filter { it.isActiveOn(today) }

    /** Сколько потрачено из лимита: расходы по категории в его датах, не разовые. */
    fun spentOn(limit: Limit, ops: List<Operation>): Long =
        ops
            .filter { op ->
                op.type == OperationType.EXPENSE &&
                    op.categoryId == limit.categoryId &&
                    !op.isOneOff &&
                    !op.date.isBefore(limit.startDate) &&
                    (limit.endDate == null || !op.date.isAfter(limit.endDate))
            }
            .sumOf { it.amountCents }

    /** Остаток лимита; может быть отрицательным (перерасход). */
    fun remaining(limit: Limit, ops: List<Operation>): Long =
        limit.amountCents - spentOn(limit, ops)

    /** Резерв: сумма положительных остатков действующих лимитов. */
    fun reserve(limits: List<Limit>, ops: List<Operation>, today: LocalDate): Long =
        activeLimits(limits, today).sumOf { remaining(it, ops).coerceAtLeast(0) }

    fun free(capitalCents: Long, potsCents: Long, reserveCents: Long): Long =
        capitalCents - potsCents - reserveCents

    fun incomeIn(ops: List<Operation>, window: ClosedRange<LocalDate>): Long =
        ops.filter { it.type == OperationType.INCOME && it.date in window }
            .sumOf { it.amountCents }

    fun expensesIn(ops: List<Operation>, window: ClosedRange<LocalDate>): Long =
        ops.filter { it.type == OperationType.EXPENSE && it.date in window }
            .sumOf { it.amountCents }

    /**
     * Дневная норма по плану дохода: сколько можно тратить в день,
     * чтобы к концу периода выйти в план. Пол — 0, не уходит в минус.
     */
    fun dailyAllowance(planIncomeCents: Long, spentCents: Long, daysLeft: Int): Long =
        if (daysLeft <= 0) 0L
        else ((planIncomeCents - spentCents) / daysLeft).coerceAtLeast(0)

    /** Дневная норма по срочному лимиту: остаток на оставшиеся дни. */
    fun dailyAllowanceForLimit(remainingCents: Long, endDate: LocalDate, today: LocalDate): Long {
        val days = ChronoUnit.DAYS.between(today, endDate).toInt() + 1
        return if (days <= 0) 0L else remainingCents.coerceAtLeast(0) / days
    }
}
