package caseclosed.ui

import caseclosed.data.ButtonIcons
import caseclosed.model.CaseData
import caseclosed.model.CrimeScene
import caseclosed.model.InspectionPanelMode
import caseclosed.model.ItemOrigin
import caseclosed.model.PercentBox
import caseclosed.model.SubScene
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.time.DurationUnit

/**
 * First visit to a screen. A spotlight, a moving finger and a card with the
 * important words in gold. Each id is stored and does not play again.
 */
private data class GuideRect(val x: Double, val y: Double, val w: Double, val h: Double) {
    val cx: Double get() = x + w / 2.0
    val cy: Double get() = y + h / 2.0

    fun pad(extra: Double) = GuideRect(x - extra, y - extra, w + extra * 2.0, h + extra * 2.0)

    fun clamp(): GuideRect {
        val left = x.coerceIn(8.0, Desk.W - 48.0)
        val top = y.coerceIn(8.0, Desk.H - 48.0)
        return GuideRect(
            left,
            top,
            w.coerceIn(36.0, Desk.W - 16.0 - left),
            h.coerceIn(36.0, Desk.H - 16.0 - top),
        )
    }
}

private data class GuideBeat(
    val title: String,
    val body: String,
    val focus: () -> GuideRect,
    val prepare: () -> Unit = {},
    val taps: (GuideRect) -> List<Pair<Double, Double>> = { listOf(it.cx to it.cy) },
    val illustrate: (Container, GuideRect) -> Unit = { _, _ -> },
    val sweep: Boolean = false,
)

private data class TextRun(val text: String, val hot: Boolean, val x: Double, val y: Double, val w: Double)

fun Container.offerDeskGuide(nav: Navigator, top: Double) {
    playGuide(nav, "desk", listOf(
        GuideBeat(
            "La historia",
            "Toca el *encabezado* cuando quieras volver a leer qué pasó.",
            { GuideRect(12.0, 6.0, 520.0, 112.0) },
        ),
        GuideBeat(
            "El teléfono",
            "El inspector y el forense dejan aquí lo que van encontrando. El punto rojo es una llamada *sin leer*.",
            { GuideRect(18.0, top, 196.0, 248.0) },
        ),
        GuideBeat(
            "Expedientes",
            "Informes y cartas del caso. Más adelante *vinculas* una frase a un objeto de la escena.",
            { GuideRect(214.0, top + 18.0, 228.0, 268.0) },
        ),
        GuideBeat(
            "Personas",
            "Cada ficha se *toca* para interrogar. Las respuestas sirven después en la acusación.",
            { GuideRect(468.0, top - 6.0, 220.0, 268.0) },
        ),
        GuideBeat(
            "La escena",
            "Empieza por el lugar. Este botón abre la casa y, dentro, los *objetos* que puedes investigar.",
            { GuideRect(32.0, Desk.H - 96.0, 656.0, 68.0) },
        ),
    ))
}

fun Container.offerSceneMapGuide(nav: Navigator, scene: CrimeScene) {
    if (scene.subscenes.isEmpty()) return
    val slot = mapSlot()
    playGuide(nav, "scene-map", listOf(
        GuideBeat(
            "Las zonas",
            "Toca una *zona* de la imagen para entrar. El dedo recorre las que se pueden pulsar.",
            { fittedPlate(nav, scene.image, slot) },
            taps = { frame ->
                scene.subscenes.map { part -> percentBox(frame, part.bounds).center() }
            },
        ),
        GuideBeat(
            "La lista de zonas",
            "Si prefieres los nombres, este botón abre la *lista* y eliges la habitación.",
            { GuideRect(slot.x + 8.0, slot.y + slot.h - 60.0, 52.0, 52.0) },
        ),
    ))
}

