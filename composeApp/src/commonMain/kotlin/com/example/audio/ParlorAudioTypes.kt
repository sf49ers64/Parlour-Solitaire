package com.example.audio

import kotlinx.coroutines.flow.StateFlow
import kotlin.math.*

enum class ParlorSfx {
    CARD_SHUFFLE,
    STOCK_RECYCLE,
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
    val fileBaseName: String,
    val isMenuOnly: Boolean = false
) {
    GRAND_OVERTURE(
        id = "overture",
        displayName = "Grand Parlour Overture",
        subtitle = "Welcoming chamber theme for the Parlour Hall",
        fileBaseName = "music_menu_grand_overture",
        isMenuOnly = true
    ),
    BACH_GOLDBERG_ARIA(
        id = "bach_goldberg_aria",
        displayName = "Goldberg Variations: Aria",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_01_goldberg_aria"
    ),
    BACH_GOLDBERG_VAR13(
        id = "bach_goldberg_var13",
        displayName = "Goldberg Variations: Variation 13",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_02_goldberg_var13"
    ),
    BACH_PRELUDE_C(
        id = "bach_prelude_c",
        displayName = "Prelude in C Major, BWV 846",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_03_bach_prelude_c"
    ),
    BACH_PRELUDE_E_FLAT_MINOR(
        id = "bach_prelude_eflat_minor",
        displayName = "Prelude in E-flat Minor, BWV 853",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_04_bach_prelude_eflat_minor"
    ),
    BACH_PRELUDE_B_FLAT_MINOR(
        id = "bach_prelude_bflat_minor",
        displayName = "Prelude in B-flat Minor, BWV 867",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_05_bach_prelude_bflat_minor"
    ),
    BACH_PRELUDE_B_MINOR(
        id = "bach_prelude_b_minor",
        displayName = "Prelude in B Minor, BWV 869",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_06_bach_prelude_b_minor"
    ),
    BACH_PRELUDE_C_SHARP_MINOR(
        id = "bach_prelude_csharp_minor",
        displayName = "Prelude in C-sharp Minor, BWV 849",
        subtitle = "J. S. Bach — Kimiko Ishizaka, piano",
        fileBaseName = "music_piano_07_bach_prelude_csharp_minor"
    ),
    SCHUBERT_SONATA_D664_ANDANTE(
        id = "schubert_d664_andante",
        displayName = "Sonata in A Major, D. 664: Andante",
        subtitle = "Franz Schubert — solo piano",
        fileBaseName = "music_piano_08_schubert_d664"
    ),
    SCHUBERT_SONATA_D568_ANDANTE(
        id = "schubert_d568_andante",
        displayName = "Sonata in E-flat, D. 568: Andante molto",
        subtitle = "Franz Schubert — solo piano",
        fileBaseName = "music_piano_09_schubert_d568"
    ),
    LISZT_CONSOLATION_3(
        id = "liszt_consolation_3",
        displayName = "Consolation No. 3",
        subtitle = "Franz Liszt — solo piano",
        fileBaseName = "music_piano_10_liszt_consolation3"
    ),
    CHOPIN_NOCTURNE_C_MINOR(
        id = "chopin_nocturne_c_minor",
        displayName = "Nocturne in C Minor, B. 108",
        subtitle = "Frédéric Chopin — solo piano",
        fileBaseName = "music_piano_11_chopin_nocturne_c_minor"
    ),
    CHOPIN_NOCTURNE_G_MAJOR(
        id = "chopin_nocturne_g_major",
        displayName = "Nocturne in G Major, Op. 37 No. 2",
        subtitle = "Frédéric Chopin — Olga Gurevich, piano",
        fileBaseName = "music_piano_12_chopin_nocturne_g"
    );

    companion object {
        val gameplayTracks: List<ParlorMusicTrack> = entries.filterNot { it.isMenuOnly }
    }
}

/**
 * Equal-power gain curves for smooth musical fades without abrupt volume jumps.
 */
object MusicFadeCurves {
    fun fadeOutGain(progress: Float): Float {
        val t = progress.coerceIn(0f, 1f)
        return cos(t * (PI / 2.0)).toFloat().coerceIn(0f, 1f)
    }

    fun fadeInGain(progress: Float): Float {
        val t = progress.coerceIn(0f, 1f)
        return sin(t * (PI / 2.0)).toFloat().coerceIn(0f, 1f)
    }
}

