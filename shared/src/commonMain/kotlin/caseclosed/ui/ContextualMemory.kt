package caseclosed.ui

import caseclosed.data.ButtonIcons
import caseclosed.engine.MemoryQuery
import caseclosed.model.CaseData
import caseclosed.model.CaseFile
import caseclosed.model.HighlightRange
import caseclosed.model.InspectionPanelMode
import caseclosed.model.Item
import caseclosed.model.ReferenceType
import korlibs.image.color.Colors
import korlibs.korge.input.onClick
import korlibs.korge.input.onMouseDrag
import korlibs.korge.input.onOut
import korlibs.korge.input.onOver
import korlibs.korge.input.onScroll
import korlibs.korge.tween.get
import korlibs.korge.tween.tweenNoWait
import korlibs.korge.ui.uiTextInput
import korlibs.korge.view.Container
import korlibs.korge.view.addUpdater
import korlibs.korge.view.alpha
import korlibs.korge.view.circle
import korlibs.korge.view.container
import korlibs.korge.view.fixedSizeContainer
import korlibs.korge.view.image
import korlibs.korge.view.position
import korlibs.korge.view.rotation
import korlibs.korge.view.scale
import korlibs.korge.view.solidRect
import korlibs.korge.view.text
import korlibs.math.geom.Point
import korlibs.math.geom.Size
import korlibs.math.geom.degrees
import korlibs.math.interpolation.EASE_OUT_QUAD
import korlibs.math.interpolation.Easing
import korlibs.time.seconds
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.time.DurationUnit

fun memoryPanelHeight(mode: InspectionPanelMode, documents: Int, notes: Int, canSend: Boolean): Double =
    when (mode) {
        InspectionPanelMode.DESCRIPTION -> if (canSend) 360.0 else 270.0
        InspectionPanelMode.CONVERSATION -> 360.0
        InspectionPanelMode.DOCUMENTS -> (180.0 + documents.coerceAtLeast(1) * 120.0).coerceAtMost(540.0)
        InspectionPanelMode.MENTAL_NOTES -> (180.0 + notes.coerceAtLeast(1) * 140.0).coerceAtMost(560.0)
    }

fun Container.drawMemoryIcons(
    assets: AssetBank,
    frameX: Double,
    frameY: Double,
    frameW: Double,
    frameH: Double,
    boxX: Double,
    boxY: Double,
    boxW: Double,
    boxH: Double,
    mode: InspectionPanelMode,
    onAsk: () -> Unit,
    onDocuments: () -> Unit,
    onNotes: () -> Unit,
) {
    val size = 82.0
    val gap = 16.0
    val stack = size * 3 + gap * 2
    val spaceRight = frameX + frameW - (boxX + boxW)
    val spaceLeft = boxX - frameX
    val preferRight = spaceRight >= spaceLeft
    var x = if (preferRight) boxX + boxW + 10.0 else boxX - size - 10.0
    x = x.coerceIn(frameX + 4.0, frameX + frameW - size - 4.0)
    val overlaps = x < boxX + boxW && x + size > boxX
    if (overlaps) {
        x = if (preferRight) {
            (boxX - size - 10.0).coerceAtLeast(frameX + 4.0)
        } else {
            (boxX + boxW + 10.0).coerceAtMost(frameX + frameW - size - 4.0)
        }
    }
    val minY = frameY + 4.0
    val maxY = (frameY + frameH - stack - 4.0).coerceAtLeast(minY)
    val y = (boxY + (boxH - stack) / 2.0).coerceIn(minY, maxY)
    val hover = container { mouseEnabled = false }
    fun hideHelp() = hover.clearChildren()
    fun showHelp(anchorX: Double, anchorY: Double, help: String) {
        hover.clearChildren()
        val chipW = (help.length * 11.0 + 28.0).coerceIn(140.0, 360.0)
        val chipH = 40.0
        val cx = (anchorX + size / 2.0 - chipW / 2.0).coerceIn(frameX, frameX + frameW - chipW)
        var cy = anchorY - chipH - 8.0
        if (cy < frameY) cy = anchorY + size + 8.0
        hover.solidRect(chipW, chipH, Palette.brass) { position(cx, cy); mouseEnabled = false }
        hover.solidRect(chipW - 4.0, chipH - 4.0, Palette.paper) { position(cx + 2.0, cy + 2.0); mouseEnabled = false }
        hover.text(help, textSize = 18.0, color = Palette.ink) { position(cx + 12.0, cy + 8.0); mouseEnabled = false }
    }
    memoryMark(assets, x, y, size, "?", ButtonIcons.PREGUNTA, mode == InspectionPanelMode.CONVERSATION, "Preguntar a una persona", ::showHelp, ::hideHelp, onAsk)
    memoryMark(assets, x, y + size + gap, size, "▤", ButtonIcons.TAB_EXPEDIENTES, mode == InspectionPanelMode.DOCUMENTS, "Ver y leer expedientes", ::showHelp, ::hideHelp, onDocuments)
    memoryMark(assets, x, y + (size + gap) * 2, size, "◉", ButtonIcons.NOTAS, mode == InspectionPanelMode.MENTAL_NOTES, "Notas mentales", ::showHelp, ::hideHelp, onNotes)
    hover.removeFromParent()
    addChild(hover)
}

fun Container.drawMemoryPanel(
    host: Container,
    nav: Navigator,
    case: CaseData,
    placeName: String,
    item: Item?,
    sceneItemIds: List<String>,
    mode: InspectionPanelMode,
    suspectId: String?,
    canSend: Boolean,
    sheetY: Double,
    sheetH: Double,
    animate: Boolean,
    onClose: () -> Unit,
    onRefresh: () -> Unit,
) {
    val sheet = container { position(16.0, if (animate) sheetY + 28.0 else sheetY) }
    val width = Desk.W - 32.0
    sheet.solidRect(width, sheetH, Palette.panelShadow) { position(4.0, 6.0); alpha = 0.45; mouseEnabled = false }
    sheet.solidRect(width, sheetH, Palette.brass)
    sheet.solidRect(width - 10.0, sheetH - 10.0, Palette.paper) { position(5.0, 5.0) }
    if (item == null) {
        sheet.memoryHeading("Observa $placeName", 22.0, 28.0, width - 44.0)
        sheet.text("Toca un objeto para investigar.", textSize = 22.0, color = Palette.ink) { position(22.0, 100.0) }
    } else {
        when (mode) {
            InspectionPanelMode.DESCRIPTION -> sheet.drawDescription(nav, item, canSend, width, sheetH, onClose, onRefresh)
            InspectionPanelMode.CONVERSATION -> sheet.drawConversation(nav, case, item, suspectId, width, sheetH)
            InspectionPanelMode.DOCUMENTS -> sheet.drawDocuments(host, nav, case, item, width, sheetH, onRefresh)
            InspectionPanelMode.MENTAL_NOTES -> sheet.drawNotes(host, nav, case, item, sceneItemIds, width, sheetH, onRefresh)
        }
    }
    if (animate) {
        sheet.tweenNoWait(sheet::y[sheetY], time = 0.22.seconds, easing = Easing.EASE_OUT_QUAD)
    }
}

private fun Container.drawDescription(
    nav: Navigator,
    item: Item,
    canSend: Boolean,
    width: Double,
    sheetH: Double,
    onClose: () -> Unit,
    onRefresh: () -> Unit,
) {
    val openItem = { nav.push(Route.ItemDetail(item.id)) }
    memoryPortrait(nav.assets, item.image, 18.0, 16.0, 72.0)
    memoryHit(18.0, 16.0, 72.0, 72.0, "Ver el objeto", openItem)
    val titleW = (width - 196.0).coerceAtLeast(160.0)
    memoryHeading(clipText(item.name, 24), 104.0, 18.0, titleW)
    memoryHit(104.0, 16.0, titleW.coerceAtMost(420.0), 48.0, "Ver el objeto", openItem)
    cornerMark(width - 58.0, 16.0, "×", "Dejar el objeto") { onClose() }
    val body = wrapLines(item.description, width - 56.0, 22.0).take(4).joinToString("\n")
    blockText(body, 22.0, 108.0, width - 56.0, 22.0, Palette.ink)
    if (canSend) {
        actionButton(
            "Al escritorio",
            22.0,
            sheetH - 70.0,
            280.0,
            52.0,
            Palette.wax,
            Palette.paper,
            nav.assets,
            ButtonIcons.ENVIAR,
        ) {
            nav.engine.discoverItem(item.id)
            onRefresh()
        }
    }
}

