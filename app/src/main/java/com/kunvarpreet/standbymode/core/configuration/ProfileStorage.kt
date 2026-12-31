package com.kunvarpreet.standbymode.core.configuration

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.kunvarpreet.standbymode.core.configuration.DisplayProfileRepository.Companion.KEY_ACTIVE_PROFILE_JSON
import com.kunvarpreet.standbymode.core.configuration.DisplayProfileRepository.Companion.KEY_SCHEMA_VERSION
import com.kunvarpreet.standbymode.core.configuration.DisplayProfileSerializer.CURRENT_SCHEMA_VERSION
import com.kunvarpreet.standbymode.core.configuration.DisplayProfileSerializer.EXTENDED_SCHEMA_VERSION
import com.kunvarpreet.standbymode.core.widget.DuoWidgetType
import org.json.JSONException
import java.security.MessageDigest
import java.util.Base64

internal enum class ProfileSlot { COMPATIBLE, EXTENDED }

internal data class ProfileState(
    val profile: DisplayProfile,
    val slot: ProfileSlot = ProfileSlot.COMPATIBLE,
    val alternative: DisplayProfile? = null,
    val conflict: Boolean = false
) {
    companion object {
        fun protected(profile: DisplayProfile? = null) =
            ProfileState((profile ?: DisplayProfile.createDefaultProfile()).copy(isReadOnly = true))
    }
}

/** The two payloads and selection metadata live in the same Preferences DataStore transaction. */
internal object ProfileStorage {
    val extendedJson = stringPreferencesKey("active_display_profile_json_v3")
    val extendedVersion = intPreferencesKey("profile_schema_version_v3")
    val compatibleFingerprint = stringPreferencesKey("profile_v3_acknowledged_v2")
    val useCompatible = booleanPreferencesKey("profile_use_compatible_copy")

    // Freeze v2's capabilities. Newly registered widget types automatically require v3.
    private val compatibleTypes = setOf(
        DuoWidgetType.CLOCK, DuoWidgetType.BATTERY_STATUS, DuoWidgetType.MEDIA,
        DuoWidgetType.CALENDAR, DuoWidgetType.WEATHER, DuoWidgetType.PHOTO_FRAME,
        DuoWidgetType.UNAVAILABLE // opaque records already round-trip in the original reader
    )
    private val compatiblePanes = setOf(PaneConfig.PANE_LEFT, PaneConfig.PANE_RIGHT)

    private fun DisplayProfile.requiresExtended() =
        layoutMode != DisplayProfile.LAYOUT_DUO || panes.any { (id, pane) ->
            id !in compatiblePanes || pane.widgets.any { it.widgetType !in compatibleTypes }
        }

    private fun fingerprint(raw: String) = Base64.getEncoder().encodeToString(
        MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
    )

    private fun hasExtendedData(p: Preferences) =
        extendedJson in p || extendedVersion in p || compatibleFingerprint in p || useCompatible in p

    fun needsLegacyMigration(p: Preferences): Boolean = try {
        !hasExtendedData(p) && p[KEY_ACTIVE_PROFILE_JSON].isNullOrBlank() &&
            (p[KEY_SCHEMA_VERSION] ?: 1) <= CURRENT_SCHEMA_VERSION
    } catch (_: ClassCastException) {
        false
    }

    fun read(p: Preferences): ProfileState = try {
        resolve(p)
    } catch (_: ClassCastException) {
        // A mismatched key type in a restored preferences file must not reset the layout.
        ProfileState.protected()
    }

