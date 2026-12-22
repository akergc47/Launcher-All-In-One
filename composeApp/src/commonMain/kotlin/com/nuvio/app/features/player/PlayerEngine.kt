package com.nuvio.app.features.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

interface PlayerEngineController {
    val playbackEngine: AndroidPlaybackEngine? get() = null
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun trySeekTo(positionMs: Long): Boolean {
        seekTo(positionMs)
        return true
    }
    fun seekBy(offsetMs: Long)
    fun retry()
    fun setPlaybackSpeed(speed: Float)
    fun setMuted(muted: Boolean) {}
    /** Adjusts output volume by [deltaFraction] on a 0..1 scale; true when the platform applied it. */
    fun adjustVolumeBy(deltaFraction: Float): Boolean = false
    fun getAudioTracks(): List<AudioTrack>
    fun getSubtitleTracks(): List<SubtitleTrack>
    fun applyAudioLanguagePreferences(languages: List<String>)
    fun selectAudioTrack(index: Int)
    fun selectSubtitleTrack(index: Int)
    fun setSubtitleUri(url: String)
    fun clearExternalSubtitle()
    fun clearExternalSubtitleAndSelect(trackIndex: Int)
    fun applySubtitleStyle(style: SubtitleStyleState, useLibass: Boolean = false) {}
    fun applySubtitlePreferences(
        preferredLanguage: String,
        secondaryPreferredLanguage: String? = null,
        useForcedSubtitles: Boolean,
        autoSelectionApplied: Boolean,
        hasActiveSubtitle: Boolean,
        useCustomSubtitles: Boolean = false,
    ) {}
    fun setSubtitleVisible(visible: Boolean) {}
    fun setSubtitleDelayMs(delayMs: Int) {}
    val supportsAssStyleCustomization: Boolean get() = false
    val rendersAssNatively: Boolean get() = false
    /** Whether [setAudioDelayMs] has an effect; the player hides the audio delay control otherwise. */
    val supportsAudioDelay: Boolean get() = false
    /** Plays the audio [delayMs] later than the video; negative values play it earlier. */
    fun setAudioDelayMs(delayMs: Int) {}
    /** Whether [setAudioAmplificationDb] has an effect; the player hides the amplification control otherwise. */
    val supportsAudioAmplification: Boolean get() = false
    /** Boosts the audio by [db] decibels, from 0 (off) to [AUDIO_AMPLIFICATION_MAX_DB]. */
    fun setAudioAmplificationDb(db: Int) {}
    /** Whether the audio playing now goes through a downmix whose center level [setCenterMixLevelDb] changes. */
    fun isCenterMixActive(): Boolean = false
    /** Center channel level in the downmix, from [CENTER_MIX_LEVEL_MIN_DB] to [CENTER_MIX_LEVEL_MAX_DB]. */
    fun setCenterMixLevelDb(db: Int) {}
    /** Whether [setNightMode] has an effect; the player hides the night mode control otherwise. */
    val supportsNightMode: Boolean get() = false
    /** Lifts dialogue and quiet sounds by the [mode]'s level; [NightMode.OFF] leaves the audio as mixed. */
    fun setNightMode(mode: NightMode) {}
    fun configureIosVideoOutput(settings: PlayerSettingsUiState) {}
    fun updateNowPlayingMetadata(info: PlayerNowPlayingInfo) {}
    fun clearNowPlayingInfo() {}

    /** Optional barrier for platforms that must release native resources before their route is removed. */
    fun releaseBeforeNavigation(
        onReleased: () -> Unit,
        onReleaseFailed: (String) -> Unit = {},
    ) {
        onReleased()
    }

    suspend fun getMediaInfo(): PlayerMediaInfo = PlayerMediaInfo()
    /** The loaded file's chapters, unsorted; empty when the engine cannot read them. */
    suspend fun getChapters(): List<PlayerChapter> = emptyList()
}

enum class PlayerControlsAction {
    ToggleChrome,
    RevealLockedOverlay,
    Back,
    TogglePlayback,
    KeyboardTogglePlayback,
    SeekBack,
    KeyboardSeekBack,
    SeekForward,
    KeyboardSeekForward,
    KeyboardVolumeDown,
    KeyboardVolumeUp,
    PictureInPicture,
    ResizeMode,
    Speed,
    Subtitles,
    Audio,
    Sources,
    Episodes,
    OpenExternalPlayer,
    LockToggle,
    VideoSettings,
    DoubleTapSeekBack,
    DoubleTapSeekForward,
}

data class PlayerControlSubtitleFont(
    val id: String,
    val label: String,
)

data class PlayerControlChapter(
    val startMs: Long,
    val title: String,
)

data class PlayerControlInfoItem(
    val label: String,
    val value: String,
)

