package caseclosed.ui

import caseclosed.data.ButtonIcons
import caseclosed.data.CaseCatalog
import caseclosed.engine.FiledMark
import caseclosed.engine.HypothesisLine
import caseclosed.engine.HypothesisReading
import caseclosed.engine.analyzeHypothesis
import caseclosed.model.CaseData
import caseclosed.model.CaseInvestigationState
import caseclosed.model.ReferenceType
import caseclosed.model.Suspect
import caseclosed.model.Verdict
import korlibs.image.color.Colors
import korlibs.image.font.DefaultTtfFont
import korlibs.image.font.getTextBoundsWithGlyphs
import korlibs.korge.input.onClick
import korlibs.korge.view.Container
import korlibs.korge.view.View
import korlibs.korge.view.addUpdater
import korlibs.korge.view.alpha
import korlibs.korge.view.anchor
import korlibs.korge.view.container
import korlibs.korge.view.fixedSizeContainer
import korlibs.korge.view.image
import korlibs.korge.view.position
import korlibs.korge.view.rotation
import korlibs.korge.view.scale
import korlibs.korge.view.solidRect
import korlibs.korge.view.text
import korlibs.math.geom.Size
import korlibs.math.geom.degrees
import kotlin.math.max
import kotlin.math.sin
import kotlin.time.DurationUnit