fun Container.offerSceneObjectGuide(
    nav: Navigator,
    sub: SubScene,
    apply: (itemId: String?, mode: InspectionPanelMode, suspectId: String?) -> Unit,
) {
    if (sub.items.isEmpty()) return
    val case = nav.engine.activeCase()
    var shownId: String? = null
    var shownMode = InspectionPanelMode.DESCRIPTION
    fun use(itemId: String?, mode: InspectionPanelMode, suspectId: String?) {
        shownId = itemId
        shownMode = mode
        apply(itemId, mode, suspectId)
    }
    fun sheetH(): Double {
        val item = shownId?.let { id -> case.items.firstOrNull { it.id == id } }
        if (item == null) return 220.0
        val memory = nav.engine.objectMemory(item.id)
        val canSend = item.origin == ItemOrigin.SCENE && item.id !in nav.engine.investigation().discoveredItemIds
        return memoryPanelHeight(shownMode, memory.documents.size, memory.notes.size, canSend)
    }
    fun plate(): GuideRect = fittedPlate(nav, sub.image, placeSlot(sheetH()))
    fun spotOf(itemId: String): GuideRect {
        val spot = sub.items.first { it.itemId == itemId }
        return percentBox(plate(), spot.bounds)
    }
    val firstId = sub.items.first().itemId
    val suspectId = case.suspects.firstOrNull()?.id
    val thing = case.items.firstOrNull { it.id == firstId }?.name ?: "este objeto"
    fun icons(): List<GuideRect> = memoryIcons(plate(), spotOf(firstId))
    fun sheetHole(): GuideRect {
        val top = sheetTop(sheetH())
        return GuideRect(16.0, top, Desk.W - 32.0, sheetH().coerceAtMost(340.0))
    }
    playGuide(
        nav,
        "scene-buttons",
        listOf(
            GuideBeat(
                "Objetos de la escena",
                "Toca lo que ves en la habitación. Al elegir un *objeto* aparecen tres botones a su lado.",
                { plate() },
                prepare = { use(null, InspectionPanelMode.DESCRIPTION, null) },
                taps = { frame ->
                    sub.items.map { spot -> percentBox(frame, spot.bounds).center() }
                },
            ),
            GuideBeat(
                "Preguntar",
                "El primer botón abre el submenú de *personas*. Sirve para preguntar por este objeto.",
                {
                    use(firstId, InspectionPanelMode.DESCRIPTION, null)
                    icons()[0]
                },
            ),
            GuideBeat(
                "Submenú de personas",
                "Cada nombre se toca. La respuesta de esa *persona* queda escrita en la ficha de abajo.",
                { GuideRect(40.0, 188.0, 640.0, 520.0) },
                illustrate = { host, rect -> host.coachAskList(nav, rect, case, thing) },
                taps = { rect ->
                    val count = case.suspects.size.coerceAtLeast(1).coerceAtMost(4)
                    (0 until count).map { index -> rect.x + 300.0 to rect.y + 118.0 + index * 96.0 }
                },
            ),
            GuideBeat(
                "Lo que responde",
                "Después de elegir, lees aquí lo que sabe del objeto. Luego puedes volver a los otros botones.",
                {
                    use(firstId, InspectionPanelMode.CONVERSATION, suspectId)
                    val top = sheetTop(sheetH())
                    GuideRect(28.0, top + 64.0, Desk.W - 72.0, 200.0)
                },
                sweep = true,
            ),
            GuideBeat(
                "Expedientes",
                "El segundo botón abre los *expedientes* que tienen que ver con el objeto.",
                {
                    use(firstId, InspectionPanelMode.DESCRIPTION, null)
                    icons()[1]
                },
            ),
            GuideBeat(
                "Ficha de expedientes",
                "Abajo ves lo que ya vinculaste. El botón *editar* abre el submenú para leer y enganchar una frase.",
                {
                    use(firstId, InspectionPanelMode.DOCUMENTS, null)
                    sheetHole()
                },
            ),
            GuideBeat(
                "Submenú de expedientes",
                "Eliges un *expediente*. Lo subrayado se envía como evidencia y queda unido al objeto.",
                { GuideRect(32.0, 176.0, 656.0, 480.0) },
                illustrate = { host, rect -> host.coachFileMenu(nav, rect, case) },
                taps = { rect ->
                    val count = case.files.size.coerceAtLeast(1).coerceAtMost(3)
                    (0 until count).map { index -> rect.x + 280.0 to rect.y + 150.0 + index * 78.0 }
                },
            ),
            GuideBeat(
                "Notas",
                "El tercer botón abre las *notas mentales* de este objeto.",
                {
                    use(firstId, InspectionPanelMode.DESCRIPTION, null)
                    icons()[2]
                },
            ),
            GuideBeat(
                "Ficha de notas",
                "Aquí se leen. *Editar* abre el submenú para escribir una nota nueva.",
                {
                    use(firstId, InspectionPanelMode.MENTAL_NOTES, null)
                    sheetHole()
                },
            ),
            GuideBeat(
                "Submenú de la nota",
                "La nota puede hablar de un *objeto*, una *persona* o un *expediente*. Eliges uno y la guardas.",
                { GuideRect(28.0, 168.0, 664.0, 500.0) },
                illustrate = { host, rect -> host.coachNoteMenu(nav, rect, case) },
                taps = { rect ->
                    listOf(
                        rect.x + 110.0 to rect.y + 118.0,
                        rect.x + 310.0 to rect.y + 118.0,
                        rect.x + 510.0 to rect.y + 118.0,
                    )
                },
            ),
        ),
        onFinish = { use(null, InspectionPanelMode.DESCRIPTION, null) },
    )
}