private fun Container.drawConversation(
    nav: Navigator,
    case: CaseData,
    item: Item,
    suspectId: String?,
    width: Double,
    sheetH: Double,
) {
    val suspect = case.suspects.firstOrNull { it.id == suspectId }
    if (suspect == null) {
        text("Elige a quién preguntar.", textSize = 22.0, color = Palette.ink) { position(22.0, 36.0) }
        return
    }
    val openSuspect = { nav.push(Route.Interview(suspect.id)) }
    memoryPortrait(nav.assets, suspect.portrait, 18.0, 22.0, 108.0)
    memoryHit(18.0, 22.0, 108.0, 108.0, "Ir al interrogatorio", openSuspect)
    val nameW = (width - 180.0).coerceAtLeast(160.0)
    memoryHeading(suspect.name, 142.0, 18.0, nameW)
    memoryHit(142.0, 18.0, nameW.coerceAtMost(420.0), 48.0, "Ir al interrogatorio", openSuspect)
    val reply = MemoryQuery.reply(case, nav.engine.investigation(), suspect.id, item)
    val typed = container { position(142.0, 78.0) }
    var shown = 0
    var running = reply.isNotEmpty()
    var carry = 0.0
    val cue = text("seguir ▸", textSize = 18.0, color = Palette.wax) {
        position(width - 150.0, sheetH - 42.0)
        visible = running
    }
    fun paint() {
        typed.clearChildren()
        typed.blockText(reply.take(shown), 0.0, 0.0, width - 170.0, 22.0, Palette.ink)
        cue.visible = running
    }
    paint()
    solidRect(width - 160.0, sheetH - 90.0, Colors.WHITE) {
        position(136.0, 70.0)
        alpha = 0.01
        onClick {
            if (!running) return@onClick
            shown = reply.length
            running = false
            carry = 0.0
            paint()
        }
    }
    addUpdater { dt ->
        if (!running) return@addUpdater
        carry += dt.toDouble(DurationUnit.SECONDS) * 42.0
        val step = carry.toInt()
        if (step <= 0) return@addUpdater
        carry -= step
        shown = (shown + step).coerceAtMost(reply.length)
        if (shown >= reply.length) running = false
        paint()
    }
}

private fun Container.drawDocuments(
    host: Container,
    nav: Navigator,
    case: CaseData,
    item: Item,
    width: Double,
    sheetH: Double,
    onRefresh: () -> Unit,
) {
    memoryHeading("Expedientes", 22.0, 12.0, width - 120.0)
    cornerMark(width - 90.0, 6.0, "✎", "Ver y vincular expedientes", nav.assets, ButtonIcons.EDITAR, 72.0) {
        host.documentMemoryDialog(nav, case, item, onRefresh)
    }
    val docs = nav.engine.objectMemory(item.id).documents
    if (docs.isEmpty()) {
        text("Sin registro todavía.", textSize = 20.0, color = Palette.ink) { position(22.0, 84.0) }
        blockText(
            "Con el botón editar abres los expedientes. La frase que marques se envía como evidencia.",
            22.0,
            118.0,
            width - 44.0,
            20.0,
            Palette.inkSoft,
        )
        return
    }
    text("Toca la imagen o el título para leer el expediente.", textSize = 16.0, color = Palette.inkSoft) {
        position(22.0, 64.0)
        mouseEnabled = false
    }
    scrollBox(16.0, 96.0, width - 32.0, (sheetH - 112.0).coerceAtLeast(80.0), 0.0, onScroll = {}) {
        var y = 0.0
        for (link in docs) {
            val file = case.files.firstOrNull { it.id == link.documentId }
            val row = y
            val openFile = { if (file != null) nav.push(Route.Document(file.id)) }
            memoryPortrait(nav.assets, file?.thumbnail, 0.0, row, 64.0)
            memoryHit(0.0, row, 64.0, 64.0, "Leer expediente", openFile)
            val titleW = (width - 170.0).coerceAtLeast(160.0)
            memorySubtitle(file?.title ?: "Expediente", 76.0, row, titleW)
            memoryHit(76.0, row, titleW.coerceAtMost(420.0), 36.0, "Leer expediente", openFile)
            cornerMark(width - 88.0, row, "×", "Quitar extracto") {
                nav.engine.removeDocumentFragment(item.id, link.id)
                onRefresh()
            }
            y = row + 44.0
            y += markedWords(link.fragment, link.highlights, 76.0, y, width - 150.0, null, 20.0) + 16.0
            if (y < row + 80.0) y = row + 80.0
        }
        y
    }
}

private fun Container.drawNotes(
    host: Container,
    nav: Navigator,
    case: CaseData,
    item: Item,
    sceneItemIds: List<String>,
    width: Double,
    sheetH: Double,
    onRefresh: () -> Unit,
) {
    memoryHeading("Notas mentales", 22.0, 12.0, width - 100.0)
    cornerMark(width - 58.0, 14.0, "✎", "Editar notas", nav.assets, ButtonIcons.EDITAR) {
        host.mentalNotesDialog(nav, case, item, sceneItemIds, onRefresh)
    }
    val notes = nav.engine.objectMemory(item.id).notes
    if (notes.isEmpty()) {
        text("Sin notas todavía.", textSize = 20.0, color = Palette.ink) { position(22.0, 84.0) }
        return
    }
    scrollBox(16.0, 72.0, width - 32.0, sheetH - 88.0, 0.0, onScroll = {}) {
        var y = 0.0
        for (note in notes) {
            val row = y
            val help = linkHelp(note.referenceType)
            val openNote = { openLinked(nav, note.referenceType, note.referenceId) }
            memoryPortrait(nav.assets, MemoryQuery.referenceImage(case, note.referenceType, note.referenceId), 0.0, row, 76.0)
            memoryHit(0.0, row, 76.0, 76.0, help, openNote)
            val titleW = (width - 170.0).coerceAtLeast(160.0)
            y += memorySubtitle(
                MemoryQuery.referenceName(case, note.referenceType, note.referenceId),
                88.0,
                row,
                titleW,
            )
            memoryHit(88.0, row, titleW.coerceAtMost(420.0), 36.0, help, openNote)
            y += markedWords(note.text, note.highlights, 88.0, y, width - 150.0, null, 20.0) + 20.0
            if (y < row + 88.0) y = row + 88.0
        }
        y
    }
}

private class GlassDialog(
    val inner: Container,
    val fit: (Double) -> Unit,
    val dismiss: () -> Unit,
)

private fun Container.glassDialog(panelW: Double): GlassDialog {
    val layer = container()
    layer.solidRect(Desk.W, Desk.H, Colors.BLACK) { alpha = 0.28 }
    val shell = layer.container()
    val inner = container()
    val fit: (Double) -> Unit = { contentH ->
        if (inner.parent != null) inner.removeFromParent()
        shell.clearChildren()
        val panelH = (contentH + 44.0).coerceIn(180.0, Desk.H - 32.0)
        shell.position((Desk.W - panelW) / 2.0, ((Desk.H - panelH) / 2.0).coerceAtLeast(12.0))
        shell.solidRect(panelW, panelH, Palette.brass) { alpha = 0.62 }
        shell.solidRect(panelW - 10.0, panelH - 10.0, Palette.paper) {
            position(5.0, 5.0)
            alpha = 0.82
        }
        inner.position(22.0, 18.0)
        shell.addChild(inner)
    }
    return GlassDialog(inner, fit) { layer.removeFromParent() }
}

