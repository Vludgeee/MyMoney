package ai.mymoney.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class MoneyTest {

    @Test
    fun `разбирает рубли с копейками через точку`() {
        assertEquals(123_456L, Money.parse("1234.56"))
    }

    @Test
    fun `разбирает рубли с копейками через запятую`() {
        assertEquals(123_456L, Money.parse("1234,56"))
    }

    @Test
    fun `разбирает целые рубли`() {
        assertEquals(500L, Money.parse("5"))
    }

    @Test
    fun `разбирает число с пробелами-разделителями`() {
        assertEquals(6_500_000L, Money.parse("65 000"))
    }

    @Test
    fun `добивает копейки нулём`() {
        assertEquals(50L, Money.parse("0.5"))
    }

    @Test
    fun `понимает знак минуса и тире`() {
        assertEquals(-10_000L, Money.parse("-100"))
        assertEquals(-10_000L, Money.parse("−100"))
    }

    @Test
    fun `мусор даёт ноль`() {
        assertEquals(0L, Money.parse("abc"))
        assertEquals(0L, Money.parse(""))
    }

    @Test
    fun `игнорирует символ рубля`() {
        assertEquals(123_456L, Money.parse("1234,56 ₽"))
    }
}