data class PlayerControlInfoSection(
    val title: String,
    val logo: String? = null,
    val name: String? = null,
    val subtitle: String? = null,
    val description: String? = null,
    val items: List<PlayerControlInfoItem> = emptyList(),
)

data class PlayerControlsState(
    val pipPlaceholderTitle: String = "",
    val pipRestoreLabel: String = "",
    val pipWindowTitle: String = "",
    val skipSegments: List<PlayerControlSegment> = emptyList(),
    val title: String = "",
    val episodeText: String = "",
    val streamTitle: String = "",
    val providerName: String = "",
    val pauseOverlayEnabled: Boolean = true,
    val pauseOverlayLogo: String? = null,
    val pauseOverlayEpisodeInfo: String = "",
    val pauseOverlayEpisodeTitle: String = "",
    val pauseOverlayDescription: String = "",
    val playbackSpeedLabel: String = "1x",
    val holdToSpeedEnabled: Boolean = true,
    val holdToSpeedValue: Float? = 2f,
    val volumeLevel: Float? = null,
    val playbackErrorMessage: String = "",
    val p2pConsentBody: String = "",
    val subtitleFonts: List<PlayerControlSubtitleFont> = emptyList(),
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val controlsVisible: Boolean = true,
    val parentalWarnings: List<ParentalWarning> = emptyList(),
    val showParentalGuide: Boolean = false,
    val showOpeningOverlay: Boolean = false,
    val openingArtwork: String? = null,
    val openingLogo: String? = null,
    val openingTitle: String = "",
    val openingMessage: String? = null,
    val openingProgress: Float? = null,
    val skipPromptVisible: Boolean = false,
    val skipPromptLabel: String = "Skip",
    val skipPromptStartMs: Long = 0L,
    val skipPromptEndMs: Long = 0L,
    val skipPromptDismissed: Boolean = false,
    val nextEpisodeVisible: Boolean = false,
    val nextEpisodeHeaderLabel: String = "Next episode",
    val nextEpisodeTitle: String = "",
    val nextEpisodeThumbnail: String = "",
    val nextEpisodeThumbnailBlurred: Boolean = false,
    val nextEpisodeStatus: String = "",
    val nextEpisodePlayable: Boolean = false,
    val nextEpisodeExitLabel: String = "",
    val showSources: Boolean = false,
    val showEpisodes: Boolean = false,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val sourceIsLoading: Boolean = false,
    val sourceFilters: List<PlayerControlFilterItem> = emptyList(),
    val sourceItems: List<PlayerControlSourceItem> = emptyList(),
    val episodeItems: List<PlayerControlEpisodeItem> = emptyList(),
    val episodeSeasons: List<PlayerControlSeasonItem> = emptyList(),
    val episodeStreamsVisible: Boolean = false,
    val episodeStreamsIsLoading: Boolean = false,
    val selectedEpisodeLabel: String = "",
    val episodeStreamFilters: List<PlayerControlFilterItem> = emptyList(),
    val episodeStreamItems: List<PlayerControlSourceItem> = emptyList(),
    val blurUnwatchedEpisodes: Boolean = false,
    val showP2pConsent: Boolean = false,
    val subtitleLanguageItems: List<PlayerControlSubtitleLanguageItem> = emptyList(),
    val subtitleOptionItems: List<PlayerControlSubtitleOptionItem> = emptyList(),
    val selectedSubtitleLanguageKey: String = "__off__",
    val selectedSubtitleOptionId: String = "",
    val isLoadingAddonSubtitles: Boolean = false,
    val showCustomSubtitleStyleToggle: Boolean = false,
    val customSubtitleStylingEnabled: Boolean = false,
    val subtitleStyle: SubtitleStyleState = SubtitleStyleState.DEFAULT,
    val subtitleDelayMs: Int = 0,
    val hasSelectedAddonSubtitle: Boolean = false,
    val subtitleAutoSyncCapturedPositionMs: Long = -1L,
    val subtitleAutoSyncCues: List<PlayerControlSubtitleCueItem> = emptyList(),
    val subtitleAutoSyncIsLoading: Boolean = false,
    val subtitleAutoSyncErrorMessage: String = "",
    val closeModalsToken: Long = 0L,
    val notificationMessage: String = "",
    val notificationToken: Long = 0L,
    val chapters: List<PlayerControlChapter> = emptyList(),
    val chapterTitleEnabled: Boolean = true,
    val subtitleSyncState: String = "",
)

data class PlayerControlFilterItem(
    val id: String = "",
    val label: String = "",
    val isSelected: Boolean = false,
    val isLoading: Boolean = false,
    val hasError: Boolean = false,
)

data class PlayerControlSeasonItem(
    val season: Int = 0,
    val label: String = "",
    val isSelected: Boolean = false,
)

