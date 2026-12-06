package com.example.model

import androidx.compose.ui.graphics.Color

data class SuitColorOption(
    val id: String,
    val label: String,
    val primary: Color,
    val shadow: Color
)

data class CosmeticItem(
    val id: String,
    val label: String,
    val unlockLevel: Int = 1
)

object CosmeticsCatalog {
    val colors = listOf(
        SuitColorOption("crimson", "Crimson", Color(0xFFFF2E54), Color(0xFF9E0E2A)),
        SuitColorOption("cyan", "Cyan", Color(0xFF00E5FF), Color(0xFF007A8C)),
        SuitColorOption("lime", "Plasma Lime", Color(0xFF00E676), Color(0xFF008744)),
        SuitColorOption("violet", "Nebula", Color(0xFF8B5CF6), Color(0xFF4F2CA6)),
        SuitColorOption("amber", "Solar", Color(0xFFFFB300), Color(0xFFA66F00)),
        SuitColorOption("coral", "Coral", Color(0xFFFF6B6B), Color(0xFFA83232)),
        SuitColorOption("cobalt", "Cobalt", Color(0xFF3B82F6), Color(0xFF1E40AF)),
        SuitColorOption("rose", "Rose", Color(0xFFEC4899), Color(0xFF9D174D)),
        SuitColorOption("mint", "Mint", Color(0xFF2DD4BF), Color(0xFF0F766E)),
        SuitColorOption("tangerine", "Tangerine", Color(0xFFF97316), Color(0xFF9A3412)),
        SuitColorOption("silver", "Titanium", Color(0xFFE2E8F0), Color(0xFF64748B)),
        SuitColorOption("obsidian", "Obsidian", Color(0xFF334155), Color(0xFF0F172A)),
        SuitColorOption("gold", "Aurelia", Color(0xFFFACC15), Color(0xFFA16207)),
        SuitColorOption("magenta", "Pulse", Color(0xFFD946EF), Color(0xFF86198F)),
        SuitColorOption("teal", "Abyssal", Color(0xFF14B8A6), Color(0xFF115E59))
    )

    val hats = listOf(
        CosmeticItem("none", "No Hat", 1),
        CosmeticItem("antenna", "Comms Antenna", 1),
        CosmeticItem("visor_cap", "Flight Cap", 1),
        CosmeticItem("leaf", "Fungle Sprout", 2),
        CosmeticItem("chef", "Galley Chef", 3),
        CosmeticItem("crown", "Star Crown", 4),
        CosmeticItem("halo", "Orbital Halo", 6),
        CosmeticItem("horns", "Void Horns", 8)
    )

    val skins = listOf(
        CosmeticItem("standard", "Standard EVA", 1),
        CosmeticItem("flight_suit", "Pilot Jacket", 1),
        CosmeticItem("hazmat", "Bio-Hazmat", 2),
        CosmeticItem("captain", "Admiral Coat", 4),
        CosmeticItem("cyber", "Cyber Rig", 5),
        CosmeticItem("stealth", "Stealth Ops", 7)
    )

    val pets = listOf(
        CosmeticItem("none", "No Companion", 1),
        CosmeticItem("mini_drone", "Scout Drone", 1),
        CosmeticItem("void_slime", "Nebula Slime", 2),
        CosmeticItem("astro_pup", "Astro Pup", 3),
        CosmeticItem("holo_bot", "Holo Cube", 5),
        CosmeticItem("star_crab", "Polus Crab", 7)
    )

    val accessories = listOf(
        CosmeticItem("none", "None", 1),
        CosmeticItem("comms_ear", "Tactical Mic", 1),
        CosmeticItem("holo_glasses", "Holo Shades", 2),
        CosmeticItem("med_mask", "Med Respirator", 3),
        CosmeticItem("visor_scar", "Meteor Scar", 4),
        CosmeticItem("monocle", "Cyber Monocle", 6)
    )

    val nameplates = listOf(
        CosmeticItem("default", "Starlight Slate", 1),
        CosmeticItem("nebula", "Nebula Drift", 1),
        CosmeticItem("reactor", "Reactor Pulse", 2),
        CosmeticItem("crimson", "Red Alert", 3),
        CosmeticItem("emerald", "Matrix Grid", 5),
        CosmeticItem("gold_nova", "Supernova Gold", 7)
    )

    fun colorById(id: String): SuitColorOption =
        colors.firstOrNull { it.id == id } ?: colors.first()

    fun labelFor(list: List<CosmeticItem>, id: String): String =
        list.firstOrNull { it.id == id }?.label ?: id

    fun levelForXp(xp: Int): Int = (xp / 250) + 1

    fun xpIntoCurrentLevel(xp: Int): Int = xp % 250

    fun xpPerLevel(): Int = 250
}
