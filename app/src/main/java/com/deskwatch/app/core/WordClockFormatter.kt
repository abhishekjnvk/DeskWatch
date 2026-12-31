package com.deskwatch.app.core

/**
 * Pure Kotlin formatter producing minimalist stacked English words for the Word Clock face.
 */
object WordClockFormatter {

    data class WordTime(
        val line1: String,
        val line2: String,
        val line3: String
    )

    private val ONES = arrayOf(
        "TWELVE", "ONE", "TWO", "THREE", "FOUR", "FIVE", "SIX", "SEVEN", "EIGHT", "NINE",
        "TEN", "ELEVEN", "TWELVE", "THIRTEEN", "FOURTEEN", "FIFTEEN", "SIXTEEN", "SEVENTEEN",
        "EIGHTEEN", "NINETEEN"
    )

    private val TENS = arrayOf(
        "", "", "TWENTY", "THIRTY", "FORTY", "FIFTY"
    )

    fun format(hour24: Int, minute: Int): WordTime {
        val h12 = (hour24 % 12).let { if (it == 0) 12 else it }
        val hourWord = ONES[h12]
        val m = minute.coerceIn(0, 59)

        return when {
            m == 0 -> WordTime(hourWord, "O'CLOCK", "")
            m < 10 -> WordTime(hourWord, "OH", ONES[m])
            m < 20 -> WordTime(hourWord, ONES[m], "")
            m % 10 == 0 -> WordTime(hourWord, TENS[m / 10], "")
            else -> WordTime(hourWord, TENS[m / 10], ONES[m % 10])
        }
    }
}
