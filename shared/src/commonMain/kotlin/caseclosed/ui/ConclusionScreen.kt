package caseclosed.ui

import caseclosed.data.ButtonIcons
import caseclosed.data.CaseCatalog
import caseclosed.engine.FiledMark
import caseclosed.engine.analyzeHypothesis
import caseclosed.model.CaseContradiction
import caseclosed.model.CaseData
import caseclosed.model.CaseInvestigationState
import caseclosed.model.ReferenceType
import caseclosed.model.Verdict
import korlibs.image.color.Colors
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
import kotlin.time.DurationUnit

fun buildConclusion(root: Container, nav: Navigator) {
    val engine = nav.engine
    val case = engine.activeCase()
    root.solidRect(Desk.W, Desk.H, Palette.mahoganyDeep)
    root.chrome("Acusación", case.title, nav, true)

    val accused = arrayOfNulls<String>(1)
    val picked = linkedSetOf<String>()
    val labels = mutableMapOf<String, EvidenceLabel>()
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
                val tag = labels[card.id]?.let { evidenceCaption(case, it) }.orEmpty()
                val titleLines = wrapLines(card.title, titleW, 20.0)
                val subLines = wrapLines(card.subtitle, titleW, 16.0)
                val bodyLines = wrapLines(card.excerpt, bodyW, 18.0)
                val tagLines = if (tag.isBlank()) emptyList() else wrapLines(tag, bodyW - 24.0, 16.0)
                val chipH = if (tagLines.isEmpty()) 0.0 else 16.0 + tagLines.size * 22.0
                val rowH = (
                    20.0 + titleLines.size * 26.0 + subLines.size * 22.0 + 6.0 + bodyLines.size * 24.0 + chipH + 16.0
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
                if (tagLines.isNotEmpty()) {
                    lineY += 6.0
                    solidRect(bodyW, chipH, Palette.mahoganyDeep) {
                        position(textX, lineY)
                        mouseEnabled = false
                    }
                    tagLines.forEachIndexed { index, line ->
                        text(line, textSize = 16.0, color = Palette.gold) {
                            position(textX + 12.0, lineY + 8.0 + index * 22.0)
                            mouseEnabled = false
                        }
                    }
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
                        if (cardId in picked) {
                            picked.remove(cardId)
                            labels.remove(cardId)
                            nav.post { paintList() }
                        } else {
                            root.pickEvidenceType(nav.assets) { type ->
                                if (type == "Contradicción") {
                                    root.pickContradiction(nav.assets, case) { clash ->
                                        picked.add(cardId)
                                        labels[cardId] = EvidenceLabel(type, clash.id)
                                        paintList()
                                    }
                                } else {
                                    picked.add(cardId)
                                    labels[cardId] = EvidenceLabel(type, null)
                                    paintList()
                                }
                            }
                        }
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
            val label = labels[id] ?: return@mapNotNull null
            val card = filed.firstOrNull { it.id == id } ?: return@mapNotNull null
            val clash = case.contradictions.firstOrNull { it.id == label.contradictionId }
            FiledMark(
                label.type,
                clash?.section ?: card.section,
                listOf(card.excerpt, clash?.detail.orEmpty()).filter { it.isNotBlank() }.joinToString(" "),
            )
        }
        val reading = analyzeHypothesis(case, marks)
        root.hypothesisDialog(nav.assets, reading.paragraph)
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

private data class EvidenceLabel(val type: String, val contradictionId: String?)

private fun evidenceCaption(case: CaseData, label: EvidenceLabel): String {
    val clash = case.contradictions.firstOrNull { it.id == label.contradictionId }
    return if (clash == null) label.type else "${label.type} · ${clash.title}"
}

private val EVIDENCE_TYPES = listOf("Material", "Testimonio", "Extracto", "Motivo", "Contradicción")

private fun Container.pickEvidenceType(assets: AssetBank, onPick: (String) -> Unit) {
    overlay(620.0, 560.0, dismissOnScrim = true) { dismiss ->
        text("Tipo de evidencia", textSize = 26.0, color = Palette.ink)
        var y = 52.0
        for (type in EVIDENCE_TYPES) {
            val row = y
            solidRect(560.0, 56.0, Palette.paperShade) { position(0.0, row) }
            text(type, textSize = 20.0, color = Palette.ink) {
                position(16.0, row + 16.0)
                mouseEnabled = false
            }
            solidRect(560.0, 56.0, Colors.WHITE) {
                position(0.0, row)
                alpha = 0.01
                onClick {
                    dismiss()
                    onPick(type)
                }
            }
            y += 68.0
        }
        actionButton("Cancelar", 0.0, 420.0, 220.0, 52.0, Palette.brassDim, Palette.paper, assets, ButtonIcons.CANCELAR) {
            dismiss()
        }
    }
}

private fun Container.pickContradiction(
    assets: AssetBank,
    case: CaseData,
    onPick: (CaseContradiction) -> Unit,
) {
    val rows = case.contradictions
    if (rows.isEmpty()) {
        confirmDialog(
            "Sin contradicciones",
            "Este expediente no archiva una contradicción para elegir.",
            "Volver",
            assets,
            ButtonIcons.VOLVER,
        ) {}
        return
    }
    val panelH = (150.0 + rows.size * 92.0).coerceAtMost(860.0)
    overlay(640.0, panelH, dismissOnScrim = true) { dismiss ->
        text("Elige la contradicción", textSize = 26.0, color = Palette.ink)
        scrollBox(0.0, 48.0, 590.0, panelH - 170.0, 0.0, onScroll = {}) {
            var y = 0.0
            for (clash in rows) {
                val row = y
                val lines = wrapLines(clash.detail, 540.0, 15.0).take(2)
                val h = 36.0 + lines.size * 20.0
                solidRect(570.0, h, Palette.paperShade) { position(0.0, row) }
                text(clash.title, textSize = 18.0, color = Palette.ink) {
                    position(12.0, row + 8.0)
                    mouseEnabled = false
                }
                lines.forEachIndexed { index, line ->
                    text(line, textSize = 15.0, color = Palette.inkSoft) {
                        position(12.0, row + 32.0 + index * 20.0)
                        mouseEnabled = false
                    }
                }
                solidRect(570.0, h, Colors.WHITE) {
                    position(0.0, row)
                    alpha = 0.01
                    onClick {
                        dismiss()
                        onPick(clash)
                    }
                }
                y += h + 12.0
            }
            y
        }
        actionButton("Cancelar", 0.0, panelH - 110.0, 220.0, 52.0, Palette.brassDim, Palette.paper, assets, ButtonIcons.CANCELAR) {
            dismiss()
        }
    }
}

private fun Container.hypothesisDialog(assets: AssetBank, paragraph: String) {
    val lines = wrapLines(paragraph, 560.0, 20.0)
    val textH = lines.size * 28.0
    val panelH = (textH + 220.0).coerceIn(320.0, 720.0)
    overlay(640.0, panelH, dismissOnScrim = true) { dismiss ->
        text("Hipótesis", textSize = 28.0, color = Palette.ink)
        lines.forEachIndexed { index, line ->
            text(line, textSize = 20.0, color = Palette.ink) { position(0.0, 52.0 + index * 28.0) }
        }
        actionButton(
            "Cerrar",
            0.0,
            textH + 80.0,
            220.0,
            56.0,
            Palette.brassDim,
            Palette.paper,
            assets,
            ButtonIcons.CERRAR,
        ) { dismiss() }
    }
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
                )
                "todos", "expedientes" -> cards += ChargeCard(
                    document.id,
                    file?.thumbnail ?: host?.image,
                    file?.title ?: "Expediente",
                    "Vinculado a $hostName",
                    document.fragment,
                    textSection(case, document.fragment, file?.title ?: "Expediente"),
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
