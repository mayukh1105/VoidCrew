package com.example.model

import androidx.compose.ui.graphics.Color

data class MapRoomRect(
    val id: String,
    val name: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val floorColor: Color,
    val accentColor: Color,
    val hasDoor: Boolean = false
)

data class MapCorridor(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float
)

data class VentNode(
    val id: String,
    val roomId: String,
    val x: Float,
    val y: Float,
    val connectedVentIds: List<String>
)

data class MapTaskNode(
    val id: String,
    val title: String,
    val category: TaskCategory,
    val roomId: String,
    val x: Float,
    val y: Float,
    val isVisual: Boolean = false
)

data class SabotageRepairNode(
    val sabotageType: SabotageType,
    val stageBit: Int,
    val roomId: String,
    val label: String,
    val x: Float,
    val y: Float
)

data class SecurityCameraNode(
    val id: String,
    val label: String,
    val x: Float,
    val y: Float
)

data class GameMapDefinition(
    val id: GameMapId,
    val width: Float,
    val height: Float,
    val backdropColor: Color,
    val corridorColor: Color,
    val spawnX: Float,
    val spawnY: Float,
    val emergencyButtonX: Float,
    val emergencyButtonY: Float,
    val securityMonitorX: Float,
    val securityMonitorY: Float,
    val rooms: List<MapRoomRect>,
    val corridors: List<MapCorridor>,
    val vents: List<VentNode>,
    val tasks: List<MapTaskNode>,
    val sabotageNodes: List<SabotageRepairNode>,
    val securityCameras: List<SecurityCameraNode>
) {
    fun isWalkable(px: Float, py: Float, closedDoors: List<String>): Boolean {
        val inRoom = rooms.firstOrNull {
            px >= it.x && px <= it.x + it.width && py >= it.y && py <= it.y + it.height
        }
        if (inRoom != null) {
            if (inRoom.id in closedDoors) {
                // Allow staying inside room, block walking right onto the outer doorway edge
                return true
            }
            return true
        }
        val inCorridor = corridors.any {
            px >= it.x && px <= it.x + it.width && py >= it.y && py <= it.y + it.height
        }
        if (inCorridor) {
            // Check if corridor touches a closed door room entrance
            val blockedByDoor = rooms.any { room ->
                room.id in closedDoors &&
                    px >= room.x - 16f && px <= room.x + room.width + 16f &&
                    py >= room.y - 16f && py <= room.y + room.height + 16f
            }
            return !blockedByDoor
        }
        return false
    }
}

object MapCatalog {
    fun getMap(id: GameMapId): GameMapDefinition = when (id) {
        GameMapId.SKELD -> skeld
        GameMapId.MIRA_HQ -> miraHq
        GameMapId.POLUS -> polus
        GameMapId.AIRSHIP -> airship
        GameMapId.FUNGLE -> fungle
    }

    private fun buildStandardTasks(
        prefix: String,
        rooms: List<MapRoomRect>
    ): List<MapTaskNode> {
        val r = { idx: Int -> rooms[idx % rooms.size] }
        return listOf(
            MapTaskNode("${prefix}_elec", "Fix Wiring", TaskCategory.ELECTRICAL, r(4).id, r(4).x + 65f, r(4).y + 70f),
            MapTaskNode("${prefix}_nav", "Chart Course", TaskCategory.NAVIGATION, r(2).id, r(2).x + 120f, r(2).y + 75f),
            MapTaskNode("${prefix}_reac", "Start Reactor", TaskCategory.REACTOR, r(1).id, r(1).x + 80f, r(1).y + 80f),
            MapTaskNode("${prefix}_comm", "Upload Telemetry", TaskCategory.COMMUNICATIONS, r(6).id, r(6).x + 95f, r(6).y + 75f),
            MapTaskNode("${prefix}_stor", "Fuel Engines", TaskCategory.STORAGE, r(5).id, r(5).x + 100f, r(5).y + 90f),
            MapTaskNode("${prefix}_admn", "Swipe Keycard", TaskCategory.ADMIN, r(3).id, r(3).x + 90f, r(3).y + 75f),
            MapTaskNode("${prefix}_engn", "Align Engine", TaskCategory.ENGINE, r(7).id, r(7).x + 85f, r(7).y + 75f),
            MapTaskNode("${prefix}_med", "Submit Scan", TaskCategory.MEDICAL, r(8).id, r(8).x + 90f, r(8).y + 85f, isVisual = true),
            MapTaskNode("${prefix}_weap", "Clear Asteroids", TaskCategory.WEAPONS, r(0).id, r(0).x + 140f, r(0).y + 70f, isVisual = true)
        )
    }

