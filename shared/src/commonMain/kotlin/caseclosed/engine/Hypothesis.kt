package caseclosed.engine

import caseclosed.model.CaseData

/** One checked card, with the label the detective gave it. */
data class FiledMark(
    val type: String,
    val section: String,
    val text: String,
)

data class HypothesisReading(
    val enough: Boolean,
    val paragraph: String,
)

/**
 * Reads the filed cards against the full case and answers in plain language:
 * what those cards already prove, and what is still missing to show with what
 * and how the killing was done.
 */
fun analyzeHypothesis(case: CaseData, marks: List<FiledMark>): HypothesisReading {
    val enough = marks.size >= 2
    val lead = if (enough) "Buenas evidencias." else "Todavía no son dos evidencias."
    val body = if (case.id == "case_001") blackwoodStory(marks) else genericStory(case, marks)
    val paragraph = listOf(lead, body).filter { it.isNotBlank() }.joinToString(" ")
    return HypothesisReading(enough, paragraph)
}

private fun blackwoodStory(marks: List<FiledMark>): String {
    val prints = marks.any { it.covers("huella") || it.section == "Huellas" }
    val entry = marks.any {
        it.section == "La puerta" ||
            it.covers("entro mientras", "maletin negro", "lo vio entrar", "vieron entrar", "niega haber entrado")
    }
    val cup = marks.any { it.covers("residuo") || it.covers("concentrada") }
    val vial = marks.any { it.section == "El frasco" || it.covers("dracma", "frasco", "tintura") }
    val poured = marks.any { it.covers("vertid") } || (cup && vial)

    val held = mutableListOf<String>()
    if (prints) held += "las huellas del Dr. Reid"
    if (entry) held += "que Morris Graves lo vio entrar"
    if (cup) held += "el residuo de belladona en la copa"
    if (vial) held += "el frasco al que le faltan dos dracmas"

    val asks = mutableListOf<String>()
    if (!prints && !entry) {
        asks += "que él estuvo en el estudio"
    } else if (!entry) {
        asks += "que alguien lo vio entrar"
    } else if (!prints) {
        asks += "las huellas que lo dejan en la copa"
    }
    if (!cup && !vial) {
        asks += "con qué lo mató y cómo"
    } else {
        if (!cup) asks += "que ese veneno está en la copa"
        if (!vial) asks += "que el veneno salió de su frasco"
        if (!poured) asks += "cómo lo hizo"
    }

    val have = if (held.isEmpty()) "" else "Tienes ${spanishJoin(held)}."
    val gap = if (asks.isEmpty()) {
        "Con eso se puede sostener con qué lo mató y cómo."
    } else {
        "Sin embargo, si él fue quien lo mató necesitamos probar ${spanishJoin(asks)}."
    }
    return listOf(have, gap).filter { it.isNotBlank() }.joinToString(" ")
}

private fun genericStory(case: CaseData, marks: List<FiledMark>): String {
    val missing = case.solution.requiredEvidenceIds.mapNotNull { evidencePhrase(case, it) }
        .filter { phrase -> marks.none { it.covers(*phrase.split(" ").filter { word -> word.length >= 5 }.toTypedArray()) } }
    if (missing.isEmpty()) return "Con lo reunido se cubre lo que este expediente pide para cerrar el caso."
    return "Sin embargo, si esa es la persona, todavía falta ${spanishJoin(missing)}."
}

private fun evidencePhrase(case: CaseData, id: String): String? {
    case.items.firstOrNull { it.id == id }?.let { return it.name }
    for (file in case.files) {
        for (section in file.sections) {
            val clue = section.highlightableClues.orEmpty().firstOrNull { it.id == id } ?: continue
            return clue.description.ifBlank { clue.text }
        }
    }
    return null
}

private fun FiledMark.covers(vararg needles: String): Boolean {
    val blob = fold("$text $section $type")
    return needles.any { fold(it) in blob }
}

private fun spanishJoin(parts: List<String>): String = when (parts.size) {
    0 -> ""
    1 -> parts[0]
    2 -> "${parts[0]} y ${parts[1]}"
    else -> parts.dropLast(1).joinToString(", ") + " y " + parts.last()
}

private fun fold(word: String): String = buildString(word.length) {
    for (ch in word.lowercase()) {
        append(
            when (ch) {
                'á' -> 'a'
                'é' -> 'e'
                'í' -> 'i'
                'ó' -> 'o'
                'ú', 'ü' -> 'u'
                'ñ' -> 'n'
                else -> ch
            },
        )
    }
}
