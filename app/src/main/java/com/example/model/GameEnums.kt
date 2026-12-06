package com.example.model

enum class GameMapId(
    val displayName: String,
    val subtitle: String,
    val badgeTag: String
) {
    SKELD("The Skeld", "Orbital Research Cruiser", "CRUISER"),
    MIRA_HQ("MIRA HQ", "Stratospheric Skybase", "SKYBASE"),
    POLUS("Polus", "Sub-Zero Exoplanet Outpost", "OUTPOST"),
    AIRSHIP("The Airship", "Toppat Aerial Dreadnought", "DREADNOUGHT"),
    FUNGLE("The Fungle", "Bioluminescent Spore Island", "ISLAND");

    companion object {
        fun fromRaw(raw: String): GameMapId =
            entries.firstOrNull { it.name == raw } ?: SKELD
    }
}

enum class PlayerRole {
    CREWMATE,
    IMPOSTOR;

    companion object {
        fun fromRaw(raw: String): PlayerRole =
            entries.firstOrNull { it.name == raw } ?: CREWMATE
    }
}

enum class RoomStatus {
    LOBBY,
    ROLE_REVEAL,
    PLAYING,
    MEETING,
    VOTING_RESULTS,
    ENDED;

    companion object {
        fun fromRaw(raw: String): RoomStatus =
            entries.firstOrNull { it.name == raw } ?: LOBBY
    }
}

enum class SabotageType(val label: String, val isCritical: Boolean, val durationSec: Int) {
    NONE("Nominal", false, 0),
    LIGHTS("Lights Out", false, 0),
    REACTOR("Reactor Meltdown", true, 45),
    OXYGEN("O2 Depleted", true, 45),
    COMMS("Comms Jammed", false, 0);

    companion object {
        fun fromRaw(raw: String): SabotageType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class MeetingStage {
    NONE,
    DISCUSSION,
    VOTING,
    RESULTS;

    companion object {
        fun fromRaw(raw: String): MeetingStage =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class WinnerTeam {
    NONE,
    CREWMATES,
    IMPOSTORS;

    companion object {
        fun fromRaw(raw: String): WinnerTeam =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class ChatChannel {
    LOBBY,
    MEETING,
    GHOST;

    companion object {
        fun fromRaw(raw: String): ChatChannel =
            entries.firstOrNull { it.name == raw } ?: LOBBY
    }
}

enum class TaskCategory(val displayName: String) {
    ELECTRICAL("Electrical"),
    NAVIGATION("Navigation"),
    REACTOR("Reactor"),
    COMMUNICATIONS("Communications"),
    STORAGE("Storage"),
    ADMIN("Admin"),
    ENGINE("Engine"),
    MEDICAL("Medical"),
    WEAPONS("Weapons")
}
