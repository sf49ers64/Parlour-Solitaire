package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import androidx.annotation.RawRes
import com.example.R
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.*

enum class ParlorSfx {
    CARD_SHUFFLE,
    CARD_DEAL,
    CARD_SNAP,
    CARD_FLIP,
    BOOK_OR_TRICK,
    WILD_OR_BONUS,
    HINT_CHIME,
    UNDO_TAP,
    VICTORY_FANFARE,
    DEFEAT_CADENCE,
    DRAW_CADENCE
}

enum class ParlorMusicScene {
    MAIN_MENU,
    GAMEPLAY
}

enum class ParlorMusicTrack(
    val id: String,
    val displayName: String,
    val subtitle: String,
    @RawRes val rawResId: Int,
    val isMenuOnly: Boolean = false
) {
    GRAND_OVERTURE(
        id = "overture",
        displayName = "Grand Parlour Overture",
        subtitle = "Welcoming chamber theme for the Parlour Hall",
        rawResId = R.raw.music_menu_grand_overture,
        isMenuOnly = true
    ),
    EVENING_WALTZ(
        id = "waltz",
        displayName = "Evening Waltz",
        subtitle = "Warm felt-piano chamber 3/4",
        rawResId = R.raw.music_game_01_evening_waltz
    ),
    FIRESIDE_PARLOR(
        id = "parlor",
        displayName = "Fireside Ragtime",
        subtitle = "Breezy vintage Hoyle parlour stride",
        rawResId = R.raw.music_game_02_fireside_ragtime
    ),
    VELVET_NOCTURNE(
        id = "nocturne",
        displayName = "Velvet Nocturne",
        subtitle = "Mellow late-night Rhodes jazz lounge",
        rawResId = R.raw.music_game_03_velvet_nocturne
    ),
    EMERALD_BOSSA(
        id = "bossa",
        displayName = "Emerald Bossa",
        subtitle = "Sunlit nylon-guitar & vibraphone groove",
        rawResId = R.raw.music_game_04_emerald_bossa
    ),
    CANDLELIGHT_MINUET(
        id = "minuet",
        displayName = "Candlelight Minuet",
        subtitle = "Delicate 3/4 baroque parlour minuet",
        rawResId = R.raw.music_game_05_candlelight_minuet
    ),
    BRASS_LAMP_SWING(
        id = "swing",
        displayName = "Brass Lamp Swing",
        subtitle = "Upbeat vintage club vibraphone swing",
        rawResId = R.raw.music_game_06_brass_lamp_swing
    );

    companion object {
        val gameplayTracks: List<ParlorMusicTrack> = entries.filterNot { it.isMenuOnly }

        fun fromId(id: String): ParlorMusicTrack =
            gameplayTracks.find { it.id == id } ?: EVENING_WALTZ
    }
}

/**
 * Audio engine for Parlour - Solitaire:
 * - Plays the dedicated non-randomized Grand Parlour Overture on the Main Menu.
 * - Plays a 6-track randomized shuffle-bag soundtrack (or a user-pinned track) during gameplay
 *   from bundled stereo OGG Vorbis assets in res/raw/.
 * - Synthesizes crisp tactile cardstock SFX (shuffles, deals, flips, snaps, chimes) via AudioTrack.
 */
class ParlorSoundEngine(context: Context) {
    private val appContext = context.applicationContext
    private val sampleRate = 22050
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Sound effects sleep while they play, so they run on the IO pool instead of the small
    // Default pool that hint calculations use. At most a few play at once so rapid taps can't
    // exhaust the system's AudioTrack slots.
    private val sfxSlots = kotlinx.coroutines.sync.Semaphore(6)

    // MediaPlayer.prepare() reads from disk; keep it off the main thread, one job at a time and in order.
    @OptIn(ExperimentalCoroutinesApi::class)
    private val musicDispatcher = Dispatchers.IO.limitedParallelism(1)

    private fun music(block: () -> Unit) {
        engineScope.launch(musicDispatcher) { block() }
    }

    @Volatile
    private var sfxEnabled: Boolean = true
    @Volatile
    private var musicEnabled: Boolean = true
    @Volatile
    private var musicVolume: Float = 0.45f
    @Volatile
    private var shuffleEnabled: Boolean = true
    @Volatile
    private var pinnedGameplayTrack: ParlorMusicTrack = ParlorMusicTrack.EVENING_WALTZ
    @Volatile
    private var currentScene: ParlorMusicScene = ParlorMusicScene.MAIN_MENU
    @Volatile
    private var appInForeground: Boolean = true

