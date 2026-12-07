package com.ipdial.data.model

import java.util.UUID

data class SipAccount(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "",          // Friendly name, e.g. "Work", "Personal"
    val username: String = "",
    val authUsername: String? = null, // Optional digest auth ID (falls back to username when blank/null)
    val password: String = "",
    val domain: String = "",
    val proxy: String = "",          // Optional outbound proxy
    val port: Int? = null,
    val transport: Transport = Transport.UDP,
    val isEnabled: Boolean = true,
    val isDefault: Boolean = false,
    val regStatus: RegStatus = RegStatus.UNREGISTERED,
    val regStatusText: String = "",
    // Audio quality settings
    val codec: PreferredCodec? = null,                 // Preferred (priority) codec
    val enabledCodecs: Set<PreferredCodec> = DEFAULT_ENABLED_CODECS, // codecs offered in SDP
    // EC and NS are OFF by default: on some devices these SIP-side effects keep
    // the microphone muted/silent. The device's own (automatic) audio processing
    // still applies. AGC stays ON (gain is safe and usually needed).
    val ecEnabled: Boolean = false,  // Echo cancellation
    val nsEnabled: Boolean = false,  // Noise suppression
    val agcEnabled: Boolean = true,  // Auto gain control
    val ringtoneUri: String? = null,
) {
    val displayName: String get() = label.ifBlank { "$username@$domain" }
}

enum class Transport { UDP, TCP, TLS }

/**
 * TURN relay transport selection. Used by the global NAT traversal settings
 * (Settings → Network) — TURN credentials are user-supplied per device and
 * applied to ALL accounts, not baked into the app.
 */
enum class TurnTransport { UDP, TCP, TLS }

enum class PreferredCodec {
    G722,
    G711A,
    G711U,
    G729,
    Speex,
    GSM,
    ILBC,
}

val DEFAULT_ENABLED_CODECS: Set<PreferredCodec> = setOf(
    PreferredCodec.G722,
    PreferredCodec.G711A,
    PreferredCodec.G711U,
    PreferredCodec.G729,
    PreferredCodec.GSM,
)

val UNIVERSAL_FALLBACK_CODECS: Set<PreferredCodec> = setOf(
    PreferredCodec.G711A,
    PreferredCodec.G711U,
    PreferredCodec.G729,
)

enum class CodecProfile(
    val title: String,
    val subtitle: String,
    val preferred: PreferredCodec?,
    val enabled: Set<PreferredCodec>
) {
    AUTO_BALANCED(
        title = "Auto (Balanced)",
        subtitle = "HD G.722 first with PCMA, PCMU, G.729 & GSM fallbacks",
        preferred = null,
        enabled = setOf(
            PreferredCodec.G722,
            PreferredCodec.G711A,
            PreferredCodec.G711U,
            PreferredCodec.G729,
            PreferredCodec.GSM,
        )
    ),
    HD_VOICE(
        title = "HD Voice First",
        subtitle = "Prioritize G.722 & Speex 16kHz while keeping G.711/G.729 safe fallbacks",
        preferred = PreferredCodec.G722,
        enabled = setOf(
            PreferredCodec.G722,
            PreferredCodec.Speex,
            PreferredCodec.G711A,
            PreferredCodec.G711U,
            PreferredCodec.G729,
        )
    ),
    BD_LOW_DATA(
        title = "BD / Low Data",
        subtitle = "G.729 (8 kbps) first for mobile data & BD IPTSP trunks",
        preferred = PreferredCodec.G729,
        enabled = setOf(
            PreferredCodec.G729,
            PreferredCodec.G711A,
            PreferredCodec.G711U,
            PreferredCodec.ILBC,
            PreferredCodec.GSM,
        )
    ),
    MAX_COMPATIBILITY(
        title = "Max Compatibility",
        subtitle = "G.711 A-Law (PCMA) first for legacy PBXs & gateways",
        preferred = PreferredCodec.G711A,
        enabled = setOf(
            PreferredCodec.G711A,
            PreferredCodec.G711U,
            PreferredCodec.G729,
            PreferredCodec.GSM,
        )
    );

    companion object {
        fun matching(account: SipAccount): CodecProfile? = entries.firstOrNull { profile ->
            account.codec == profile.preferred && account.enabledCodecs == profile.enabled
        }
    }
}