    private fun buildStandardSabotages(rooms: List<MapRoomRect>): List<SabotageRepairNode> {
        val r = { idx: Int -> rooms[idx % rooms.size] }
        return listOf(
            SabotageRepairNode(SabotageType.LIGHTS, 1, r(4).id, "Breaker Panel", r(4).x + r(4).width - 55f, r(4).y + 65f),
            SabotageRepairNode(SabotageType.REACTOR, 1, r(1).id, "Reactor Core A", r(1).x + 55f, r(1).y + 55f),
            SabotageRepairNode(SabotageType.REACTOR, 2, r(7).id, "Reactor Core B", r(7).x + 55f, r(7).y + 55f),
            SabotageRepairNode(SabotageType.OXYGEN, 1, r(3).id, "O2 Filter Valve", r(3).x + 60f, r(3).y + 65f),
            SabotageRepairNode(SabotageType.OXYGEN, 2, r(5).id, "O2 Scrubber", r(5).x + 60f, r(5).y + 65f),
            SabotageRepairNode(SabotageType.COMMS, 1, r(6).id, "Comms Dish", r(6).x + 65f, r(6).y + 65f)
        )
    }

    private val skeldRooms = listOf(
        MapRoomRect("cafeteria", "Cafeteria", 560f, 120f, 280f, 220f, Color(0xFF1A2542), Color(0xFF00E5FF), true),
        MapRoomRect("reactor", "Reactor", 100f, 340f, 210f, 220f, Color(0xFF231C3A), Color(0xFF8B5CF6)),
        MapRoomRect("navigation", "Navigation", 1160f, 340f, 210f, 220f, Color(0xFF162A45), Color(0xFF38BDF8)),
        MapRoomRect("admin", "Admin", 770f, 430f, 210f, 180f, Color(0xFF182C3E), Color(0xFF2DD4BF)),
        MapRoomRect("electrical", "Electrical", 370f, 540f, 210f, 190f, Color(0xFF2B2233), Color(0xFFFFB300), true),
        MapRoomRect("storage", "Storage", 590f, 700f, 240f, 210f, Color(0xFF24243B), Color(0xFFF97316), true),
        MapRoomRect("comms", "Communications", 880f, 740f, 210f, 170f, Color(0xFF1C2742), Color(0xFFA78BFA)),
        MapRoomRect("engines", "Upper Engine", 220f, 120f, 200f, 170f, Color(0xFF26203C), Color(0xFFFF2E54), true),
        MapRoomRect("medbay", "MedBay", 360f, 320f, 190f, 160f, Color(0xFF142E3E), Color(0xFF00E676), true)
    )

