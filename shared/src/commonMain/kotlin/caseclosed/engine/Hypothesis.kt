package caseclosed.engine

import caseclosed.model.CaseData
import caseclosed.model.HypothesisLink

/** One checked card. [evidenceIds] are the catalog ids this card stands for. */
data class FiledMark(
    val type: String,
    val section: String,
    val text: String,
    val evidenceIds: Set<String> = emptySet(),
)

data class HypothesisLine(
    val text: String,
    val image: String,
    val keywords: List<String> = emptyList(),
    val force: List<String> = emptyList(),
)

data class HypothesisReading(
    val proved: List<HypothesisLine>,
    val missing: List<HypothesisLine>,
)

/**
 * A sentence is convincing only when the point and the proof that backs it are both filed.
 * Anything short of that stays a question, so the sheet does not state the missing fact.
 */
fun analyzeHypothesis(case: CaseData, marks: List<FiledMark>): HypothesisReading {
    val filed = marks.flatMap { it.evidenceIds }.toSet()
    val proved = mutableListOf<HypothesisLine>()
    val missing = mutableListOf<HypothesisLine>()
    for (link in case.hypothesisLinks) {
        val line = readingOf(link, filed)
        if (line.text == link.phrase) proved += line else missing += line
    }
    return HypothesisReading(proved, missing)
}

private fun readingOf(link: HypothesisLink, filed: Set<String>): HypothesisLine {
    val hasNeed = link.needs.any { it in filed }
    val hasBack = link.backedBy.any { it in filed }
    return when {
        hasNeed && hasBack -> HypothesisLine(link.phrase, link.image, link.keywords, link.force)
        hasNeed -> HypothesisLine(link.askBacking, link.askBackingImage, link.questionKeys)
        hasBack -> HypothesisLine(link.askNeed, link.askNeedImage, link.questionKeys)
        else -> HypothesisLine(link.question, link.questionImage, link.questionKeys)
    }
}