fun buildConclusion(root: Container, nav: Navigator) {
    val engine = nav.engine
    val case = engine.activeCase()
    root.solidRect(Desk.W, Desk.H, Palette.mahoganyDeep)
    root.chrome("Acusación", case.title, nav, true)

    val accused = arrayOfNulls<String>(1)
    val picked = linkedSetOf<String>()
    val faceMarks = mutableMapOf<String, View>()
    var filter = "todos"

    val faceTop = Desk.HEADER + 12.0
    val gap = 14.0
    val cell = (688.0 - gap * 3) / 4.0
    val portrait = 112.0
    case.suspects.forEachIndexed { index, suspect ->
        val x = 16.0 + index * (cell + gap)
        val frame = root.solidRect(portrait + 8.0, portrait + 8.0, Palette.gold) {
            position(x + (cell - portrait - 8.0) / 2.0, faceTop)
            alpha = 0.0
            mouseEnabled = false
        }
        faceMarks[suspect.id] = frame
        root.chargePortrait(nav.assets, suspect.portrait, x + (cell - portrait) / 2.0, faceTop + 4.0, portrait)
        val name = clipText(suspect.name, 16)
        val nameX = x + (cell - name.length * 7.2) / 2.0
        root.text(name, textSize = 14.0, color = Palette.paper) {
            position(nameX.coerceAtLeast(x), faceTop + portrait + 14.0)
            mouseEnabled = false
        }
        root.solidRect(cell, portrait + 42.0, Colors.WHITE) {
            position(x, faceTop)
            alpha = 0.01
            onClick {
                accused[0] = suspect.id
                for ((id, box) in faceMarks) box.alpha = if (id == suspect.id) 1.0 else 0.0
            }
        }
    }

    val filterY = faceTop + portrait + 48.0
    val filters = listOf(
        "todos" to ButtonIcons.TAB_TODOS,
        "objetos" to ButtonIcons.TAB_OBJETOS,
        "personas" to ButtonIcons.TAB_SOSPECHOSOS,
        "expedientes" to ButtonIcons.TAB_EXPEDIENTES,
    )
    val filterMarks = mutableMapOf<String, View>()
    lateinit var paintList: () -> Unit
    filters.forEachIndexed { index, (id, icon) ->
        val button = root.container { position(16.0 + index * 64.0, filterY) }
        button.solidRect(52.0, 52.0, Palette.brass)
        val glow = button.solidRect(52.0, 52.0, Palette.gold) {
            alpha = if (id == filter) 1.0 else 0.0
            mouseEnabled = false
        }
        filterMarks[id] = glow
        button.solidRect(46.0, 46.0, Palette.mahoganyDeep) {
            position(3.0, 3.0)
            mouseEnabled = false
        }
        val bmp = nav.assets.get(icon)
        if (bmp != null) {
            val fitted = kotlin.math.min(36.0 / bmp.width.toDouble(), 36.0 / bmp.height.toDouble())
            button.image(bmp) {
                scale(fitted)
                position((52.0 - bmp.width * fitted) / 2.0, (52.0 - bmp.height * fitted) / 2.0)
                mouseEnabled = false
            }
        }
        button.solidRect(52.0, 52.0, Colors.WHITE) {
            alpha = 0.01
            onClick {
                filter = id
                for ((key, box) in filterMarks) box.alpha = if (key == filter) 1.0 else 0.0
                paintList()
            }
        }
    }

    val listTop = filterY + 64.0
    val listHost = root.container()
    paintList = {
        listHost.clearChildren()
        val cards = chargeCards(case, engine.investigation(), filter)
        listHost.scrollBox(16.0, listTop, 688.0, Desk.H - listTop - 128.0, 0.0, onScroll = {}) {
            var y = 4.0
            if (filter == "todos" || filter == "personas") {
                actionButton(
                    "Añadir respuesta",
                    8.0,
                    y,
                    360.0,
                    52.0,
                    Palette.wax,
                    Palette.paper,
                    nav.assets,
                    ButtonIcons.PREGUNTA,
                ) {
                    root.answerEvidenceDialog(nav) { paintList() }
                }
                y += 64.0
            }
            if (cards.isEmpty()) {
                y += blockText(emptyLead(filter), 8.0, y, 640.0, 18.0, Palette.paper)
                y += 12.0
                for (hint in emptyJumps(case, filter)) {
                    y += jumpHint(nav, hint, y)
                }
            }
            for (card in cards) {
                val textX = 112.0
                val titleW = 470.0
                val bodyW = 520.0
                val titleLines = wrapLines(card.title, titleW, 20.0)
                val subLines = wrapLines(card.subtitle, titleW, 16.0)
                val bodyLines = wrapLines(card.excerpt, bodyW, 18.0)
                val rowH = (
                    20.0 + titleLines.size * 26.0 + subLines.size * 22.0 + 6.0 + bodyLines.size * 24.0 + 16.0
                    ).coerceAtLeast(108.0)
                val row = y
                solidRect(660.0, rowH, if (card.id in picked) Palette.gold else Palette.brass) {
                    position(8.0, row)
                }
                solidRect(652.0, rowH - 8.0, Palette.paper) {
                    position(12.0, row + 4.0)
                    mouseEnabled = false
                }
                chargePortrait(nav.assets, card.image, 22.0, row + 16.0, 72.0)
                var lineY = row + 14.0
                solidRect(6.0, 22.0, Palette.wax) {
                    position(textX, lineY + 2.0)
                    mouseEnabled = false
                }
                for (line in titleLines) {
                    text(line, textSize = 20.0, color = Palette.mahoganyDeep) {
                        position(textX + 14.0, lineY)
                        mouseEnabled = false
                    }
                    lineY += 26.0
                }
                for (line in subLines) {
                    text(line, textSize = 16.0, color = Palette.inkSoft) {
                        position(textX + 14.0, lineY)
                        mouseEnabled = false
                    }
                    lineY += 22.0
                }
                lineY += 6.0
                for (line in bodyLines) {
                    text(line, textSize = 18.0, color = Palette.ink) {
                        position(textX, lineY)
                        mouseEnabled = false
                    }
                    lineY += 24.0
                }
                solidRect(28.0, 28.0, Palette.paperShade) {
                    position(608.0, row + 16.0)
                    mouseEnabled = false
                }
                solidRect(18.0, 18.0, Palette.wax) {
                    position(613.0, row + 21.0)
                    alpha = if (card.id in picked) 1.0 else 0.0
                    mouseEnabled = false
                }
                val cardId = card.id
                solidRect(660.0, rowH, Colors.WHITE) {
                    position(8.0, row)
                    alpha = 0.01
                    onClick {
                        if (cardId in picked) picked.remove(cardId) else picked.add(cardId)
                        nav.post { paintList() }
                    }
                }
                y += rowH + 12.0
            }
            y + 12.0
        }
    }
    paintList()

    root.actionButton(
        "Analizar hipótesis",
        20.0,
        Desk.H - 96.0,
        330.0,
        64.0,
        Palette.brass,
        Palette.ink,
        nav.assets,
        ButtonIcons.HIPOTESIS,
    ) {
        val filed = chargeCards(case, engine.investigation(), "todos")
        val marks = picked.mapNotNull { id ->
            val card = filed.firstOrNull { it.id == id } ?: return@mapNotNull null
            FiledMark(card.section, card.section, card.excerpt, card.keys)
        }
        val reading = analyzeHypothesis(case, marks)
        val suspect = accused[0]?.let { id -> case.suspects.firstOrNull { it.id == id } }
        root.hypothesisDialog(nav.assets, suspect, reading)
    }
    root.actionButton("Presentar acusación", 362.0, Desk.H - 96.0, 336.0, 64.0, Palette.wax, Palette.paper, nav.assets, ButtonIcons.ACUSAR) {
        val suspectId = accused[0]
        if (suspectId == null) {
            root.confirmDialog(
                "Sin nombre en el expediente",
                "Elige a la persona que acusas antes de enviar esto arriba.",
                "Volver",
                nav.assets,
                ButtonIcons.VOLVER,
            ) {}
            return@actionButton
        }
        val name = case.suspects.first { it.id == suspectId }.name
        root.confirmDialog(
            "¿Estás seguro?",
            "¿Archivar esta acusación contra $name? Un nombre equivocado queda en tu expediente. Si el jefe la rechaza, las notas siguen donde estaban.",
            "Presentar",
            nav.assets,
            ButtonIcons.ACUSAR,
        ) {
            val verdict = engine.evaluate(suspectId, picked)
            presentVerdict(root, nav, verdict)
        }
    }
    root.offerChargeGuide(nav)
}