fun Container.offerPeopleGuide(nav: Navigator) {
    val case = nav.engine.activeCase()
    if (case.suspects.isEmpty()) return
    playGuide(nav, "people", listOf(
        GuideBeat(
            "Toca a la persona",
            "Cada ficha se abre con un toque. Entras al *interrogatorio* y puedes hacer preguntas.",
            { GuideRect(24.0, Desk.HEADER + 20.0, 650.0, 196.0) },
        ),
    ))
}

fun Container.offerInterviewGuide(nav: Navigator) {
    val railX = Desk.W - 104.0 + 20.0
    fun slot(index: Int) = Desk.HEADER + 36.0 + index * 118.0
    playGuide(nav, "interview", listOf(
        GuideBeat(
            "Preguntas",
            "Abre la lista y elige una *pregunta*. Algunas aparecen solo cuando ya encontraste la pista.",
            { GuideRect(railX, slot(0), 64.0, 64.0) },
        ),
        GuideBeat(
            "La respuesta",
            "Si un *objeto* sale en la respuesta, esa palabra se puede tocar y te lleva a la escena.",
            { GuideRect(24.0, Desk.H - 320.0, 672.0, 250.0) },
            sweep = true,
        ),
        GuideBeat(
            "Guardar como evidencia",
            "Cuando la respuesta te sirva, *guárdala como evidencia*. Así entra en la acusación.",
            { GuideRect(railX, slot(2), 64.0, 64.0) },
        ),
    ))
}

fun Container.offerChargeGuide(nav: Navigator) {
    val faceTop = Desk.HEADER + 12.0
    val portrait = 112.0
    val filterY = faceTop + portrait + 48.0
    val listTop = filterY + 64.0
    playGuide(nav, "charge-v2", listOf(
        GuideBeat(
            "A quién acusas",
            "Arriba solo están los *rostros*. Toca a la persona que vas a nombrar.",
            { GuideRect(16.0, faceTop, 688.0, portrait + 42.0) },
            taps = { rect ->
                val count = nav.engine.activeCase().suspects.size.coerceAtLeast(1)
                val cell = rect.w / count
                (0 until count).map { index -> rect.x + cell * index + cell / 2.0 to rect.y + portrait / 2.0 }
            },
        ),
        GuideBeat(
            "Filtra las pruebas",
            "Abajo eliges qué ver: *todo*, *objetos*, *personas* o *expedientes*.",
            { GuideRect(16.0, filterY, 256.0, 52.0) },
            taps = { rect ->
                (0 until 4).map { index -> rect.x + 26.0 + index * 64.0 to rect.cy }
            },
        ),
        GuideBeat(
            "Qué presentar",
            "Marca las fichas que demuestran el cargo. *Añadir respuesta* trae lo que dijo un sospechoso.",
            { GuideRect(16.0, listTop, 400.0, 64.0) },
        ),
        GuideBeat(
            "Analizar hipótesis",
            "Este botón escribe tu teoría *poco a poco*. Toca la hoja para ver el resto de una vez.",
            { GuideRect(20.0, Desk.H - 96.0, 330.0, 64.0) },
        ),
    ))
}