    private fun resolve(p: Preferences): ProfileState {
        val raw = p[KEY_ACTIVE_PROFILE_JSON]
        val compatible = if (raw.isNullOrBlank()) null else DisplayProfileSerializer.readProfile(raw)
        if ((p[KEY_SCHEMA_VERSION] ?: 1) > CURRENT_SCHEMA_VERSION) return ProfileState.protected()
        if (!hasExtendedData(p)) {
            if (raw.isNullOrBlank()) return ProfileState(DisplayProfile.createDefaultProfile())
            return compatible?.let { ProfileState(it) } ?: ProfileState.protected()
        }

        // Never discard a future or incomplete slot by starting a fresh migration.
        if ((p[extendedVersion] ?: EXTENDED_SCHEMA_VERSION) > EXTENDED_SCHEMA_VERSION) {
            return ProfileState.protected(compatible)
        }
        val extended = DisplayProfileSerializer.readProfile(p[extendedJson], EXTENDED_SCHEMA_VERSION)
            ?: return ProfileState.protected(compatible)
        if (raw.isNullOrBlank()) return ProfileState(extended, ProfileSlot.EXTENDED)
        if (compatible == null) return ProfileState.protected(extended)
        // A missing fingerprint with two valid payloads is ambiguous after a partial restore.
        val conflict = p[compatibleFingerprint] != fingerprint(raw)
        if (!conflict && p[useCompatible] == true) {
            return ProfileState(compatible, ProfileSlot.COMPATIBLE, extended)
        }
        return ProfileState(extended.copy(isReadOnly = conflict), ProfileSlot.EXTENDED, compatible, conflict)
    }

    /** Resolve only the exact pair the user saw. Neither payload is rewritten. */
    fun select(p: MutablePreferences, expected: ProfileState, slot: ProfileSlot): Boolean {
        if (expected.alternative == null || read(p) != expected) return false
        p[compatibleFingerprint] = fingerprint(requireNotNull(p[KEY_ACTIVE_PROFILE_JSON]))
        p[useCompatible] = slot == ProfileSlot.COMPATIBLE
        return true
    }

    private fun verified(profile: DisplayProfile, version: Int): String? {
        if (profile.isReadOnly || profile.panes.isEmpty()) return null
        return try {
            val json = DisplayProfileSerializer.encode(profile, version)
            json.takeIf { DisplayProfileSerializer.readProfile(it, version) == profile }
        } catch (_: JSONException) {
            null // An opaque widget or extra field could not be serialized.
        } catch (_: IllegalArgumentException) {
            null // A widget was missing its registration or preserved record.
        }
    }

    fun mutate(p: MutablePreferences, transform: (DisplayProfile) -> DisplayProfile): Boolean {
        val state = read(p)
        if (state.profile.isReadOnly) return false
        val candidate = transform(state.profile)
        if (candidate.isReadOnly) return false
        val raw = p[KEY_ACTIVE_PROFILE_JSON]
        if (candidate == state.profile && (state.slot == ProfileSlot.EXTENDED || !raw.isNullOrBlank())) return true

        if (state.slot == ProfileSlot.EXTENDED) {
            p[extendedJson] = verified(candidate, EXTENDED_SCHEMA_VERSION) ?: return false
            p[extendedVersion] = EXTENDED_SCHEMA_VERSION
            return true
        }
        if (!candidate.requiresExtended()) {
            val encoded = verified(candidate, CURRENT_SCHEMA_VERSION) ?: return false
            p[KEY_ACTIVE_PROFILE_JSON] = encoded
            p[KEY_SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION
            if (state.alternative != null) p[compatibleFingerprint] = fingerprint(encoded)
            return true
        }

        // A deliberately selected compatible layout may never replace an existing extended one.
        if (state.alternative != null) return false
        val extended = verified(candidate, EXTENDED_SCHEMA_VERSION) ?: return false
        val snapshot = raw?.takeUnless { it.isBlank() }
            ?: verified(state.profile, CURRENT_SCHEMA_VERSION) ?: return false
        p[KEY_ACTIVE_PROFILE_JSON] = snapshot
        p[KEY_SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION
        p[extendedJson] = extended
        p[extendedVersion] = EXTENDED_SCHEMA_VERSION
        p[compatibleFingerprint] = fingerprint(snapshot)
        return true
    }
}