private fun emptyLead(filter: String): String = when (filter) {
    "objetos" -> "Aún no hay objetos. Consíguelos en la escena."
    "personas" -> "Aún no hay respuestas. Si ya preguntaste, toca Añadir respuesta."
    "expedientes" -> "Aún no hay extractos. Márcalos en un expediente o en la escena."
    else -> "Aún no hay pruebas. Toca una pantalla para conseguirlas."
}

private data class JumpHint(val icon: String, val screen: String, val action: String, val route: Route)

private fun emptyJumps(case: CaseData, filter: String): List<JumpHint> {
    val scene = if (case.scenes.size == 1) Route.SceneMap(case.scenes.first().id) else Route.SceneList
    val suspects = JumpHint(
        ButtonIcons.TAB_SOSPECHOSOS,
        "Sospechosos",
        "Elige a una persona, pregunta y toca Guardar como evidencia.",
        Route.Suspects,
    )
    val files = JumpHint(
        ButtonIcons.TAB_EXPEDIENTES,
        "Expedientes",
        "Abre un expediente, toca la ficha PISTA y luego Enviar como evidencia.",
        Route.Files,
    )
    val place = JumpHint(
        ButtonIcons.ESCENA,
        "Escena",
        "Abre un objeto, toca el botón editar y Enviar como evidencia.",
        scene,
    )
    return when (filter) {
        "objetos" -> listOf(place)
        "personas" -> listOf(suspects)
        "expedientes" -> listOf(files, place)
        else -> listOf(suspects, files, place)
    }
}

private fun Container.jumpHint(nav: Navigator, hint: JumpHint, y: Double, width: Double = 644.0): Double {
    val lines = wrapLines(hint.action, width - 130.0, 18.0)
    val h = (56.0 + lines.size * 24.0).coerceAtLeast(104.0)
    solidRect(width, h, Palette.brass) { position(8.0, y) }
    solidRect(width - 6.0, h - 6.0, Palette.paper) { position(11.0, y + 3.0); mouseEnabled = false }
    val iconY = y + (h - 64.0) / 2.0
    solidRect(64.0, 64.0, Palette.gold) { position(22.0, iconY); mouseEnabled = false }
    solidRect(56.0, 56.0, Palette.mahoganyDeep) { position(26.0, iconY + 4.0); mouseEnabled = false }
    val bmp = nav.assets.get(hint.icon)
    if (bmp != null) {
        val fitted = kotlin.math.min(40.0 / bmp.width.toDouble(), 40.0 / bmp.height.toDouble())
        image(bmp) {
            scale(fitted)
            position(
                26.0 + (56.0 - bmp.width * fitted) / 2.0,
                iconY + 4.0 + (56.0 - bmp.height * fitted) / 2.0,
            )
            mouseEnabled = false
        }
    }
    text("Ir a ${hint.screen}", textSize = 18.0, color = Palette.wax) {
        position(104.0, y + 14.0)
        mouseEnabled = false
    }
    lines.forEachIndexed { index, line ->
        text(line, textSize = 18.0, color = Palette.ink) {
            position(104.0, y + 42.0 + index * 24.0)
            mouseEnabled = false
        }
    }
    solidRect(width, h, Colors.WHITE) {
        position(8.0, y)
        alpha = 0.01
        onClick { nav.push(hint.route) }
    }
    return h + 12.0
}

private const val HYP_TEXT = 24.0
private const val HYP_SPEED = 22.0

private data class TypedSlot(
    val view: korlibs.korge.view.Text,
    val full: String,
    val at: Int,
    val y: Double,
    val charged: Boolean = false,
    val underline: korlibs.korge.view.View? = null,
    val glow: korlibs.korge.view.View? = null,
)

