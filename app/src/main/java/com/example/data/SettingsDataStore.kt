package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CosmeticsCatalog
import com.example.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.settingsDataStore by preferencesDataStore(name = "voidcrew_settings")

data class AudioSettings(
    val musicVolume: Float = 0.65f,
    val sfxVolume: Float = 0.85f
)

data class GuestSessionState(
    val active: Boolean = false,
    val guestUid: String = "",
    val profile: UserProfile = UserProfile()
)

class SettingsDataStore(private val context: Context) {
    private val musicKey = floatPreferencesKey("music_volume")
    private val sfxKey = floatPreferencesKey("sfx_volume")

    private val guestActiveKey = booleanPreferencesKey("guest_active")
    private val guestUidKey = stringPreferencesKey("guest_uid")
    private val guestNameKey = stringPreferencesKey("guest_username")
    private val guestColorKey = stringPreferencesKey("guest_color_id")
    private val guestHatKey = stringPreferencesKey("guest_hat_id")
    private val guestSkinKey = stringPreferencesKey("guest_skin_id")
    private val guestPetKey = stringPreferencesKey("guest_pet_id")
    private val guestAccessoryKey = stringPreferencesKey("guest_accessory_id")
    private val guestNameplateKey = stringPreferencesKey("guest_nameplate_id")
    private val guestXpKey = longPreferencesKey("guest_xp")
    private val guestLevelKey = longPreferencesKey("guest_level")
    private val guestGamesKey = longPreferencesKey("guest_games_played")
    private val guestCrewWinsKey = longPreferencesKey("guest_crewmate_wins")
    private val guestImpWinsKey = longPreferencesKey("guest_impostor_wins")
    private val guestTasksKey = longPreferencesKey("guest_tasks_completed")
    private val guestKillsKey = longPreferencesKey("guest_eliminations")
    private val guestMeetingsKey = longPreferencesKey("guest_meetings_called")
    private val guestVotesKey = longPreferencesKey("guest_votes_received")
    private val guestPlaytimeKey = longPreferencesKey("guest_playtime_seconds")
    private val guestBotSeedKey = intPreferencesKey("guest_bot_seed")

    val audioSettings: Flow<AudioSettings> = context.settingsDataStore.data.map { prefs ->
        AudioSettings(
            musicVolume = prefs[musicKey] ?: 0.65f,
            sfxVolume = prefs[sfxKey] ?: 0.85f
        )
    }

    val guestSession: Flow<GuestSessionState> = context.settingsDataStore.data.map { prefs ->
        val uid = prefs[guestUidKey] ?: "guest_local"
        val profile = UserProfile(
            userId = uid,
            username = prefs[guestNameKey] ?: "Guest Crew",
            level = prefs[guestLevelKey] ?: 1L,
            xp = prefs[guestXpKey] ?: 0L,
            colorId = prefs[guestColorKey] ?: "cyan",
            hatId = prefs[guestHatKey] ?: "none",
            skinId = prefs[guestSkinKey] ?: "standard",
            petId = prefs[guestPetKey] ?: "none",
            accessoryId = prefs[guestAccessoryKey] ?: "none",
            nameplateId = prefs[guestNameplateKey] ?: "default",
            gamesPlayed = prefs[guestGamesKey] ?: 0L,
            crewmateWins = prefs[guestCrewWinsKey] ?: 0L,
            impostorWins = prefs[guestImpWinsKey] ?: 0L,
            tasksCompleted = prefs[guestTasksKey] ?: 0L,
            eliminations = prefs[guestKillsKey] ?: 0L,
            meetingsCalled = prefs[guestMeetingsKey] ?: 0L,
            votesReceived = prefs[guestVotesKey] ?: 0L,
            playtimeSeconds = prefs[guestPlaytimeKey] ?: 0L
        )
        GuestSessionState(
            active = prefs[guestActiveKey] ?: false,
            guestUid = uid,
            profile = profile
        )
    }

