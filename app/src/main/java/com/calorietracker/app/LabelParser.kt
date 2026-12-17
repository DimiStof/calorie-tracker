package com.calorietracker.app

import kotlin.math.roundToInt

data class ParsedLabel(
    /** Calorie values found on the label, best guess first. */
    val kcalCandidates: List<Double>,
    /** Serving size in grams, if the label states one. */
    val servingGrams: Double?,
    /** True if the label mentions a "per 100 g" column. */
    val mentionsPer100: Boolean
)

/** Pulls calorie numbers out of text read from a nutrition panel photo. */
object LabelParser {
    private val kcalRe = Regex("""(\d{1,4}(?:[.,]\d+)?)\s*(?:kcal|cal)\b""", RegexOption.IGNORE_CASE)
    private val caloriesWordRe = Regex("""calories\D{0,12}(\d{1,4})""", RegexOption.IGNORE_CASE)
    private val kjRe = Regex("""(\d{1,5}(?:[.,]\d+)?)\s*kj\b""", RegexOption.IGNORE_CASE)
    private val servingHeadRe = Regex("""serv(?:ing|e)?\s*size""", RegexOption.IGNORE_CASE)
    private val gramsRe = Regex("""(\d{1,4}(?:[.,]\d+)?)\s*g\b""", RegexOption.IGNORE_CASE)
    private val per100Re = Regex("""(per|/)\s*100\s*(g|ml)|100\s*g""", RegexOption.IGNORE_CASE)

    private fun num(s: String): Double? = s.replace(',', '.').toDoubleOrNull()

    fun parse(text: String): ParsedLabel {
        val kcal = LinkedHashSet<Double>()
        kcalRe.findAll(text).forEach { m -> num(m.groupValues[1])?.let { kcal.add(it) } }
        caloriesWordRe.findAll(text).forEach { m -> num(m.groupValues[1])?.let { kcal.add(it) } }

        if (kcal.isEmpty()) {
            // Only kilojoules printed: convert (1 kcal = 4.184 kJ)
            kjRe.findAll(text).forEach { m ->
                num(m.groupValues[1])?.let { kcal.add((it / 4.184).roundToInt().toDouble()) }
            }
        }

        val sensible = kcal.filter { it > 0 && it <= 1500 }

        var serving: Double? = null
        val head = servingHeadRe.find(text)
        if (head != null) {
            val tail = text.substring(head.range.last + 1, minOf(text.length, head.range.last + 45))
            serving = gramsRe.find(tail)?.let { num(it.groupValues[1]) }
        }

        return ParsedLabel(
            kcalCandidates = sensible,
            servingGrams = serving,
            mentionsPer100 = per100Re.containsMatchIn(text)
        )
    }
}