private fun Container.hypothesisDialog(assets: AssetBank, suspect: Suspect?, reading: HypothesisReading) {
    val panelW = 688.0
    val panelH = 1180.0
    val scrollY = 124.0
    overlay(panelW, panelH, dismissOnScrim = true) { dismiss ->
        text("Estás culpando a:", textSize = 22.0, color = Palette.inkSoft) {
            position(0.0, 0.0)
            mouseEnabled = false
        }
        chargePortrait(assets, suspect?.portrait, 0.0, 32.0, 78.0)
        val name = text(suspect?.name ?: "Nadie, todavía", textSize = 28.0, color = Palette.ink) {
            position(96.0, 48.0)
            mouseEnabled = false
        }
        text("Toca para verlo de una vez.", textSize = 16.0, color = Palette.inkSoft) {
            position(96.0, 84.0)
            mouseEnabled = false
        }
        val viewW = panelW - 56.0
        val viewH = panelH - 304.0
        val slots = mutableListOf<TypedSlot>()
        var nextAt = 0
        var rush = false
        val scroller = scrollBox(0.0, scrollY, viewW, viewH, 0.0, onScroll = {}, onTap = { rush = true }) {
            var y = 4.0
            y = hypothesisGroup(assets, reading.proved, "Sus evidencias", Palette.greenFelt, viewW, y, slots, { nextAt }, { nextAt = it })
            y += 12.0
            y = hypothesisGroup(assets, reading.missing, "Lo que falta", Palette.wax, viewW, y, slots, { nextAt }, { nextAt = it })
            y + 8.0
        }
        var shown = 0.0
        var time = 0.0
        val total = nextAt
        solidRect(viewW, scrollY, Colors.WHITE) {
            position(0.0, 0.0)
            alpha = 0.01
            onClick { rush = true }
        }
        name.mouseEnabled = false
        addUpdater { dt ->
            val seconds = dt.toDouble(DurationUnit.SECONDS)
            time += seconds
            val pulse = (sin(time * 6.0) + 1.0) / 2.0
            if (shown < total) {
                val speed = if (rush) total.toDouble() else HYP_SPEED * seconds
                shown = (shown + speed).coerceAtMost(total.toDouble())
            }
            var follow = -1.0
            for (slot in slots) {
                val local = (shown.toInt() - slot.at).coerceIn(0, slot.full.length)
                val next = slot.full.take(local)
                if (slot.view.text != next) slot.view.text = next
                val ratio = if (slot.full.isEmpty()) 0.0 else local.toDouble() / slot.full.length
                slot.underline?.scale(ratio, 1.0)
                slot.glow?.scale(ratio, 1.0)
                if (slot.charged) {
                    slot.glow?.alpha = 0.22 + 0.5 * pulse
                    slot.view.color = if (pulse > 0.62) Palette.gold else Palette.wax
                }
                if (local in 1 until slot.full.length) follow = slot.y
            }
            if (follow >= 0.0 && follow > scroller.offset + viewH - 160.0) scroller.set(follow - 40.0)
        }
        actionButton(
            "Cerrar",
            0.0,
            scrollY + viewH + 16.0,
            240.0,
            64.0,
            Palette.brassDim,
            Palette.paper,
            assets,
            ButtonIcons.CERRAR,
        ) { dismiss() }
    }
}

private fun Container.hypothesisGroup(
    assets: AssetBank,
    lines: List<HypothesisLine>,
    heading: String,
    accent: korlibs.image.color.RGBA,
    width: Double,
    startY: Double,
    slots: MutableList<TypedSlot>,
    readAt: () -> Int,
    writeAt: (Int) -> Unit,
): Double {
    var y = startY
    text(heading, textSize = 22.0, color = accent) {
        position(8.0, y)
        mouseEnabled = false
    }
    y += 34.0
    if (lines.isEmpty()) {
        val line = if (heading == "Sus evidencias") {
            "Todavía ninguna se sostiene con otra."
        } else {
            "No queda ninguna pregunta abierta."
        }
        val view = text("", textSize = HYP_TEXT, color = Palette.inkSoft, font = DefaultTtfFont) {
            position(16.0, y)
            mouseEnabled = false
        }
        val at = readAt()
        slots += TypedSlot(view, line, at, y)
        writeAt(at + line.length)
        return y + 44.0
    }
    val textX = 92.0
    val textW = width - textX - 16.0
    for (line in lines) {
        val wrapped = wrapLines(line.text, textW, HYP_TEXT)
        val cardH = (18.0 + wrapped.size * 34.0).coerceAtLeast(84.0)
        solidRect(width - 8.0, cardH, Palette.paperShade) {
            position(0.0, y)
            mouseEnabled = false
        }
        solidRect(8.0, cardH, accent) {
            position(0.0, y)
            mouseEnabled = false
        }
        chargePortrait(assets, line.image, 16.0, y + (cardH - 64.0) / 2.0, 64.0)
        var lineY = y + (cardH - wrapped.size * 34.0) / 2.0
        for (row in wrapped) {
            hypothesisRuns(row, line.keywords, line.force, textX, lineY, y, slots, readAt, writeAt)
            lineY += 34.0
        }
        y += cardH + 12.0
    }
    return y
}

private enum class RunKind { PLAIN, KEY, FORCE }

private data class HypothesisRun(val text: String, val kind: RunKind)

private fun Container.hypothesisRuns(
    line: String,
    keywords: List<String>,
    force: List<String>,
    x: Double,
    lineY: Double,
    cardY: Double,
    slots: MutableList<TypedSlot>,
    readAt: () -> Int,
    writeAt: (Int) -> Unit,
) {
    val runs = textRuns(line, keywords, force)
    var consumed = ""
    for (run in runs) {
        val start = advanceWidth(consumed, HYP_TEXT)
        val end = advanceWidth(consumed + run.text, HYP_TEXT)
        val width = (end - start).coerceAtLeast(1.0)
        val charged = run.kind == RunKind.FORCE
        val marked = run.kind != RunKind.PLAIN
        val glow = if (charged) {
            solidRect(width, HYP_TEXT + 8.0, Palette.gold) {
                position(x + start, lineY - 4.0)
                alpha = 0.0
                scale(0.0, 1.0)
                mouseEnabled = false
            }
        } else {
            null
        }
        val bar = if (marked) {
            solidRect(width, 2.4, if (charged) Palette.wax else Palette.brassDim) {
                position(x + start, lineY + HYP_TEXT + 1.0)
                scale(0.0, 1.0)
                mouseEnabled = false
            }
        } else {
            null
        }
        val view = text("", textSize = HYP_TEXT, color = if (charged) Palette.wax else Palette.ink, font = DefaultTtfFont) {
            position(x + start, lineY)
            mouseEnabled = false
        }
        val at = readAt()
        slots += TypedSlot(view, run.text, at, cardY, charged, bar, glow)
        writeAt(at + run.text.length)
        consumed += run.text
    }
}

