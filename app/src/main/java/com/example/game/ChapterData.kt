package com.example.game

/**
 * Helper: converts grid cell center (gx, gz) to world (x, z) coordinates.
 */
private fun wx(gx: Int): Float = (gx + 0.5f) * LevelGeometryBuilder.CELL_SIZE
private fun wz(gz: Int): Float = (gz + 0.5f) * LevelGeometryBuilder.CELL_SIZE

object ChapterData {

    fun allChapters(): List<ChapterDefinition> = listOf(
        chapter1(),
        chapter2(),
        chapter3()
    )

    fun byIndex(index: Int): ChapterDefinition = when (index.coerceIn(0, 2)) {
        0 -> chapter1()
        1 -> chapter2()
        else -> chapter3()
    }

    /**
     * CAPÍTULO I — A Recepção Esquecida
     * Monster: COSTURA (stitched porcelain doll that stalks quietly and lunges when provoked).
     * Flow: Spawn lobby -> Grab VHS #1 -> Pull Blue Button to open Security Door ->
     *       Find Chave Mestra in West Storage -> Energize Circuit A (Source -> Target) with Multi-Grab ->
     *       Survive Costura awakening & reach the East Freight Gate!
     */
    private fun chapter1(): ChapterDefinition {
        val map = listOf(
            "###############", // 0
            "#...#.....#...#", // 1  West Storage (1..3,1..3) | Power Hall (5..9,1..3) | Exit (11..13,1..3)
            "#...#.....#...#", // 2
            "#...#.....#...#", // 3
            "#.#.###.###.###", // 4  Door West (2,4), Door Power (7,4), Door Exit (11,4)
            "#.............#", // 5  Main Concourse (1..13,5..6)
            "#.............#", // 6
            "#####.###.#####", // 7  Central Door (7,7)? Let's use (7,7) + open (5,7)? No, single door at (7,7) + side vent at (9,7)
            "#...#...#.....#", // 8  Reception (5..7,8..10)
            "#...#...#.....#", // 9
            "#.............#", // 10 Entry Hall
            "###############"  // 11
        )
        return ChapterDefinition(
            index = 0,
            code = "CAPÍTULO I",
            title = "A Recepção Esquecida",
            subtitle = "Investigue o saguão, restaure a energia e sobreviva a Costura.",
            monsterName = "COSTURA",
            monsterArchetype = 0,
            map = map,
            spawnX = wx(6),
            spawnZ = wz(10),
            spawnYaw = 0f, // facing north (-Z)
            exitX = wx(12),
            exitZ = wz(1),
            fogR = 0.055f, fogG = 0.052f, fogB = 0.058f,
            fogDensity = 0.058f,
            ambientBoost = 0.14f,
            wallTheme = 0,
            initialObjective = "Use a mão AZUL no botão da recepção para abrir o portão.",
            introTitle = "MENSAGEM ANÔNIMA — 1998",
            introMessage = "Você recebeu um bilhete sem remetente: \"Eles ainda estão lá dentro. Tragam luz ao saguão da Playhouse.\"",
            doors = listOf(
                DoorObject(
                    id = "d1_lobby", gridX = 7, gridZ = 7, vertical = false,
                    label = "Portão do Saguão", requiredButtonId = "b1_lobby", colorAccent = 0xFF2CC5F6
                ),
                DoorObject(
                    id = "d1_west", gridX = 2, gridZ = 4, vertical = false,
                    label = "Depósito Oeste", requiredKeyId = "k1_master", colorAccent = 0xFFE8A838
                ),
                DoorObject(
                    id = "d1_power", gridX = 7, gridZ = 4, vertical = false,
                    label = "Sala do Gerador", requiredButtonId = "b1_gen", colorAccent = 0xFFE24444
                ),
                DoorObject(
                    id = "d1_exit", gridX = 11, gridZ = 4, vertical = false,
                    label = "Acesso à Montagem", requiredCircuitId = "c1_main", colorAccent = 0xFF5CE08C
                )
            ),
            buttons = listOf(
                GrabButton(
                    id = "b1_lobby",
                    x = wx(5), y = 1.65f, z = 7f * LevelGeometryBuilder.CELL_SIZE + 0.14f,
                    normalX = 0f, normalZ = 1f,
                    label = "Botão Azul — Portão", handFilter = HandSide.LEFT
                ),
                GrabButton(
                    id = "b1_gen",
                    x = wx(8), y = 1.65f, z = 4f * LevelGeometryBuilder.CELL_SIZE + 0.14f,
                    normalX = 0f, normalZ = 1f,
                    label = "Botão Vermelho — Gerador", handFilter = HandSide.RIGHT
                )
            ),
            powerNodes = listOf(
                PowerNode(
                    id = "p1_src", circuitId = "c1_main", role = NodeRole.SOURCE,
                    x = wx(6), y = 1.55f, z = 1f * LevelGeometryBuilder.CELL_SIZE + 0.25f,
                    label = "Gerador Principal (Fonte)"
                ),
                PowerNode(
                    id = "p1_dst", circuitId = "c1_main", role = NodeRole.TARGET,
                    x = wx(8), y = 1.55f, z = 1f * LevelGeometryBuilder.CELL_SIZE + 0.25f,
                    label = "Terminal do Portão Leste"
                )
            ),
            keys = listOf(
                KeyItem(
                    id = "k1_master",
                    name = "Chave do Depósito",
                    x = wx(12), y = 1.05f, z = wz(9)
                )
            ),
            loreItems = listOf(
                LoreItem(
                    id = "vhs_1_intro",
                    title = "Fita VHS #01 — Protocolo de Fechamento",
                    typeLabel = "FITA VHS",
                    speaker = "Engenheiro Marcos Vale",
                    transcript = "\"Se alguém estiver assistindo isso depois de 1994... não olhe nos olhos da unidade Costura. Ela foi costurada com sobras do setor de porcelana. Quando as luzes apagam, ela ainda acha que está brincando de esconde-esconde.\"",
                    x = wx(2), y = 1.05f, z = wz(9)
                ),
                LoreItem(
                    id = "doc_1_notice",
                    title = "Memorando — Manutenção do Multi-Grab",
                    typeLabel = "DOCUMENTO",
                    speaker = "Diretoria Playhouse",
                    transcript = "\"As mãos mecânicas do Multi-Grab suportam descarga elétrica curta. Segure energia na mão AZUL ou VERMELHA no Gerador e transfira diretamente para o Terminal de Abertura.\"",
                    x = wx(2), y = 1.05f, z = wz(2)
                )
            ),
            props = listOf(
                PropBox(wx(3), wz(6), 1.1f, 1.0f, 1.1f, kind = 0),
                PropBox(wx(10), wz(6), 1.3f, 1.05f, 1.0f, kind = 0),
                PropBox(wx(1), wz(1), 1.2f, 1.4f, 1.2f, kind = 1),
                PropBox(wx(5), wz(2), 0.9f, 2.8f, 0.9f, kind = 1),
                PropBox(wx(9), wz(2), 0.9f, 2.8f, 0.9f, kind = 1)
            ),
            lights = listOf(
                SceneLight(wx(6), 3.1f, wz(9), 1.0f, 0.78f, 0.42f, 1.1f, 0.2f, isVolumetric = true),
                SceneLight(wx(7), 3.1f, wz(5), 0.85f, 0.92f, 0.85f, 0.9f, 1.4f, isVolumetric = true),
                SceneLight(wx(2), 3.0f, wz(5), 1.0f, 0.55f, 0.25f, 0.8f, 2.7f),
                SceneLight(wx(7), 3.0f, wz(2), 0.35f, 0.85f, 1.0f, 1.1f, 0.9f, isVolumetric = true),
                SceneLight(wx(12), 3.0f, wz(2), 0.35f, 1.0f, 0.55f, 1.0f, 3.1f, isVolumetric = true),
                SceneLight(wx(11), 3.0f, wz(9), 1.0f, 0.35f, 0.28f, 0.85f, 4.2f)
            ),
            checkpoints = listOf(
                CheckpointZone("cp1_hall", "Corredor Central", wx(7), wz(5))
            ),
            triggers = listOf(
                TriggerZone(
                    id = "t1_wake", x = wx(7), z = wz(5), radius = 2.4f,
                    action = "wake_monster",
                    payload = "Você ouve algo arrastar porcelana no escuro..."
                )
            ),
            monsterSpawn = wx(12) to wz(5),
            monsterPatrol = listOf(
                wx(12) to wz(5),
                wx(10) to wz(6),
                wx(4) to wz(5),
                wx(1) to wz(6),
                wx(7) to wz(5)
            ),
            monsterStartsActive = false
        )
    }

