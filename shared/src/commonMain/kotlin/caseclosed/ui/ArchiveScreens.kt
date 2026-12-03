package caseclosed.ui

import caseclosed.model.CaseFile
import korlibs.image.color.Colors
import korlibs.korge.input.onClick
import korlibs.korge.view.Container
import korlibs.korge.view.addUpdater
import korlibs.korge.view.alpha
import korlibs.korge.view.circle
import korlibs.korge.view.container
import korlibs.korge.view.position
import korlibs.korge.view.rotation
import korlibs.korge.view.solidRect
import korlibs.korge.view.text
import korlibs.math.geom.degrees
import kotlin.time.DurationUnit

fun buildPhone(root: Container, nav: Navigator) {
    val engine = nav.engine
    val case = engine.activeCase()
    val read = engine.investigation().readMessageIds.toSet()
    root.solidRect(Desk.W, Desk.H, Palette.mahoganyDeep)
    root.chrome("Transcripciones", case.title, nav, true)
    root.scrollBox(24.0, Desk.HEADER + 16.0, 672.0, Desk.H - Desk.HEADER - 32.0, 0.0, onScroll = {}) {
        var y = 8.0
        text("Inspector y forense", textSize = 16.0, color = Palette.brass) { position(8.0, y) }
        y += 36.0
        for (message in case.phoneMessages) {
            val fresh = message.unread && message.id !in read
            solidRect(640.0, 8.0, if (fresh) Palette.wax else Palette.brass) { position(8.0, y) }
            y += 16.0
            text(message.caller, textSize = 22.0, color = Palette.paper) { position(8.0, y) }
            y += 32.0
            text(message.time, textSize = 15.0, color = Palette.brass) { position(8.0, y) }
            y += 28.0
            y += blockText(message.message, 8.0, y, 630.0, 18.0, Palette.paper)
            y += 28.0
        }
        y + 20.0
    }
    engine.markMessagesRead()
}

fun buildFiles(root: Container, nav: Navigator) {
    val engine = nav.engine
    val case = engine.activeCase()
    root.solidRect(Desk.W, Desk.H, Palette.mahoganyDeep)
    root.chrome("Expedientes", case.title, nav, true)
    val files = case.files.sortedBy { it.title.lowercase() }
    root.scrollBox(24.0, Desk.HEADER + 12.0, 672.0, Desk.H - Desk.HEADER - 24.0, 0.0, onScroll = {}) {
        var y = 8.0
        text("Orden alfabético", textSize = 15.0, color = Palette.brass) { position(8.0, y) }
        y += 36.0
        for (file in files) {
            y += fileCard(this, file, y, nav)
        }
        y + 12.0
    }
}

private fun fileCard(parent: Container, file: CaseFile, y: Double, nav: Navigator): Double {
    val h = 168.0
    val card = parent.container { position(0.0, y) }
    card.solidRect(650.0, h, Palette.brass)
    card.solidRect(642.0, h - 8.0, Palette.paper) { position(4.0, 4.0) }
    val thumb = card.container { position(16.0, 20.0) }
    thumb.photo(nav.assets.get(file.thumbnail), 120.0, 120.0, "Archivo", Palette.dossier)
    card.text(file.title, textSize = 22.0, color = Palette.ink) { position(152.0, 18.0) }
    card.text("${file.documentNumber}   ${file.date}", textSize = 14.0, color = Palette.inkSoft) { position(152.0, 52.0) }
    card.blockText(file.shortDescription, 152.0, 78.0, 470.0, 16.0, Palette.ink)
    var opening = false

    card.solidRect(650.0, h, Colors.WHITE) {
        alpha = 0.01

        onClick {
            if (opening) return@onClick

            opening = true

            var elapsed = 0.0
            var navigated = false

            card.addUpdater { dt ->

                elapsed = (elapsed + dt.toDouble(DurationUnit.SECONDS))
                    .coerceAtMost(0.16)

                val progress = elapsed / 0.16

                card.y = y - (8.0 * progress)

                if (progress >= 1.0 && !navigated) {
                    navigated = true

                    nav.post {
                        nav.push(Route.Document(file.id))
                    }
                }
            }
        }
    }
    return h + 16.0
}

fun buildDocument(root: Container, nav: Navigator, fileId: String) {
    val case = nav.engine.activeCase()
    val file = case.files.first { it.id == fileId }
    root.solidRect(Desk.W, Desk.H, Palette.mahoganyDeep)
    root.chrome(clipText(file.title, 24), file.documentNumber, nav, true)
    val top = Desk.HEADER + 6.0
    val sheetH = Desk.H - top - 10.0
    val sheet = root.container { position(12.0, top) }
    sheet.notebookPage(688.0, sheetH)
    val page = sheet.container { position(64.0, 14.0) }
    page.deskPhraseReader(nav, file)
}

private fun Container.notebookPage(width: Double, height: Double) {
    solidRect(width, height, Palette.panelShadow) {
        position(8.0, 10.0)
        alpha = 0.42
        mouseEnabled = false
    }
    solidRect(width - 6.0, height - 4.0, Palette.paper) { position(0.0, 0.0); mouseEnabled = false }
    solidRect(210.0, 86.0, Palette.paperShade) {
        position(width - 250.0, 22.0)
        alpha = 0.5
        mouseEnabled = false
    }
    solidRect(150.0, 64.0, Palette.paperShade) {
        position(48.0, height - 110.0)
        alpha = 0.38
        mouseEnabled = false
    }
    solidRect(width - 40.0, 3.0, Palette.paperEdge) {
        position(36.0, height * 0.33)
        alpha = 0.35
        mouseEnabled = false
    }
    notebookStain(width - 150.0, 210.0, 48.0)
    notebookStain(78.0, height - 190.0, 32.0)
    notebookStain(width * 0.46, height * 0.58, 18.0)
    solidRect(34.0, height, Palette.manila) { mouseEnabled = false }
    solidRect(5.0, height, Palette.dossier) {
        position(31.0, 0.0)
        alpha = 0.45
        mouseEnabled = false
    }
    val holes = 7
    for (index in 0 until holes) {
        val y = 64.0 + index * ((height - 128.0) / (holes - 1))
        circle(11.0, Palette.mahoganyDeep) {
            position(6.0, y)
            mouseEnabled = false
        }
        circle(6.0, Palette.void) {
            position(11.0, y + 5.0)
            alpha = 0.35
            mouseEnabled = false
        }
    }
    solidRect(2.2, height - 40.0, Palette.wax) {
        position(50.0, 20.0)
        alpha = 0.5
        mouseEnabled = false
    }
    solidRect(1.3, height * 0.37, Palette.wax) {
        position(53.0, 48.0)
        alpha = 0.28
        mouseEnabled = false
    }
    solidRect(28.0, 28.0, Palette.paperShade) {
        position(width - 22.0, height - 16.0)
        rotation = 42.degrees
        mouseEnabled = false
    }
}

private fun Container.notebookStain(cx: Double, cy: Double, radius: Double) {
    circle(radius, Palette.dossier) {
        position(cx - radius, cy - radius)
        alpha = 0.08
        mouseEnabled = false
    }
    circle(radius * 0.62, Palette.cork) {
        position(cx - radius * 0.4, cy - radius * 0.5)
        alpha = 0.1
        mouseEnabled = false
    }
}