private fun Container.playGuide(
    nav: Navigator,
    id: String,
    beats: List<GuideBeat>,
    onFinish: () -> Unit = {},
) {
    if (beats.isEmpty() || nav.engine.hasSeenGuide(id)) return
    nav.engine.markGuideSeen(id)
    val layer = container()
    val scrim = layer.container()
    val stage = layer.container()
    var index = 0
    var elapsed = 0.0
    var ready = false
    var finished = false
    var finger: Container? = null
    var ripple: Container? = null
    var bars = emptyList<View>()
    var points = emptyList<Pair<Double, Double>>()
    var sweepBar: View? = null
    var sweepHole = GuideRect(0.0, 0.0, 0.0, 0.0)
    var rippleLife = -1.0
    var pressed = false
    var chevron: View? = null
    var chevronX = 0.0
    var card: Container? = null

    fun finish() {
        if (finished) return
        finished = true
        layer.removeFromParent()
        onFinish()
    }

    var showBeat: () -> Unit = {}
    var advanceBeat: () -> Unit = {}
    showBeat = {
        val beat = beats[index]
        beat.prepare()
        val raw = beat.focus()
        val hole = raw.pad(8.0).clamp()
        elapsed = 0.0
        ready = false
        pressed = false
        rippleLife = -1.0
        scrim.clearChildren()
        stage.clearChildren()
        scrim.dimAround(hole)
        scrim.solidRect(hole.w, hole.h, Colors.WHITE) {
            position(hole.x, hole.y)
            alpha = 0.01
            onClick { if (ready) advanceBeat() }
        }
        beat.illustrate(stage, raw)
        stage.gloomWreath(hole)
        val page = stage.container()
        card = page
        val copy = page.guideCopy(beat.title, beat.body, beats.size, index)
        val bodyH = copy.bodyH
        bars = copy.bars
        val cardH = 36.0 + 44.0 + bodyH + 88.0
        val cardY = cardTop(hole, cardH)
        page.position(40.0, cardY)
        page.alpha = 0.0
        val last = index == beats.lastIndex
        page.actionButton(
            if (last) "Entendido" else "Siguiente",
            300.0,
            36.0 + 44.0 + bodyH + 16.0,
            280.0,
            56.0,
            Palette.wax,
            Palette.paper,
            nav.assets,
            if (last) ButtonIcons.CONFIRMAR else ButtonIcons.SIGUIENTE,
        ) { if (ready) advanceBeat() }
        chevronX = 548.0
        chevron = page.text("▸", textSize = 22.0, color = Palette.paper) {
            position(chevronX, 36.0 + 44.0 + bodyH + 30.0)
            mouseEnabled = false
        }
        points = beat.taps(raw).ifEmpty { listOf(raw.cx to raw.cy) }
        sweepHole = hole
        sweepBar = if (beat.sweep) {
            stage.solidRect(88.0, hole.h.coerceAtMost(28.0), Palette.gold) {
                position(hole.x, hole.y + hole.h * 0.35)
                alpha = 0.28
                mouseEnabled = false
            }
        } else {
            null
        }
        val tapRing = stage.emberMark()
        tapRing.visible = false
        ripple = tapRing
        val hand = stage.coachFinger()
        val start = points.first()
        hand.position(start.first + 64.0, start.second + 72.0)
        finger = hand
    }
    advanceBeat = {
        if (ready && !finished) {
            ready = false
            if (index >= beats.lastIndex) finish() else {
                index += 1
                showBeat()
            }
        }
    }

    layer.addUpdater { dt ->
        if (finished) return@addUpdater
        val step = dt.toDouble(DurationUnit.SECONDS).coerceAtMost(0.05)
        elapsed += step
        val fade = (elapsed / 0.45).coerceIn(0.0, 1.0)
        card?.alpha = fade
        ready = fade >= 1.0
        val grow = ((elapsed - 0.25) / 0.7).coerceIn(0.02, 1.0)
        for (bar in bars) bar.scale(grow, 1.0)
        chevron?.x = chevronX + sin(elapsed * 1.6) * 3.0
        if (points.isEmpty()) return@addUpdater
        val span = 1.55
        val count = points.size
        val local = (elapsed % (span * count)) / span
        val which = local.toInt().coerceIn(0, count - 1)
        val along = local - which
        val dest = points[which]
        val origin = if (count == 1) {
            dest.first + 78.0 to dest.second + 96.0
        } else {
            points[(which - 1 + count) % count]
        }
        val move = (along / 0.48).coerceIn(0.0, 1.0)
        val eased = move * move * (3.0 - 2.0 * move)
        val arc = sin(move * PI) * 26.0
        finger?.position(
            origin.first + (dest.first - origin.first) * eased,
            origin.second + (dest.second - origin.second) * eased - arc,
        )
        val pressing = along in 0.48..0.66
        finger?.scale(if (pressing) 0.78 else 1.0)
        if (along < 0.35) pressed = false
        if (!pressed && along >= 0.48) {
            pressed = true
            ripple?.position(dest.first, dest.second)
            ripple?.visible = true
            rippleLife = 0.0
        }
        if (rippleLife >= 0.0) {
            rippleLife += step
            val life = (rippleLife / 0.9).coerceIn(0.0, 1.0)
            ripple?.scale(0.55 + life * 0.7)
            ripple?.alpha = (1.0 - life) * 0.55
            if (life >= 1.0) {
                rippleLife = -1.0
                ripple?.visible = false
            }
        }
        val bar = sweepBar
        if (bar != null) {
            val travel = (sin(elapsed * 1.7) + 1.0) / 2.0
            bar.x = sweepHole.x + 8.0 + (sweepHole.w - 100.0) * travel
        }
    }
    layer.container {
        position(Desk.W - 168.0, 22.0)
        solidRect(140.0, 44.0, Palette.brassDim)
        text("Saltar", textSize = 18.0, color = Palette.paper) {
            position(36.0, 10.0)
            mouseEnabled = false
        }
        solidRect(140.0, 44.0, Colors.WHITE) {
            alpha = 0.01
            onClick { finish() }
        }
    }
    showBeat()
}