fun Container.askAboutObject(nav: Navigator, case: CaseData, item: Item, onPick: (String) -> Unit) {
    val dialog = glassDialog(640.0)
    val listH = (case.suspects.size * 108.0).coerceAtLeast(108.0)
    val scrollH = listH.coerceAtMost(520.0)
    dialog.fit(96.0 + scrollH)
    dialog.inner.apply {
        text("¿Qué sabes sobre este objeto?", textSize = 24.0, color = Palette.ink)
        text(clipText(item.name, 36), textSize = 16.0, color = Palette.inkSoft) { position(0.0, 38.0) }
        cornerMark(540.0, 0.0, "×", "Cerrar") { dialog.dismiss() }
        scrollBox(0.0, 78.0, 580.0, scrollH, 0.0, onScroll = {}) {
            var y = 0.0
            for (suspect in case.suspects) {
                val row = y
                solidRect(560.0, 96.0, Palette.paperShade) { position(0.0, row) }
                memoryPortrait(nav.assets, suspect.portrait, 10.0, row + 12.0, 72.0)
                text(suspect.name, textSize = 20.0, color = Palette.ink) { position(98.0, row + 34.0); mouseEnabled = false }
                val help = container { mouseEnabled = false }
                solidRect(560.0, 96.0, Colors.WHITE) {
                    position(0.0, row)
                    alpha = 0.01
                    onClick {
                        dialog.dismiss()
                        onPick(suspect.id)
                    }
                    onOver {
                        help.clearChildren()
                        val label = "Preguntar a ${suspect.name}"
                        val chipW = label.length * 8.0 + 20.0
                        help.solidRect(chipW, 28.0, Palette.brass) { position(98.0, row + 62.0); mouseEnabled = false }
                        help.solidRect(chipW - 4.0, 24.0, Palette.paper) { position(100.0, row + 64.0); mouseEnabled = false }
                        help.text(label, textSize = 13.0, color = Palette.ink) { position(108.0, row + 68.0); mouseEnabled = false }
                    }
                    onOut { help.clearChildren() }
                }
                y += 108.0
            }
            y
        }
    }
}

fun Container.documentMemoryDialog(nav: Navigator, case: CaseData, item: Item, onDone: () -> Unit) {
    val dialog = glassDialog(660.0)
    val body = dialog.inner
        var page = 0
        var fileId: String? = null
        var anchor: Int? = null
        var tail: Int? = null
        var marks = emptySet<Int>()
        var chosen: String? = null
        var readerScroll = 0.0
        var marking = false
        fun close() {
            dialog.dismiss()
            onDone()
        }
        var paint: () -> Unit = {}
        fun openFile(id: String) {
            fileId = id
            anchor = null
            tail = null
            marks = emptySet()
            chosen = null
            readerScroll = 0.0
            marking = false
            page = 1
            paint()
        }
        paint = {
            body.clearChildren()
            val file = if (page == 0) null else case.files.firstOrNull { it.id == fileId }
            if (page != 0 && file == null) page = 0
            val contentH = if (page == 0 || file == null) {
                body.drawFileChoices(nav, case, item, onClose = ::close, onOpen = ::openFile)
            } else {
                    val presets = file.sections.flatMap { section ->
                        section.highlightableClues.orEmpty().map { it.text }
                    } + nav.engine.investigation().highlights
                        .filter { it.sourceId == file.id }
                        .map { it.text }
                    val script = documentScript(file, presets)
                    fun currentPhrase(): String? {
                        chosen?.let { return it }
                        val start = anchor ?: return null
                        val end = tail ?: return null
                        val lo = min(start, end)
                        val hi = max(start, end)
                        val slice = script.words.subList(lo, hi + 1)
                        if (slice.isEmpty()) return null
                        return script.plain.substring(slice.first().start, slice.last().end)
                    }
                    fun markPhrase(): String? {
                        val phrase = currentPhrase() ?: return null
                        val sectionId = file.sections.firstOrNull { phrase in it.content }?.id
                        val existing = nav.engine.investigation().highlights
                            .find { it.sourceId == file.id && it.text == phrase }
                        nav.engine.saveHighlight(existing?.id, "document", file.id, sectionId, null, phrase, "")
                        chosen = phrase
                        anchor = null
                        tail = null
                        marks = emptySet()
                        return phrase
                    }
                    body.drawReader(
                        file,
                        script,
                        anchor,
                        tail,
                        marks,
                        chosen,
                        nav.assets,
                        onClose = ::close,
                        onBack = {
                            page = 0
                            paint()
                        },
                        onRange = { lo, hi ->
                            chosen = null
                            anchor = lo
                            tail = hi
                            marks = emptySet()
                            paint()
                        },
                        scroll = readerScroll,
                        onScrolled = { readerScroll = it },
                        marking = marking,
                        onToggleMark = {
                            marking = !marking
                            paint()
                        },
                        onWord = { index ->
                            val word = script.words[index]
                            val start = anchor
                            val end = tail
                            val midSelection = start != null && end == null
                            if (word.preset != null && !midSelection) {
                                chosen = word.preset
                                anchor = null
                                tail = null
                                marks = emptySet()
                            } else {
                                chosen = null
                                if (start == null || end == null) {
                                    if (start == null) {
                                        anchor = index
                                        marks = emptySet()
                                    } else {
                                        tail = index
                                        marks = emptySet()
                                    }
                                } else {
                                    val lo = min(start, end)
                                    val hi = max(start, end)
                                    if (index in lo..hi) {
                                        marks = if (index in marks) marks - index else marks + index
                                    } else {
                                        anchor = index
                                        tail = null
                                        marks = emptySet()
                                    }
                                }
                            }
                            paint()
                        },
                        onMark = {
                            if (markPhrase() != null) paint()
                        },
                        onSend = {
                            val phrase = currentPhrase() ?: return@drawReader
                            val id = fileId ?: return@drawReader
                            val start = anchor
                            val end = tail
                            val ranges = if (chosen == null && start != null && end != null) {
                                val lo = min(start, end)
                                val hi = max(start, end)
                                val phraseStart = script.words[lo].start
                                marks.filter { it in lo..hi }.map { index ->
                                    val word = script.words[index]
                                    HighlightRange(word.start - phraseStart, word.end - phraseStart)
                                }
                            } else {
                                emptyList()
                            }
                            markPhrase()
                            if (nav.engine.saveDocumentFragment(item.id, id, phrase, ranges)) close()
                        },
                    )
            }
            dialog.fit(contentH)
        }
        paint()
}

fun Container.mentalNotesDialog(
    nav: Navigator,
    case: CaseData,
    item: Item,
    sceneItemIds: List<String>,
    onDone: () -> Unit,
) {
    val dialog = glassDialog(660.0)
    val body = dialog.inner
        var page = 0
        var editingId: String? = null
        var kind = ReferenceType.OBJECT
        var pickedId: String? = null
        var draft = ""
        var marking = false
        var highlights = emptyList<HighlightRange>()
        fun close() {
            dialog.dismiss()
            onDone()
        }
        fun targets(): List<Pair<String, String>> = when (kind) {
            ReferenceType.PERSON -> case.suspects.map { it.id to it.name }
            ReferenceType.OBJECT -> (sceneItemIds + nav.engine.investigation().discoveredItemIds)
                .distinct()
                .mapNotNull { id -> case.items.firstOrNull { it.id == id }?.let { found -> found.id to found.name } }
            ReferenceType.DOCUMENT -> case.files.map { it.id to it.title }
        }
        fun paint() {
            body.clearChildren()
            val contentH = if (page == 0) {
                body.drawNoteList(nav, case, item, onClose = ::close, onAdd = {
                    editingId = null
                    kind = ReferenceType.OBJECT
                    pickedId = null
                    draft = ""
                    marking = false
                    highlights = emptyList()
                    page = 1
                    paint()
                }, onEdit = { noteId ->
                    val note = nav.engine.objectMemory(item.id).notes.firstOrNull { it.id == noteId }
                    if (note != null) {
                        editingId = note.id
                        kind = note.referenceType
                        pickedId = note.referenceId
                        draft = note.text
                        highlights = note.highlights
                        marking = true
                        page = 1
                        paint()
                    }
                }, onRemove = { noteId ->
                    nav.engine.removeMentalNote(item.id, noteId)
                    paint()
                })
            } else {
                body.drawNoteEditor(
                    nav, case, item, kind, pickedId, targets(), draft, marking, highlights,
                    onClose = ::close,
                    onBack = { page = 0; paint() },
                    onKind = {
                        kind = it
                        pickedId = null
                        paint()
                    },
                    onPick = { pickedId = it; paint() },
                    onDraft = { draft = it },
                    onMark = {
                        draft = it
                        marking = true
                        if (highlights.any { range -> range.endExclusive > draft.length }) highlights = emptyList()
                        paint()
                    },
                    onRewrite = { marking = false; paint() },
                    onToggle = { start, end ->
                        highlights = if (highlights.any { it.start == start && it.endExclusive == end }) {
                            highlights.filterNot { it.start == start && it.endExclusive == end }
                        } else {
                            highlights + HighlightRange(start, end)
                        }
                        paint()
                    },
                    onSave = { text, ranges ->
                        val ref = pickedId
                        if (ref != null && nav.engine.saveMentalNote(item.id, editingId, kind, ref, text, ranges)) {
                            close()
                        }
                    },
                )
            }
            dialog.fit(contentH)
        }
        paint()
}