/**
 * Shuffle-bag queue for the gameplay soundtrack that plays every track once per cycle
 * and never repeats the immediately preceding track across bag boundaries.
 */
class GameplayShuffleBag(
    private val tracks: List<ParlorMusicTrack> = ParlorMusicTrack.gameplayTracks,
    private val shuffler: (List<ParlorMusicTrack>) -> List<ParlorMusicTrack> = { it.shuffled() }
) {
    private val queue = ArrayDeque<ParlorMusicTrack>()
    var lastTrack: ParlorMusicTrack? = null
        private set

    fun next(): ParlorMusicTrack {
        if (queue.isEmpty() || (queue.size == 1 && queue.first() == lastTrack)) {
            queue.clear()
            val bag = shuffler(tracks).toMutableList()
            // Never repeat the immediately preceding track across bag boundaries
            if (bag.size > 1 && bag.first() == lastTrack) {
                val first = bag.removeAt(0)
                bag.add(first)
            }
            queue.addAll(bag)
        }
        if (queue.size > 1 && queue.first() == lastTrack) {
            queue.addLast(queue.removeFirst())
        }
        val next = queue.removeFirst()
        lastTrack = next
        return next
    }
}

interface ParlorAudioEngine {
    val nowPlayingTrack: StateFlow<ParlorMusicTrack>
    fun updateSettings(sfxEnabled: Boolean, musicEnabled: Boolean, volume: Float)
    fun setScene(scene: ParlorMusicScene, pickFreshGameplayTrack: Boolean = false)
    fun skipToNextGameplayTrack()
    fun onForegroundChanged(inForeground: Boolean)
    fun playSfx(sfx: ParlorSfx)
    fun release()
}

/**
 * Pure-Kotlin procedural cardstock & parlour chime DSP synthesizer shared between Android and Web.
 */
object ParlorSfxSynthesizer {
    const val SAMPLE_RATE: Int = 22050