    private val _nowPlayingTrack = MutableStateFlow(ParlorMusicTrack.GRAND_OVERTURE)
    val nowPlayingTrack: StateFlow<ParlorMusicTrack> = _nowPlayingTrack.asStateFlow()

    private val shuffleQueue = ArrayDeque<ParlorMusicTrack>()
    private var lastGameplayTrack: ParlorMusicTrack? = null
    private var activeTrack: ParlorMusicTrack? = null
    private var mediaPlayer: MediaPlayer? = null
    private val sfxCache = HashMap<ParlorSfx, ShortArray>()
    private val lock = Any()

    init {
        engineScope.launch {
            ParlorSfx.entries.forEach { sfx ->
                synchronized(sfxCache) {
                    if (!sfxCache.containsKey(sfx)) {
                        sfxCache[sfx] = synthesizeSfx(sfx)
                    }
                }
            }
        }
    }

    fun updateSettings(
        sfxEnabled: Boolean,
        musicEnabled: Boolean,
        shuffleEnabled: Boolean,
        pinnedTrack: ParlorMusicTrack,
        volume: Float
    ) {
        val safePinned = if (pinnedTrack.isMenuOnly) ParlorMusicTrack.EVENING_WALTZ else pinnedTrack
        val musicToggled = this.musicEnabled != musicEnabled
        val shuffleChanged = this.shuffleEnabled != shuffleEnabled
        val pinnedChanged = this.pinnedGameplayTrack != safePinned

        this.sfxEnabled = sfxEnabled
        this.musicEnabled = musicEnabled
        this.shuffleEnabled = shuffleEnabled
        this.pinnedGameplayTrack = safePinned
        this.musicVolume = volume.coerceIn(0f, 1f)

        music { applySettingsChange(musicToggled, shuffleChanged, pinnedChanged) }
    }

    private fun applySettingsChange(musicToggled: Boolean, shuffleChanged: Boolean, pinnedChanged: Boolean) {
        synchronized(lock) {
            runCatching { mediaPlayer?.setVolume(this.musicVolume, this.musicVolume) }
        }

        if (!musicEnabled || !appInForeground) {
            stopMusicInternal()
            return
        }

        val needsTrackSwitch = when (currentScene) {
            ParlorMusicScene.MAIN_MENU -> musicToggled || mediaPlayer == null || activeTrack != ParlorMusicTrack.GRAND_OVERTURE
            ParlorMusicScene.GAMEPLAY -> {
                musicToggled ||
                    mediaPlayer == null ||
                    (shuffleChanged && !shuffleEnabled) ||
                    (!shuffleEnabled && pinnedChanged) ||
                    (shuffleChanged && shuffleEnabled && activeTrack == null)
            }
        }

        if (needsTrackSwitch) {
            startMusicForCurrentScene(forceNextShuffle = false)
        } else if (currentScene == ParlorMusicScene.GAMEPLAY && shuffleChanged) {
            // Toggling shuffle back on while already playing a gameplay song: keep playing smoothly
            // and let completion advance into the randomized queue instead of cutting off mid-phrase.
            synchronized(lock) {
                runCatching { mediaPlayer?.isLooping = !shuffleEnabled }
            }
        }
    }

    fun setScene(scene: ParlorMusicScene, pickFreshGameplayTrack: Boolean = false) {
        val sceneChanged = currentScene != scene
        currentScene = scene
        if (!musicEnabled || !appInForeground) return

        if (sceneChanged || (scene == ParlorMusicScene.GAMEPLAY && pickFreshGameplayTrack && shuffleEnabled)) {
            music { startMusicForCurrentScene(forceNextShuffle = true) }
        }
    }

    fun skipToNextGameplayTrack() {
        if (currentScene != ParlorMusicScene.GAMEPLAY || !musicEnabled || !appInForeground) return
        music { startMusicForCurrentScene(forceNextShuffle = true) }
    }