    val skeld = GameMapDefinition(
        id = GameMapId.SKELD,
        width = 1480f,
        height = 1020f,
        backdropColor = Color(0xFF070B16),
        corridorColor = Color(0xFF121B33),
        spawnX = 700f,
        spawnY = 230f,
        emergencyButtonX = 700f,
        emergencyButtonY = 225f,
        securityMonitorX = 320f,
        securityMonitorY = 420f,
        rooms = skeldRooms,
        corridors = listOf(
            MapCorridor(420f, 170f, 140f, 80f),
            MapCorridor(840f, 200f, 220f, 75f),
            MapCorridor(1000f, 200f, 80f, 240f),
            MapCorridor(1060f, 400f, 100f, 90f),
            MapCorridor(270f, 290f, 90f, 120f),
            MapCorridor(310f, 380f, 50f, 80f),
            MapCorridor(550f, 340f, 120f, 140f),
            MapCorridor(670f, 340f, 80f, 360f),
            MapCorridor(750f, 480f, 20f, 80f),
            MapCorridor(440f, 480f, 70f, 60f),
            MapCorridor(580f, 600f, 100f, 100f),
            MapCorridor(830f, 780f, 50f, 80f),
            MapCorridor(980f, 560f, 90f, 180f),
            MapCorridor(160f, 560f, 90f, 210f),
            MapCorridor(250f, 740f, 340f, 80f)
        ),
        vents = listOf(
            VentNode("v_caf", "cafeteria", 795f, 165f, listOf("v_adm", "v_med")),
            VentNode("v_adm", "admin", 815f, 470f, listOf("v_caf", "v_nav")),
            VentNode("v_nav", "navigation", 1220f, 390f, listOf("v_adm", "v_comm")),
            VentNode("v_comm", "comms", 1040f, 860f, listOf("v_nav", "v_elec")),
            VentNode("v_elec", "electrical", 415f, 585f, listOf("v_comm", "v_med", "v_reac")),
            VentNode("v_med", "medbay", 405f, 435f, listOf("v_elec", "v_caf")),
            VentNode("v_reac", "reactor", 150f, 505f, listOf("v_elec", "v_eng")),
            VentNode("v_eng", "engines", 265f, 160f, listOf("v_reac"))
        ),
        tasks = buildStandardTasks("skeld", skeldRooms),
        sabotageNodes = buildStandardSabotages(skeldRooms),
        securityCameras = listOf(
            SecurityCameraNode("cam1", "Cafeteria Hall", 545f, 210f),
            SecurityCameraNode("cam2", "MedBay Corridor", 340f, 390f),
            SecurityCameraNode("cam3", "Navigation Wing", 1090f, 440f),
            SecurityCameraNode("cam4", "Admin Junction", 710f, 520f)
        )
    )

    private val miraRooms = listOf(
        MapRoomRect("cafeteria", "Sky Cafeteria", 560f, 100f, 260f, 210f, Color(0xFF1F2747), Color(0xFF38BDF8), true),
        MapRoomRect("reactor", "Reactor Deck", 130f, 280f, 200f, 200f, Color(0xFF281E40), Color(0xFFA78BFA)),
        MapRoomRect("navigation", "Launchpad", 1120f, 280f, 220f, 210f, Color(0xFF1B2E48), Color(0xFF00E5FF)),
        MapRoomRect("admin", "Greenhouse", 580f, 410f, 240f, 180f, Color(0xFF163532), Color(0xFF00E676), true),
        MapRoomRect("electrical", "Laboratory", 260f, 560f, 220f, 180f, Color(0xFF2A243C), Color(0xFFFFB300)),
        MapRoomRect("storage", "Storage Bay", 600f, 700f, 220f, 190f, Color(0xFF27223B), Color(0xFFF97316)),
        MapRoomRect("comms", "Comms Tower", 950f, 560f, 210f, 180f, Color(0xFF1F2A4A), Color(0xFFEC4899)),
        MapRoomRect("engines", "Balcony", 190f, 100f, 190f, 140f, Color(0xFF1B2742), Color(0xFF2DD4BF)),
        MapRoomRect("medbay", "MedBay", 380f, 260f, 160f, 140f, Color(0xFF163242), Color(0xFF00E5FF))
    )

    val miraHq = GameMapDefinition(
        id = GameMapId.MIRA_HQ,
        width = 1480f,
        height = 1020f,
        backdropColor = Color(0xFF0A1024),
        corridorColor = Color(0xFF172342),
        spawnX = 690f,
        spawnY = 205f,
        emergencyButtonX = 690f,
        emergencyButtonY = 200f,
        securityMonitorX = 690f,
        securityMonitorY = 490f,
        rooms = miraRooms,
        corridors = listOf(
            MapCorridor(380f, 140f, 180f, 75f),
            MapCorridor(820f, 180f, 200f, 80f),
            MapCorridor(960f, 260f, 80f, 120f),
            MapCorridor(1020f, 340f, 100f, 90f),
            MapCorridor(210f, 240f, 80f, 40f),
            MapCorridor(330f, 310f, 50f, 80f),
            MapCorridor(540f, 290f, 100f, 120f),
            MapCorridor(650f, 310f, 80f, 100f),
            MapCorridor(660f, 590f, 80f, 110f),
            MapCorridor(480f, 500f, 100f, 120f),
            MapCorridor(480f, 640f, 120f, 90f),
            MapCorridor(820f, 490f, 130f, 110f),
            MapCorridor(820f, 720f, 180f, 80f),
            MapCorridor(980f, 700f, 80f, 100f)
        ),
        vents = listOf(
            VentNode("m_caf", "cafeteria", 770f, 145f, listOf("m_grn", "m_lab", "m_lnch")),
            VentNode("m_grn", "admin", 620f, 450f, listOf("m_caf", "m_reac", "m_com")),
            VentNode("m_reac", "reactor", 180f, 340f, listOf("m_grn", "m_lab")),
            VentNode("m_lab", "electrical", 310f, 680f, listOf("m_reac", "m_caf")),
            VentNode("m_com", "comms", 1080f, 620f, listOf("m_grn", "m_lnch")),
            VentNode("m_lnch", "navigation", 1250f, 340f, listOf("m_caf", "m_com"))
        ),
        tasks = buildStandardTasks("mira", miraRooms),
        sabotageNodes = buildStandardSabotages(miraRooms),
        securityCameras = listOf(
            SecurityCameraNode("mcam1", "Sky Hallway", 660f, 360f),
            SecurityCameraNode("mcam2", "Reactor Bridge", 340f, 340f),
            SecurityCameraNode("mcam3", "Comms Walkway", 910f, 540f)
        )
    )