    fun synthesizeFloat(sfx: ParlorSfx): FloatArray {
        if (sfx == ParlorSfx.CARD_SHUFFLE) {
            return renderDealFlutter(cardCount = 20, stepSec = 0.058f, durationSec = 1.24f)
        }
        if (sfx == ParlorSfx.STOCK_RECYCLE) {
            return renderDealFlutter(cardCount = 8, stepSec = 0.044f, durationSec = 0.46f)
        }
        val buf = when (sfx) {
            ParlorSfx.CARD_SHUFFLE,
            ParlorSfx.STOCK_RECYCLE -> FloatArray(1)
            ParlorSfx.CARD_DEAL -> renderFloatBuffer(0.14f) { b ->
                addCardSlide(b, startSec = 0.0f, durationSec = 0.082f, amp = 0.44f, seed = 313, brightness = 0.95f)
                addCardFlick(b, startSec = 0.054f, durationSec = 0.024f, amp = 0.24f, centerHz = 1250f, seed = 419)
                addFeltThump(b, startSec = 0.062f, baseFreq = 165f, amp = 0.30f, decay = 58f)
            }
            ParlorSfx.CARD_SNAP -> renderFloatBuffer(0.11f) { b ->
                addCardFlick(b, startSec = 0.0f, durationSec = 0.028f, amp = 0.56f, centerHz = 1450f, seed = 521)
                addCardSlide(b, startSec = 0.006f, durationSec = 0.046f, amp = 0.28f, seed = 617, brightness = 0.90f)
                addFeltThump(b, startSec = 0.003f, baseFreq = 152f, amp = 0.50f, decay = 52f)
            }
            ParlorSfx.CARD_FLIP -> renderFloatBuffer(0.12f) { b ->
                addCardSlide(b, startSec = 0.0f, durationSec = 0.056f, amp = 0.34f, seed = 911, brightness = 0.92f)
                addCardFlick(b, startSec = 0.022f, durationSec = 0.024f, amp = 0.24f, centerHz = 1150f, seed = 823)
                addFeltThump(b, startSec = 0.036f, baseFreq = 195f, amp = 0.32f, decay = 68f)
            }
            ParlorSfx.BOOK_OR_TRICK -> renderFloatBuffer(0.28f) { b ->
                addCardSlide(b, startSec = 0.0f, durationSec = 0.085f, amp = 0.40f, seed = 1021, brightness = 0.92f)
                addCardSnapAccent(b, startSec = 0.065f, amp = 0.48f, seed = 1103)
                addFeltNote(b, startSec = 0.07f, freq = 523.25f, duration = 0.14f, amp = 0.24f)
                addFeltNote(b, startSec = 0.12f, freq = 659.25f, duration = 0.14f, amp = 0.24f)
            }
            ParlorSfx.WILD_OR_BONUS -> renderFloatBuffer(0.46f) { b ->
                addCardSnapAccent(b, startSec = 0.0f, amp = 0.52f, seed = 1231)
                addFeltNote(b, 0.02f, 523.25f, 0.20f, 0.32f)
                addFeltNote(b, 0.09f, 659.25f, 0.22f, 0.34f)
                addFeltNote(b, 0.16f, 783.99f, 0.26f, 0.36f)
                addFeltNote(b, 0.24f, 1046.50f, 0.20f, 0.32f)
            }
            ParlorSfx.HINT_CHIME -> renderFloatBuffer(0.32f) { b ->
                addBrassChime(b, 0.00f, 987.77f, 0.26f)
                addFeltNote(b, 0.06f, 1318.51f, 0.24f, 0.24f)
            }
            ParlorSfx.UNDO_TAP -> renderFloatBuffer(0.13f) { b ->
                addCardSlide(b, startSec = 0.0f, durationSec = 0.082f, amp = 0.38f, seed = 1409, brightness = 0.85f)
                addCardFlick(b, startSec = 0.050f, durationSec = 0.022f, amp = 0.22f, centerHz = 1100f, seed = 1487)
            }
            ParlorSfx.VICTORY_FANFARE -> renderFloatBuffer(1.05f) { b ->
                addCardSnapAccent(b, startSec = 0.0f, amp = 0.36f, seed = 1601)
                addFeltNote(b, 0.02f, 349.23f, 0.24f, 0.34f)
                addFeltNote(b, 0.13f, 440.00f, 0.24f, 0.36f)
                addFeltNote(b, 0.24f, 523.25f, 0.28f, 0.38f)
                addFeltNote(b, 0.36f, 698.46f, 0.64f, 0.42f)
                addFeltNote(b, 0.36f, 523.25f, 0.64f, 0.26f)
                addFeltNote(b, 0.36f, 440.00f, 0.64f, 0.22f)
                addFeltNote(b, 0.36f, 174.61f, 0.64f, 0.26f)
            }
            ParlorSfx.DEFEAT_CADENCE -> renderFloatBuffer(0.85f) { b ->
                addFeltNote(b, 0.00f, 440.00f, 0.26f, 0.30f)
                addFeltNote(b, 0.18f, 392.00f, 0.26f, 0.28f)
                addFeltNote(b, 0.36f, 349.23f, 0.46f, 0.32f)
                addFeltNote(b, 0.36f, 293.66f, 0.46f, 0.24f)
                addFeltNote(b, 0.36f, 220.00f, 0.46f, 0.22f)
            }
            ParlorSfx.DRAW_CADENCE -> renderFloatBuffer(0.55f) { b ->
                addFeltNote(b, 0.00f, 392.00f, 0.26f, 0.30f)
                addFeltNote(b, 0.16f, 440.00f, 0.36f, 0.30f)
                addFeltNote(b, 0.16f, 329.63f, 0.36f, 0.22f)
            }
        }
        for (i in buf.indices) {
            buf[i] = tanh(buf[i].toDouble()).toFloat()
        }
        return buf
    }