fun SipAccount.withSanitizedCodecs(): SipAccount {
    val cleanCodecs = (enabledCodecs as Iterable<PreferredCodec?>)
        .filterNotNull()
        .toSet()
        .ifEmpty { DEFAULT_ENABLED_CODECS }
    val cleanPreferred = codec?.takeIf { it in cleanCodecs }
    return copy(codec = cleanPreferred, enabledCodecs = cleanCodecs)
}

enum class RegStatus {
    UNREGISTERED,
    REGISTERING,
    REGISTERED,
    ERROR
}

data class RegistrationEvent(
    val accountId: String,
    val status: RegStatus,
    val statusCode: Int,
    val reason: String = "",
    val regLastErr: Int = 0
)

enum class CallTransport { SIP, SIM }

data class CallSession(
    val callId: Int = -1,
    val accountId: String = "",
    val remoteUri: String = "",
    val remoteDisplayName: String = "",
    val direction: CallDirection = CallDirection.OUTGOING,
    val state: CallState = CallState.IDLE,
    val durationSeconds: Long = 0L,
    val isMuted: Boolean = false,
    val isSpeaker: Boolean = false,
    val isOnHold: Boolean = false,
    val isRecording: Boolean = false,
    val isRecordingPending: Boolean = false,
    val rxVolume: Float = com.ipdial.service.SipAudioController.DEFAULT_RX_VOLUME,
    val negotiatedCodec: String? = null,
    val disconnectCode: Int? = null,
    val disconnectReason: String? = null,
    val callLogId: String = UUID.randomUUID().toString(),
    val startedAtMs: Long = System.currentTimeMillis(),
    val transport: CallTransport = CallTransport.SIP,
    val lineLabel: String = "",
    val isHdAudio: Boolean = false,
)

enum class CallDirection { INCOMING, OUTGOING }

/**
 * Persisted call-log entry written at the end of every completed/missed call.
 */
data class CallLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val accountId: String = "",
    val remoteUri: String = "",
    val remoteDisplayName: String = "",
    val direction: CallDirection = CallDirection.OUTGOING,
    val missed: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis(),
    val durationSeconds: Long = 0L,
    val disconnectCode: Int? = null,
    val disconnectReason: String? = null,
    val transport: CallTransport = CallTransport.SIP,
    val lineLabel: String = "",
    val isHdAudio: Boolean = false,
)

enum class CallState {
    IDLE,
    CALLING,
    INCOMING,
    EARLY,
    CONNECTING,
    CONFIRMED,  // Active call
    DISCONNECTED,
}

enum class KeypadDesign { Grid, Rounded, Ring, OneHandLeft, OneHandRight }

enum class IncomingCallMode { Slider, Buttons }

enum class ThemeMode { System, Light, Dark, Dynamic, GlassAuto, Obsidian, Quartz }

data class CodecInfo(
    val id: String,
    val name: String,
    val priority: Short,
    val isAvailable: Boolean,
    val quality: CodecQuality,
    val clockRate: Int,
    val channelCount: Int,
    val frameLength: Int,
    val bandwidthKbps: Int = 0,
    val estimatedMOS: Float = 0f,
)

enum class CodecQuality(val label: String, val level: Int) {
   Excellent("Excellent", 5),
    Good("Good", 4),
    Fair("Fair", 3),
    Low("Low", 2),
    Minimal("Minimal", 1),
}

enum class AudioDeviceMode { EARPIECE, SPEAKER, BLUETOOTH }

// ── Server Inspector Models ─────────────────────────────────────────

/** Overall result state for each inspection step. */
enum class InspectStatus { IDLE, RUNNING, PASS, WARN, FAIL }

/** DNS resolution result for a SIP host. */
data class DnsResult(
    val status: InspectStatus = InspectStatus.IDLE,
    val host: String = "",
    val resolvedIp: String? = null,
    val latencyMs: Long = 0,
    val error: String? = null,
)

/** SIP REGISTER probe result. */
data class RegisterResult(
    val status: InspectStatus = InspectStatus.IDLE,
    val statusCode: Int = 0,
    val statusText: String = "",
    val latencyMs: Long = 0,
    val transport: String = "",
    val error: String? = null,
)