private fun Container.dimAround(hole: GuideRect) {
    val veil = Colors.BLACK
    solidRect(Desk.W, hole.y.coerceAtLeast(0.0), veil) { alpha = 0.84; mouseEnabled = true }
    val bottom = hole.y + hole.h
    solidRect(Desk.W, (Desk.H - bottom).coerceAtLeast(0.0), veil) {
        position(0.0, bottom)
        alpha = 0.84
    }
    solidRect(hole.x.coerceAtLeast(0.0), hole.h, veil) {
        position(0.0, hole.y)
        alpha = 0.84
    }
    val right = hole.x + hole.w
    solidRect((Desk.W - right).coerceAtLeast(0.0), hole.h, veil) {
        position(right, hole.y)
        alpha = 0.84
    }
}

private fun Container.gloomWreath(hole: GuideRect): Container {
    val host = container {
        position(hole.cx, hole.cy)
        mouseEnabled = false
    }
    val rx = hole.w / 2.0 + 26.0
    val ry = hole.h / 2.0 + 26.0
    data class Wisp(val mark: View, val base: Double, val speed: Double, val orbit: Double, val wobble: Double)
    val wisps = mutableListOf<Wisp>()
    fun spawn(count: Int, color: korlibs.image.color.RGBA, sign: Double, girth: Double) {
        repeat(count) { index ->
            val length = 26.0 + (index * 5 % 4) * 11.0
            val mark = host.solidRect(length, girth, color) {
                anchor(0.5, 0.5)
                alpha = 0.2
                mouseEnabled = false
            }
            wisps += Wisp(
                mark,
                base = index.toDouble() / count * PI * 2.0 + index * 0.37,
                speed = sign * (0.16 + (index % 3) * 0.035),
                orbit = 0.9 + (index % 3) * 0.07,
                wobble = index * 0.85,
            )
        }
    }
    spawn(7, Palette.yarnShadow, 0.55, 2.0)
    spawn(5, Palette.wax, -0.32, 1.4)
    var time = 0.0
    host.addUpdater { dt ->
        time += dt.toDouble(DurationUnit.SECONDS).coerceAtMost(0.05)
        for (wisp in wisps) {
            val angle = wisp.base + time * wisp.speed
            val breathe = 1.0 + sin(time * 0.42 + wisp.wobble) * 0.045
            wisp.mark.position(cos(angle) * rx * wisp.orbit * breathe, sin(angle) * ry * wisp.orbit * breathe)
            wisp.mark.rotation = (angle * 180.0 / PI + sin(time * 0.3 + wisp.wobble) * 8.0).degrees
            val flame = 0.5 + 0.5 * sin(time * (0.55 + (wisp.wobble % 0.4)) + wisp.wobble)
            wisp.mark.alpha = 0.12 + flame * 0.38
        }
    }
    return host
}

private fun Container.emberMark(): Container {
    val mark = container { mouseEnabled = false }
    repeat(6) { index ->
        val angle = index / 6.0 * PI * 2.0
        mark.solidRect(16.0, 2.0, Palette.yarnShadow) {
            anchor(0.5, 0.5)
            position(cos(angle) * 14.0, sin(angle) * 14.0)
            rotation = (angle * 180.0 / PI).degrees
            alpha = 0.7
            mouseEnabled = false
        }
    }
    return mark
}