    private val polusRooms = listOf(
        MapRoomRect("office", "Office", 570f, 130f, 260f, 210f, Color(0xFF1B243B), Color(0xFF38BDF8), true),
        MapRoomRect("specimen", "Specimen Lab", 110f, 330f, 210f, 210f, Color(0xFF231E3E), Color(0xFF8B5CF6)),
        MapRoomRect("weapons", "Weapons Dome", 1120f, 320f, 210f, 200f, Color(0xFF1C2B45), Color(0xFFFF2E54)),
        MapRoomRect("o2", "O2 Plant", 580f, 430f, 240f, 180f, Color(0xFF16323B), Color(0xFF00E676), true),
        MapRoomRect("elec", "Electrical Outpost", 250f, 620f, 220f, 180f, Color(0xFF2E2235), Color(0xFFFFB300)),
        MapRoomRect("storage", "Boiler Room", 610f, 700f, 220f, 190f, Color(0xFF2B2036), Color(0xFFF97316)),
        MapRoomRect("comms", "Comms Dish", 960f, 620f, 210f, 180f, Color(0xFF1D2847), Color(0xFFA78BFA)),
        MapRoomRect("dropship", "Dropship", 200f, 110f, 200f, 160f, Color(0xFF1E2B46), Color(0xFF00E5FF)),
        MapRoomRect("medbay", "Laboratory", 880f, 160f, 190f, 150f, Color(0xFF173140), Color(0xFF2DD4BF), true)
    )

    val polus = GameMapDefinition(
        id = GameMapId.POLUS,
        width = 1480f,
        height = 1020f,
        backdropColor = Color(0xFF0A0918),
        corridorColor = Color(0xFF191D35),
        spawnX = 700f,
        spawnY = 235f,
        emergencyButtonX = 700f,
        emergencyButtonY = 225f,
        securityMonitorX = 330f,
        securityMonitorY = 690f,
        rooms = polusRooms,
        corridors = listOf(
            MapCorridor(400f, 160f, 170f, 80f),
            MapCorridor(830f, 190f, 50f, 90f),
            MapCorridor(1070f, 210f, 120f, 110f),
            MapCorridor(240f, 270f, 80f, 60f),
            MapCorridor(320f, 410f, 260f, 90f),
            MapCorridor(650f, 340f, 90f, 90f),
            MapCorridor(820f, 460f, 300f, 90f),
            MapCorridor(320f, 540f, 80f, 80f),
            MapCorridor(470f, 670f, 140f, 90f),
            MapCorridor(830f, 700f, 130f, 90f),
            MapCorridor(670f, 610f, 90f, 90f)
        ),
        vents = listOf(
            VentNode("p_off", "office", 615f, 175f, listOf("p_lab", "p_o2")),
            VentNode("p_lab", "medbay", 1020f, 200f, listOf("p_off", "p_wpn")),
            VentNode("p_wpn", "weapons", 1200f, 460f, listOf("p_lab", "p_com")),
            VentNode("p_com", "comms", 1050f, 750f, listOf("p_wpn", "p_elc")),
            VentNode("p_elc", "elec", 300f, 750f, listOf("p_com", "p_spc")),
            VentNode("p_spc", "specimen", 160f, 470f, listOf("p_elc", "p_o2")),
            VentNode("p_o2", "o2", 770f, 480f, listOf("p_off", "p_spc"))
        ),
        tasks = buildStandardTasks("polus", polusRooms),
        sabotageNodes = buildStandardSabotages(polusRooms),
        securityCameras = listOf(
            SecurityCameraNode("pcam1", "Tundra West", 410f, 450f),
            SecurityCameraNode("pcam2", "Office Plaza", 690f, 380f),
            SecurityCameraNode("pcam3", "Tundra East", 950f, 500f)
        )
    )