private fun Container.drawFileChoices(
    nav: Navigator,
    case: CaseData,
    item: Item,
    onClose: () -> Unit,
    onOpen: (String) -> Unit,
): Double {
    text("Elegir expediente", textSize = 26.0, color = Palette.ink)
    cornerMark(560.0, 0.0, "×", "Cerrar") { onClose() }
    val rows = case.files.map { file ->
        file to (item.id in file.relatedItemIds || file.id in item.relatedFileIds)
    }
    val listH = rows.sumOf { (_, mentions) -> if (mentions) 118.0 else 88.0 }.coerceAtLeast(88.0)
    val scrollH = listH.coerceAtMost(560.0)
    scrollBox(0.0, 56.0, 600.0, scrollH, 0.0, onScroll = {}) {
        var y = 0.0
        for ((file, mentions) in rows) {
            val row = y
            val rowH = if (mentions) 108.0 else 80.0
            solidRect(580.0, rowH, Palette.paperShade) { position(0.0, row) }
            memoryPortrait(nav.assets, file.thumbnail, 8.0, row + 8.0, 64.0)
            val title = clipText(file.title, 28)
            text(title, textSize = 20.0, color = Palette.ink) { position(84.0, row + 14.0); mouseEnabled = false }
            if (mentions) {
                val lineW = (title.length * 20.0 * 0.52).coerceAtMost(470.0)
                solidRect(lineW, 2.4, Palette.wax) { position(84.0, row + 40.0); mouseEnabled = false }
                text(clipText("Este expediente menciona ${item.name}.", 40), textSize = 15.0, color = Palette.inkSoft) {
                    position(84.0, row + 52.0)
                    mouseEnabled = false
                }
            } else {
                text("Leer y marcar una frase", textSize = 15.0, color = Palette.mahoganyDeep) {
                    position(84.0, row + 44.0)
                    mouseEnabled = false
                }
            }
            solidRect(580.0, rowH, Colors.WHITE) {
                position(0.0, row)
                alpha = 0.01
                onClick { onOpen(file.id) }
            }
            y += rowH + 10.0
        }
        y
    }
    return 68.0 + scrollH
}

fun Container.deskPhraseReader(nav: Navigator, file: CaseFile) {
    var anchor: Int? = null
    var tail: Int? = null
    var marks = emptySet<Int>()
    var chosen: String? = null
    var readerScroll = 0.0
    var marking = false
    val stage = container()
    fun paint() {
        stage.clearChildren()
        val presets = file.sections.flatMap { section ->
            section.highlightableClues.orEmpty().map { it.text }
        } + nav.engine.investigation().highlights
            .filter { it.sourceId == file.id }
            .map { it.text }
        val script = documentScript(file, presets)
        fun currentPhrase(): String? {
            chosen?.let { return it }
            val start = anchor ?: return null
            val end = tail ?: return null
            val lo = min(start, end)
            val hi = max(start, end)
            val slice = script.words.subList(lo, hi + 1)
            if (slice.isEmpty()) return null
            return script.plain.substring(slice.first().start, slice.last().end)
        }
        fun savePhrase(): String? {
            val phrase = currentPhrase()?.trim().orEmpty()
            if (phrase.isEmpty()) return null
            val section = file.sections.firstOrNull { phrase in it.content }
            val clue = section?.highlightableClues.orEmpty().firstOrNull { it.text == phrase }
            val existing = nav.engine.investigation().highlights
                .find { it.sourceId == file.id && it.text == phrase }
            nav.engine.saveHighlight(
                id = clue?.id ?: existing?.id,
                sourceType = "document",
                sourceId = file.id,
                sectionId = section?.id,
                questionId = null,
                text = phrase,
                note = existing?.note ?: clue?.description.orEmpty(),
            )
            chosen = phrase
            anchor = null
            tail = null
            marks = emptySet()
            return phrase
        }
        stage.drawReader(
            file,
            script,
            anchor,
            tail,
            marks,
            chosen,
            nav.assets,
            onClose = {},
            onBack = {},
            onWord = { index ->
                val word = script.words[index]
                val start = anchor
                val end = tail
                val midSelection = start != null && end == null
                if (word.preset != null && !midSelection) {
                    chosen = word.preset
                    anchor = null
                    tail = null
                    marks = emptySet()
                } else {
                    chosen = null
                    if (start == null || end == null) {
                        if (start == null) {
                            anchor = index
                            marks = emptySet()
                        } else {
                            tail = index
                            marks = emptySet()
                        }
                    } else {
                        val lo = min(start, end)
                        val hi = max(start, end)
                        if (index in lo..hi) {
                            marks = if (index in marks) marks - index else marks + index
                        } else {
                            anchor = index
                            tail = null
                            marks = emptySet()
                        }
                    }
                }
                paint()
            },
            onRange = { lo, hi ->
                chosen = null
                anchor = lo
                tail = hi
                marks = emptySet()
                paint()
            },
            scroll = readerScroll,
            onScrolled = { readerScroll = it },
            marking = marking,
            onToggleMark = {
                marking = !marking
                paint()
            },
            onMark = {
                savePhrase()
                paint()
            },
            onSend = {
                savePhrase()
                paint()
            },
            pageW = 608.0,
            bodyLimit = 800.0,
            showFrame = false,
            showImages = true,
            notebook = true,
            sentPhrases = nav.engine.investigation().highlights
                .filter { it.sourceId == file.id && it.text.isNotBlank() }
                .map { it.text }
                .toSet(),
        )
    }
    paint()
}

