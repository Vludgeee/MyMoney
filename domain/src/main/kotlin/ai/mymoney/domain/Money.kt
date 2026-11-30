package ai.mymoney.domain

/**
 * Деньги хранятся целыми копейками (Long).
 * Никаких float/double в расчётах.
 */
object Money {

    /**
     * Разбирает строку в копейки. Принимает «1234.56», «1234,56», «65 000», «5».
     * Некорректный ввод даёт 0.
     */
    fun parse(text: String): Long {
        val t = text
            .trim()
            .replace("₽", "")
            .replace("\u20BD", "")
            .replace(" ", "")
            .replace("\u00A0", "")
            .replace(",", ".")
        if (t.isEmpty()) return 0L

        val negative = t.startsWith("-") || t.startsWith("−")
        val body = t.removePrefix("-").removePrefix("−")
        val parts = body.split(".")
        val value = when (parts.size) {
            1 -> (parts[0].toLongOrNull() ?: 0L) * 100
            2 -> {
                val rub = parts[0].toLongOrNull() ?: 0L
                val kop = parts[1].padEnd(2, '0').take(2).toLongOrNull() ?: 0L
                rub * 100 + kop
            }
            else -> 0L
        }
        return if (negative) -value else value
    }
}