private fun textRuns(line: String, keywords: List<String>, force: List<String>): List<HypothesisRun> {
    data class Hit(val start: Int, val end: Int, val kind: RunKind)
    val hits = mutableListOf<Hit>()
    fun take(words: List<String>, kind: RunKind) {
        val lower = line.lowercase()
        for (word in words.sortedByDescending { it.length }) {
            val needle = word.lowercase()
            if (needle.isBlank()) continue
            var from = 0
            while (from < line.length) {
                val at = lower.indexOf(needle, from)
                if (at < 0) break
                val end = at + needle.length
                val before = if (at == 0) ' ' else line[at - 1]
                val after = if (end >= line.length) ' ' else line[end]
                val whole = !before.isLetter() && !after.isLetter()
                val overlaps = hits.any { at < it.end && end > it.start }
                if (whole && !overlaps) hits += Hit(at, end, kind)
                from = end
            }
        }
    }
    take(force, RunKind.FORCE)
    take(keywords, RunKind.KEY)
    hits.sortBy { it.start }
    val runs = mutableListOf<HypothesisRun>()
    var cursor = 0
    for (hit in hits) {
        if (hit.start > cursor) runs += HypothesisRun(line.substring(cursor, hit.start), RunKind.PLAIN)
        runs += HypothesisRun(line.substring(hit.start, hit.end), hit.kind)
        cursor = hit.end
    }
    if (cursor < line.length) runs += HypothesisRun(line.substring(cursor), RunKind.PLAIN)
    return runs.ifEmpty { listOf(HypothesisRun(line, RunKind.PLAIN)) }
}

private fun advanceWidth(sample: String, size: Double): Double {
    if (sample.isEmpty()) return 0.0
    val glyphs = DefaultTtfFont.getTextBoundsWithGlyphs(size, sample).glyphs
    val last = glyphs.lastOrNull() ?: return 0.0
    return last.pos.x + last.metrics.xadvance
}

private fun evidenceKeys(case: CaseData, text: String, vararg ids: String): Set<String> {
    val keys = ids.filter { it.isNotBlank() }.toMutableSet()
    val body = text.trim()
    if (body.isEmpty()) return keys
    for (file in case.files) {
        for (section in file.sections) {
            for (clue in section.highlightableClues.orEmpty()) {
                val sentence = clue.text.trim()
                if (sentence.isNotEmpty() && sentence in body) keys += clue.id
            }
        }
    }
    return keys
}

private fun clueSection(case: CaseData, clueId: String?): String {
    if (clueId != null) {
        for (file in case.files) {
            for (section in file.sections) {
                if (section.highlightableClues.orEmpty().any { it.id == clueId } && section.heading.isNotBlank()) {
                    return section.heading
                }
            }
        }
    }
    return "Testimonios"
}

private fun textSection(case: CaseData, text: String, fallback: String): String {
    val hit = case.files.flatMap { it.sections }.firstOrNull {
        it.heading.isNotBlank() && text.isNotBlank() && text in it.content
    }
    return hit?.heading ?: fallback
}

private data class ChargeCard(
    val id: String,
    val image: String?,
    val title: String,
    val subtitle: String,
    val excerpt: String,
    val section: String,
    val keys: Set<String> = emptySet(),
)

