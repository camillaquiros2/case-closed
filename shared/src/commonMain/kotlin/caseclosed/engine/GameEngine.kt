package caseclosed.engine

import caseclosed.data.CaseCatalog
import caseclosed.model.CaseData
import caseclosed.model.CaseInvestigationState
import caseclosed.model.ClueEntry
import caseclosed.model.GlobalProgression
import caseclosed.model.HighlightRange
import caseclosed.model.ObjectMemory
import caseclosed.model.Question
import caseclosed.model.ReferenceType
import caseclosed.model.Verdict
import caseclosed.state.GameState

/**
 * Changes [GameState] and writes it through [GameSaves].
 * Screens call these commands. They do not edit the investigation themselves.
 */
class GameEngine(
    private val saves: GameSaves,
    private val now: () -> Long,
) {
    private val ids = IdFactory(now)
    private val unlockedQuestionNotices = mutableListOf<String>()

    var state: GameState = GameState()
        private set

    val progression: GlobalProgression get() = state.progression

    fun investigation(): CaseInvestigationState = state.investigation()

    fun activeCase(): CaseData = state.activeCase()

    fun takeUnlockedQuestionNotice(): String? {
        if (unlockedQuestionNotices.isEmpty()) return null

        return unlockedQuestionNotices.removeAt(0)
    }

    fun discoveredIds(): Set<String> =
        InvestigationRules.discoveredIds(
            investigation(),
            activeCase(),
        )

    fun canDiscover(id: String): Boolean =
        InvestigationRules.canDiscover(
            investigation(),
            activeCase(),
            id,
        )

    fun canAskQuestion(
        suspectId: String,
        question: Question,
    ): Boolean =
        InvestigationRules.canAskQuestion(
            investigation(),
            activeCase(),
            suspectId,
            question,
        )

    fun unreadCount(): Int = state.unreadCount()

    fun isPinned(type: String, entityId: String): Boolean = state.isPinned(type, entityId)

    fun isCompleted(caseId: String): Boolean = state.isCompleted(caseId)

    fun isStarted(caseId: String = progression.activeCaseId): Boolean = state.isStarted(caseId)

    fun clueLog(): List<ClueEntry> = ClueLog.entries(investigation(), activeCase())

    fun isReferenced(entry: ClueEntry): Boolean = isPinned(entry.kind.boardType, entry.id)

    /**
     * Sends a logged clue to the evidence board so it can be tied to others.
     * Only clues already in the log can be referenced. Pinning twice keeps one card.
     */
    fun addReference(entry: ClueEntry): String? {
        if (clueLog().none { it.id == entry.id }) return null
        return pin(entry.kind.boardType, entry.id, entry.text)
    }

    fun load() {
        var progression = saves.loadProgress() ?: GlobalProgression()
        val known = CaseCatalog.packs.map { it.data.id }
        if (progression.activeCaseId !in known) progression = GlobalProgression()
        if ("case_001" !in progression.unlockedCaseIds) {
            progression = progression.copy(unlockedCaseIds = listOf("case_001") + progression.unlockedCaseIds)
        }
        val investigations = CaseCatalog.packs.associate { pack ->
            pack.data.id to (saves.loadCase(pack.data.id) ?: CaseCatalog.freshState(pack))
        }
        state = GameState(progression, investigations)
        saves.saveProgress(state.progression)
    }

    fun setActiveCase(caseId: String) {
        if (caseId !in state.progression.unlockedCaseIds) return
        if (CaseCatalog.packs.none { it.data.id == caseId }) return
        var investigations = state.investigations
        if (caseId !in investigations) {
            investigations = investigations + (caseId to CaseCatalog.freshState(CaseCatalog.require(caseId)))
        }
        state = state.copy(
            progression = state.progression.copy(activeCaseId = caseId),
            investigations = investigations,
        )
        saves.saveProgress(state.progression)
    }

    /**
     * Opens the active case from the title screen.
     * The first time it lays out the authored starting state; after that it keeps the saved investigation.
     */
    fun startCase() {
        val caseId = state.progression.activeCaseId
        if (state.isStarted(caseId)) return
        val fresh = CaseCatalog.freshState(CaseCatalog.require(caseId))
        val progression = state.progression.copy(
            startedCaseIds = state.progression.startedCaseIds + caseId,
        )
        state = state.copy(
            progression = progression,
            investigations = state.investigations + (caseId to fresh),
        )
        saves.saveCase(caseId, fresh)
        saves.saveProgress(progression)
    }

    /**
     * Throws away the active case's investigation and lays out the authored starting state again.
     * This case opens once more. Other solved cases stay solved.
     */
    fun restartCase() {
        val caseId = state.progression.activeCaseId
        val fresh = CaseCatalog.freshState(CaseCatalog.require(caseId))
        val progression = state.progression.copy(
            startedCaseIds = (state.progression.startedCaseIds + caseId).distinct(),
            completedCaseIds = state.progression.completedCaseIds.filter { it != caseId },
            tutorialSeen = false,
            guidesSeen = emptyList(),
        )
        state = state.copy(
            progression = progression,
            investigations = state.investigations + (caseId to fresh),
        )
        unlockedQuestionNotices.clear()
        saves.saveCase(caseId, fresh)
        saves.saveProgress(progression)
    }

    fun isTutorialSeen(): Boolean = progression.tutorialSeen

    /**
     * Records that the player finished or skipped the tutorial, so it is not offered again on launch.
     * Only the progression changes. Investigations stay as they are.
     */
    fun markTutorialSeen() {
        if (progression.tutorialSeen) return
        val updated = progression.copy(tutorialSeen = true)
        state = state.copy(progression = updated)
        saves.saveProgress(updated)
    }

    fun hasSeenGuide(id: String): Boolean = id in progression.guidesSeen

    /** The guide plays once. Later visits go straight to the screen. */
    fun markGuideSeen(id: String) {
        if (id in progression.guidesSeen) return
        val updated = progression.copy(guidesSeen = progression.guidesSeen + id)
        state = state.copy(progression = updated)
        saves.saveProgress(updated)
    }

    fun markMessagesRead() {
        val ids = activeCase().phoneMessages.map { it.id }
        edit { InvestigationRules.markMessagesRead(it, ids) }
    }

    fun saveHighlight(
        id: String?,
        sourceType: String,
        sourceId: String,
        sectionId: String?,
        questionId: String?,
        text: String,
        note: String,
    ): String {
        val highlightId = id ?: ids.next("hl")
        edit {
            InvestigationRules.saveHighlight(
                it, highlightId, sourceType, sourceId, sectionId, questionId, text, note, now(),
            )
        }
        return highlightId
    }

    fun askQuestion(suspectId: String, question: Question) {
        val case = activeCase()
        edit { InvestigationRules.askQuestion(it, case, suspectId, question, now()) }
    }

    fun fileTestimony(suspectId: String, questionId: String): Boolean {
        val case = activeCase()
        val id = "testimony_${suspectId}_$questionId"
        edit { InvestigationRules.fileTestimony(it, case, id, suspectId, questionId) }
        return investigation().filedTestimonies.any { it.id == id }
    }

    fun resetInterview(suspectId: String) {
        edit { InvestigationRules.resetInterview(it, suspectId) }
    }

    fun setSuspectNote(suspectId: String, note: String) {
        edit { InvestigationRules.setSuspectNote(it, suspectId, note) }
    }

    fun setItemNote(itemId: String, note: String) {
        edit { InvestigationRules.setItemNote(it, itemId, note) }
    }

    fun discoverItem(itemId: String): Boolean {
        val case = activeCase()

        if (case.items.none { it.id == itemId }) return false
        if (!canDiscover(itemId)) return false

        edit {
            InvestigationRules.discoverItem(it, case, itemId)
        }

        return itemId in investigation().discoveredItemIds
    }

    fun setScroll(fileId: String, offset: Double) {
        edit { InvestigationRules.setScroll(it, fileId, offset) }
    }

    fun pin(
        type: String,
        entityId: String,
        excerpt: String?,
        xPercent: Double? = null,
        yPercent: Double? = null,
    ): String {
        val existing = investigation().boardNodes.find { it.type == type && it.entityId == entityId }
        if (existing != null) return existing.id
        val id = ids.next("node")
        edit { InvestigationRules.pin(it, id, type, entityId, excerpt, xPercent, yPercent) }
        return id
    }

    fun moveNode(nodeId: String, x: Double, y: Double, persist: Boolean = true) {
        val id = state.progression.activeCaseId
        state = state.withInvestigation(id) { InvestigationRules.moveNode(it, nodeId, x, y) }
        if (persist) saves.saveCase(id, state.investigation(id))
    }

    fun setNodeExcerpt(nodeId: String, excerpt: String) {
        edit { InvestigationRules.setNodeExcerpt(it, nodeId, excerpt) }
    }

    fun setNodeNote(nodeId: String, note: String) {
        edit { InvestigationRules.setNodeNote(it, nodeId, note) }
    }

    fun removeNode(nodeId: String) {
        edit { InvestigationRules.removeNode(it, nodeId) }
    }

    fun connect(fromNodeId: String, toNodeId: String, label: String = "hilo") {
        if (fromNodeId == toNodeId) return
        val id = ids.next("conn")
        edit { InvestigationRules.connect(it, id, fromNodeId, toNodeId, label) }
    }

    fun removeConnection(connectionId: String) {
        edit { InvestigationRules.removeConnection(it, connectionId) }
    }

    fun objectMemory(itemId: String): ObjectMemory = MemoryQuery.memory(investigation(), itemId)

    fun saveDocumentFragment(
        itemId: String,
        documentId: String,
        fragment: String,
        highlights: List<HighlightRange> = emptyList(),
    ): Boolean {
        val case = activeCase()
        val id = ids.next("doclink")
        edit { InvestigationRules.saveDocumentFragment(it, case, itemId, id, documentId, fragment, highlights) }
        return objectMemory(itemId).documents.any { it.id == id }
    }

    fun removeDocumentFragment(itemId: String, connectionId: String) {
        edit { InvestigationRules.removeDocumentFragment(it, itemId, connectionId) }
    }

    fun saveMentalNote(
        itemId: String,
        noteId: String?,
        referenceType: ReferenceType,
        referenceId: String,
        text: String,
        highlights: List<HighlightRange>,
    ): Boolean {
        val case = activeCase()
        val id = noteId ?: ids.next("mnote")
        edit {
            InvestigationRules.saveMentalNote(it, case, itemId, id, referenceType, referenceId, text, highlights)
        }
        return objectMemory(itemId).notes.any { it.id == id && it.text == text.trim() }
    }

    fun removeMentalNote(itemId: String, noteId: String) {
        edit { InvestigationRules.removeMentalNote(it, itemId, noteId) }
    }

    fun evaluate(accusedId: String, selectedMemoryIds: Set<String>): Verdict {
        val case = activeCase()
        val entityIds = memoryEvidenceIds(case, investigation(), selectedMemoryIds)
        return evaluateIndictment(case.solution, accusedId, entityIds)
    }

    /** Marks the case solved, clears its investigation, and unlocks the next file. */
    fun applySuccess(): String? {
        val currentId = state.progression.activeCaseId
        val next = CaseCatalog.nextId(currentId)
        val unlocked = state.progression.unlockedCaseIds.toMutableList()
        if (next != null && next !in unlocked) unlocked += next
        val progression = state.progression.copy(
            activeCaseId = next ?: currentId,
            unlockedCaseIds = unlocked,
            completedCaseIds = (state.progression.completedCaseIds + currentId).distinct(),
        )
        val cleared = CaseCatalog.freshState(CaseCatalog.require(currentId))
        var investigations = state.investigations + (currentId to cleared)
        if (next != null && next !in investigations) {
            investigations = investigations + (next to CaseCatalog.freshState(CaseCatalog.require(next)))
        }
        state = state.copy(progression = progression, investigations = investigations)
        saves.saveCase(currentId, cleared)
        saves.saveProgress(progression)
        return next
    }

    private fun edit(
        block: (CaseInvestigationState) -> CaseInvestigationState,
    ) {
        val id = state.progression.activeCaseId
        val case = activeCase()
        val itemsBefore = investigation().discoveredItemIds.toSet()
        val availableBefore = case.suspects.flatMap { suspect ->
            suspect.questions
                .filter { canAskQuestion(suspect.id, it) }
                .map { it.id }
        }.toSet()
        state = state.withInvestigation(id, block)
        saves.saveCase(id, state.investigation(id))
        val current = investigation()
        val newItemIds = current.discoveredItemIds.filter {
            it !in itemsBefore
        }
        for (itemId in newItemIds) {
            val item = case.items.firstOrNull {
                it.id == itemId
            } ?: continue

            unlockedQuestionNotices += "Objeto descubierto: ${item.name}"
        }
        for (suspect in case.suspects) {
            val asked = current.interviews[suspect.id]
                ?.askedQuestionIds
                .orEmpty()
            for (question in suspect.questions) {
                if (question.id in availableBefore) continue
                if (question.id in asked) continue
                if (!canAskQuestion(suspect.id, question)) continue
                val requirementIds = (
                    question.requiredDiscoveryIds +
                        listOfNotNull(
                            question.revealsItem,
                            question.revealsClue,
                        ).flatMap { rewardId ->
                            case.discoveries
                                .firstOrNull { it.id == rewardId }
                                ?.requiredDiscoveryIds
                                .orEmpty()
                        }
                    ).distinct()
                val evidenceNames = requirementIds.map { discoveryId ->
                    case.items
                        .firstOrNull { it.id == discoveryId }
                        ?.name
                        ?: CaseCatalog.findClue(case, discoveryId)
                            ?.description
                        ?: discoveryId
                }
                val evidenceText = evidenceNames
                    .mapIndexed { index, name ->
                        "${index + 1}. $name"
                    }
                    .joinToString("\n")
                val message = buildString {
                    append("${suspect.name}: ${question.question}")

                    if (evidenceText.isNotBlank()) {
                        append("\n\nDesbloqueada gracias a:\n")
                        append(evidenceText)
                    }
                }
                unlockedQuestionNotices += message
            }
        }
    }
}

private class IdFactory(private val now: () -> Long) {
    private var sequence = 0

    fun next(prefix: String): String {
        sequence += 1
        return "${prefix}_${now().toString(16)}_$sequence"
    }
}