private fun Container.drawReader(
    file: caseclosed.model.CaseFile,
    script: DocumentScript,
    anchor: Int?,
    tail: Int?,
    marks: Set<Int>,
    chosen: String?,
    assets: AssetBank,
    onClose: () -> Unit,
    onBack: () -> Unit,
    onWord: (Int) -> Unit,
    onRange: (Int, Int) -> Unit,
    scroll: Double,
    onScrolled: (Double) -> Unit,
    marking: Boolean,
    onToggleMark: () -> Unit,
    onMark: () -> Unit,
    onSend: () -> Unit,
    pageW: Double = 600.0,
    bodyLimit: Double = 420.0,
    showFrame: Boolean = true,
    showImages: Boolean = false,
    notebook: Boolean = false,
    sentPhrases: Set<String> = emptySet(),
): Double {
    val textW = if (notebook) pageW - 28.0 else pageW - 40.0
    val help = if (marking) {
        "Modo marca. Arrastra para subrayar. La bolita de arriba es el inicio y la de abajo el final."
    } else {
        "Arrastra para leer el expediente. Toca Marcar texto cuando quieras subrayar una frase."
    }
    val viewTop = if (showFrame) {
        memoryHeading(clipText(file.title, 28), 0.0, 0.0, textW)
        blockText(help, 0.0, 52.0, textW, 16.0, Palette.ink)
        cornerMark(0.0, 108.0, "‹", "Volver") { onBack() }
        cornerMark(pageW - 40.0, 0.0, "×", "Cerrar") { onClose() }
        160.0
    } else if (notebook) {
        0.0
    } else {
        blockText(help, 0.0, 0.0, textW, 16.0, Palette.ink)
        52.0
    }
    val chosenRange = if (chosen == null) {
        null
    } else {
        wordsCovering(script, chosen) ?: run {
            val indexes = script.words.mapIndexedNotNull { index, word -> if (word.preset == chosen) index else null }
            if (indexes.isEmpty()) null else indexes.min()..indexes.max()
        }
    }
    val sentSpans = sentPhrases.mapNotNull { wordsCovering(script, it) }
    val sentWords = sentSpans.flatMap { it.toList() }.toSet()
    val sentEnds = sentSpans.map { it.last }.toSet()
    val currentPhrase = when {
        chosen != null -> chosen
        anchor != null && tail != null -> {
            val lo = min(anchor, tail)
            val hi = max(anchor, tail)
            val slice = script.words.subList(lo, hi + 1)
            if (slice.isEmpty()) null else script.plain.substring(slice.first().start, slice.last().end)
        }
        else -> null
    }
    val alreadySent = currentPhrase != null && sentPhrases.any { it.trim() == currentPhrase.trim() }
    val phrase = chosenRange ?: when {
        anchor != null && tail != null -> min(anchor, tail)..max(anchor, tail)
        anchor != null -> anchor..anchor
        else -> null
    }
    val bodyH = if (notebook) bodyLimit else scriptBodyHeight(script).coerceIn(80.0, bodyLimit)
    val hits = mutableListOf<WordHit>()
    val viewport = fixedSizeContainer(Size(pageW, bodyH), clip = true) { position(0.0, viewTop) }
    val page = viewport.container()
    val selection = page.container { mouseEnabled = false }
    var y = 4.0
    if (notebook) y = page.notebookHeader(file, textW, help)
    if (script.words.isEmpty()) {
        page.text("Este expediente no tiene texto.", textSize = 20.0, color = Palette.ink) { position(0.0, y) }
        y += 40.0
    }
    var wordIndex = 0
    for (block in script.blocks) {
        if (block.heading.isNotBlank()) {
            y += if (notebook) {
                page.penHeading(block.heading, 0.0, y, textW)
            } else {
                page.sectionHeading(block.heading, 0.0, y, textW)
            }
        }
        val count = block.words.size
        y += page.flowPhrase(
            block.words,
            wordIndex,
            marks,
            0.0,
            y,
            textW,
            hits,
            ruled = notebook,
            sentWords = sentWords,
            sentEnds = sentEnds,
        )
        wordIndex += count
        y += 22.0
    }
    if (showImages) {
        for (section in file.sections) {
            val image = section.image ?: continue
            val photoW = textW.coerceAtMost(420.0)
            val frame = page.container { position(8.0, y) }
            if (notebook) {
                frame.solidRect(photoW + 10.0, 228.0, Palette.paperShade) {
                    position(-6.0, -4.0)
                    mouseEnabled = false
                }
                frame.solidRect(52.0, 14.0, Palette.manila) {
                    position(16.0, -8.0)
                    alpha = 0.85
                    mouseEnabled = false
                }
                frame.solidRect(38.0, 12.0, Palette.manila) {
                    position(photoW - 70.0, 206.0)
                    alpha = 0.75
                    mouseEnabled = false
                }
            }
            frame.photo(assets.get(image.src), photoW, 220.0, image.caption, Palette.dossier)
            y += 236.0
            y += page.blockText(image.caption, 0.0, y, textW, 14.0, Palette.inkSoft)
            y += 16.0
        }
    }
    val contentH = y + 8.0
    val handles = page.container { mouseEnabled = false }
    var offset = scroll.coerceIn(0.0, (contentH - bodyH).coerceAtLeast(0.0))
    val maxOffset = (contentH - bodyH).coerceAtLeast(0.0)
    val thumbH = if (maxOffset <= 0.0) bodyH else (bodyH * bodyH / contentH).coerceIn(36.0, bodyH)
    val thumb = if (maxOffset > 0.0) {
        viewport.solidRect(8.0, bodyH, Palette.paperShade) { position(pageW - 12.0, 0.0); mouseEnabled = false }
        viewport.solidRect(8.0, thumbH, Palette.brass) { position(pageW - 12.0, 0.0); mouseEnabled = false }
    } else {
        null
    }
    fun placeThumb() {
        val bar = thumb ?: return
        val travel = (bodyH - thumbH).coerceAtLeast(1.0)
        bar.y = if (maxOffset <= 0.0) 0.0 else offset / maxOffset * travel
    }
    fun setOffset(value: Double) {
        offset = value.coerceIn(0.0, maxOffset)
        page.y = -offset
        placeThumb()
        onScrolled(offset)
    }
    setOffset(offset)
    var startGrab = Point(-1000.0, -1000.0)
    var endGrab = Point(-1000.0, -1000.0)
    var fixedStart = phrase?.first ?: 0
    var fixedEnd = phrase?.last ?: 0
    var liveLo = phrase?.first
    var liveHi = phrase?.last
    fun paintSelection(range: IntRange?) {
        selection.clearChildren()
        handles.clearChildren()
        val shown = if (range == null) emptyList() else hits.filter { it.index in range }
        if (shown.isEmpty()) return
        for (hit in shown) {
            selection.solidRect(hit.w + 2.0, READER_TEXT + 6.0, Palette.gold) {
                position(hit.x - 1.0, hit.y - 2.0)
                mouseEnabled = false
            }
        }
        val first = shown.minBy { it.index }
        val last = shown.maxBy { it.index }
        liveLo = first.index
        liveHi = last.index
        if (!marking) {
            startGrab = Point(-1000.0, -1000.0)
            endGrab = Point(-1000.0, -1000.0)
            return
        }
        handles.selectionHandle(first.x, first.y, first.h, ballOnTop = true)
        handles.selectionHandle(last.x + last.w, last.y, last.h, ballOnTop = false)
        startGrab = Point(first.x, first.y - 12.0)
        endGrab = Point(last.x + last.w, last.y + last.h + 6.0)
    }
    paintSelection(phrase)
    val catcher = page.solidRect(textW, contentH.coerceAtLeast(bodyH), Colors.WHITE) {
        alpha = 0.01
    }
    var dragMode = "new"
    var dragMoved = false
    var dragOrigin: Int? = null
    var holdStart = fixedStart
    var holdEnd = fixedEnd
    var scrollOrigin = offset
    catcher.onMouseDrag { info ->
        if (!marking) {
            if (info.start) scrollOrigin = offset
            else if (!info.end) setOffset(scrollOrigin - info.dy)
            return@onMouseDrag
        }
        val inView = viewport.globalToLocal(Point(info.cx, info.cy))
        if (!info.start && !info.end) {
            if (inView.y < 36.0) setOffset(offset - 18.0)
            else if (inView.y > bodyH - 36.0) setOffset(offset + 18.0)
        }
        val local = page.globalToLocal(Point(info.cx, info.cy))
        if (info.start) {
            dragMode = when {
                nearPoint(local, startGrab) -> "start"
                nearPoint(local, endGrab) -> "end"
                else -> "new"
            }
            dragMoved = false
            dragOrigin = wordAt(hits, local.x, local.y)
            holdStart = fixedStart
            holdEnd = fixedEnd
        } else if (!info.end) {
            if (dragMode == "new" && abs(info.dx) + abs(info.dy) < 8.0) return@onMouseDrag
            dragMoved = true
            val word = wordAt(hits, local.x, local.y) ?: return@onMouseDrag
            val origin = dragOrigin ?: word
            val range = when (dragMode) {
                "start" -> min(word, holdEnd)..max(word, holdEnd)
                "end" -> min(holdStart, word)..max(holdStart, word)
                else -> min(origin, word)..max(origin, word)
            }
            paintSelection(range)
        } else if (dragMode == "new" && !dragMoved) {
            val index = dragOrigin ?: return@onMouseDrag
            onWord(index)
        } else {
            val lo = liveLo ?: return@onMouseDrag
            val hi = liveHi ?: return@onMouseDrag
            onRange(lo, hi)
        }
    }
    if (maxOffset > 0.0) {
        viewport.onScroll { event ->
            setOffset(offset - event.scrollDeltaYPixels.toDouble())
        }
        viewport.solidRect(24.0, bodyH, Colors.WHITE) {
            position(pageW - 24.0, 0.0)
            alpha = 0.01
            onMouseDrag { info ->
                val localY = viewport.globalToLocal(Point(info.cx, info.cy)).y
                val travel = (bodyH - thumbH).coerceAtLeast(1.0)
                setOffset((localY - thumbH / 2.0) / travel * maxOffset)
            }
        }
    }
    y = viewTop + bodyH + 10.0
    if (notebook && alreadySent) {
        solidRect(textW, 58.0, Palette.paperShade) {
            position(0.0, y)
            mouseEnabled = false
        }
        solidRect(8.0, 58.0, Palette.greenFelt) {
            position(0.0, y)
            mouseEnabled = false
        }
        text("Enviada como evidencia", textSize = 16.0, color = Palette.greenFelt) {
            position(16.0, y + 6.0)
            mouseEnabled = false
        }
        text(clipText(currentPhrase, 52), textSize = 14.0, color = Palette.ink) {
            position(16.0, y + 30.0)
            mouseEnabled = false
        }
        y += 68.0
    }
    val markW = (pageW * 0.46).coerceAtMost(300.0)
    actionButton(
        "Marcar texto",
        0.0,
        y,
        markW,
        56.0,
        if (marking) Palette.gold else Palette.brassDim,
        Palette.paper,
        assets,
        ButtonIcons.EDITAR,
        onToggleMark,
    )
    y += 68.0
    val ready = chosen != null || (anchor != null && tail != null)
    if (ready) {
        val half = ((pageW - 12.0) / 2.0).coerceAtMost(318.0)
        actionButton(
            "Guardar texto",
            0.0,
            y,
            half,
            56.0,
            Palette.wax,
            Palette.paper,
            assets,
            ButtonIcons.GUARDAR,
            onMark,
        )
        actionButton(
            if (alreadySent) "Enviada" else "Enviar como evidencia",
            half + 12.0,
            y,
            half,
            56.0,
            if (alreadySent) Palette.gold else Palette.greenFelt,
            Palette.paper,
            assets,
            ButtonIcons.GUARDAR,
            onSend,
        )
        y += 68.0
    }
    return y
}

