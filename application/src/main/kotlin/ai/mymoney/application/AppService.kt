package ai.mymoney.application

import ai.mymoney.data.ExportImport
import ai.mymoney.data.LedgerRepository
import ai.mymoney.data.MigrationResult
import ai.mymoney.domain.Calc
import ai.mymoney.domain.ExpireResult
import ai.mymoney.domain.Ledger
import ai.mymoney.domain.LedgerOps
import ai.mymoney.domain.Limit
import ai.mymoney.domain.Operation
import java.time.LocalDate

/**
 * Прикладной слой: сценарии поверх ядра и репозитория.
 * Никакого UI — только поведение и персистентность.
 */
class AppService(private val repository: LedgerRepository) {

    fun load(): Ledger = repository.load()

    fun addOperation(op: Operation): Ledger =
        commit { LedgerOps.addOperation(it, op) }

    fun renameCategory(categoryId: String, newName: String): Ledger =
        commit { LedgerOps.renameCategory(it, categoryId, newName) }

    fun expireLimits(today: LocalDate): ExpireResult {
        val current = repository.load()
        val result = LedgerOps.expireLimits(current, today)
        repository.save(result.ledger)
        return result
    }

    fun closeLimit(limitId: String): ExpireResult {
        val current = repository.load()
        val result = LedgerOps.closeLimit(current, limitId)
        repository.save(result.ledger)
        return result
    }

    /** Показывает, что будет при создании лимита, без сохранения. */
    fun previewCreateLimit(limit: Limit, today: LocalDate): CreateLimitResult =
        CreateLimitResult.compute(repository.load(), limit, today)

    /** Создаёт лимит и возвращает результат с признаком перерезервирования. */
    fun createLimit(limit: Limit, today: LocalDate): CreateLimitResult {
        val result = previewCreateLimit(limit, today)
        repository.save(result.ledger)
        return result
    }

    fun dashboard(today: LocalDate, window: ClosedRange<LocalDate>, planIncomeCents: Long?): Dashboard =
        Dashboard.build(repository.load(), today, window, planIncomeCents)

    fun export(): String = ExportImport.export(repository.load())

    /** Импорт старого формата SeaVerse: переносит данные и сохраняет их. */
    fun importLegacy(text: String): MigrationResult =
        ExportImport.importLegacy(text).also { repository.save(it.ledger) }

    private inline fun commit(block: (Ledger) -> Ledger): Ledger {
        val updated = block(repository.load())
        repository.save(updated)
        return updated
    }
}

data class CreateLimitResult(
    val ledger: Ledger,
    val freeBeforeCents: Long,
    val freeAfterCents: Long,
) {
    val overAllocated: Boolean get() = freeAfterCents < 0
    val overByCents: Long get() = if (overAllocated) -freeAfterCents else 0

    companion object {
        fun compute(prev: Ledger, limit: Limit, today: LocalDate): CreateLimitResult {
            val capital = Calc.capital(prev.operations)
            val pots = Calc.potsTotal(prev.pots)
            val before = Calc.free(capital, pots, Calc.reserve(prev.limits, prev.operations, today))
            val next = LedgerOps.createLimit(prev, limit)
            val after = Calc.free(capital, pots, Calc.reserve(next.limits, next.operations, today))
            return CreateLimitResult(next, before, after)
        }
    }
}