    fun onForegroundChanged(inForeground: Boolean) {
        appInForeground = inForeground
        music {
            // Read the latest state: a later pause/resume may already have arrived
            val foreground = appInForeground
            if (foreground && musicEnabled) {
                // Pick up where the song left off if it's still the right one for this screen
                val resumed = synchronized(lock) {
                    val mp = mediaPlayer
                    val wanted = when (currentScene) {
                        ParlorMusicScene.MAIN_MENU -> activeTrack == ParlorMusicTrack.GRAND_OVERTURE
                        ParlorMusicScene.GAMEPLAY -> activeTrack != null && activeTrack != ParlorMusicTrack.GRAND_OVERTURE &&
                            (shuffleEnabled || activeTrack == pinnedGameplayTrack)
                    }
                    if (mp != null && wanted) {
                        runCatching { mp.setVolume(musicVolume, musicVolume); mp.start() }.isSuccess
                    } else false
                }
                if (!resumed) startMusicForCurrentScene(forceNextShuffle = false)
            } else if (!foreground) {
                synchronized(lock) {
                    runCatching { mediaPlayer?.takeIf { it.isPlaying }?.pause() }
                }
            } else {
                stopMusicInternal()
            }
        }
    }

    fun playSfx(sfx: ParlorSfx) {
        if (!sfxEnabled) return
        engineScope.launch(Dispatchers.IO) {
            // Drop the sound rather than queue it late if too many are already playing
            if (!sfxSlots.tryAcquire()) return@launch
            try {
                val pcm = synchronized(sfxCache) {
                    sfxCache.getOrPut(sfx) { synthesizeSfx(sfx) }
                }
                playOneShotPcm(pcm, volume = 0.84f)
            } finally {
                sfxSlots.release()
            }
        }
    }

    fun release() {
        engineScope.cancel()
        stopMusicInternal()
    }

    private fun nextShuffledGameplayTrack(): ParlorMusicTrack {
        synchronized(lock) {
            if (shuffleQueue.isEmpty()) {
                val bag = ParlorMusicTrack.gameplayTracks.shuffled().toMutableList()
                // Never repeat the immediately preceding track across bag boundaries
                if (bag.size > 1 && bag.first() == lastGameplayTrack) {
                    val first = bag.removeAt(0)
                    bag.add(first)
                }
                shuffleQueue.addAll(bag)
            }
            val next = shuffleQueue.removeFirst()
            lastGameplayTrack = next
            return next
        }
    }

    private fun startMusicForCurrentScene(forceNextShuffle: Boolean) {
        val targetTrack: ParlorMusicTrack
        val shouldLoop: Boolean

        when (currentScene) {
            ParlorMusicScene.MAIN_MENU -> {
                targetTrack = ParlorMusicTrack.GRAND_OVERTURE
                shouldLoop = true
            }
            ParlorMusicScene.GAMEPLAY -> {
                if (shuffleEnabled) {
                    val current = activeTrack
                    targetTrack = if (!forceNextShuffle && current != null && !current.isMenuOnly) {
                        current
                    } else {
                        nextShuffledGameplayTrack()
                    }
                    shouldLoop = false
                } else {
                    targetTrack = pinnedGameplayTrack
                    shouldLoop = true
                }
            }
        }

        playTrackInternal(targetTrack, loop = shouldLoop)
    }

    private fun playTrackInternal(track: ParlorMusicTrack, loop: Boolean) {
        synchronized(lock) {
            releasePlayerLocked()
            if (!musicEnabled || !appInForeground) return

            val player = MediaPlayer()
            val prepared = runCatching {
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                appContext.resources.openRawResourceFd(track.rawResId).use { afd ->
                    player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                }
                player.isLooping = loop
                player.setVolume(musicVolume, musicVolume)
                player.setOnCompletionListener { completed ->
                    val shouldAdvance = synchronized(lock) {
                        mediaPlayer === completed &&
                            musicEnabled &&
                            appInForeground &&
                            currentScene == ParlorMusicScene.GAMEPLAY &&
                            shuffleEnabled
                    }
                    if (shouldAdvance) {
                        music { startMusicForCurrentScene(forceNextShuffle = true) }
                    }
                }
                player.prepare()
                player.start()
                true
            }.getOrDefault(false)

            if (prepared) {
                mediaPlayer = player
                activeTrack = track
                _nowPlayingTrack.value = track
            } else {
                runCatching { player.release() }
            }
        }
    }

    private fun stopMusicInternal() {
        synchronized(lock) {
            releasePlayerLocked()
        }
    }