private fun chargeCards(case: CaseData, state: CaseInvestigationState, filter: String): List<ChargeCard> {
    val cards = mutableListOf<ChargeCard>()
    if (filter == "todos" || filter == "personas") {
        for (filed in state.filedTestimonies) {
            val suspect = case.suspects.firstOrNull { it.id == filed.suspectId } ?: continue
            val question = suspect.questions.firstOrNull { it.id == filed.questionId } ?: continue
            cards += ChargeCard(
                filed.id,
                suspect.portrait,
                suspect.name,
                question.question,
                question.answer,
                clueSection(case, question.revealsClue),
                evidenceKeys(case, question.answer, filed.id, question.id, question.revealsClue.orEmpty(), question.revealsItem.orEmpty()),
            )
        }
    }
    for ((objectId, memory) in state.objectMemories) {
        val host = case.items.firstOrNull { it.id == objectId }
        val hostName = host?.name ?: "Objeto"
        for (document in memory.documents) {
            val file = case.files.firstOrNull { it.id == document.documentId }
            when (filter) {
                "objetos" -> cards += ChargeCard(
                    document.id,
                    host?.image,
                    hostName,
                    file?.title ?: "Expediente",
                    document.fragment,
                    textSection(case, document.fragment, file?.title ?: "Expediente"),
                    evidenceKeys(case, document.fragment, document.id, objectId),
                )
                "todos", "expedientes" -> cards += ChargeCard(
                    document.id,
                    file?.thumbnail ?: host?.image,
                    file?.title ?: "Expediente",
                    "Vinculado a $hostName",
                    document.fragment,
                    textSection(case, document.fragment, file?.title ?: "Expediente"),
                    evidenceKeys(case, document.fragment, document.id, objectId),
                )
            }
        }
        for (note in memory.notes) {
            if (note.referenceType == ReferenceType.PERSON) continue
            val kind = when (note.referenceType) {
                ReferenceType.OBJECT -> "objetos"
                ReferenceType.DOCUMENT -> "expedientes"
                ReferenceType.PERSON -> continue
            }
            if (filter != "todos" && filter != kind) continue
            val image = when (note.referenceType) {
                ReferenceType.OBJECT -> case.items.firstOrNull { it.id == note.referenceId }?.image
                ReferenceType.DOCUMENT -> case.files.firstOrNull { it.id == note.referenceId }?.thumbnail
                ReferenceType.PERSON -> null
            }
            val title = when (note.referenceType) {
                ReferenceType.OBJECT -> case.items.firstOrNull { it.id == note.referenceId }?.name ?: "Objeto"
                ReferenceType.DOCUMENT -> case.files.firstOrNull { it.id == note.referenceId }?.title ?: "Expediente"
                ReferenceType.PERSON -> continue
            }
            val about = if (note.referenceType == ReferenceType.OBJECT && note.referenceId == objectId) {
                "Nota mental"
            } else {
                "Nota sobre $hostName"
            }
            cards += ChargeCard(
                note.id,
                image ?: host?.image,
                title,
                about,
                note.text,
                textSection(case, note.text, "Notas"),
                evidenceKeys(case, note.text, note.id, note.referenceId, objectId),
            )
        }
    }
    if (filter == "todos" || filter == "expedientes") {
        for (highlight in state.highlights) {
            if (highlight.sourceType != "document" || highlight.text.isBlank()) continue
            val file = case.files.firstOrNull { it.id == highlight.sourceId }
            val heading = case.files.flatMap { it.sections }
                .firstOrNull { it.id == highlight.sectionId }
                ?.heading
                ?.takeIf { it.isNotBlank() }
            cards += ChargeCard(
                highlight.id,
                file?.thumbnail,
                file?.title ?: "Expediente",
                "Extracto marcado",
                highlight.text,
                heading ?: textSection(case, highlight.text, file?.title ?: "Expediente"),
                evidenceKeys(case, highlight.text, highlight.id),
            )
        }
    }
    return cards
}