/** Call quality snapshot sampled during a live test call. */
data class CallQualitySnapshot(
    val status: InspectStatus = InspectStatus.IDLE,
    val negotiatedCodec: String = "",
    val clockRateHz: Int = 0,
    val callDurationSec: Long = 0,
    /** Human-readable quality summary derived from codec + call behaviour. */
    val qualitySummary: String = "",
    val error: String? = null,
)

/** DTMF delivery probe result. */
data class DtmfResult(
    val status: InspectStatus = InspectStatus.IDLE,
    /** The method used to deliver the digit (RFC2833, SIP-INFO, or BUFFERED). */
    val method: String = "",
    /** The digit that was sent. */
    val digit: Char = ' ',
    /** true when PJSIP accepted the send without throwing. */
    val accepted: Boolean = false,
    val error: String? = null,
)

/** Aggregate output of a full server inspection run. */
data class ServerInspection(
    val host: String = "",
    val dns: DnsResult = DnsResult(),
    val register: RegisterResult = RegisterResult(),
    val callQuality: CallQualitySnapshot = CallQualitySnapshot(),
    val dtmf: DtmfResult = DtmfResult(),
    val startedAtMs: Long = 0L,
    val finishedAtMs: Long = 0L,
)

// ── Speed Dial & Call Blocking Models ───────────────────────────────

data class SpeedDialEntry(
    val digit: Int,
    val label: String,
    val number: String,
)

data class BlockedNumber(
    val id: String = UUID.randomUUID().toString(),
    val number: String,
    val label: String = "",
    val isPrefix: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
)

object CallBlockMatcher {

    fun normalizeNumber(raw: String): String {
        val trimmed = raw.trim()
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        if (digits.isEmpty()) return trimmed.lowercase()
        return if (hasPlus) "+$digits" else digits
    }

    fun digitsOnly(raw: String): String = raw.filter { it.isDigit() }

    private fun isUnknownCaller(rawNumber: String, displayName: String): Boolean {
        val candidate = rawNumber.trim().lowercase()
        val nameCandidate = displayName.trim().lowercase()
        val unknownTokens = setOf("", "anonymous", "unknown", "private", "restricted", "unavailable", "withheld")
        val digits = digitsOnly(rawNumber)
        if (digits.isEmpty() && (candidate in unknownTokens || nameCandidate in unknownTokens)) {
            return true
        }
        return candidate in unknownTokens
    }

    fun matchesEntry(rawNumber: String, entry: BlockedNumber): Boolean {
        val targetDigits = digitsOnly(rawNumber)
        val patternDigits = digitsOnly(entry.number)
        if (patternDigits.isEmpty()) {
            val cleanRaw = rawNumber.trim().lowercase()
            val cleanPat = entry.number.trim().lowercase()
            if (cleanPat.isEmpty()) return false
            return if (entry.isPrefix) cleanRaw.startsWith(cleanPat) else cleanRaw == cleanPat
        }
        if (targetDigits.isEmpty()) return false
        if (entry.isPrefix) {
            if (targetDigits.startsWith(patternDigits)) return true
            // Handle BD / international prefix variations like +88017 vs 017
            val strippedTarget = if (targetDigits.startsWith("880") && targetDigits.length > 3) {
                val rest = targetDigits.removePrefix("880")
                if (rest.startsWith("0")) rest else "0$rest"
            } else targetDigits
            val strippedPattern = if (patternDigits.startsWith("880") && patternDigits.length > 3) {
                val rest = patternDigits.removePrefix("880")
                if (rest.startsWith("0")) rest else "0$rest"
            } else patternDigits
            return strippedTarget.startsWith(strippedPattern)
        } else {
            if (targetDigits == patternDigits) return true
            if (targetDigits.length >= 10 && patternDigits.length >= 10) {
                return targetDigits.takeLast(10) == patternDigits.takeLast(10)
            }
            return false
        }
    }

    fun findMatchingRule(
        rawNumber: String,
        displayName: String = "",
        blockedList: List<BlockedNumber>,
    ): BlockedNumber? {
        if (blockedList.isEmpty()) return null
        return blockedList.firstOrNull { matchesEntry(rawNumber, it) }
            ?: if (rawNumber.isBlank() && displayName.isNotBlank()) {
                blockedList.firstOrNull { matchesEntry(displayName, it) }
            } else null
    }

