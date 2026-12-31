package com.loyltworks.astrohop.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.loyltworks.astrohop.game.R
import com.loyltworks.astrohop.game.model.AstroHopSound
import java.util.EnumMap

/** Plays the bundled offline effects from `res/raw`. */
class AstroHopSoundPlayer(context: Context) {
    var isEnabled = true
        set(value) {
            field = value
            if (!value) stopAll()
        }

    private val pool = SoundPool.Builder()
        .setMaxStreams(MAX_STREAMS)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val soundIds = EnumMap<AstroHopSound, Int>(AstroHopSound::class.java)
    private val recentStreams = IntArray(MAX_STREAMS)
    private var nextStream = 0

    init {
        val app = context.applicationContext
        AstroHopSound.values().forEach { soundIds[it] = pool.load(app, resourceFor(it), 1) }
    }

    fun play(sound: AstroHopSound) {
        if (!isEnabled) return
        // Returns 0 while a sample is still loading; that cue is just skipped
        val stream = pool.play(soundIds.getValue(sound), VOLUME, VOLUME, 1, 0, 1f)
        if (stream != 0) {
            recentStreams[nextStream] = stream
            nextStream = (nextStream + 1) % MAX_STREAMS
        }
    }

    fun stopAll() {
        for (i in recentStreams.indices) {
            if (recentStreams[i] != 0) pool.stop(recentStreams[i])
            recentStreams[i] = 0
        }
    }

    fun release() = pool.release()

    private fun resourceFor(sound: AstroHopSound): Int = when (sound) {
        AstroHopSound.UI_CLICK -> R.raw.astro_hop_ui_click
        AstroHopSound.BOUNCE -> R.raw.astro_hop_bounce
        AstroHopSound.SPRING -> R.raw.astro_hop_spring
        AstroHopSound.CRUMBLE -> R.raw.astro_hop_crumble
        AstroHopSound.LASER -> R.raw.astro_hop_laser
        AstroHopSound.BLAST -> R.raw.astro_hop_blast
        AstroHopSound.SHIELD -> R.raw.astro_hop_shield
        AstroHopSound.SHIELD_BREAK -> R.raw.astro_hop_shield_break
        AstroHopSound.ROCKET -> R.raw.astro_hop_rocket
        AstroHopSound.STAGE_CLEAR -> R.raw.astro_hop_stage_clear
        AstroHopSound.GAME_OVER -> R.raw.astro_hop_game_over
    }

    private companion object {
        const val MAX_STREAMS = 6
        const val VOLUME = 0.8f
    }
}