    /**
     * CAPÍTULO II — Linha de Montagem
     * Monster: TICK-TOCK (towering brass clockwork clown with rhythmic metallic chime).
     * Flow: Twin-relay electrical circuit puzzle across the assembly floor + VHS #2.
     */
    private fun chapter2(): ChapterDefinition {
        val map = listOf(
            "###############", // 0
            "#...#.....#...#", // 1
            "#...#.....#...#", // 2
            "#...###.###...#", // 3  Door Relay A (3,3)? Use open gaps at (5,3)? Keep doors clean: (7,3)
            "#.............#", // 4
            "#..##..#..##..#", // 5  Pillars for stealth & breaking line of sight!
            "#..##..#..##..#", // 6
            "#.............#", // 7
            "###.#######.###", // 8  West corridor (3,8), East corridor (11,8)
            "#...#.....#...#", // 9
            "#...#..#..#...#", // 10
            "#.............#", // 11 Entry south
            "###############"  // 12
        )
        return ChapterDefinition(
            index = 1,
            code = "CAPÍTULO II",
            title = "Linha de Montagem",
            subtitle = "Conecte os dois relés sob o olhar mecânico de Tick-Tock.",
            monsterName = "TICK-TOCK",
            monsterArchetype = 1,
            map = map,
            spawnX = wx(7),
            spawnZ = wz(11),
            spawnYaw = 0f,
            exitX = wx(13),
            exitZ = wz(1),
            fogR = 0.042f, fogG = 0.052f, fogB = 0.068f,
            fogDensity = 0.055f,
            ambientBoost = 0.13f,
            wallTheme = 1,
            initialObjective = "Ative o Relé de Energia na sala norte e alcance a saída.",
            introTitle = "SETOR 02 — MONTAGEM",
            introMessage = "O cheiro de óleo quente domina o ar. Um relógio gigantesco marca segundos no fundo do galpão.",
            doors = listOf(
                DoorObject(
                    id = "d2_north", gridX = 7, gridZ = 3, vertical = false,
                    label = "Cabine de Controle", requiredButtonId = "b2_ctrl", colorAccent = 0xFF2CC5F6
                ),
                DoorObject(
                    id = "d2_exit", gridX = 11, gridZ = 3, vertical = false,
                    label = "Elevador de Carga", requiredCircuitId = "c2_line", colorAccent = 0xFF5CE08C
                )
            ),
            buttons = listOf(
                GrabButton(
                    id = "b2_ctrl",
                    x = wx(5), y = 1.65f, z = 4f * LevelGeometryBuilder.CELL_SIZE + 0.14f,
                    normalX = 0f, normalZ = 1f,
                    label = "Trava da Cabine", handFilter = null
                )
            ),
            powerNodes = listOf(
                PowerNode(
                    id = "p2_src", circuitId = "c2_line", role = NodeRole.SOURCE,
                    x = wx(1), y = 1.55f, z = 4f * LevelGeometryBuilder.CELL_SIZE + 0.25f,
                    label = "Turbina Oeste (Fonte)"
                ),
                PowerNode(
                    id = "p2_r1", circuitId = "c2_line", role = NodeRole.RELAY,
                    x = wx(7), y = 1.55f, z = 1f * LevelGeometryBuilder.CELL_SIZE + 0.25f,
                    label = "Relé da Cabine"
                ),
                PowerNode(
                    id = "p2_dst", circuitId = "c2_line", role = NodeRole.TARGET,
                    x = wx(13), y = 1.55f, z = 4f * LevelGeometryBuilder.CELL_SIZE + 0.25f,
                    label = "Painel do Elevador"
                )
            ),
            keys = emptyList(),
            loreItems = listOf(
                LoreItem(
                    id = "vhs_2_clown",
                    title = "Fita VHS #02 — O Despertar de Tick-Tock",
                    typeLabel = "FITA VHS",
                    speaker = "Supervisora Helena Cruz",
                    transcript = "\"Tick-Tock ouve qualquer metal batendo no chão. Quando você corre ou dispara o Multi-Grab, o pêndulo dele acelera. Use os pilares da linha de montagem para cortar a visão dele.\"",
                    x = wx(2), y = 1.05f, z = wz(10)
                ),
                LoreItem(
                    id = "doc_2_incident",
                    title = "Relatório do Incidente — 14/09",
                    typeLabel = "DOCUMENTO",
                    speaker = "Segurança Interna",
                    transcript = "\"Todas as portas do Subsolo foram seladas manualmente. O único acesso restante desce pelo Elevador de Carga do Setor 02.\"",
                    x = wx(12), y = 1.05f, z = wz(10)
                )
            ),
            props = listOf(
                PropBox(wx(3), wz(4), 1.4f, 0.9f, 1.0f, kind = 1),
                PropBox(wx(10), wz(7), 1.4f, 0.9f, 1.0f, kind = 1),
                PropBox(wx(6), wz(7), 1.1f, 1.1f, 1.1f, kind = 0),
                PropBox(wx(12), wz(6), 1.1f, 1.2f, 1.1f, kind = 0)
            ),
            lights = listOf(
                SceneLight(wx(7), 3.1f, wz(11), 1.0f, 0.45f, 0.25f, 1.0f, 0.5f, isVolumetric = true),
                SceneLight(wx(2), 3.1f, wz(4), 0.35f, 0.85f, 1.0f, 1.1f, 1.3f, isVolumetric = true),
                SceneLight(wx(7), 3.1f, wz(1), 1.0f, 0.30f, 0.25f, 1.1f, 2.0f, isVolumetric = true),
                SceneLight(wx(13), 3.1f, wz(4), 0.35f, 1.0f, 0.55f, 1.0f, 3.3f),
                SceneLight(wx(7), 3.0f, wz(7), 0.95f, 0.82f, 0.45f, 0.9f, 4.1f, isVolumetric = true),
                SceneLight(wx(12), 3.0f, wz(10), 1.0f, 0.35f, 0.25f, 0.85f, 5.2f)
            ),
            checkpoints = listOf(
                CheckpointZone("cp2_mid", "Galpão de Montagem", wx(7), wz(7))
            ),
            triggers = listOf(
                TriggerZone("t2_wake", wx(7), wz(7), 2.5f, "wake_monster", "O som metálico de engrenagens ecoa atrás dos pilares...")
            ),
            monsterSpawn = wx(12) to wz(4),
            monsterPatrol = listOf(
                wx(12) to wz(4),
                wx(1) to wz(4),
                wx(1) to wz(7),
                wx(13) to wz(7),
                wx(7) to wz(4)
            ),
            monsterStartsActive = true
        )
    }