    fun synthesizePcm16(sfx: ParlorSfx): ShortArray {
        val shaped = synthesizeFloat(sfx)
        val out = ShortArray(shaped.size)
        for (i in shaped.indices) {
            out[i] = (shaped[i] * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }

    private fun renderFloatBuffer(durationSec: Float, block: (FloatArray) -> Unit): FloatArray {
        val buf = FloatArray((durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1))
        block(buf)
        return buf
    }

    /**
     * Synthesizes the classic tabletop rapid cardstock deal flutter (Option A2 timbre):
     * physical card-flex impulse + resonant biquad cardboard body + linen-edge snap + subtle table reflection.
     */
    private fun renderDealFlutter(
        cardCount: Int,
        stepSec: Float,
        durationSec: Float,
        reflectionGain: Float = 0.09f
    ): FloatArray {
        val len = (durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val buf = FloatArray(len)
        var t = 0.018f
        for (i in 0 until cardCount) {
            val u = if (cardCount > 1) i.toFloat() / (cardCount - 1) else 0f
            val colWave = sin((i % 7) * 0.65).toFloat() * 0.06f
            val jitter = (((i * 47) % 5) - 2) * (stepSec * 0.036f)
            val pitch = 0.94f + 0.12f * u + colWave + (((i * 29) % 5) - 2) * 0.02f
            val amp = (0.58f + 0.22f * sin(PI * u).toFloat()) * (if (i == cardCount - 1) 1.12f else 1.0f)
            addSingleDealtCard(
                buf = buf,
                t = (t + jitter).coerceAtLeast(0.005f),
                amp = amp,
                pitchMult = pitch,
                brightness = 1.0f,
                softness = 0.15f,
                seed = 301 + i * 53
            )
            t += stepSec - (stepSec * 0.075f) * sin(PI * u).toFloat()
        }

        if (reflectionGain > 0f) {
            val d1 = (0.0058f * SAMPLE_RATE).toInt()
            val d2 = (0.0132f * SAMPLE_RATE).toInt()
            val dry = buf.copyOf()
            for (i in 0 until len) {
                if (i >= d1) buf[i] += dry[i - d1] * reflectionGain
                if (i >= d2) buf[i] += dry[i - d2] * (reflectionGain * 0.45f)
            }
        }

        var maxAbs = 0.001f
        for (i in 0 until len) {
            val a = abs(buf[i])
            if (a > maxAbs) maxAbs = a
        }
        val scale = if (maxAbs > 0.86f) 0.86f / maxAbs else 1.0f
        for (i in 0 until len) {
            buf[i] = tanh((buf[i] * scale).toDouble()).toFloat()
        }

        val fadeIn = minOf(len, (0.002f * SAMPLE_RATE).toInt())
        val fadeOut = minOf(len, (0.014f * SAMPLE_RATE).toInt())
        for (i in 0 until fadeIn) buf[i] *= i.toFloat() / fadeIn
        for (i in 0 until fadeOut) buf[len - 1 - i] *= i.toFloat() / fadeOut
        return buf
    }

    private fun addSingleDealtCard(
        buf: FloatArray,
        t: Float,
        amp: Float,
        pitchMult: Float,
        brightness: Float,
        softness: Float,
        seed: Int
    ) {
        addCardBand(
            buf = buf,
            startSec = t,
            durationSec = 0.016f + softness * 0.010f,
            amp = amp * (0.42f * brightness),
            fStartHz = 2300f * pitchMult,
            fEndHz = 3100f * pitchMult,
            q = 1.5f,
            attackSec = 0.002f,
            decayExp = 3.8f,
            seed = seed
        )
        addCardFlexPop(
            buf = buf,
            startSec = t + 0.0025f,
            amp = amp * (0.58f - softness * 0.14f),
            startHz = (510f - softness * 110f) * pitchMult,
            endHz = (175f - softness * 35f) * pitchMult,
            decayRate = 380f - softness * 90f
        )
        addCardBand(
            buf = buf,
            startSec = t + 0.002f,
            durationSec = 0.015f + softness * 0.006f,
            amp = amp * 0.78f,
            fStartHz = (920f - softness * 180f) * pitchMult,
            fEndHz = (680f - softness * 130f) * pitchMult,
            q = 1.9f,
            attackSec = 0.0012f,
            decayExp = 4.4f,
            seed = seed + 131
        )
        addCardBand(
            buf = buf,
            startSec = t + 0.003f,
            durationSec = 0.013f,
            amp = amp * (0.34f * brightness),
            fStartHz = 3400f * pitchMult,
            fEndHz = 2100f * pitchMult,
            q = 1.6f,
            attackSec = 0.001f,
            decayExp = 5.2f,
            seed = seed + 257
        )
    }

    private fun addCardFlexPop(
        buf: FloatArray,
        startSec: Float,
        amp: Float,
        startHz: Float,
        endHz: Float,
        decayRate: Float
    ) {
        val start = (startSec * SAMPLE_RATE).toInt()
        val len = (0.014f * SAMPLE_RATE).toInt()
        var phase = 0.0
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / SAMPLE_RATE
            val freq = endHz + (startHz - endHz) * exp(-t * 320f)
            phase += (2.0 * PI * freq) / SAMPLE_RATE
            val att = minOf(1f, t / 0.0009f)
            val env = att * exp(-t * decayRate)
            buf[idx] += (sin(phase) * env * amp).toFloat()
        }
    }

    private fun addCardBand(
        buf: FloatArray,
        startSec: Float,
        durationSec: Float,
        amp: Float,
        fStartHz: Float,
        fEndHz: Float,
        q: Float,
        attackSec: Float,
        decayExp: Float,
        seed: Int
    ) {
        val start = (startSec * SAMPLE_RATE).toInt()
        val len = (durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
        var rng = seed * 1664525 + 1013904223
        var x1 = 0f
        var x2 = 0f
        var y1 = 0f
        var y2 = 0f
        val maxFc = SAMPLE_RATE * 0.44f

        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val u = i.toFloat() / len
            val t = i.toFloat() / SAMPLE_RATE
            val fc = (fStartHz + (fEndHz - fStartHz) * u).coerceIn(120f, maxFc)
            val w0 = (2.0 * PI * fc) / SAMPLE_RATE
            val sinW = sin(w0).toFloat()
            val cosW = cos(w0).toFloat()
            val alpha = sinW / (2f * q)
            val a0 = 1f + alpha
            val a1 = -2f * cosW
            val a2 = 1f - alpha

            rng = rng * 1664525 + 1013904223
            val x0 = ((rng ushr 16) and 0x7FFF) / 16383.5f - 1f
            val y0 = (alpha * x0 - alpha * x2 - a1 * y1 - a2 * y2) / a0
            x2 = x1
            x1 = x0
            y2 = y1
            y1 = y0

            val att = if (attackSec > 0f) minOf(1f, t / attackSec) else 1f
            val env = att * exp(-u * decayExp)
            buf[idx] += y0 * env * amp
        }
    }

    private fun addCardFlick(
        buf: FloatArray,
        startSec: Float,
        durationSec: Float,
        amp: Float,
        centerHz: Float,
        seed: Int
    ) {
        val start = (startSec * SAMPLE_RATE).toInt()
        val len = (durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
        var rng = seed * 1664525 + 1013904223
        var prevIn = 0f
        var hpOut = 0f
        var lp1 = 0f
        var lp2 = 0f
        val hpAlpha = 0.90f
        val omega = (2.0 * PI * centerHz).toFloat()
        val lpAlpha = (omega / (SAMPLE_RATE + omega)).coerceIn(0.10f, 0.38f)

        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            rng = rng * 1664525 + 1013904223
            val white = ((rng ushr 16) and 0x7FFF) / 16383.5f - 1f
            hpOut = hpAlpha * (hpOut + white - prevIn)
            prevIn = white
            lp1 += lpAlpha * (hpOut - lp1)
            lp2 += lpAlpha * (lp1 - lp2)

            val t = i.toFloat() / SAMPLE_RATE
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
        val start = (startSec * SAMPLE_RATE).toInt()
        val len = (durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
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
            val hz = (680f + 520f * sin(PI * u).toFloat()) * brightness
            val omega = (2.0 * PI * hz).toFloat()
            val lpAlpha = (omega / (SAMPLE_RATE + omega)).coerceIn(0.08f, 0.36f)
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
        val start = (startSec * SAMPLE_RATE).toInt()
        val len = (0.075f * SAMPLE_RATE).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * decay) * minOf(1f, t * 800f)
            val freq = baseFreq * (1f + 0.28f * exp(-t * 110f))
            val body = sin(2.0 * PI * freq * t)
            buf[idx] += (body * env * amp).toFloat()
        }
    }

    private fun addBrassChime(buf: FloatArray, startSec: Float, freq: Float, amp: Float) {
        val start = (startSec * SAMPLE_RATE).toInt()
        val len = (0.10f * SAMPLE_RATE).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / SAMPLE_RATE
            val env = exp(-t * 42f) * minOf(1f, t * 1400f)
            val tone = sin(2.0 * PI * freq * t) + 0.42 * sin(2.0 * PI * freq * 2.71 * t)
            buf[idx] += (tone * env * amp).toFloat()
        }
    }

    private fun addFeltNote(buf: FloatArray, startSec: Float, freq: Float, duration: Float, amp: Float) {
        val start = (startSec * SAMPLE_RATE).toInt()
        val len = ((duration + 0.08f) * SAMPLE_RATE).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx !in buf.indices) continue
            val t = i.toFloat() / SAMPLE_RATE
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
}