private fun Container.coachFinger(): Container = container {
    solidRect(10.0, 22.0, Palette.yarnShadow) {
        anchor(0.5, 1.0)
        rotation = (-38).degrees
        mouseEnabled = false
    }
    solidRect(26.0, 26.0, Palette.brassDim) {
        anchor(0.5, 0.5)
        position(14.0, 16.0)
        rotation = 45.degrees
        mouseEnabled = false
    }
    solidRect(14.0, 14.0, Palette.wax) {
        anchor(0.5, 0.5)
        position(14.0, 16.0)
        rotation = 45.degrees
        mouseEnabled = false
    }
    mouseEnabled = false
}

private data class GuideCopy(val bodyH: Double, val bars: List<View>)

private fun Container.guideCopy(title: String, body: String, total: Int, current: Int): GuideCopy {
    val runs = layoutRuns(body, 580.0, 20.0)
    val bodyH = if (runs.isEmpty()) 28.0 else runs.maxOf { it.y } + 28.0
    val cardH = 36.0 + 44.0 + bodyH + 88.0
    solidRect(640.0, cardH, Palette.brass) { mouseEnabled = false }
    solidRect(628.0, cardH - 12.0, Palette.paper) {
        position(6.0, 6.0)
        mouseEnabled = false
    }
    text(title, textSize = 26.0, color = Palette.ink) {
        position(24.0, 18.0)
        mouseEnabled = false
    }
    text("${current + 1} / $total", textSize = 14.0, color = Palette.brassDim) {
        position(540.0, 26.0)
        mouseEnabled = false
    }
    solidRect(120.0, 3.0, Palette.gold) {
        position(24.0, 54.0)
        mouseEnabled = false
    }
    val bars = mutableListOf<View>()
    for (run in runs) {
        if (run.hot) {
            val bar = solidRect(run.w.coerceAtLeast(4.0), 24.0, Palette.gold) {
                position(24.0 + run.x, 68.0 + run.y)
                alpha = 0.55
                mouseEnabled = false
            }
            bar.scale(0.02, 1.0)
            bars += bar
        }
        text(run.text, textSize = 20.0, color = if (run.hot) Palette.ink else Palette.inkSoft) {
            position(24.0 + run.x, 68.0 + run.y)
            mouseEnabled = false
        }
    }
    return GuideCopy(bodyH, bars)
}

private fun Container.coachFrame(rect: GuideRect) {
    solidRect(rect.w, rect.h, Palette.mahoganyDeep) { position(rect.x, rect.y); mouseEnabled = false }
    solidRect(rect.w - 10.0, rect.h - 10.0, Palette.brassDim) {
        position(rect.x + 5.0, rect.y + 5.0)
        mouseEnabled = false
    }
    solidRect(rect.w - 18.0, rect.h - 18.0, Palette.paper) {
        position(rect.x + 9.0, rect.y + 9.0)
        mouseEnabled = false
    }
}

private fun Container.coachAskList(nav: Navigator, rect: GuideRect, case: CaseData, thing: String) {
    coachFrame(rect)
    text("¿Qué sabes sobre este objeto?", textSize = 22.0, color = Palette.ink) {
        position(rect.x + 28.0, rect.y + 22.0)
        mouseEnabled = false
    }
    text(clipText(thing, 36), textSize = 16.0, color = Palette.inkSoft) {
        position(rect.x + 28.0, rect.y + 52.0)
        mouseEnabled = false
    }
    case.suspects.take(4).forEachIndexed { index, suspect ->
        val row = container {
            position(rect.x + 24.0, rect.y + 76.0 + index * 96.0)
            alpha = 0.0
        }
        row.solidRect(rect.w - 48.0, 84.0, Palette.paperShade) { mouseEnabled = false }
        val portrait = nav.assets.get(suspect.portrait)
        if (portrait != null) {
            val inner = 64.0
            val fitted = maxOf(inner / portrait.width, inner / portrait.height)
            row.fixedSizeContainer(Size(inner, inner), clip = true) {
                position(10.0, 10.0)
                mouseEnabled = false
                image(portrait) {
                    scale(fitted)
                    position((inner - portrait.width * fitted) / 2.0, (inner - portrait.height * fitted) / 2.0)
                    mouseEnabled = false
                }
            }
        }
        row.text(suspect.name, textSize = 20.0, color = Palette.ink) {
            position(88.0, 28.0)
            mouseEnabled = false
        }
        row.rise(index)
    }
}