    private fun releasePlayerLocked() {
        mediaPlayer?.let { mp ->
            runCatching { mp.setOnCompletionListener(null) }
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
        mediaPlayer = null
    }

    private fun playOneShotPcm(pcm: ShortArray, volume: Float) {
        val byteSize = (pcm.size * 2).coerceAtLeast(
            AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
        )
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        } catch (_: Throwable) {
            return
        }

        try {
            track.write(pcm, 0, pcm.size)
            track.setVolume(volume)
            track.play()
            val durationMs = ((pcm.size.toLong() * 1000L) / sampleRate) + 45L
            Thread.sleep(durationMs)
        } catch (_: Throwable) {
        } finally {
            try {
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }
    }

    // --- PROCEDURAL CARD-TABLE SOUND EFFECTS ---

    private fun synthesizeSfx(sfx: ParlorSfx): ShortArray = when (sfx) {
        ParlorSfx.CARD_SHUFFLE -> renderBuffer(0.88f) { buf ->
            // Stage 1: organic riffle flutter (accelerates naturally through the arc)
            var t = 0.025f
            for (i in 0 until 22) {
                val arc = sin(PI * (i + 1) / 23.0).toFloat()
                val amp = 0.22f + 0.30f * arc
                val tone = 1020f + ((i * 137) % 4) * 110f
                val jitter = (((i * 73) % 5) - 2) * 0.0012f
                addCardFlick(
                    buf = buf,
                    startSec = (t + jitter).coerceAtLeast(0.01f),
                    durationSec = 0.020f,
                    amp = amp,
                    centerHz = tone,
                    seed = 101 + i * 37
                )
                t += 0.025f - 0.011f * arc
            }
            // Stage 2: smooth bridge waterfall + velvety card-mesh slide
            var tBridge = t + 0.035f
            addCardSlide(buf, startSec = tBridge - 0.01f, durationSec = 0.24f, amp = 0.34f, seed = 777, brightness = 0.88f)
            for (i in 0 until 10) {
                val u = i / 9f
                val arc = sin(PI * (i + 1) / 11.0).toFloat()
                val amp = 0.16f + 0.20f * arc
                val tone = 900f + (i % 3) * 100f
                addCardFlick(
                    buf = buf,
                    startSec = tBridge,
                    durationSec = 0.018f,
                    amp = amp,
                    centerHz = tone,
                    seed = 503 + i * 29
                )
                tBridge += 0.022f - 0.008f * u
            }
            // Stage 3: soft two-tap square-up on the baize felt
            addFeltThump(buf, startSec = tBridge + 0.02f, baseFreq = 148f, amp = 0.36f, decay = 52f)
            addFeltThump(buf, startSec = tBridge + 0.11f, baseFreq = 128f, amp = 0.42f, decay = 46f)
        }
        ParlorSfx.CARD_DEAL -> renderBuffer(0.14f) { buf ->
            addCardSlide(buf, startSec = 0.0f, durationSec = 0.082f, amp = 0.44f, seed = 313, brightness = 0.95f)
            addCardFlick(buf, startSec = 0.054f, durationSec = 0.024f, amp = 0.24f, centerHz = 1250f, seed = 419)
            addFeltThump(buf, startSec = 0.062f, baseFreq = 165f, amp = 0.30f, decay = 58f)
        }
        ParlorSfx.CARD_SNAP -> renderBuffer(0.11f) { buf ->
            addCardFlick(buf, startSec = 0.0f, durationSec = 0.028f, amp = 0.56f, centerHz = 1450f, seed = 521)
            addCardSlide(buf, startSec = 0.006f, durationSec = 0.046f, amp = 0.28f, seed = 617, brightness = 0.90f)
            addFeltThump(buf, startSec = 0.003f, baseFreq = 152f, amp = 0.50f, decay = 52f)
        }
        ParlorSfx.CARD_FLIP -> renderBuffer(0.12f) { buf ->
            // Silky linen air-turn finishing in a soft, warm felt-padded cardstock pat
            addCardSlide(buf, startSec = 0.0f, durationSec = 0.056f, amp = 0.34f, seed = 911, brightness = 0.92f)
            addCardFlick(buf, startSec = 0.022f, durationSec = 0.024f, amp = 0.24f, centerHz = 1150f, seed = 823)
            addFeltThump(buf, startSec = 0.036f, baseFreq = 195f, amp = 0.32f, decay = 68f)
        }
        ParlorSfx.BOOK_OR_TRICK -> renderBuffer(0.28f) { buf ->
            addCardSlide(buf, startSec = 0.0f, durationSec = 0.085f, amp = 0.40f, seed = 1021, brightness = 0.92f)
            addCardSnapAccent(buf, startSec = 0.065f, amp = 0.48f, seed = 1103)
            addFeltNote(buf, startSec = 0.07f, freq = 523.25f, duration = 0.14f, amp = 0.24f)
            addFeltNote(buf, startSec = 0.12f, freq = 659.25f, duration = 0.14f, amp = 0.24f)
        }
        ParlorSfx.WILD_OR_BONUS -> renderBuffer(0.46f) { buf ->
            addCardSnapAccent(buf, startSec = 0.0f, amp = 0.52f, seed = 1231)
            addFeltNote(buf, 0.02f, 523.25f, 0.20f, 0.32f)
            addFeltNote(buf, 0.09f, 659.25f, 0.22f, 0.34f)
            addFeltNote(buf, 0.16f, 783.99f, 0.26f, 0.36f)
            addFeltNote(buf, 0.24f, 1046.50f, 0.20f, 0.32f)
        }
        ParlorSfx.HINT_CHIME -> renderBuffer(0.32f) { buf ->
            addBrassChime(buf, 0.00f, 987.77f, 0.26f)
            addFeltNote(buf, 0.06f, 1318.51f, 0.24f, 0.24f)
        }
        ParlorSfx.UNDO_TAP -> renderBuffer(0.13f) { buf ->
            addCardSlide(buf, startSec = 0.0f, durationSec = 0.082f, amp = 0.38f, seed = 1409, brightness = 0.85f)
            addCardFlick(buf, startSec = 0.050f, durationSec = 0.022f, amp = 0.22f, centerHz = 1100f, seed = 1487)
        }
        ParlorSfx.VICTORY_FANFARE -> renderBuffer(1.05f) { buf ->
            addCardSnapAccent(buf, startSec = 0.0f, amp = 0.36f, seed = 1601)
            addFeltNote(buf, 0.02f, 349.23f, 0.24f, 0.34f)
            addFeltNote(buf, 0.13f, 440.00f, 0.24f, 0.36f)
            addFeltNote(buf, 0.24f, 523.25f, 0.28f, 0.38f)
            addFeltNote(buf, 0.36f, 698.46f, 0.64f, 0.42f)
            addFeltNote(buf, 0.36f, 523.25f, 0.64f, 0.26f)
            addFeltNote(buf, 0.36f, 440.00f, 0.64f, 0.22f)
            addFeltNote(buf, 0.36f, 174.61f, 0.64f, 0.26f)
        }
        ParlorSfx.DEFEAT_CADENCE -> renderBuffer(0.85f) { buf ->
            addFeltNote(buf, 0.00f, 440.00f, 0.26f, 0.30f)
            addFeltNote(buf, 0.18f, 392.00f, 0.26f, 0.28f)
            addFeltNote(buf, 0.36f, 349.23f, 0.46f, 0.32f)
            addFeltNote(buf, 0.36f, 293.66f, 0.46f, 0.24f)
            addFeltNote(buf, 0.36f, 220.00f, 0.46f, 0.22f)
        }
        ParlorSfx.DRAW_CADENCE -> renderBuffer(0.55f) { buf ->
            addFeltNote(buf, 0.00f, 392.00f, 0.26f, 0.30f)
            addFeltNote(buf, 0.16f, 440.00f, 0.36f, 0.30f)
            addFeltNote(buf, 0.16f, 329.63f, 0.36f, 0.22f)
        }
    }

    // --- DSP BUILDING BLOCKS FOR CARDSTOCK SFX ---

    private fun renderBuffer(durationSec: Float, block: (FloatArray) -> Unit): ShortArray {
        val buf = FloatArray((durationSec * sampleRate).toInt().coerceAtLeast(1))
        block(buf)
        return floatToPcm16(buf)
    }

    private fun addCardFlick(
        buf: FloatArray,
        startSec: Float,
        durationSec: Float,
        amp: Float,
        centerHz: Float,
        seed: Int
    ) {
        val start = (startSec * sampleRate).toInt()
        val len = (durationSec * sampleRate).toInt().coerceAtLeast(1)
        var rng = seed * 1664525 + 1013904223
        var prevIn = 0f
        var hpOut = 0f
        var lp1 = 0f
        var lp2 = 0f
        val hpAlpha = 0.90f
        // Cascaded 2-pole lowpass rolls off harsh upper-treble grit (-12 dB/oct) for smooth cardstock
        val omega = (2.0 * PI * centerHz).toFloat()
        val lpAlpha = (omega / (sampleRate + omega)).coerceIn(0.10f, 0.38f)

        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            rng = rng * 1664525 + 1013904223
            val white = ((rng ushr 16) and 0x7FFF) / 16383.5f - 1f
            hpOut = hpAlpha * (hpOut + white - prevIn)
            prevIn = white
            lp1 += lpAlpha * (hpOut - lp1)
            lp2 += lpAlpha * (lp1 - lp2)

            val t = i.toFloat() / sampleRate
            val env = minOf(1f, t / 0.0045f) * exp(-t * (5.0f / durationSec))
            val paperBody = 0.16f * sin(2.0 * PI * centerHz * 0.28 * t).toFloat() * exp(-t * 95f)
            buf[idx] += (lp2 * 2.4f + paperBody) * env * amp
        }
    }