private fun Container.drawNoteList(
    nav: Navigator,
    case: CaseData,
    item: Item,
    onClose: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onRemove: (String) -> Unit,
): Double {
    val notes = nav.engine.objectMemory(item.id).notes
    text("Notas mentales", textSize = 26.0, color = Palette.ink)
    text("${notes.size}/${MemoryQuery.LIMIT}", textSize = 18.0, color = Palette.inkSoft) { position(0.0, 36.0) }
    cornerMark(560.0, 0.0, "×", "Cerrar") { onClose() }
    var y = 78.0
    if (notes.isEmpty()) {
        text("No hay notas todavía.", textSize = 18.0, color = Palette.inkSoft) { position(0.0, y) }
        y += 44.0
    }
    for (note in notes) {
        val row = y
        solidRect(580.0, 110.0, Palette.paperShade) { position(0.0, row); alpha = 0.72 }
        memoryPortrait(nav.assets, MemoryQuery.referenceImage(case, note.referenceType, note.referenceId), 8.0, row + 16.0, 72.0)
        text(clipText(MemoryQuery.referenceName(case, note.referenceType, note.referenceId), 22), textSize = 16.0, color = Palette.inkSoft) {
            position(92.0, row + 10.0)
        }
        text(clipText(note.text, 42), textSize = 18.0, color = Palette.ink) { position(92.0, row + 38.0) }
            cornerMark(430.0, row + 58.0, "✎", "Editar nota", nav.assets, ButtonIcons.EDITAR) { onEdit(note.id) }
        cornerMark(500.0, row + 58.0, "×", "Quitar nota") { onRemove(note.id) }
        y += 122.0
    }
    val full = notes.size >= MemoryQuery.LIMIT
    actionButton(
        if (full) "Límite de cuatro" else "+ Añadir nota",
        0.0,
        y + 8.0,
        360.0,
        56.0,
        if (full) Palette.brassDim else Palette.wax,
        Palette.paper,
        nav.assets,
        ButtonIcons.NOTAS,
    ) {
        if (!full) onAdd()
    }
    return y + 76.0
}

private fun Container.drawNoteEditor(
    nav: Navigator,
    case: CaseData,
    item: Item,
    kind: ReferenceType,
    pickedId: String?,
    targets: List<Pair<String, String>>,
    draft: String,
    marking: Boolean,
    highlights: List<HighlightRange>,
    onClose: () -> Unit,
    onBack: () -> Unit,
    onKind: (ReferenceType) -> Unit,
    onPick: (String) -> Unit,
    onDraft: (String) -> Unit,
    onMark: (String) -> Unit,
    onRewrite: () -> Unit,
    onToggle: (Int, Int) -> Unit,
    onSave: (String, List<HighlightRange>) -> Unit,
): Double {
    text("Nota sobre ${clipText(item.name, 24)}", textSize = 22.0, color = Palette.ink)
    cornerMark(0.0, 36.0, "‹", "Volver") { onBack() }
    cornerMark(560.0, 0.0, "×", "Cerrar") { onClose() }
    val field = if (!marking) {
        uiTextInput(draft, Size(580.0, 90.0)) {
            position(0.0, 418.0)
            textSize = 16.0
        }
    } else {
        null
    }
    listOf(
        ReferenceType.OBJECT to "Objeto",
        ReferenceType.PERSON to "Persona",
        ReferenceType.DOCUMENT to "Expediente",
    ).forEachIndexed { index, (type, label) ->
        val x = index * 196.0
        solidRect(188.0, 40.0, if (kind == type) Palette.gold else Palette.paperShade) { position(x, 78.0) }
        text(label, textSize = 16.0, color = Palette.ink) { position(x + 46.0, 88.0); mouseEnabled = false }
        solidRect(188.0, 40.0, Colors.WHITE) {
            position(x, 78.0)
            alpha = 0.01
            onClick {
                if (field != null) onDraft(field.text)
                onKind(type)
            }
        }
    }
    val picked = pickedId?.let { id ->
        MemoryQuery.referenceName(case, kind, id) to MemoryQuery.referenceImage(case, kind, id)
    }
    if (picked != null) {
        memoryPortrait(nav.assets, picked.second, 0.0, 132.0, 56.0)
        text(clipText(picked.first, 32), textSize = 16.0, color = Palette.ink) { position(68.0, 150.0) }
    }
    scrollBox(0.0, 200.0, 600.0, 180.0, 0.0, onScroll = {}) {
        var y = 0.0
        for ((id, title) in targets) {
            val row = y
            val on = id == pickedId
            solidRect(580.0, 44.0, if (on) Palette.gold else Palette.paperShade) { position(0.0, row) }
            text(clipText(title, 40), textSize = 15.0, color = Palette.ink) { position(12.0, row + 12.0); mouseEnabled = false }
            solidRect(580.0, 44.0, Colors.WHITE) {
                position(0.0, row)
                alpha = 0.01
                onClick {
                    if (field != null) onDraft(field.text)
                    onPick(id)
                }
            }
            y += 52.0
        }
        y
    }
    text("Escribe tu pensamiento", textSize = 14.0, color = Palette.inkSoft) { position(0.0, 392.0) }
    if (field != null) {
        solidRect(260.0, 48.0, Palette.brassDim) { position(0.0, 522.0) }
        text("Marcar palabras", textSize = 16.0, color = Palette.paper) { position(48.0, 536.0); mouseEnabled = false }
        solidRect(260.0, 48.0, Colors.WHITE) {
            position(0.0, 522.0)
            alpha = 0.01
            onClick { onMark(field.text) }
        }
        solidRect(310.0, 48.0, Palette.greenFelt) { position(270.0, 522.0) }
        text("Enviar como evidencia", textSize = 14.0, color = Palette.paper) { position(292.0, 537.0); mouseEnabled = false }
        solidRect(310.0, 48.0, Colors.WHITE) {
            position(270.0, 522.0)
            alpha = 0.01
            onClick { onSave(field.text, emptyList()) }
        }
        return 590.0
    } else {
        text("Toca una palabra para resaltarla. Vuelve a tocarla para quitarla.", textSize = 13.0, color = Palette.inkSoft) {
            position(0.0, 418.0)
        }
        scrollBox(0.0, 442.0, 600.0, 160.0, 0.0, onScroll = {}) {
            markedWords(draft, highlights, 0.0, 0.0, 560.0, onToggle) + 8.0
        }
        solidRect(220.0, 48.0, Palette.brassDim) { position(0.0, 620.0) }
        text("Reescribir", textSize = 16.0, color = Palette.paper) { position(52.0, 634.0); mouseEnabled = false }
        solidRect(220.0, 48.0, Colors.WHITE) {
            position(0.0, 620.0)
            alpha = 0.01
            onClick { onDraft(draft); onRewrite() }
        }
        solidRect(340.0, 48.0, Palette.greenFelt) { position(240.0, 620.0) }
        text("Enviar como evidencia", textSize = 14.0, color = Palette.paper) { position(262.0, 635.0); mouseEnabled = false }
        solidRect(340.0, 48.0, Colors.WHITE) {
            position(240.0, 620.0)
            alpha = 0.01
            onClick { onSave(draft, highlights) }
        }
        return 688.0
    }
}