    private val airshipRooms = listOf(
        MapRoomRect("meeting", "Meeting Room", 560f, 110f, 280f, 200f, Color(0xFF281E38), Color(0xFFFF2E54), true),
        MapRoomRect("engine", "Engine Room", 110f, 340f, 210f, 210f, Color(0xFF2C2233), Color(0xFFFFB300)),
        MapRoomRect("cockpit", "Cockpit", 1130f, 320f, 220f, 210f, Color(0xFF172C47), Color(0xFF00E5FF)),
        MapRoomRect("vault", "Vault", 590f, 420f, 230f, 190f, Color(0xFF2B2838), Color(0xFFFACC15), true),
        MapRoomRect("electrical", "Electrical", 250f, 630f, 220f, 180f, Color(0xFF25213B), Color(0xFF8B5CF6)),
        MapRoomRect("cargo", "Cargo Bay", 600f, 700f, 240f, 190f, Color(0xFF1D2B42), Color(0xFFF97316)),
        MapRoomRect("comms", "Comms Deck", 960f, 620f, 210f, 180f, Color(0xFF1B2B47), Color(0xFF38BDF8)),
        MapRoomRect("brig", "Brig", 210f, 120f, 190f, 150f, Color(0xFF2A1D35), Color(0xFFEC4899), true),
        MapRoomRect("medbay", "Medical", 890f, 140f, 190f, 160f, Color(0xFF14313D), Color(0xFF00E676))
    )

    val airship = GameMapDefinition(
        id = GameMapId.AIRSHIP,
        width = 1480f,
        height = 1020f,
        backdropColor = Color(0xFF0B0E1D),
        corridorColor = Color(0xFF1C233F),
        spawnX = 700f,
        spawnY = 210f,
        emergencyButtonX = 700f,
        emergencyButtonY = 205f,
        securityMonitorX = 1170f,
        securityMonitorY = 470f,
        rooms = airshipRooms,
        corridors = listOf(
            MapCorridor(400f, 160f, 160f, 75f),
            MapCorridor(840f, 175f, 50f, 80f),
            MapCorridor(1080f, 200f, 110f, 120f),
            MapCorridor(240f, 270f, 80f, 70f),
            MapCorridor(320f, 420f, 270f, 85f),
            MapCorridor(820f, 440f, 310f, 85f),
            MapCorridor(660f, 310f, 90f, 110f),
            MapCorridor(670f, 610f, 90f, 90f),
            MapCorridor(470f, 690f, 130f, 85f),
            MapCorridor(840f, 690f, 120f, 85f),
            MapCorridor(310f, 550f, 80f, 80f)
        ),
        vents = listOf(
            VentNode("a_mtg", "meeting", 785f, 150f, listOf("a_vlt", "a_med")),
            VentNode("a_med", "medbay", 960f, 240f, listOf("a_mtg", "a_cpk")),
            VentNode("a_cpk", "cockpit", 1250f, 370f, listOf("a_med", "a_com")),
            VentNode("a_com", "comms", 1040f, 730f, listOf("a_cpk", "a_crg")),
            VentNode("a_crg", "cargo", 720f, 830f, listOf("a_com", "a_elc")),
            VentNode("a_elc", "electrical", 300f, 720f, listOf("a_crg", "a_eng")),
            VentNode("a_eng", "engine", 160f, 420f, listOf("a_elc", "a_vlt")),
            VentNode("a_vlt", "vault", 635f, 465f, listOf("a_eng", "a_mtg"))
        ),
        tasks = buildStandardTasks("air", airshipRooms),
        sabotageNodes = buildStandardSabotages(airshipRooms),
        securityCameras = listOf(
            SecurityCameraNode("acam1", "Vault Bridge", 480f, 460f),
            SecurityCameraNode("acam2", "Cargo Hall", 700f, 650f),
            SecurityCameraNode("acam3", "Cockpit Wing", 980f, 480f)
        )
    )