    private fun addCardSlide(
        buf: FloatArray,
        startSec: Float,
        durationSec: Float,
        amp: Float,
        seed: Int,
        brightness: Float = 1.0f
    ) {
        val start = (startSec * sampleRate).toInt()
        val len = (durationSec * sampleRate).toInt().coerceAtLeast(1)
        var rng = seed * 1103515245 + 12345
        var prev = 0f
        var hp = 0f
        var lp1 = 0f
        var lp2 = 0f

        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val u = i.toFloat() / len
            rng = rng * 1103515245 + 12345
            val white = ((rng ushr 16) and 0x7FFF) / 16383.5f - 1f
            hp = 0.91f * (hp + white - prev)
            prev = white
            // Smooth 2-pole warm bandpass sweep eliminates sandpaper hiss on baize felt
            val hz = (680f + 520f * sin(PI * u).toFloat()) * brightness
            val omega = (2.0 * PI * hz).toFloat()
            val lpAlpha = (omega / (sampleRate + omega)).coerceIn(0.08f, 0.36f)
            lp1 += lpAlpha * (hp - lp1)
            lp2 += lpAlpha * (lp1 - lp2)

            val env = sin(PI * u).toFloat().pow(1.35f) * (1f - 0.25f * u)
            buf[idx] += lp2 * env * amp * 2.5f
        }
    }

    private fun addCardSnapAccent(buf: FloatArray, startSec: Float, amp: Float, seed: Int) {
        addCardFlick(buf, startSec, 0.024f, amp, 1400f, seed)
        addFeltThump(buf, startSec + 0.002f, 150f, amp * 0.55f, 54f)
    }

    private fun addFeltThump(buf: FloatArray, startSec: Float, baseFreq: Float, amp: Float, decay: Float) {
        val start = (startSec * sampleRate).toInt()
        val len = (0.075f * sampleRate).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / sampleRate
            val env = exp(-t * decay) * minOf(1f, t * 800f)
            val freq = baseFreq * (1f + 0.28f * exp(-t * 110f))
            val body = sin(2.0 * PI * freq * t)
            buf[idx] += (body * env * amp).toFloat()
        }
    }

    private fun addBrassChime(buf: FloatArray, startSec: Float, freq: Float, amp: Float) {
        val start = (startSec * sampleRate).toInt()
        val len = (0.10f * sampleRate).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 42f) * minOf(1f, t * 1400f)
            val tone = sin(2.0 * PI * freq * t) + 0.42 * sin(2.0 * PI * freq * 2.71 * t)
            buf[idx] += (tone * env * amp).toFloat()
        }
    }

    private fun addFeltNote(buf: FloatArray, startSec: Float, freq: Float, duration: Float, amp: Float) {
        val start = (startSec * sampleRate).toInt()
        val len = ((duration + 0.08f) * sampleRate).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / sampleRate
            val attack = minOf(1f, t / 0.014f)
            val release = if (t > duration) maxOf(0f, 1f - (t - duration) / 0.08f) else 1f
            val decay = exp(-t * 2.8f)
            val env = attack * release * decay
            val wave = sin(2.0 * PI * freq * t) +
                0.24 * sin(2.0 * PI * freq * 2.0 * t) * exp(-t * 4.5) +
                0.08 * sin(2.0 * PI * freq * 3.0 * t) * exp(-t * 8.0)
            buf[idx] += (wave * env * amp).toFloat()
        }
    }

    private fun floatToPcm16(buf: FloatArray): ShortArray {
        val out = ShortArray(buf.size)
        for (i in buf.indices) {
            val shaped = tanh(buf[i].toDouble()).toFloat()
            out[i] = (shaped * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }
}