private fun Container.memoryMark(
    assets: AssetBank,
    x: Double,
    y: Double,
    size: Double,
    glyph: String,
    icon: String?,
    active: Boolean,
    help: String,
    showHelp: (Double, Double, String) -> Unit,
    hideHelp: () -> Unit,
    onPress: () -> Unit,
) {
    val plate = container { position(x, y) }
    if (active) {
        plate.solidRect(size + 12.0, size + 18.0, Palette.gold) { position(-6.0, -6.0) }
        plate.solidRect(size, size, Palette.wax)
        plate.solidRect(size - 12.0, size - 12.0, Palette.gold) {
            position(6.0, 6.0)
            mouseEnabled = false
        }
    } else {
        plate.solidRect(size, size, Palette.brass) { alpha = 0.92 }
        plate.solidRect(size - 4.0, size - 4.0, Palette.mahoganyDeep) {
            position(2.0, 2.0)
            alpha = 0.78
            mouseEnabled = false
        }
    }
    val bmp = icon?.let { assets.get(it) }
    if (bmp != null) {
        val pad = if (active) 22.0 else 14.0
        val fitted = min((size - pad) / bmp.width.toDouble(), (size - pad) / bmp.height.toDouble())
        plate.image(bmp) {
            scale(fitted)
            position((size - bmp.width * fitted) / 2.0, (size - bmp.height * fitted) / 2.0)
            mouseEnabled = false
        }
    } else {
        plate.text(glyph, textSize = if (active) 40.0 else 34.0, color = if (active) Palette.wax else Palette.paper) {
            position(if (glyph == "?") size * 0.30 else size * 0.26, size * 0.22)
            mouseEnabled = false
        }
    }
    plate.solidRect(size, size, Colors.WHITE) {
        alpha = 0.01
        onClick {
            hideHelp()
            onPress()
        }
        onOver { showHelp(x, y, help) }
        onOut { hideHelp() }
    }
}

private fun wordsCovering(script: DocumentScript, phrase: String): IntRange? {
    val target = phrase.trim().replace(Regex("\\s+"), " ")
    if (target.isEmpty()) return null
    for (start in script.words.indices) {
        val joined = StringBuilder()
        for (end in start..script.words.lastIndex) {
            if (joined.isNotEmpty()) joined.append(' ')
            joined.append(script.words[end].text)
            if (joined.toString() == target) return start..end
            if (joined.length > target.length) break
        }
    }
    return null
}

private fun phraseCovers(content: String, phrase: String, range: IntRange): Boolean {
    var from = 0
    while (from < content.length) {
        val at = content.indexOf(phrase, from)
        if (at < 0) return false
        if (range.first < at + phrase.length && range.last >= at) return true
        from = at + phrase.length.coerceAtLeast(1)
    }
    return false
}

private fun Container.cornerMark(
    x: Double,
    y: Double,
    glyph: String,
    help: String,
    assets: AssetBank? = null,
    icon: String? = null,
    size: Double = 40.0,
    onPress: () -> Unit,
) {
    val plate = container { position(x, y) }
    val hover = container { mouseEnabled = false }
    plate.solidRect(size, size, Palette.brass)
    plate.solidRect(size - 4.0, size - 4.0, Palette.paper) { position(2.0, 2.0); mouseEnabled = false }
    val bmp = if (assets != null && !icon.isNullOrBlank()) assets.get(icon) else null
    if (bmp != null) {
        val box = size * 0.7
        val fitted = min(box / bmp.width.toDouble().coerceAtLeast(1.0), box / bmp.height.toDouble().coerceAtLeast(1.0))
        plate.image(bmp) {
            scale(fitted)
            position((size - bmp.width * fitted) / 2.0, (size - bmp.height * fitted) / 2.0)
            mouseEnabled = false
        }
    } else {
        plate.text(glyph, textSize = size * 0.5, color = Palette.ink) {
            position(size * 0.28, size * 0.2)
            mouseEnabled = false
        }
    }
    plate.solidRect(size, size, Colors.WHITE) {
        alpha = 0.01
        onClick { onPress() }
        onOver {
            hover.clearChildren()
            val chipW = help.length * 8.0 + 18.0
            hover.solidRect(chipW, 28.0, Palette.brass) { position(-chipW + size, size + 4.0); mouseEnabled = false }
            hover.solidRect(chipW - 4.0, 24.0, Palette.paper) { position(-chipW + size + 2.0, size + 6.0); mouseEnabled = false }
            hover.text(help, textSize = 13.0, color = Palette.ink) { position(-chipW + size + 8.0, size + 10.0); mouseEnabled = false }
        }
        onOut { hover.clearChildren() }
    }
}

private fun openLinked(nav: Navigator, type: ReferenceType, id: String) {
    when (type) {
        ReferenceType.PERSON -> nav.push(Route.Interview(id))
        ReferenceType.DOCUMENT -> nav.push(Route.Document(id))
        ReferenceType.OBJECT -> nav.push(Route.ItemDetail(id))
    }
}

private fun linkHelp(type: ReferenceType): String = when (type) {
    ReferenceType.PERSON -> "Ir al interrogatorio"
    ReferenceType.DOCUMENT -> "Abrir expediente"
    ReferenceType.OBJECT -> "Ver el objeto"
}

private fun Container.memoryHit(x: Double, y: Double, w: Double, h: Double, help: String, onPress: () -> Unit) {
    val host = this
    val hover = container { mouseEnabled = false }
    solidRect(w, h, Colors.WHITE) {
        position(x, y)
        alpha = 0.01
        onClick { onPress() }
        onOver {
            hover.removeFromParent()
            host.addChild(hover)
            hover.clearChildren()
            val chipW = help.length * 8.2 + 18.0
            val chipX = x.coerceAtMost((x + w - chipW).coerceAtLeast(0.0))
            val chipY = y + h + 2.0
            hover.solidRect(chipW, 28.0, Palette.brass) { position(chipX, chipY); mouseEnabled = false }
            hover.solidRect(chipW - 4.0, 24.0, Palette.paper) { position(chipX + 2.0, chipY + 2.0); mouseEnabled = false }
            hover.text(help, textSize = 13.0, color = Palette.ink) { position(chipX + 8.0, chipY + 6.0); mouseEnabled = false }
        }
        onOut { hover.clearChildren() }
    }
}

private fun Container.memoryPortrait(assets: AssetBank, path: String?, x: Double, y: Double, size: Double) {
    solidRect(size, size, Palette.brass) { position(x, y); mouseEnabled = false }
    val bmp = path?.let { assets.get(it) } ?: return
    val inner = size - 6.0
    val fitted = max(inner / bmp.width.toDouble(), inner / bmp.height.toDouble())
    fixedSizeContainer(Size(inner, inner), clip = true) {
        position(x + 3.0, y + 3.0)
        mouseEnabled = false
        image(bmp) {
            scale(fitted)
            position((inner - bmp.width * fitted) / 2.0, (inner - bmp.height * fitted) / 2.0)
            mouseEnabled = false
        }
    }
}

private fun Container.markedWords(
    body: String,
    highlights: List<HighlightRange>,
    x: Double,
    y: Double,
    maxWidth: Double,
    onToggle: ((Int, Int) -> Unit)?,
    textSize: Double = 20.0,
): Double {
    val tokens = Regex("\\S+").findAll(body).toList()
    if (tokens.isEmpty()) return 0.0
    var cx = x
    var cy = y
    val lineH = textSize * 1.45
    for (token in tokens) {
        val word = token.value
        val width = word.length * textSize * 0.56 + 12.0
        if (cx > x && cx + width > x + maxWidth) {
            cx = x
            cy += lineH
        }
        val start = token.range.first
        val end = token.range.last + 1
        val marked = highlights.any { it.start == start && it.endExclusive == end }
        if (marked) {
            solidRect(width, lineH - 4.0, Palette.gold) { position(cx, cy - 2.0); mouseEnabled = false }
        }
        text(word, textSize = textSize, color = if (marked) Palette.mahoganyDeep else Palette.ink) {
            position(cx + 4.0, cy)
            mouseEnabled = false
        }
        if (onToggle != null) {
            solidRect(width, lineH - 4.0, Colors.WHITE) {
                position(cx, cy - 2.0)
                alpha = 0.01
                onClick { onToggle(start, end) }
            }
        }
        cx += width
    }
    return cy + lineH - y
}

private fun Container.memoryHeading(label: String, x: Double, y: Double, width: Double) {
    text(label, textSize = 30.0, color = Palette.ink) { position(x, y); mouseEnabled = false }
    solidRect(width.coerceAtMost(420.0), 5.0, Palette.gold) { position(x, y + 38.0); mouseEnabled = false }
}

private fun Container.memorySubtitle(label: String, x: Double, y: Double, width: Double): Double {
    solidRect(8.0, 28.0, Palette.wax) { position(x, y); mouseEnabled = false }
    text(clipText(label, 32), textSize = 22.0, color = Palette.mahoganyDeep) {
        position(x + 16.0, y)
        mouseEnabled = false
    }
    solidRect(width.coerceAtMost(480.0), 2.0, Palette.brass) { position(x + 16.0, y + 30.0); mouseEnabled = false }
    return 40.0
}