    fun isBlocked(
        rawNumber: String,
        displayName: String = "",
        blockedList: List<BlockedNumber>,
        blockUnknownCallers: Boolean,
    ): Boolean {
        if (blockUnknownCallers && isUnknownCaller(rawNumber, displayName)) {
            return true
        }
        return findMatchingRule(rawNumber, displayName, blockedList) != null
    }
}

// ── Audio Lab Models ────────────────────────────────────────────────

enum class AudioOutputPreset(val label: String) {
    AUTO("Auto"),
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    MANUAL("Manual")
}

enum class MicProfilePreset(
    val label: String,
    val subtitle: String,
    val gainDb: Int
) {
    AUTO("Auto (Recommended)", "Balanced loudness boost, auto gain and echo cancel", 0),
    BOOSTED("Loud & Clear", "Extra +4 dB voice boost for noisy rooms or quiet mics", 4),
    NATURAL("Natural", "Gentle pickup with minimal processing (-2 dB)", -2),
    MANUAL("Manual", "Custom microphone dB gain and processing toggles", 0)
}

enum class AudioOutputRoute(val label: String) {
    EARPIECE("Earpiece"),
    SPEAKER("Loudspeaker"),
    BLUETOOTH("Bluetooth"),
    HEADPHONES("Headphones")
}

data class AudioLabSettings(
    val micPreset: MicProfilePreset = MicProfilePreset.AUTO,
    val micGainDb: Int = 0,
    val outputPreset: AudioOutputPreset = AudioOutputPreset.AUTO,
    val earpieceDb: Int = 2,
    val speakerDb: Int = 5,
    val bluetoothDb: Int = 2,
    val headphonesDb: Int = 2,
) {
    fun dbForRoute(route: AudioOutputRoute): Int = when (route) {
        AudioOutputRoute.EARPIECE -> earpieceDb
        AudioOutputRoute.SPEAKER -> speakerDb
        AudioOutputRoute.BLUETOOTH -> bluetoothDb
        AudioOutputRoute.HEADPHONES -> headphonesDb
    }
}

object AudioLabMath {
    const val MIN_OUTPUT_DB = -6
    const val MAX_OUTPUT_DB = 12
    const val MIN_MIC_DB = -6
    const val MAX_MIC_DB = 10

    fun presetValues(preset: AudioOutputPreset): Map<AudioOutputRoute, Int> = when (preset) {
        AudioOutputPreset.AUTO -> mapOf(
            AudioOutputRoute.EARPIECE to 2,
            AudioOutputRoute.SPEAKER to 5,
            AudioOutputRoute.BLUETOOTH to 2,
            AudioOutputRoute.HEADPHONES to 2,
        )
        AudioOutputPreset.LOW -> mapOf(
            AudioOutputRoute.EARPIECE to 0,
            AudioOutputRoute.SPEAKER to 1,
            AudioOutputRoute.BLUETOOTH to 0,
            AudioOutputRoute.HEADPHONES to 0,
        )
        AudioOutputPreset.MEDIUM -> mapOf(
            AudioOutputRoute.EARPIECE to 2,
            AudioOutputRoute.SPEAKER to 4,
            AudioOutputRoute.BLUETOOTH to 2,
            AudioOutputRoute.HEADPHONES to 2,
        )
        AudioOutputPreset.HIGH -> mapOf(
            AudioOutputRoute.EARPIECE to 4,
            AudioOutputRoute.SPEAKER to 8,
            AudioOutputRoute.BLUETOOTH to 3,
            AudioOutputRoute.HEADPHONES to 4,
        )
        AudioOutputPreset.MANUAL -> presetValues(AudioOutputPreset.AUTO)
    }

    fun applyOutputPreset(current: AudioLabSettings, preset: AudioOutputPreset): AudioLabSettings {
        if (preset == AudioOutputPreset.MANUAL) {
            return current.copy(outputPreset = AudioOutputPreset.MANUAL)
        }
        val values = presetValues(preset)
        return current.copy(
            outputPreset = preset,
            earpieceDb = values.getValue(AudioOutputRoute.EARPIECE),
            speakerDb = values.getValue(AudioOutputRoute.SPEAKER),
            bluetoothDb = values.getValue(AudioOutputRoute.BLUETOOTH),
            headphonesDb = values.getValue(AudioOutputRoute.HEADPHONES),
        )
    }

