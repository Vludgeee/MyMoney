package ai.mymoney.data

import ai.mymoney.domain.Ledger
import ai.mymoney.domain.LedgerOps
import ai.mymoney.domain.Limit
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class RepositoryTest {

    @Test
    fun `сохранение и загрузка возвращают одно и то же состояние`() {
        val repo = InMemoryLedgerRepository()
        val ledger = LedgerOps.createLimit(
            Ledger(),
            Limit("l1", "cat-food", 1_500_000L, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)),
        )
        repo.save(ledger)
        assertEquals(ledger, repo.load())
    }

    @Test
    fun `начальное состояние пустое`() {
        val repo = InMemoryLedgerRepository()
        assertEquals(Ledger(), repo.load())
    }
}
