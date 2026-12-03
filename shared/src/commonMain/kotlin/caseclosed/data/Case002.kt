package caseclosed.data

import caseclosed.model.CaseData
import caseclosed.model.CaseFile
import caseclosed.model.CasePack
import caseclosed.model.CaseSolution
import caseclosed.model.ClueDef
import caseclosed.model.CrimeScene
import caseclosed.model.DiscoveryDef
import caseclosed.model.DocReference
import caseclosed.model.FileSection
import caseclosed.model.HypothesisLink
import caseclosed.model.ImageRef
import caseclosed.model.Item
import caseclosed.model.ItemOrigin
import caseclosed.model.PhoneMessage
import caseclosed.model.Question
import caseclosed.model.SubScene
import caseclosed.model.Suspect

private const val WAREHOUSE = "images/cases/case_002/scenes/warehouse/overhead.png"
private const val OFFICE = "images/cases/case_002/scenes/harbor_office/overhead.png"
private const val MALONE = "images/cases/case_002/suspects/suspect_malone.png"
private const val LEDGER = "images/cases/case_002/items/item_ledger.png"
private const val KEY = "images/cases/case_002/items/item_key.png"

internal val case002 = CasePack(
    data = CaseData(
        id = "case_002",
        caseNumber = "CC-1925-009",
        title = "Medianoche en el Muelle 9",
        subtitle = "Lluvia en la puerta del almacén",
        briefing = "El vigilante Eddie Crowe apareció dentro del Almacén 9 cuando empezó la lluvia. En el abrigo llevaba un libro de contrabando. Dos hombres tenían motivos para impedir que ese libro llegara a la policía: el capataz del muelle y el capitán de puerto, que guarda las llaves.",
        victim = "Eddie Crowe, vigilante nocturno",
        location = "Almacén 9, distrito del puerto",
        date = "3 de marzo de 1925",
        files = listOf(
            CaseFile(
                id = "file_201",
                title = "Informe del muelle",
                documentNumber = "CC-1925-009-A",
                date = "3 de marzo de 1925",
                thumbnail = WAREHOUSE,
                shortDescription = "Dónde cayó el vigilante y a qué hora empezó la lluvia.",
                relatedSuspectIds = listOf("suspect_malone", "suspect_silas"),
                relatedItemIds = listOf("item_ledger", "item_key"),
                sections = listOf(
                    FileSection(
                        id = "sec_201",
                        heading = "La puerta",
                        content = "Eddie Crowe fue hallado justo dentro de la puerta del Almacén 9. Un golpe en la sien. Murió donde cayó. La lluvia empezó a las 11:30. El abrigo está mojado en los hombros y seco por debajo, así que ya estaba dentro antes del aguacero y no volvió a levantarse.",
                        image = ImageRef(WAREHOUSE, "El Almacén 9 en el Muelle 9, fotografiado bajo la lluvia después de retirar el cuerpo."),
                        references = listOf(
                            DocReference("item", "item_key", "Llave del almacén"),
                            DocReference("item", "item_ledger", "Libro de cuentas"),
                        ),
                    ),
                    FileSection(
                        id = "sec_205",
                        heading = "El libro del abrigo",
                        content = "Un libro de cuentas en el abrigo del vigilante registra pagos nocturnos con las iniciales S.V. Una página está copiada de puño y letra de Eddie Crowe, doblada como si pensara sacarla del muelle.",
                        highlightableClues = listOf(
                            ClueDef(
                                id = "hl_204",
                                text = "Un libro de cuentas en el abrigo del vigilante registra pagos nocturnos con las iniciales S.V.",
                                description = "La columna de pagos señala al capitán de puerto.",
                            ),
                        ),
                        references = listOf(
                            DocReference("item", "item_ledger", "Libro de contrabando"),
                            DocReference("suspect", "suspect_silas", "Capitán Silas Vance"),
                        ),
                    ),
                ),
            ),
            CaseFile(
                id = "file_202",
                title = "El reloj del forense",
                documentNumber = "CC-1925-009-B",
                date = "4 de marzo de 1925",
                thumbnail = WAREHOUSE,
                shortDescription = "La hora en que murió de verdad el vigilante.",
                relatedSuspectIds = listOf("suspect_malone"),
                relatedItemIds = emptyList(),
                sections = listOf(
                    FileSection(
                        id = "sec_202",
                        heading = "Hora de la muerte",
                        content = "El calor del cuerpo y el trozo seco bajo el abrigo sitúan la muerte entre las 11:40 y las 11:55. No más tarde. Quien siguiera en una mesa de cartas después de medianoche no estaba en esa puerta.",
                        highlightableClues = listOf(
                            ClueDef(
                                id = "hl_201",
                                text = "El calor del cuerpo y el trozo seco bajo el abrigo sitúan la muerte entre las 11:40 y las 11:55.",
                                description = "La hora del golpe se cierra antes de medianoche.",
                            ),
                        ),
                    ),
                ),
            ),
            CaseFile(
                id = "file_203",
                title = "Declaración del salón de cartas",
                documentNumber = "CC-1925-009-C",
                date = "4 de marzo de 1925",
                thumbnail = MALONE,
                shortDescription = "Tres jugadores juran que Malone no se levantó de la mesa.",
                relatedSuspectIds = listOf("suspect_malone"),
                relatedItemIds = emptyList(),
                sections = listOf(
                    FileSection(
                        id = "sec_203",
                        heading = "La mesa",
                        content = "Frank Malone estuvo en el salón de cartas del Ancla desde las 11:15 hasta las 12:50 y no se levantó de la mesa. El crupier, el barman y un oficial de aduanas firman las mismas horas. Hacía ruido. Lo vigilaban. No estaba en el Muelle 9.",
                        highlightableClues = listOf(
                            ClueDef(
                                id = "hl_202",
                                text = "Frank Malone estuvo en el salón de cartas del Ancla desde las 11:15 hasta las 12:50 y no se levantó de la mesa.",
                                description = "La coartada de Malone cubre toda la hora del golpe.",
                            ),
                        ),
                        references = listOf(
                            DocReference("suspect", "suspect_malone", "Frank Malone"),
                            DocReference("file", "file_202", "El reloj del forense"),
                        ),
                    ),
                ),
            ),
            CaseFile(
                id = "file_204",
                title = "Registro de llaves",
                documentNumber = "CC-1925-009-D",
                date = "3 de marzo de 1925",
                thumbnail = KEY,
                shortDescription = "Qué llave durmió en la caja y qué gancho quedó vacío.",
                relatedSuspectIds = listOf("suspect_malone", "suspect_silas"),
                relatedItemIds = listOf("item_key"),
                sections = listOf(
                    FileSection(
                        id = "sec_204",
                        heading = "Los ganchos",
                        content = "La llave del almacén de Malone se firmó en la caja de la oficina del muelle a las 9:10 y seguía allí a la 1:00. El gancho del capitán de puerto, en la oficina de mareas, estuvo vacío toda la noche. El empleado no dirá que vio salir la llave maestra. Diría que el gancho estaba desnudo.",
                        highlightableClues = listOf(
                            ClueDef(
                                id = "hl_203",
                                text = "El gancho del capitán de puerto, en la oficina de mareas, estuvo vacío toda la noche.",
                                description = "La llave de Silas no estaba donde dijo que colgaba.",
                            ),
                        ),
                        references = listOf(
                            DocReference("suspect", "suspect_silas", "Capitán Silas Vance"),
                            DocReference("item", "item_key", "Llave de latón"),
                            DocReference("suspect", "suspect_malone", "Frank Malone"),
                        ),
                    ),
                ),
            ),
        ),
        suspects = listOf(
            Suspect(
                id = "suspect_malone",
                name = "Frank Malone",
                alias = "Clavos",
                portrait = MALONE,
                shortDescription = "Capataz del muelle. Manda los turnos de noche y la mesa de cartas. Ruidoso, vigilado y furioso de que alguien tocara sus libros.",
                occupation = "Capataz del muelle",
                knownInformation = "Controla las cuadrillas de noche del Muelle 9. Su llave quedó registrada en la caja. El libro nombra pagos que preferiría callar.",
                alibi = "En el salón de cartas del Ancla, de 11:15 a 12:50. Tres testigos, entre ellos un oficial de aduanas, dicen que no se levantó.",
                questions = listOf(
                    Question(
                        id = "q_n1",
                        question = "¿Dónde estaba cuando murió el vigilante?",
                        answer = "En el Ancla. Cartas. Desde las once y cuarto hasta casi la una. Pregunte en la mesa. Yo no fui al Almacén 9.",
                        revealsClue = "hl_202",
                    ),
                    Question(
                        id = "q_n2",
                        question = "¿Este libro es suyo?",
                        answer = "Ese libro es veneno de escribiente. Mi parte se dice, no se escribe. Yo no firmo páginas con iniciales, y no mato a un hombre para esconder una columna.",
                    ),
                    Question(
                        id = "q_n3",
                        question = "¿Quién tiene llave del Almacén 9?",
                        answer = "El vigilante y el capitán de puerto. Mi llave duerme en la caja de la oficina del muelle. El empleado jurará la firma.",
                    ),
                ),
            ),
            Suspect(
                id = "suspect_silas",
                name = "Capitán Silas Vance",
                alias = "El capitán de puerto",
                portrait = "images/cases/case_002/suspects/suspect_silas.png",
                shortDescription = "Capitán de puerto. Guarda las llaves del almacén, el libro de mareas y un arreglo callado con las cuadrillas que pagan por no ser vistas.",
                occupation = "Capitán de puerto",
                knownInformation = "Una de las dos llaves maestras del Almacén 9 cuelga en su oficina. La columna de pagos del libro va con las iniciales S.V.",
                alibi = "Dice que estuvo en el paseo de la marea desde las once hasta y media, y que su llave no salió del gancho.",
                questions = listOf(
                    Question(
                        id = "q_s1",
                        question = "¿Dónde estuvo su llave maestra esta noche?",
                        answer = "En el gancho de mi oficina. Si ahora no está, alguien la levantó. Yo estuve en el paseo de la marea desde las once hasta y media.",
                    ),
                    Question(
                        id = "q_s2",
                        question = "El empleado dice que el gancho estaba vacío. ¿Qué hay en su escritorio?",
                        answer = "Entonces registre el escritorio. Guardo una de repuesto para las tormentas. Eso no me pone en el muelle. Tómela, si está tan seguro de una llave.",
                        revealsItem = "item_key",
                        requiredDiscoveryIds = listOf("hl_203"),
                    ),
                    Question(
                        id = "q_s3",
                        question = "¿Quién es S.V. en el libro del vigilante?",
                        answer = "Media dársena tiene esas iniciales. Eddie Crowe se hizo enemigos al copiar páginas que no eran suyas.",
                        revealsClue = "hl_204",
                    ),
                ),
            ),
        ),
        items = listOf(
            Item(
                id = "item_ledger",
                name = "Libro de contrabando",
                image = LEDGER,
                shortNotes = "Pagos nocturnos con las iniciales S.V. Una página es de puño de Eddie.",
                description = "Un libro estrecho, forrado de hule, hallado en el abrigo de Eddie Crowe. Las columnas anotan cargamentos que nunca llegaron a la aduana.",
                findings = "Los pagos van con las iniciales S.V. Una página está copiada con la letra del vigilante y doblada en el lomo, como si pensara llevarla a la policía.",
                relatedFileIds = listOf("file_201", "file_204"),
                origin = ItemOrigin.FILE,
            ),
            Item(
                id = "item_key",
                name = "Llave maestra del almacén",
                image = KEY,
                shortNotes = "Llave de latón. El barniz del aro coincide con el escritorio del capitán.",
                description = "Una llave de latón, pesada, recuperada del cajón superior del escritorio del capitán Vance. Abre el Almacén 9.",
                findings = "Los dientes coinciden con la cerradura del Almacén 9. El barniz del aro es el del escritorio del capitán, no el de la caja del muelle. La llave de Malone seguía firmada.",
                relatedFileIds = listOf("file_204", "file_201"),
                origin = ItemOrigin.SCENE,
            ),
            Item(
                id = "item_flask",
                name = "Petaca de hojalata abollada",
                image = "images/cases/case_002/items/item_flask.png",
                shortNotes = "Ron barato. Sin sangre y sin barniz del almacén.",
                description = "Una petaca de hojalata abollada, bajo un cajón del Almacén 9. Todavía huele a ron.",
                findings = "La petaca no figura en el rol del muelle. No tiene sangre, ni marcas de llave, ni nada que ver con el libro.",
                relevant = false,
                origin = ItemOrigin.SCENE,
            ),
        ),

        scenes = listOf(
            CrimeScene(
                id = "warehouse",
                name = "Almacén 9",
                image = WAREHOUSE,
                subscenes = listOf(
                    SubScene(
                        id = "doorway",
                        name = "La puerta",
                        image = "images/cases/case_002/scenes/warehouse/doorway.png",
                        bounds = box(6.0, 18.0, 30.0, 50.0),
                    ),
                    SubScene(
                        id = "coat",
                        name = "El abrigo",
                        image = "images/cases/case_002/scenes/warehouse/coat.png",
                        bounds = box(40.0, 28.0, 28.0, 40.0),
                        items = listOf(
                            spot("item_ledger", cutout("warehouse", "coat", "item_ledger"), 30.0, 34.0, 36.0, 32.0),
                        ),
                    ),
                    SubScene(
                        id = "crates",
                        name = "Los cajones",
                        image = "images/cases/case_002/scenes/warehouse/crates.png",
                        bounds = box(70.0, 55.0, 24.0, 32.0),
                        items = listOf(
                            spot("item_flask", cutout("warehouse", "crates", "item_flask"), 24.0, 28.0, 40.0, 36.0),
                        ),
                    ),
                ),
            ),
            CrimeScene(
                id = "harbor_office",
                name = "Oficina del capitán",
                image = OFFICE,
                subscenes = listOf(
                    SubScene(
                        id = "desk",
                        name = "El escritorio",
                        image = "images/cases/case_002/scenes/harbor_office/desk.png",
                        bounds = box(22.0, 30.0, 56.0, 40.0),
                        items = listOf(
                            spot("item_key", cutout("harbor_office", "desk", "item_key"), 40.0, 38.0, 22.0, 28.0),
                        ),
                    ),
                ),
            ),
        ),
        solution = CaseSolution(
            guiltySuspectId = "suspect_silas",
            requiredEvidenceIds = listOf("item_ledger", "item_key", "hl_202"),
            minEvidenceCount = 3,
            explanation = "El capitán Silas Vance golpeó a Eddie Crowe dentro del Almacén 9 antes de medianoche. Malone estuvo en las cartas toda esa hora. El libro del abrigo nombra a S.V., y la llave del capitán no estaba en su gancho: estaba en el escritorio. Eddie iba a llevar el libro a la policía. Silas cerró la cuenta.",
            failureHints = mapOf(
                "suspect_malone" to "Clavos estaba bajo tres pares de ojos en el Ancla cuando cayó el vigilante. Un hombre ruidoso con coartada sigue teniendo coartada. Pregunte quién guarda las llaves.",
                "suspect_silas" to "El capitán tenía la hora y el gancho vacío. Fije el libro, la llave de su escritorio y el reloj del salón de cartas antes de acusarlo.",
            ),
        ),
        phoneMessages = listOf(
            PhoneMessage(
                id = "msg_201",
                caller = "Inspector Harlan Crowe",
                time = "12:10 a. m.",
                message = "El vigilante Eddie Crowe está en el suelo, dentro del Almacén 9. La lluvia empezó a las once y media. La cuadrilla de Malone ya está gritando. Retenga también al capitán de puerto.",
                unread = true,
            ),
            PhoneMessage(
                id = "msg_202",
                caller = "Forense Ada Quinn",
                time = "2:40 a. m.",
                message = "Un golpe en la sien. Murió donde cayó, justo dentro de la puerta, entre las once cuarenta y las once cincuenta y cinco. No más tarde. No deje que una coartada de medianoche lo confunda.",
                unread = true,
            ),
        ),

        discoveries = listOf(
            DiscoveryDef("item_ledger"),
            DiscoveryDef(
                "item_key",
                requiredDiscoveryIds = listOf("hl_203"),
            ),
            DiscoveryDef("hl_201"),
            DiscoveryDef("hl_202"),
            DiscoveryDef("hl_203"),
            DiscoveryDef(
                "hl_204",
                requiredDiscoveryIds = listOf("item_ledger"),
            ),
        ),
        // Una frase entra en «Sus evidencias» solo si el punto (needs) y lo que lo respalda (backedBy) están archivados.
        hypothesisLinks = listOf(
            HypothesisLink(
                id = "link_hora",
                needs = listOf("hl_202"),
                backedBy = listOf("hl_201"),
                phrase = "La mesa de cartas cubre la hora en que murió el vigilante.",
                keywords = listOf("mesa", "hora"),
                force = listOf("cubre"),
                image = MALONE,
                question = "¿Dónde estaba la gente del muelle cuando cayó?",
                questionImage = WAREHOUSE,
                askBacking = "Una mesa no se levantó. ¿Eso cubre la hora de la muerte?",
                askBackingImage = MALONE,
                askNeed = "La muerte tiene una hora corta. ¿Alguien la pasó lejos del almacén?",
                askNeedImage = WAREHOUSE,
                questionKeys = listOf("hora", "mesa", "muerte"),
            ),
            HypothesisLink(
                id = "link_libro",
                needs = listOf("hl_204", "item_ledger"),
                backedBy = listOf("item_key", "hl_203"),
                phrase = "El libro del abrigo y la llave del escritorio cuentan la misma noche.",
                keywords = listOf("libro", "llave"),
                force = listOf("misma"),
                image = LEDGER,
                question = "¿Qué se llevó el vigilante, y con qué se abrió el almacén?",
                questionImage = LEDGER,
                askBacking = "Hay un libro en el abrigo. ¿Quién pudo abrir esa puerta?",
                askBackingImage = LEDGER,
                askNeed = "Hay una llave fuera de su gancho. ¿El abrigo dice para qué?",
                askNeedImage = KEY,
                questionKeys = listOf("libro", "llave", "abrigo", "puerta"),
            ),
        ),
    ),
)

private fun cutout(sceneId: String, subSceneId: String, itemId: String) =
    sceneItemPng("case_002", sceneId, subSceneId, itemId)