    fun updateRouteDb(
        current: AudioLabSettings,
        route: AudioOutputRoute,
        deltaDb: Int
    ): AudioLabSettings {
        val nextValue = (current.dbForRoute(route) + deltaDb).coerceIn(MIN_OUTPUT_DB, MAX_OUTPUT_DB)
        return when (route) {
            AudioOutputRoute.EARPIECE -> current.copy(outputPreset = AudioOutputPreset.MANUAL, earpieceDb = nextValue)
            AudioOutputRoute.SPEAKER -> current.copy(outputPreset = AudioOutputPreset.MANUAL, speakerDb = nextValue)
            AudioOutputRoute.BLUETOOTH -> current.copy(outputPreset = AudioOutputPreset.MANUAL, bluetoothDb = nextValue)
            AudioOutputRoute.HEADPHONES -> current.copy(outputPreset = AudioOutputPreset.MANUAL, headphonesDb = nextValue)
        }
    }

    fun resetRouteToAuto(current: AudioLabSettings, route: AudioOutputRoute): AudioLabSettings {
        val autoValues = presetValues(AudioOutputPreset.AUTO)
        val updated = when (route) {
            AudioOutputRoute.EARPIECE -> current.copy(earpieceDb = autoValues.getValue(AudioOutputRoute.EARPIECE))
            AudioOutputRoute.SPEAKER -> current.copy(speakerDb = autoValues.getValue(AudioOutputRoute.SPEAKER))
            AudioOutputRoute.BLUETOOTH -> current.copy(bluetoothDb = autoValues.getValue(AudioOutputRoute.BLUETOOTH))
            AudioOutputRoute.HEADPHONES -> current.copy(headphonesDb = autoValues.getValue(AudioOutputRoute.HEADPHONES))
        }
        val matchesAuto = AudioOutputRoute.entries.all { updated.dbForRoute(it) == autoValues.getValue(it) }
        return if (matchesAuto) updated.copy(outputPreset = AudioOutputPreset.AUTO) else updated
    }

    fun applyMicPreset(current: AudioLabSettings, preset: MicProfilePreset): AudioLabSettings {
        val nextDb = if (preset == MicProfilePreset.MANUAL) {
            current.micGainDb.coerceIn(MIN_MIC_DB, MAX_MIC_DB)
        } else {
            preset.gainDb
        }
        return current.copy(micPreset = preset, micGainDb = nextDb)
    }

    fun formatDb(db: Int): String = if (db > 0) "+$db dB" else "$db dB"

    fun dbToLinearMultiplier(db: Int): Float =
        Math.pow(10.0, db / 20.0).toFloat()

    fun effectiveMicGain(baseGain: Float, settings: AudioLabSettings): Float {
        val clampedDb = settings.micGainDb.coerceIn(MIN_MIC_DB, MAX_MIC_DB)
        return (baseGain * dbToLinearMultiplier(clampedDb)).coerceIn(0.25f, 3.0f)
    }

    fun effectiveRxFactor(
        baseRxFactor: Float,
        route: AudioOutputRoute,
        settings: AudioLabSettings
    ): Float {
        val routeDb = settings.dbForRoute(route).coerceIn(MIN_OUTPUT_DB, MAX_OUTPUT_DB)
        // +2 dB is the baseline (1.0x relative to DEFAULT_RX_VOLUME)
        return (baseRxFactor * dbToLinearMultiplier(routeDb - 2)).coerceIn(0.5f, 6.0f)
    }

    fun simRouteDbToStreamIndex(routeDb: Int, minIndex: Int, maxIndex: Int): Int {
        val safeMax = maxIndex.coerceAtLeast(1)
        val safeMin = minIndex.coerceIn(0, safeMax)
        val audibleFloor = if (safeMax >= 2) kotlin.math.max(safeMin, 1) else safeMin
        val clampedDb = routeDb.coerceIn(MIN_OUTPUT_DB, MAX_OUTPUT_DB)
        val targetFraction = (0.50f + clampedDb * 0.045f).coerceIn(0.15f, 1.0f)
        val span = (safeMax - audibleFloor).coerceAtLeast(0)
        return (audibleFloor + kotlin.math.round(span * targetFraction).toInt())
            .coerceIn(audibleFloor, safeMax)
    }

