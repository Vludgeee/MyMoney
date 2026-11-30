package ai.mymoney.domain

import java.time.LocalDate

/**
 * Переходы состояния. Все функции чистые: возвращают новый [Ledger].
 * «Возврат денег» при истечении/закрытии не требует явного перевода:
 * свободные считаются от действующих лимитов, поэтому остаток архивированного
 * лимита сам перестаёт входить в резерв.
 */
object LedgerOps {

    fun renameCategory(ledger: Ledger, categoryId: String, newName: String): Ledger {
        val categories = ledger.categories.map {
            if (it.id == categoryId) it.copy(name = newName) else it
        }
        return ledger.copy(categories = categories)
    }

    fun addOperation(ledger: Ledger, op: Operation): Ledger =
        ledger.copy(operations = ledger.operations + op)

    fun createLimit(ledger: Ledger, limit: Limit): Ledger =
        ledger.copy(limits = ledger.limits + limit)

    /**
     * Закрывает срочные лимиты с наступившей датой конца.
     * Возвращает новый Ledger и сумму, вернувшуюся в свободные.
     */
    fun expireLimits(ledger: Ledger, today: LocalDate): ExpireResult {
        var returned = 0L
        val limits = ledger.limits.map { l ->
            if (!l.archived && l.endDate != null && today.isAfter(l.endDate)) {
                val rem = Calc.remaining(l, ledger.operations).coerceAtLeast(0)
                returned += rem
                l.copy(archived = true, returnedCents = rem)
            } else {
                l
            }
        }
        return ExpireResult(ledger.copy(limits = limits), returned)
    }

    /** Ручное закрытие лимита (в том числе постоянного). Остаток возвращается. */
    fun closeLimit(ledger: Ledger, limitId: String): ExpireResult {
        val limit = ledger.limits.firstOrNull { it.id == limitId && !it.archived }
            ?: return ExpireResult(ledger, 0)
        val rem = Calc.remaining(limit, ledger.operations).coerceAtLeast(0)
        val limits = ledger.limits.map {
            if (it.id == limitId) it.copy(archived = true, returnedCents = rem) else it
        }
        return ExpireResult(ledger.copy(limits = limits), rem)
    }
}

data class ExpireResult(val ledger: Ledger, val returnedCents: Long)
