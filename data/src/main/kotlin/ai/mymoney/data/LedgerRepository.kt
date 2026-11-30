package ai.mymoney.data

import ai.mymoney.domain.Ledger

/** Хранилище состояния. Позже за интерфейсом встанет Room; пока — память. */
interface LedgerRepository {
    fun load(): Ledger
    fun save(ledger: Ledger)
}

class InMemoryLedgerRepository(initial: Ledger = Ledger()) : LedgerRepository {
    private var state: Ledger = initial
    override fun load(): Ledger = state
    override fun save(ledger: Ledger) {
        state = ledger
    }
}