    fun voiceVolumeFractionToStreamIndex(fraction: Float, minIndex: Int, maxIndex: Int): Int {
        val safeMax = maxIndex.coerceAtLeast(1)
        val safeMin = minIndex.coerceIn(0, safeMax)
        val clamped = fraction.coerceIn(0f, 1f)
        val span = (safeMax - safeMin).coerceAtLeast(0)
        return (safeMin + kotlin.math.round(span * clamped).toInt()).coerceIn(safeMin, safeMax)
    }

    fun voiceStreamIndexToFraction(index: Int, minIndex: Int, maxIndex: Int): Float {
        val safeMax = maxIndex.coerceAtLeast(1)
        val safeMin = minIndex.coerceIn(0, safeMax)
        val span = (safeMax - safeMin)
        if (span <= 0) return 1f
        return ((index - safeMin).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }

    fun manualFractionToSipRxFactor(fraction: Float): Float {
        val clamped = fraction.coerceIn(0f, 1f)
        // Keep a quiet audible floor at 0% (0.35f), nominal 4.2f near 65%, and crisp boost up to 6.0f at 100%
        return if (clamped <= 0.65f) {
            0.35f + (clamped / 0.65f) * (4.2f - 0.35f)
        } else {
            4.2f + ((clamped - 0.65f) / 0.35f) * (6.0f - 4.2f)
        }
    }
}

enum class DynamicIslandStyle(val label: String, val subtitle: String) {
    CLASSIC_PILL("Classic Pill", "Matte obsidian capsule with crisp controls"),
    TRANSLUCENT_GLASS("Translucent Glass", "Frosted dark border with soft edge highlight"),
    ACCENT_GLOW("Accent Glow", "Subtle glowing rim matched to your accent color")
}

enum class DynamicIslandSize(
    val label: String,
    val collapsedWidthDp: Int,
    val collapsedHeightDp: Int,
    val expandedWidthDp: Int
) {
    COMPACT("Compact", 204, 38, 296),
    BALANCED("Balanced", 232, 44, 326),
    LARGE("Large", 260, 50, 352)
}

enum class DynamicIslandAccent(val label: String, val colorArgb: Long) {
    EMERALD("Emerald", 0xFF10B981),
    OCEAN("Ocean", 0xFF3B82F6),
    VIOLET("Violet", 0xFF8B5CF6),
    AMBER("Amber", 0xFFF59E0B),
    CRIMSON("Crimson", 0xFFEF4444)
}

enum class DynamicIslandShowWhen(val label: String, val subtitle: String) {
    OUTSIDE_APP("When outside DualCalling", "Appears when you switch to other apps during a call"),
    ALWAYS_ON_CALL("Always during calls", "Shown on top of DualCalling and other apps")
}

data class DynamicIslandSettings(
    val enabled: Boolean = false,
    val style: DynamicIslandStyle = DynamicIslandStyle.CLASSIC_PILL,
    val size: DynamicIslandSize = DynamicIslandSize.BALANCED,
    val accent: DynamicIslandAccent = DynamicIslandAccent.EMERALD,
    val showWhen: DynamicIslandShowWhen = DynamicIslandShowWhen.OUTSIDE_APP,
    val opacity: Float = 0.94f,
    val topMarginDp: Int = 10,
    val offsetXFraction: Float = 0f,
    val offsetYDp: Int = 0,
    val showWaveform: Boolean = true,
    val showTimer: Boolean = true,
    val showLineBadge: Boolean = true,
    val expandOnTap: Boolean = true
)

object DynamicIslandPolicy {
    const val MIN_OPACITY = 0.65f
    const val MAX_OPACITY = 1.0f
    const val MIN_TOP_MARGIN_DP = 0
    const val MAX_TOP_MARGIN_DP = 72
    const val MIN_OFFSET_Y_DP = -40
    const val MAX_OFFSET_Y_DP = 420
    const val MIN_OFFSET_X_FRACTION = -0.35f
    const val MAX_OFFSET_X_FRACTION = 0.35f