    /**
     * CAPÍTULO III — O Subsolo das Máquinas
     * Monster: RISO DE FERRO (tall spring-loaded iron mascot with wide glowing grin).
     * Flow: Collect Vault Key -> Trigger 2 distant valve buttons -> Complete high-voltage circuit -> Escape!
     */
    private fun chapter3(): ChapterDefinition {
        val map = listOf(
            "###############", // 0
            "#.............#", // 1  North Boiler Gallery
            "#..###...###..#", // 2
            "#..#.......#..#", // 3  Central Vault Arena
            "#..#..###..#..#", // 4
            "#.....###.....#", // 5
            "#..#.......#..#", // 6
            "#..###.###.###.", // 7
            "#.............#", // 8
            "######.###.####", // 9
            "#.............#", // 10 Entry
            "###############"  // 11
        )
        return ChapterDefinition(
            index = 2,
            code = "CAPÍTULO III",
            title = "O Subsolo das Máquinas",
            subtitle = "Libere as válvulas e escape de Riso de Ferro pelo elevador final.",
            monsterName = "RISO DE FERRO",
            monsterArchetype = 2,
            map = map,
            spawnX = wx(7),
            spawnZ = wz(10),
            spawnYaw = 0f,
            exitX = wx(13),
            exitZ = wz(1),
            fogR = 0.068f, fogG = 0.036f, fogB = 0.028f,
            fogDensity = 0.056f,
            ambientBoost = 0.14f,
            wallTheme = 2,
            initialObjective = "Ative as duas válvulas e conecte a energia ao Elevador Final.",
            introTitle = "SUBSOLO — CALDEIRA CENTRAL",
            introMessage = "Uma risada metálica vibra nos canos quentes. É a última etapa até a superfície.",
            doors = listOf(
                DoorObject(
                    id = "d3_entry", gridX = 7, gridZ = 9, vertical = false,
                    label = "Acesso às Caldeiras", requiredButtonId = "b3_entry", colorAccent = 0xFF2CC5F6
                ),
                DoorObject(
                    id = "d3_vault", gridX = 7, gridZ = 7, vertical = false,
                    label = "Câmara de Alta Tensão", requiredKeyId = "k3_valve", colorAccent = 0xFFE8A838
                )
            ),
            buttons = listOf(
                GrabButton(
                    id = "b3_entry",
                    x = wx(5), y = 1.65f, z = 9f * LevelGeometryBuilder.CELL_SIZE + 0.14f,
                    normalX = 0f, normalZ = 1f,
                    label = "Válvula de Entrada", handFilter = HandSide.LEFT
                )
            ),
            powerNodes = listOf(
                PowerNode(
                    id = "p3_src", circuitId = "c3_escape", role = NodeRole.SOURCE,
                    x = wx(1), y = 1.55f, z = 1f * LevelGeometryBuilder.CELL_SIZE + 0.25f,
                    label = "Caldeira de Força (Fonte)"
                ),
                PowerNode(
                    id = "p3_dst", circuitId = "c3_escape", role = NodeRole.TARGET,
                    x = wx(12), y = 1.55f, z = 1f * LevelGeometryBuilder.CELL_SIZE + 0.25f,
                    label = "Elevador de Emergência"
                )
            ),
            keys = listOf(
                KeyItem(
                    id = "k3_valve",
                    name = "Chave da Caldeira",
                    x = wx(1), y = 1.05f, z = wz(8)
                )
            ),
            loreItems = listOf(
                LoreItem(
                    id = "vhs_3_final",
                    title = "Áudio #03 — A Verdade da Playhouse",
                    typeLabel = "ÁUDIO",
                    speaker = "Fundador Arthur Bell",
                    transcript = "\"Não foram defeitos mecânicos. Eles queriam que a fábrica nunca fechasse... então aprendemos a mantê-los acordados. Se você encontrou o elevador, não olhe para trás.\"",
                    x = wx(13), y = 1.05f, z = wz(8)
                )
            ),
            props = listOf(
                PropBox(wx(3), wz(8), 1.1f, 1.0f, 1.1f, kind = 0),
                PropBox(wx(11), wz(8), 1.1f, 1.0f, 1.1f, kind = 1),
                PropBox(wx(5), wz(3), 0.9f, 2.5f, 0.9f, kind = 1),
                PropBox(wx(9), wz(6), 0.9f, 2.5f, 0.9f, kind = 1)
            ),
            lights = listOf(
                SceneLight(wx(7), 3.1f, wz(10), 1.0f, 0.55f, 0.22f, 1.1f, 0.8f, isVolumetric = true),
                SceneLight(wx(2), 3.0f, wz(8), 1.0f, 0.42f, 0.18f, 0.95f, 1.5f),
                SceneLight(wx(7), 3.1f, wz(6), 1.0f, 0.28f, 0.18f, 1.1f, 2.3f, isVolumetric = true),
                SceneLight(wx(1), 3.1f, wz(1), 0.35f, 0.85f, 1.0f, 1.2f, 3.0f, isVolumetric = true),
                SceneLight(wx(13), 3.1f, wz(1), 0.35f, 1.0f, 0.55f, 1.25f, 3.9f, isVolumetric = true),
                SceneLight(wx(13), 3.0f, wz(8), 1.0f, 0.55f, 0.25f, 0.9f, 4.7f)
            ),
            checkpoints = listOf(
                CheckpointZone("cp3_arena", "Galeria das Caldeiras", wx(7), wz(6))
            ),
            triggers = listOf(
                TriggerZone("t3_chase", wx(7), wz(6), 2.8f, "wake_monster", "RISO DE FERRO acordou! Corra para a energia no norte!")
            ),
            monsterSpawn = wx(13) to wz(5),
            monsterPatrol = listOf(
                wx(13) to wz(5),
                wx(13) to wz(1),
                wx(1) to wz(1),
                wx(1) to wz(5),
                wx(7) to wz(6)
            ),
            monsterStartsActive = true
        )
    }
}