    private val fungleRooms = listOf(
        MapRoomRect("campfire", "Campfire Hub", 560f, 130f, 270f, 210f, Color(0xFF261E34), Color(0xFFF97316), true),
        MapRoomRect("reactor", "Spore Reactor", 110f, 340f, 210f, 210f, Color(0xFF211C3D), Color(0xFFD946EF)),
        MapRoomRect("lookout", "Lookout Cliff", 1120f, 320f, 220f, 210f, Color(0xFF152E3C), Color(0xFF00E5FF)),
        MapRoomRect("greenhouse", "Fungal Lab", 580f, 430f, 240f, 180f, Color(0xFF143330), Color(0xFF00E676), true),
        MapRoomRect("mining", "Mine Pit", 250f, 620f, 220f, 180f, Color(0xFF292238), Color(0xFFFFB300)),
        MapRoomRect("docks", "Storage Docks", 600f, 700f, 230f, 190f, Color(0xFF1A2A42), Color(0xFF38BDF8)),
        MapRoomRect("comms", "Radio Tower", 950f, 620f, 210f, 180f, Color(0xFF212242), Color(0xFFA78BFA)),
        MapRoomRect("kitchen", "Jungle Kitchen", 200f, 120f, 190f, 160f, Color(0xFF2A2136), Color(0xFFEC4899)),
        MapRoomRect("medbay", "Infirmary", 880f, 150f, 190f, 155f, Color(0xFF15323E), Color(0xFF2DD4BF))
    )

    val fungle = GameMapDefinition(
        id = GameMapId.FUNGLE,
        width = 1480f,
        height = 1020f,
        backdropColor = Color(0xFF080D1B),
        corridorColor = Color(0xFF162138),
        spawnX = 695f,
        spawnY = 235f,
        emergencyButtonX = 695f,
        emergencyButtonY = 230f,
        securityMonitorX = 1170f,
        securityMonitorY = 470f,
        rooms = fungleRooms,
        corridors = listOf(
            MapCorridor(390f, 165f, 170f, 80f),
            MapCorridor(830f, 185f, 50f, 80f),
            MapCorridor(1070f, 210f, 120f, 110f),
            MapCorridor(240f, 280f, 80f, 60f),
            MapCorridor(320f, 420f, 260f, 90f),
            MapCorridor(820f, 445f, 300f, 85f),
            MapCorridor(655f, 340f, 90f, 90f),
            MapCorridor(665f, 610f, 90f, 90f),
            MapCorridor(470f, 690f, 130f, 85f),
            MapCorridor(830f, 690f, 120f, 85f),
            MapCorridor(310f, 550f, 80f, 70f)
        ),
        vents = listOf(
            VentNode("f_cmp", "campfire", 775f, 175f, listOf("f_grn", "f_lko")),
            VentNode("f_lko", "lookout", 1230f, 370f, listOf("f_cmp", "f_com")),
            VentNode("f_com", "comms", 1040f, 730f, listOf("f_lko", "f_dck")),
            VentNode("f_dck", "docks", 710f, 825f, listOf("f_com", "f_min")),
            VentNode("f_min", "mining", 300f, 720f, listOf("f_dck", "f_reac")),
            VentNode("f_reac", "reactor", 160f, 430f, listOf("f_min", "f_grn")),
            VentNode("f_grn", "greenhouse", 625f, 470f, listOf("f_reac", "f_cmp"))
        ),
        tasks = buildStandardTasks("fung", fungleRooms),
        sabotageNodes = buildStandardSabotages(fungleRooms),
        securityCameras = listOf(
            SecurityCameraNode("fcam1", "Spore Trail", 430f, 460f),
            SecurityCameraNode("fcam2", "Campfire Clearing", 695f, 375f),
            SecurityCameraNode("fcam3", "Cliff Overlook", 960f, 485f)
        )
    )
}