    fun sanitize(settings: DynamicIslandSettings): DynamicIslandSettings = settings.copy(
        opacity = settings.opacity.coerceIn(MIN_OPACITY, MAX_OPACITY),
        topMarginDp = settings.topMarginDp.coerceIn(MIN_TOP_MARGIN_DP, MAX_TOP_MARGIN_DP),
        offsetXFraction = settings.offsetXFraction.coerceIn(MIN_OFFSET_X_FRACTION, MAX_OFFSET_X_FRACTION),
        offsetYDp = settings.offsetYDp.coerceIn(MIN_OFFSET_Y_DP, MAX_OFFSET_Y_DP)
    )

    fun isSessionActive(session: CallSession?): Boolean =
        session != null && session.state != CallState.DISCONNECTED && session.state != CallState.IDLE

    fun shouldShowOverlay(
        settings: DynamicIslandSettings,
        hasOverlayPermission: Boolean,
        session: CallSession?,
        isMainActivityForeground: Boolean,
        isCallActivityForeground: Boolean,
        isPreviewActive: Boolean
    ): Boolean {
        if (!hasOverlayPermission) return false
        if (isPreviewActive) return true
        if (!settings.enabled) return false
        if (!isSessionActive(session)) return false
        return when (settings.showWhen) {
            DynamicIslandShowWhen.ALWAYS_ON_CALL -> !isCallActivityForeground
            DynamicIslandShowWhen.OUTSIDE_APP -> !isMainActivityForeground && !isCallActivityForeground
        }
    }

    fun formatDurationMmSs(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val mins = safe / 60L
        val secs = safe % 60L
        return "%02d:%02d".format(mins, secs)
    }
}

// ── Appearance & Language Labs Models ───────────────────────────────

enum class DialPadKeySize(val label: String, val scaleFactor: Float) {
    COMPACT("Compact", 0.88f),
    STANDARD("Standard", 1.0f),
    LARGE("Large", 1.12f)
}

enum class DialPadKeyShape(val label: String) {
    MODEL_DEFAULT("Follow Model"),
    CIRCLE("Circle"),
    SQUIRCLE("Squircle"),
    PILL("Soft Pill")
}

enum class DialPadCallButtonStyle(val label: String) {
    CLASSIC("Classic Pill"),
    WIDE_BAR("Wide Call Bar"),
    COMPACT_CIRCLE("Compact Circle")
}

enum class DialPadPressEffect(val label: String) {
    BOUNCE("Soft Bounce"),
    GLOW("Accent Flash"),
    CRISP("Crisp Ripple")
}

data class DialPadLabSettings(
    val keySize: DialPadKeySize = DialPadKeySize.STANDARD,
    val keyShape: DialPadKeyShape = DialPadKeyShape.MODEL_DEFAULT,
    val callButtonStyle: DialPadCallButtonStyle = DialPadCallButtonStyle.CLASSIC,
    val pressEffect: DialPadPressEffect = DialPadPressEffect.BOUNCE,
    val showSubLetters: Boolean = true,
    val showSpeedDialBadge: Boolean = true,
)

enum class CallingScreenLayout(val label: String, val subtitle: String) {
    CLASSIC("Classic Card", "Centered caller card with 3×2 control dock"),
    MINIMAL("Minimal Air", "Borderless caller focus with compact spacing"),
    IMMERSIVE("Immersive", "Bold full-bleed caller stage with frosted dock")
}

enum class CallingTimerStyle(val label: String) {
    STANDARD("Bold Classic"),
    LIVE_PILL("Live Green Pill"),
    COMPACT_MONO("Tabular Mono")
}

enum class CallingBorderStyle(val label: String) {
    SOFT("Soft Ring"),
    ACCENT_GLOW("Accent Glow"),
    CRISP_OUTLINE("Crisp Border"),
    NONE("Borderless")
}

data class CallingScreenLabSettings(
    val layout: CallingScreenLayout = CallingScreenLayout.CLASSIC,
    val timerStyle: CallingTimerStyle = CallingTimerStyle.STANDARD,
    val borderStyle: CallingBorderStyle = CallingBorderStyle.SOFT,
    val showWaveform: Boolean = true,
    val showHdBadge: Boolean = true,
    val showLineBadge: Boolean = true,
)

enum class UiFontFamily(val label: String, val sampleTag: String) {
    SYSTEM("System Default", "Clean native UI"),
    MODERN_SANS("Modern Sans", "Balanced geometric feel"),
    EDITORIAL_SERIF("Editorial Serif", "Warm classic readability"),
    TECHNICAL_MONO("Tech Mono", "Crisp fixed-width precision")
}

enum class UiCornerStyle(val label: String, val baseCornerDp: Int) {
    COMPACT("Crisp", 8),
    BALANCED("Balanced", 14),
    PILL("Soft Pill", 22)
}

enum class UiNavBarStyle(val label: String, val subtitle: String) {
    FLOATING_PILL("Floating Pill", "Signature floating dock + 3-dot menu"),
    DOCKED_BAR("Docked Bar", "Full-width Material 3 bottom bar"),
    COMPACT_DOCK("Compact Dock", "Minimalist condensed floating bar")
}

enum class AppLanguage(val label: String, val nativeSubtitle: String, val code: String) {
    SYSTEM("System Default", "Follow device language", "sys"),
    ENGLISH("English", "English interface", "en"),
    BENGALI("বাংলা (Bengali)", "বাংলা ইন্টারফেস", "bn")
}

data class UiLabSettings(
    val fontFamily: UiFontFamily = UiFontFamily.SYSTEM,
    val cornerStyle: UiCornerStyle = UiCornerStyle.BALANCED,
    val navBarStyle: UiNavBarStyle = UiNavBarStyle.FLOATING_PILL,
    val showNavLabels: Boolean = false,
    val language: AppLanguage = AppLanguage.SYSTEM,
)

object AppearanceLabPolicy {
    fun clampedKeySize(baseDp: Float, scale: DialPadKeySize, minDp: Float = 40f, maxDp: Float = 92f): Float =
        (baseDp * scale.scaleFactor).coerceIn(minDp, maxDp)