data class PlayerControlSourceBadgeItem(
    val name: String = "",
    val imageURL: String = "",
    val tagColor: String = "",
    val tagStyle: String = "",
    val borderColor: String = "",
)

data class PlayerControlSourceItem(
    val index: Int = 0,
    val filterId: String = "",
    val label: String = "",
    val subtitle: String = "",
    val addonName: String = "",
    val addonLogo: String = "",
    val showAddonLogo: Boolean = false,
    val isCurrent: Boolean = false,
    val isEnabled: Boolean = true,
    val badges: List<PlayerControlSourceBadgeItem> = emptyList(),
    val formattedSize: String = "",
    val badgePlacement: String = "BOTTOM",
)

data class PlayerControlEpisodeItem(
    val index: Int = 0,
    val id: String = "",
    val title: String = "",
    val code: String = "",
    val overview: String = "",
    val thumbnail: String = "",
    val released: String = "",
    val season: Int = 0,
    val episode: Int = 0,
    val isCurrent: Boolean = false,
    val isWatched: Boolean = false,
)

data class PlayerControlSubtitleLanguageItem(
    val key: String = "",
    val label: String = "",
    val count: Int = 0,
    val isSelected: Boolean = false,
)

data class PlayerControlSubtitleOptionItem(
    val id: String = "",
    val languageKey: String = "",
    val kind: String = "",
    val index: Int = 0,
    val sourceLabel: String = "",
    val title: String = "",
    val metadata: String = "",
    val formatBadge: String = "",
    val isSelected: Boolean = false,
    val isAutoSynced: Boolean = false,
    /** AIO: the add-on subtitle's address (for the secondary subtitle). */
    val url: String = "",
)

/** AIO: a stretch of the timeline (opening, recap, credits) drawn in its own color. */
data class PlayerControlSegment(
    val startMs: Long,
    val endMs: Long,
    val type: String,
)

data class PlayerControlSubtitleCueItem(
    val index: Int = 0,
    val timeMs: Long = 0L,
    val timeLabel: String = "",
    val text: String = "",
)

internal fun sanitizePlaybackHeaders(headers: Map<String, String>?): Map<String, String> {
    val rawHeaders = headers ?: return emptyMap()
    if (rawHeaders.isEmpty()) return emptyMap()

    val sanitized = LinkedHashMap<String, String>(rawHeaders.size)
    rawHeaders.forEach { (rawKey, rawValue) ->
        val key = rawKey.trim()
        val value = rawValue.trim()
        if (key.isEmpty() || value.isEmpty()) return@forEach
        if (key.equals("Range", ignoreCase = true)) return@forEach
        sanitized[key] = value
    }
    return sanitized
}

internal fun sanitizePlaybackResponseHeaders(headers: Map<String, String>?): Map<String, String> {
    val rawHeaders = headers ?: return emptyMap()
    if (rawHeaders.isEmpty()) return emptyMap()

    val sanitized = LinkedHashMap<String, String>(rawHeaders.size)
    rawHeaders.forEach { (rawKey, rawValue) ->
        val key = rawKey.trim()
        val value = rawValue.trim()
        if (key.isEmpty() || value.isEmpty()) return@forEach
        sanitized[key] = value
    }
    return sanitized
}

@Composable
expect fun PlatformPlayerSurface(
    sourceUrl: String,
    sourceAudioUrl: String? = null,
    sourceHeaders: Map<String, String> = emptyMap(),
    sourceResponseHeaders: Map<String, String> = emptyMap(),
    // ClearKey DRM pairs (`kid:key,kid:key`, hex) of the stream, or null.
    clearKeys: String? = null,
    externalSubtitles: List<com.nuvio.app.features.streams.StreamSubtitle> = emptyList(),
    streamType: String? = null,
    useYoutubeChunkedPlayback: Boolean = false,
    modifier: Modifier = Modifier,
    playWhenReady: Boolean = true,
    initialPositionMs: Long? = null,
    initialPositionRequestKey: String? = null,
    resizeMode: PlayerResizeMode = PlayerResizeMode.Fit,
    playbackEngine: AndroidPlaybackEngine? = null,
    useNativeController: Boolean = false,
    playerControlsState: PlayerControlsState = PlayerControlsState(),
    onPlayerControlsAction: (PlayerControlsAction) -> Boolean = { false },
    onPlayerControlsEvent: (String, Double) -> Boolean = { _, _ -> false },
    onPlayerControlsScrubChange: (Long) -> Boolean = { false },
    onPlayerControlsScrubFinished: (Long) -> Boolean = { false },
    onInitialPositionHandled: (key: String, handled: Boolean) -> Unit = { _, _ -> },
    onControllerReady: (PlayerEngineController) -> Unit,
    onSnapshot: (PlayerPlaybackSnapshot) -> Unit,
    onError: (String?) -> Unit,
    sourceAvailable: Boolean = true,
)