private fun Container.answerEvidenceDialog(nav: Navigator, onFiled: () -> Unit) {
    val engine = nav.engine
    val case = engine.activeCase()
    overlay(660.0, 980.0, dismissOnScrim = true) { dismiss ->
        val body = container()
        var suspectId: String? = null
        var questionId: String? = null
        fun paint() {
            body.clearChildren()
            val asked = engine.investigation().interviews
            val suspect = case.suspects.firstOrNull { it.id == suspectId }
            val question = suspect?.questions?.firstOrNull { it.id == questionId }
            when {
                suspect == null -> {
                    body.text("Elige a la persona", textSize = 26.0, color = Palette.ink)
                    val people = case.suspects.filter { asked[it.id]?.askedQuestionIds?.isNotEmpty() == true }
                    if (people.isEmpty()) {
                        body.blockText(
                            "Nadie ha respondido todavía.",
                            0.0,
                            56.0,
                            590.0,
                            18.0,
                            Palette.ink,
                        )
                        body.jumpHint(
                            nav,
                            JumpHint(
                                ButtonIcons.TAB_SOSPECHOSOS,
                                "Sospechosos",
                                "Toca a una persona, haz una pregunta y luego Guardar como evidencia.",
                                Route.Suspects,
                            ),
                            120.0,
                            590.0,
                        )
                    } else {
                        body.scrollBox(0.0, 52.0, 620.0, 760.0, 0.0, onScroll = {}) {
                            var y = 0.0
                            for (person in people) {
                                val row = y
                                solidRect(600.0, 84.0, Palette.paperShade) { position(0.0, row) }
                                chargePortrait(nav.assets, person.portrait, 10.0, row + 10.0, 64.0)
                                text(person.name, textSize = 20.0, color = Palette.ink) {
                                    position(88.0, row + 28.0)
                                    mouseEnabled = false
                                }
                                solidRect(600.0, 84.0, Colors.WHITE) {
                                    position(0.0, row)
                                    alpha = 0.01
                                    onClick {
                                        suspectId = person.id
                                        paint()
                                    }
                                }
                                y += 96.0
                            }
                            y
                        }
                    }
                    body.actionButton("Cerrar", 0.0, 860.0, 240.0, 56.0, Palette.brassDim, Palette.paper, nav.assets, ButtonIcons.CERRAR) {
                        dismiss()
                    }
                }
                question == null -> {
                    body.text(clipText(suspect.name, 32), textSize = 26.0, color = Palette.ink)
                    val answered = suspect.questions.filter { it.id in asked[suspect.id]?.askedQuestionIds.orEmpty() }
                    val filed = engine.investigation().filedTestimonies
                        .filter { it.suspectId == suspect.id }
                        .map { it.questionId }
                        .toSet()
                    body.scrollBox(0.0, 52.0, 620.0, 760.0, 0.0, onScroll = {}) {
                        var y = 0.0
                        for (item in answered) {
                            val lines = wrapLines(item.question, 540.0, 18.0)
                            val height = 44.0 + lines.size * 24.0
                            val row = y
                            solidRect(600.0, height, Palette.paperShade) { position(0.0, row) }
                            lines.forEachIndexed { index, line ->
                                text(line, textSize = 18.0, color = Palette.ink) {
                                    position(14.0, row + 10.0 + index * 24.0)
                                    mouseEnabled = false
                                }
                            }
                            text(if (item.id in filed) "En la acusación" else "Ver respuesta", textSize = 14.0, color = Palette.wax) {
                                position(14.0, row + 16.0 + lines.size * 24.0)
                                mouseEnabled = false
                            }
                            solidRect(600.0, height, Colors.WHITE) {
                                position(0.0, row)
                                alpha = 0.01
                                onClick {
                                    questionId = item.id
                                    paint()
                                }
                            }
                            y += height + 12.0
                        }
                        y
                    }
                    body.actionButton("Volver", 0.0, 860.0, 240.0, 56.0, Palette.brassDim, Palette.paper, nav.assets, ButtonIcons.VOLVER) {
                        suspectId = null
                        paint()
                    }
                }
                else -> {
                    val questionH = body.blockText(question.question, 0.0, 0.0, 590.0, 20.0, Palette.wax)
                    body.scrollBox(0.0, questionH + 16.0, 620.0, (680.0 - questionH).coerceAtLeast(240.0), 0.0, onScroll = {}) {
                        blockText(question.answer, 0.0, 0.0, 590.0, 20.0, Palette.ink) + 12.0
                    }
                    val already = engine.investigation().filedTestimonies.any {
                        it.suspectId == suspect.id && it.questionId == question.id
                    }
                    body.actionButton(
                        if (already) "Ya en la acusación" else "Añadir a evidencia",
                        0.0,
                        720.0,
                        420.0,
                        64.0,
                        if (already) Palette.brassDim else Palette.wax,
                        Palette.paper,
                        nav.assets,
                        ButtonIcons.ACUSAR,
                    ) {
                        if (!already && engine.fileTestimony(suspect.id, question.id)) {
                            onFiled()
                            paint()
                        }
                    }
                    body.actionButton("Volver", 0.0, 800.0, 240.0, 56.0, Palette.brassDim, Palette.paper, nav.assets, ButtonIcons.VOLVER) {
                        questionId = null
                        paint()
                    }
                }
            }
        }
        paint()
    }
}

