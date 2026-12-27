package com.mux.carz.audio

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.AudioAttributes
import com.mux.carz.game.RaceEvent
import java.util.concurrent.ConcurrentLinkedQueue

/** Mixes music, engine and effects on its own thread into one stream. */
class AudioEngine {
    @Volatile var musicEnabled = true
    @Volatile var effectsEnabled = true
    /** Index into [MusicTracks]; a change is picked up by the mixer. */
    @Volatile var musicTrack = 0
    @Volatile private var revs = 0f
    @Volatile private var boost = false
    @Volatile private var running = false
    private var thread: Thread? = null

    private class Voice(val data: FloatArray, val pitch: Float) {
        var position = 0f
    }

    private val queued = ConcurrentLinkedQueue<Voice>()

    fun engine(level: Float, boosting: Boolean) {
        revs = level
        boost = boosting
    }

    fun silenceEngine() {
        revs = 0f
        boost = false
    }

    /** A vehicle horn; smaller vehicles sound higher. */
    fun horn(pitch: Float) {
        if (!effectsEnabled || !running) return
        queued.add(Voice(hornSound, pitch))
    }

    private val hornSound by lazy { Synth.tone(440f, 0.28f) }

    fun play(event: RaceEvent, pitch: Float = 1f) {
        if (!effectsEnabled || !running) return
        val data = when (event) {
            RaceEvent.COUNT -> beep
            RaceEvent.GO -> null
            RaceEvent.CRASH -> crash
            RaceEvent.LAP -> lap
            RaceEvent.FINISH -> fanfare
            RaceEvent.JUMP, RaceEvent.NITRO -> lap
            RaceEvent.SMASH -> crash
        } ?: return
        queued.add(Voice(data, pitch))
    }

    private val beep by lazy { Synth.tone(520f, 0.18f) }
    private val lap by lazy { Synth.tone(880f, 0.25f) }
    private val crash by lazy { Synth.crash() }
    private val fanfare by lazy { Synth.fanfare() }

    fun start() {
        if (running) return
        running = true
        thread = Thread(::mix, "carz-audio").also { it.start() }
    }

    fun stop() {
        running = false
        thread?.join(500)
        thread = null
        queued.clear()
    }

    private fun mix() {
        val track = createTrack() ?: return
        var playing = musicTrack
        var music = Synth.musicLoop(playing)
        val block = ShortArray(512)
        val voices = ArrayList<Voice>()
        var musicAt = 0
        var phase = 0f
        var smooth = 0f
        try {
            track.play()
            while (running) {
                while (true) voices.add(queued.poll() ?: break)
                if (musicTrack != playing) {
                    playing = musicTrack
                    music = Synth.musicLoop(playing)
                    musicAt = 0
                }
                for (i in block.indices) {
                    var sample = 0f
                    if (musicEnabled) sample += music[musicAt] * 0.7f
                    musicAt = (musicAt + 1) % music.size

                    smooth += (revs - smooth) * 0.002f
                    if (effectsEnabled && smooth > 0.01f) {
                        phase = (phase + (40f + smooth * 150f) * (if (boost) 1.15f else 1f) / Synth.RATE) % 2f
                        sample += Synth.engineSample(phase) * 0.16f
                    }
                    for (voice in voices) {
                        val at = voice.position.toInt()
                        if (at < voice.data.size) sample += voice.data[at]
                        voice.position += voice.pitch
                    }
                    block[i] = (sample.coerceIn(-1f, 1f) * 30000f).toInt().toShort()
                }
                voices.removeAll { it.position >= it.data.size }
                if (track.write(block, 0, block.size) < 0) break
            }
        } finally {
            track.release()
        }
    }

    private fun createTrack(): AudioTrack? {
        val minimum = AudioTrack.getMinBufferSize(
            Synth.RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        if (minimum <= 0) return null
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(Synth.RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .build()
        val track = AudioTrack(
            attributes, format, maxOf(minimum, 4096),
            AudioTrack.MODE_STREAM, AudioManager.AUDIO_SESSION_ID_GENERATE
        )
        return if (track.state == AudioTrack.STATE_INITIALIZED) track else null
    }
}