    fun effectiveCornerDp(style: UiCornerStyle, cardOffsetDp: Int = 2): Int =
        (style.baseCornerDp + cardOffsetDp).coerceIn(4, 28)

    fun shouldShowDockedLabels(settings: UiLabSettings): Boolean =
        settings.navBarStyle == UiNavBarStyle.DOCKED_BAR || settings.showNavLabels
}

// ── Call Conference & Multi-Call Models ───────────────────────────────

data class ConferenceParticipant(
    val id: String,
    val callId: Int? = null,
    val displayName: String,
    val number: String,
    val state: CallState = CallState.CONFIRMED,
    val isOnHold: Boolean = false,
    val isMuted: Boolean = false,
    val isPrimary: Boolean = false,
    val isConferenceChild: Boolean = false,
    val canDisconnect: Boolean = true,
    val canSeparate: Boolean = false,
)

data class MultiCallState(
    val participants: List<ConferenceParticipant> = emptyList(),
    val isConference: Boolean = false,
    val canAddCall: Boolean = false,
    val canMergeConference: Boolean = false,
    val canSwapCalls: Boolean = false,
)

object CallConferencePolicy {
    fun buildMultiCallSummary(state: MultiCallState): String {
        val count = state.participants.size
        return when {
            state.isConference && count >= 2 -> "Conference ($count callers)"
            state.isConference -> "Conference call"
            count >= 2 -> "$count calls active • Ready to merge"
            else -> ""
        }
    }

    fun canMergeCalls(participants: List<ConferenceParticipant>, isAlreadyFullConference: Boolean): Boolean {
        if (isAlreadyFullConference && participants.none { it.isOnHold }) return false
        val liveCount = participants.count { it.state == CallState.CONFIRMED }
        return liveCount >= 2 && participants.size >= 2
    }

    fun canSwapTwoCalls(participants: List<ConferenceParticipant>, isConference: Boolean): Boolean {
        if (isConference) return false
        val confirmedOrHeld = participants.filter { it.state == CallState.CONFIRMED }
        return confirmedOrHeld.size >= 2
    }
}