private fun Container.chargePortrait(assets: AssetBank, path: String?, x: Double, y: Double, size: Double) {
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

private const val CLOSING_IMAGE = "images/cases/case_001/ending/closing.jpg"

private fun presentVerdict(root: Container, nav: Navigator, verdict: Verdict) {
    val caseId = nav.engine.activeCase().id
    val solved = verdict is Verdict.Solved
    val nextId = if (solved) nav.engine.applySuccess() else null
    if (solved && nextId != null) {
        val title = CaseCatalog.require(nextId).data.title
        nav.banner = "$title ya está en el escritorio."
    } else if (solved) {
        nav.banner = "El armario está despejado."
    }
    val message = when (verdict) {
        is Verdict.Solved -> verdict.explanation
        is Verdict.Rejected -> verdict.critique
    }
    if (solved && caseId == "case_001") {
        root.closingTriptych(nav, message) { nav.go(Route.Desk) }
        return
    }
    val heading = if (solved) "Caso cerrado" else "Expediente devuelto"
    root.overlay(660.0, if (solved) 760.0 else 560.0, dismissOnScrim = false) { dismiss ->
        text(heading, textSize = 32.0, color = Palette.ink) { position(0.0, 0.0) }
        if (solved) {
            val seal = container { position(300.0, 220.0) }
            repeat(12) { index ->
                seal.solidRect(10.0, 150.0, Palette.gold) {
                    anchor(0.5, 1.0)
                    alpha = 0.45
                    rotation = (index * 30).degrees
                }
            }
            seal.solidRect(150.0, 150.0, Palette.gold) {
                anchor(0.5, 0.5)
                rotation = 45.degrees
            }
            seal.text("CERRADO", textSize = 18.0, color = Palette.wax) { position(-52.0, -12.0) }
            seal.rotation = (-8).degrees
        }
        val bodyY = if (solved) 340.0 else 70.0
        blockText(message, 0.0, bodyY, 590.0, 18.0, Palette.ink)
        val buttonY = if (solved) 560.0 else 360.0
        actionButton(
            if (solved) "Volver al escritorio" else "Seguir investigando",
            0.0,
            buttonY,
            460.0,
            64.0,
            if (solved) Palette.greenFelt else Palette.brassDim,
            Palette.paper,
            nav.assets,
            if (solved) ButtonIcons.VOLVER else ButtonIcons.SEGUIR,
        ) {
            dismiss()
            if (solved) nav.go(Route.Desk) else nav.pop()
        }
    }
}

private fun Container.closingTriptych(nav: Navigator, message: String, onDone: () -> Unit) {
    val bmp = nav.assets.get(CLOSING_IMAGE)
    if (bmp == null || bmp.width < 3 || bmp.height < 1) {
        overlay(660.0, 760.0, dismissOnScrim = false) { dismiss ->
            text("Caso cerrado", textSize = 32.0, color = Palette.ink) { position(0.0, 0.0) }
            blockText(message, 0.0, 70.0, 590.0, 18.0, Palette.ink)
            actionButton("Volver al escritorio", 0.0, 560.0, 460.0, 64.0, Palette.greenFelt, Palette.paper, nav.assets, ButtonIcons.VOLVER) {
                dismiss()
                onDone()
            }
        }
        return
    }

    val layer = container()
    var elapsed = 0.0
    var revealed = false
    layer.solidRect(Desk.W, Desk.H, Palette.mahoganyDeep) {
        onClick { if (!revealed) elapsed = TEXT_AT }
    }

    val frameW = 664.0
    val frameH = frameW * bmp.height / bmp.width
    val frameX = (Desk.W - frameW) / 2.0
    val frameY = 136.0
    layer.solidRect(frameW + 16.0, frameH + 16.0, Palette.gold) {
        position(frameX - 8.0, frameY - 8.0)
        mouseEnabled = false
    }
    val stage = layer.fixedSizeContainer(Size(frameW, frameH), clip = true) {
        position(frameX, frameY)
        mouseEnabled = false
    }
    val cuts = if (bmp.width == 1024) intArrayOf(0, 341, 683, 1024) else {
        val third = bmp.width / 3
        intArrayOf(0, third, third * 2, bmp.width)
    }
    val fit = frameW / bmp.width
    val curtains = ArrayList<Container>(3)
    for (index in 0 until 3) {
        val srcX = cuts[index]
        val panelX = srcX * fit
        val panelW = (cuts[index + 1] - srcX) * fit
        stage.fixedSizeContainer(Size(panelW, frameH), clip = true) {
            position(panelX, 0.0)
            mouseEnabled = false
            image(bmp) {
                scale(fit)
                position(-srcX * fit, 0.0)
                mouseEnabled = false
            }
        }
        curtains += stage.container {
            position(panelX, 0.0)
            mouseEnabled = false
            solidRect(panelW, frameH, Colors["#120C08"]) { mouseEnabled = false }
            solidRect(panelW, 5.0, Palette.gold) {
                position(0.0, frameH - 5.0)
                mouseEnabled = false
            }
        }
    }

    val copy = layer.container {
        position(28.0, frameY + frameH + 32.0)
        alpha = 0.0
        mouseEnabled = false
    }
    copy.text("Caso cerrado", textSize = 32.0, color = Palette.gold) { position(0.0, 0.0) }
    val textH = copy.blockText(message, 0.0, 52.0, 664.0, 18.0, Palette.paper)
    copy.actionButton(
        "Volver al escritorio",
        0.0,
        52.0 + textH + 28.0,
        460.0,
        64.0,
        Palette.greenFelt,
        Palette.paper,
        nav.assets,
        ButtonIcons.VOLVER,
    ) { onDone() }

    var textElapsed = 0.0
    layer.addUpdater { dt ->
        val step = dt.toDouble(DurationUnit.SECONDS).coerceAtMost(0.05)
        elapsed += step
        curtains.forEachIndexed { index, curtain ->
            val progress = ((elapsed - REVEAL_AT[index]) / WIPE_SECONDS).coerceIn(0.0, 1.0)
            val eased = progress * progress * (3.0 - 2.0 * progress)
            curtain.y = -frameH * eased
        }
        if (elapsed < TEXT_AT) return@addUpdater
        revealed = true
        textElapsed = (textElapsed + step).coerceAtMost(0.45)
        copy.alpha = textElapsed / 0.45
        if (copy.alpha >= 1.0) copy.mouseEnabled = true
    }
}

private val REVEAL_AT = doubleArrayOf(0.45, 1.45, 2.45)
private const val WIPE_SECONDS = 0.7
private const val TEXT_AT = 2.45 + 0.7 + 0.4