    suspend fun setMusicVolume(volume: Float) {
        context.settingsDataStore.edit { prefs ->
            prefs[musicKey] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun setSfxVolume(volume: Float) {
        context.settingsDataStore.edit { prefs ->
            prefs[sfxKey] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun enterGuestMode(preferredCallsign: String = "") {
        context.settingsDataStore.edit { prefs ->
            val existingUid = prefs[guestUidKey]
            val uid = if (!existingUid.isNullOrBlank()) {
                existingUid
            } else {
                "guest_${UUID.randomUUID().toString().take(8)}"
            }
            prefs[guestUidKey] = uid
            prefs[guestActiveKey] = true
            val cleaned = preferredCallsign.trim().take(20)
            if (cleaned.length >= 2) {
                prefs[guestNameKey] = cleaned
            } else if (prefs[guestNameKey].isNullOrBlank()) {
                val tag = (1000..9999).random()
                prefs[guestNameKey] = "Guest_$tag"
            }
            if (prefs[guestColorKey].isNullOrBlank()) {
                val idx = kotlin.math.abs(uid.hashCode()) % CosmeticsCatalog.colors.size
                prefs[guestColorKey] = CosmeticsCatalog.colors[idx].id
            }
            prefs[guestBotSeedKey] = (prefs[guestBotSeedKey] ?: 0) + 1
        }
    }

    suspend fun exitGuestMode() {
        context.settingsDataStore.edit { prefs ->
            prefs[guestActiveKey] = false
        }
    }

    suspend fun updateGuestCosmetics(
        username: String,
        colorId: String,
        hatId: String,
        skinId: String,
        petId: String,
        accessoryId: String,
        nameplateId: String
    ): Result<Unit> {
        val cleanName = username.trim().take(24)
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Callsign must be at least 2 characters."))
        }
        context.settingsDataStore.edit { prefs ->
            prefs[guestNameKey] = cleanName
            prefs[guestColorKey] = colorId
            prefs[guestHatKey] = hatId
            prefs[guestSkinKey] = skinId
            prefs[guestPetKey] = petId
            prefs[guestAccessoryKey] = accessoryId
            prefs[guestNameplateKey] = nameplateId
        }
        return Result.success(Unit)
    }

    suspend fun recordGuestMatchStats(
        wonAsCrewmate: Boolean,
        wonAsImpostor: Boolean,
        tasksDone: Int,
        kills: Int,
        meetings: Int,
        votes: Int,
        playtimeSec: Long,
        xpEarned: Int
    ) {
        context.settingsDataStore.edit { prefs ->
            val newXp = (prefs[guestXpKey] ?: 0L) + xpEarned.coerceAtLeast(0)
            val newLevel = CosmeticsCatalog.levelForXp(newXp.toInt()).toLong()
            prefs[guestGamesKey] = (prefs[guestGamesKey] ?: 0L) + 1L
            if (wonAsCrewmate) prefs[guestCrewWinsKey] = (prefs[guestCrewWinsKey] ?: 0L) + 1L
            if (wonAsImpostor) prefs[guestImpWinsKey] = (prefs[guestImpWinsKey] ?: 0L) + 1L
            prefs[guestTasksKey] = (prefs[guestTasksKey] ?: 0L) + tasksDone.coerceAtLeast(0)
            prefs[guestKillsKey] = (prefs[guestKillsKey] ?: 0L) + kills.coerceAtLeast(0)
            prefs[guestMeetingsKey] = (prefs[guestMeetingsKey] ?: 0L) + meetings.coerceAtLeast(0)
            prefs[guestVotesKey] = (prefs[guestVotesKey] ?: 0L) + votes.coerceAtLeast(0)
            prefs[guestPlaytimeKey] = (prefs[guestPlaytimeKey] ?: 0L) + playtimeSec.coerceAtLeast(0L)
            prefs[guestXpKey] = newXp
            prefs[guestLevelKey] = newLevel
        }
    }
}