private fun Container.sectionHeading(label: String, x: Double, y: Double, width: Double): Double {
    solidRect(width, 48.0, Palette.paperShade) { position(x, y); mouseEnabled = false }
    solidRect(8.0, 48.0, Palette.wax) { position(x, y); mouseEnabled = false }
    text(clipText(label, 28), textSize = 30.0, color = Palette.mahoganyDeep) {
        position(x + 18.0, y + 8.0)
        mouseEnabled = false
    }
    return 58.0
}

private data class DocWord(val start: Int, val end: Int, val text: String, val preset: String? = null)

private data class DocBlock(val heading: String, val words: List<DocWord>)

private data class DocumentScript(val plain: String, val words: List<DocWord>, val blocks: List<DocBlock>)

private fun documentScript(file: caseclosed.model.CaseFile, presets: List<String> = emptyList()): DocumentScript {
    val plain = StringBuilder()
    val words = mutableListOf<DocWord>()
    val blocks = mutableListOf<DocBlock>()
    val phrases = presets.filter { it.isNotBlank() }
    for (section in file.sections) {
        val blockWords = mutableListOf<DocWord>()
        val content = section.content.trim()
        for (match in Regex("\\S+").findAll(content)) {
            if (plain.isNotEmpty() && !plain.endsWith(' ') && !plain.endsWith('\n')) plain.append(' ')
            val start = plain.length
            plain.append(match.value)
            val preset = phrases
                .filter { phrase -> phraseCovers(content, phrase, match.range) }
                .maxByOrNull { it.length }
            val word = DocWord(start, plain.length, match.value, preset)
            words += word
            blockWords += word
        }
        if (blockWords.isNotEmpty() || section.heading.isNotBlank()) {
            blocks += DocBlock(section.heading, blockWords)
        }
    }
    return DocumentScript(plain.toString(), words, blocks)
}

private const val READER_TEXT = 32.0
private const val READER_LINE = 50.0

private fun wordWidth(text: String): Double = text.length * READER_TEXT * 0.60 + 14.0

private fun scriptBodyHeight(script: DocumentScript): Double {
    if (script.words.isEmpty()) return 48.0
    var y = 4.0
    for (block in script.blocks) {
        if (block.heading.isNotBlank()) y += 58.0
        y += phraseRows(block.words, 560.0) * READER_LINE + 22.0
    }
    return y
}

private fun phraseRows(words: List<DocWord>, maxWidth: Double): Double {
    if (words.isEmpty()) return 0.0
    var cx = 0.0
    var rows = 1.0
    for (word in words) {
        val width = wordWidth(word.text)
        if (cx > 0.0 && cx + width > maxWidth) {
            cx = 0.0
            rows += 1.0
        }
        cx += width
    }
    return rows
}

private data class WordHit(val index: Int, val x: Double, val y: Double, val w: Double, val h: Double)

private fun Container.notebookHeader(file: caseclosed.model.CaseFile, width: Double, help: String): Double {
    text("EVIDENCIA", textSize = 20.0, color = Palette.wax) {
        position(width - 168.0, 34.0)
        rotation = (-16).degrees
        alpha = 0.55
        mouseEnabled = false
    }
    var y = 8.0
    text(file.title, textSize = 28.0, color = Palette.ink) {
        position(0.0, y)
        mouseEnabled = false
    }
    y += 40.0
    text("${file.documentNumber}    ${file.date}", textSize = 15.0, color = Palette.inkSoft) {
        position(0.0, y)
        mouseEnabled = false
    }
    y += 26.0
    y += blockText(file.shortDescription, 0.0, y, width - 8.0, 17.0, Palette.ink)
    y += 10.0
    y += blockText(help, 0.0, y, width - 8.0, 14.0, Palette.brassDim)
    return y + 18.0
}

private fun Container.flowPhrase(
    words: List<DocWord>,
    firstIndex: Int,
    marks: Set<Int>,
    x: Double,
    y: Double,
    maxWidth: Double,
    hits: MutableList<WordHit>,
    ruled: Boolean = false,
    sentWords: Set<Int> = emptySet(),
    sentEnds: Set<Int> = emptySet(),
): Double {
    if (words.isEmpty()) return 0.0
    val textSize = READER_TEXT
    val lineH = READER_LINE
    val gutter = if (ruled) 16.0 else 0.0
    val limit = maxWidth - gutter
    var cx = x + gutter
    var cy = y
    fun baseline(rowY: Double) {
        if (!ruled) return
        val wobble = ((rowY.toInt() / 9) % 3) - 1.0
        val rule = limit * (0.9 + ((rowY.toInt() / 13) % 4) * 0.02)
        solidRect(rule, 1.15, Palette.paperEdge) {
            position(x + gutter + wobble, rowY + textSize + 8.0)
            alpha = 0.92
            mouseEnabled = false
        }
    }
    words.forEachIndexed { offset, word ->
        val index = firstIndex + offset
        val width = wordWidth(word.text)
        if (cx > x + gutter && cx + width > x + limit) {
            baseline(cy)
            cx = x + gutter
            cy += lineH
        }
        if (ruled && index in sentWords) {
            solidRect(5.0, lineH - 10.0, Palette.greenFelt) {
                position(x, cy + 4.0)
                mouseEnabled = false
            }
            solidRect(width - 4.0, 3.4, Palette.greenFelt) {
                position(cx, cy + textSize + 2.0)
                mouseEnabled = false
            }
        } else if (ruled && (index in marks || word.preset != null)) {
            val wobble = (word.text.length % 3) - 1.0
            solidRect(width - 6.0, 2.5, Palette.wax) {
                position(cx + 1.0, cy + textSize + 1.0 + wobble)
                alpha = 0.82
                mouseEnabled = false
            }
            if (width > 40.0) {
                solidRect(width * 0.58, 1.5, Palette.wax) {
                    position(cx + 3.0, cy + textSize + 5.0)
                    alpha = 0.4
                    mouseEnabled = false
                }
            }
        } else if (index in marks) {
            solidRect(width + 2.0, textSize + 6.0, Palette.wax) {
                position(cx - 1.0, cy - 2.0)
                mouseEnabled = false
            }
        } else if (word.preset != null) {
            solidRect(width - 8.0, 3.0, Palette.wax) {
                position(cx + 2.0, cy + textSize + 4.0)
                mouseEnabled = false
            }
        }
        text(word.text, textSize = textSize, color = if (!ruled && index in marks) Palette.paper else Palette.ink) {
            position(cx + 2.0, cy)
            mouseEnabled = false
        }
        hits += WordHit(index, cx, cy, width, lineH)
        cx += width
        if (ruled && index in sentEnds) {
            val label = "Enviada"
            val labelW = label.length * 14.0 * 0.55
            if (cx + labelW + 8.0 > x + limit) {
                baseline(cy)
                cx = x + gutter
                cy += lineH
            }
            text(label, textSize = 14.0, color = Palette.greenFelt) {
                position(cx + 6.0, cy + 8.0)
                mouseEnabled = false
            }
        }
    }
    baseline(cy)
    return cy + lineH - y
}

private fun wordAt(hits: List<WordHit>, x: Double, y: Double): Int? {
    if (hits.isEmpty()) return null
    val row = hits.filter { y >= it.y - 8.0 && y <= it.y + it.h + 4.0 }
    val line = if (row.isNotEmpty()) {
        row
    } else {
        val nearest = hits.minBy { abs((it.y + it.h / 2.0) - y) }
        hits.filter { abs(it.y - nearest.y) < 2.0 }
    }
    val inside = line.firstOrNull { x >= it.x - 6.0 && x <= it.x + it.w + 6.0 }
    return (inside ?: line.minBy { abs((it.x + it.w / 2.0) - x) }).index
}

private fun nearPoint(local: Point, target: Point): Boolean {
    val dx = local.x - target.x
    val dy = local.y - target.y
    return dx * dx + dy * dy <= 18.0 * 18.0
}

private fun Container.selectionHandle(x: Double, y: Double, lineH: Double, ballOnTop: Boolean) {
    val radius = 9.0
    val lineW = 3.0
    if (ballOnTop) {
        circle(radius, Palette.wax) {
            position(x - radius, y - radius * 2.0 - 1.0)
            mouseEnabled = false
        }
        solidRect(lineW, lineH - 4.0, Palette.wax) {
            position(x - lineW / 2.0, y)
            mouseEnabled = false
        }
    } else {
        solidRect(lineW, lineH - 4.0, Palette.wax) {
            position(x - lineW / 2.0, y + 2.0)
            mouseEnabled = false
        }
        circle(radius, Palette.wax) {
            position(x - radius, y + lineH - 2.0)
            mouseEnabled = false
        }
    }
}