private fun Container.coachFileMenu(nav: Navigator, rect: GuideRect, case: CaseData) {
    coachFrame(rect)
    text("Elegir expediente", textSize = 22.0, color = Palette.ink) {
        position(rect.x + 28.0, rect.y + 22.0)
        mouseEnabled = false
    }
    text("Luego marcas la frase que vinculas.", textSize = 16.0, color = Palette.inkSoft) {
        position(rect.x + 28.0, rect.y + 56.0)
        mouseEnabled = false
    }
    case.files.take(3).forEachIndexed { index, file ->
        val row = container {
            position(rect.x + 24.0, rect.y + 116.0 + index * 78.0)
            alpha = 0.0
        }
        row.solidRect(rect.w - 48.0, 68.0, Palette.paperShade) { mouseEnabled = false }
        val thumb = nav.assets.get(file.thumbnail)
        if (thumb != null) {
            val inner = 52.0
            val fitted = maxOf(inner / thumb.width, inner / thumb.height)
            row.fixedSizeContainer(Size(inner, inner), clip = true) {
                position(8.0, 8.0)
                mouseEnabled = false
                image(thumb) {
                    scale(fitted)
                    position((inner - thumb.width * fitted) / 2.0, (inner - thumb.height * fitted) / 2.0)
                    mouseEnabled = false
                }
            }
        }
        row.text(clipText(file.title, 32), textSize = 18.0, color = Palette.ink) {
            position(72.0, 22.0)
            mouseEnabled = false
        }
        row.rise(index)
    }
    val section = case.files.firstOrNull()?.sections?.firstOrNull()
    val sample = section?.highlightableClues?.firstOrNull()?.text
        ?: section?.content?.take(90)
        ?: "Una frase del expediente queda marcada."
    text(clipText(sample, 64), textSize = 16.0, color = Palette.ink) {
        position(rect.x + 28.0, rect.y + rect.h - 72.0)
        mouseEnabled = false
    }
    solidRect(220.0, 8.0, Palette.wax) {
        position(rect.x + 28.0, rect.y + rect.h - 40.0)
        alpha = 0.85
        mouseEnabled = false
    }
}

private fun Container.coachNoteMenu(nav: Navigator, rect: GuideRect, case: CaseData) {
    coachFrame(rect)
    text("Nota sobre el objeto", textSize = 22.0, color = Palette.ink) {
        position(rect.x + 28.0, rect.y + 22.0)
        mouseEnabled = false
    }
    listOf("Objeto", "Persona", "Expediente").forEachIndexed { index, label ->
        val x = rect.x + 28.0 + index * 200.0
        solidRect(184.0, 44.0, if (index == 1) Palette.wax else Palette.paperShade) {
            position(x, rect.y + 96.0)
            mouseEnabled = false
        }
        text(label, textSize = 16.0, color = if (index == 1) Palette.paper else Palette.ink) {
            position(x + 48.0, rect.y + 108.0)
            mouseEnabled = false
        }
    }
    case.suspects.take(3).forEachIndexed { index, suspect ->
        val row = container {
            position(rect.x + 28.0, rect.y + 168.0 + index * 64.0)
            alpha = 0.0
        }
        row.solidRect(rect.w - 56.0, 54.0, Palette.paperShade) { mouseEnabled = false }
        row.text(suspect.name, textSize = 18.0, color = Palette.ink) {
            position(16.0, 14.0)
            mouseEnabled = false
        }
        row.rise(index)
    }
    text("Escribe tu pensamiento y guárdalo.", textSize = 16.0, color = Palette.inkSoft) {
        position(rect.x + 28.0, rect.y + rect.h - 56.0)
        mouseEnabled = false
    }
}

private fun Container.rise(index: Int) {
    var local = 0.0
    val home = x
    addUpdater { dt ->
        local += dt.toDouble(DurationUnit.SECONDS).coerceAtMost(0.05)
        val enter = ((local - index * 0.16) / 0.5).coerceIn(0.0, 1.0)
        val eased = enter * enter * (3.0 - 2.0 * enter)
        alpha = eased
        x = home - (1.0 - eased) * 18.0
    }
}

private fun layoutRuns(body: String, width: Double, size: Double): List<TextRun> {
    val charW = size * 0.50
    val lineH = size * 1.34
    val runs = mutableListOf<TextRun>()
    var x = 0.0
    var y = 0.0
    for ((word, hot) in tokenize(body)) {
        val w = word.length * charW
        if (x > 0.0 && x + w > width) {
            x = 0.0
            y += lineH
        }
        runs += TextRun(word, hot, x, y, w)
        x += w
    }
    return runs
}

