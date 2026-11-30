package ai.mymoney.application

import ai.mymoney.domain.Calc
import ai.mymoney.domain.Ledger
import ai.mymoney.domain.Limit
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Сводка для «Обзора». Считается по срезу состояния на дату today
 * и окну отчёта [window] (начало и конец включительно).
 */
data class Dashboard(
    val capitalCents: Long,
    val freeCents: Long,
    val reserveCents: Long,
    val potsCents: Long,
    val periodIncomeCents: Long,
    val periodExpensesCents: Long,
    val planIncomeCents: Long?,
    val dailyAllowanceCents: Long?,
    val daysLeft: Int,
) {
    companion object {
        fun build(
            ledger: Ledger,
            today: LocalDate,
            window: ClosedRange<LocalDate>,
            planIncomeCents: Long?,
        ): Dashboard {
            val capital = Calc.capital(ledger.operations)
            val pots = Calc.potsTotal(ledger.pots)
            val reserve = Calc.reserve(ledger.limits, ledger.operations, today)
            val free = Calc.free(capital, pots, reserve)
            val income = Calc.incomeIn(ledger.operations, window)
            val expenses = Calc.expensesIn(ledger.operations, window)
            val daysLeft = (ChronoUnit.DAYS.between(today, window.endInclusive).toInt() + 1).coerceAtLeast(0)
            val daily = planIncomeCents?.let { Calc.dailyAllowance(it, expenses, daysLeft) }
            return Dashboard(
                capitalCents = capital,
                freeCents = free,
                reserveCents = reserve,
                potsCents = pots,
                periodIncomeCents = income,
                periodExpensesCents = expenses,
                planIncomeCents = planIncomeCents,
                dailyAllowanceCents = daily,
                daysLeft = daysLeft,
            )
        }
    }
}