private fun tokenize(body: String): List<Pair<String, Boolean>> {
    val out = mutableListOf<Pair<String, Boolean>>()
    var hot = false
    val buf = StringBuilder()
    fun flush() {
        if (buf.isEmpty()) return
        val parts = buf.toString().split(' ')
        buf.clear()
        parts.forEachIndexed { index, part ->
            if (part.isEmpty()) return@forEachIndexed
            val text = if (index < parts.lastIndex) "$part " else "$part "
            out += text to hot
        }
    }
    for (ch in body) {
        if (ch == '*') {
            flush()
            hot = !hot
        } else {
            buf.append(ch)
        }
    }
    flush()
    return out
}

private fun cardTop(hole: GuideRect, cardH: Double): Double {
    val below = hole.y + hole.h + 20.0
    val above = hole.y - 20.0 - cardH
    if (below + cardH <= Desk.H - 12.0) return below.coerceAtLeast(76.0)
    if (above >= 76.0) return above
    return (Desk.H - cardH - 12.0).coerceAtLeast(76.0)
}

private fun mapSlot(): GuideRect {
    val top = Desk.HEADER + 8.0
    val bottom = Desk.H - 16.0
    return GuideRect(16.0, top, Desk.W - 32.0, bottom - top)
}

private fun placeSlot(sheetH: Double): GuideRect {
    val top = Desk.HEADER + 8.0
    val bottom = Desk.H - 16.0
    val imageBottom = bottom - sheetH - 8.0
    return GuideRect(16.0, top, Desk.W - 32.0, (imageBottom - top).coerceAtLeast(180.0))
}

private fun sheetTop(sheetH: Double): Double = Desk.H - 16.0 - sheetH

private fun editButton(sheetH: Double): GuideRect {
    val width = Desk.W - 32.0
    return GuideRect(16.0 + width - 58.0, sheetTop(sheetH) + 14.0, 40.0, 40.0)
}

private fun fittedPlate(nav: Navigator, imagePath: String, slot: GuideRect): GuideRect {
    val bmp = nav.assets.get(imagePath) ?: return slot
    val fitted = min(slot.w / bmp.width.toDouble(), slot.h / bmp.height.toDouble())
    val dw = bmp.width * fitted
    val dh = bmp.height * fitted
    return GuideRect(slot.x + (slot.w - dw) / 2.0, slot.y + (slot.h - dh) / 2.0, dw, dh)
}

private fun percentBox(frame: GuideRect, box: PercentBox): GuideRect {
    val w = (frame.w * box.w / 100.0).coerceAtLeast(36.0)
    val h = (frame.h * box.h / 100.0).coerceAtLeast(36.0)
    return GuideRect(frame.x + frame.w * box.x / 100.0, frame.y + frame.h * box.y / 100.0, w, h)
}

private fun memoryIcons(frame: GuideRect, box: GuideRect): List<GuideRect> {
    val size = 82.0
    val gap = 16.0
    val stack = size * 3 + gap * 2
    val spaceRight = frame.x + frame.w - (box.x + box.w)
    val spaceLeft = box.x - frame.x
    var x = if (spaceRight >= spaceLeft) box.x + box.w + 10.0 else box.x - size - 10.0
    x = x.coerceIn(frame.x + 4.0, frame.x + frame.w - size - 4.0)
    val overlaps = x < box.x + box.w && x + size > box.x
    if (overlaps) {
        x = if (spaceRight >= spaceLeft) {
            (box.x - size - 10.0).coerceAtLeast(frame.x + 4.0)
        } else {
            (box.x + box.w + 10.0).coerceAtMost(frame.x + frame.w - size - 4.0)
        }
    }
    val minY = frame.y + 4.0
    val maxY = (frame.y + frame.h - stack - 4.0).coerceAtLeast(minY)
    val y = (box.y + (box.h - stack) / 2.0).coerceIn(minY, maxY)
    return List(3) { index -> GuideRect(x, y + index * (size + gap), size, size) }
}

private fun List<GuideRect>.bounds(): GuideRect {
    val left = minOf { it.x }
    val top = minOf { it.y }
    val right = maxOf { it.x + it.w }
    val bottom = maxOf { it.y + it.h }
    return GuideRect(left, top, right - left, bottom - top)
}

private fun GuideRect.center(): Pair<Double, Double> = cx to cy
