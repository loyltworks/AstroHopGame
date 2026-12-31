package com.loyltworks.astrohop.game.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.loyltworks.astrohop.game.audio.AstroHopSoundPlayer
import com.loyltworks.astrohop.game.data.AstroHopPrefsStore
import com.loyltworks.astrohop.game.engine.AstroHopEngine
import com.loyltworks.astrohop.game.engine.AstroHopFeedback
import com.loyltworks.astrohop.game.model.AstroHopHaptic
import com.loyltworks.astrohop.game.model.AstroHopSound

/** Holds the running game, settings and audio, so a run survives activity recreation. */
class AstroHopViewModel(application: Application) : AndroidViewModel(application) {
    private val store = AstroHopPrefsStore(application)
    private val sounds = AstroHopSoundPlayer(application)

    /** Set by the visible screen; vibration needs a View. */
    var onHaptic: ((AstroHopHaptic) -> Unit)? = null

    var soundEnabled = store.soundEnabled
        private set
    var hapticsEnabled = store.hapticsEnabled
        private set
    var reduceMotionOverride = store.reduceMotion
        private set

    /** Mirrors the device-wide "remove animations" setting. */
    var systemReduceMotion = false

    val reduceMotion: Boolean get() = reduceMotionOverride || systemReduceMotion

    val engine: AstroHopEngine

    init {
        sounds.isEnabled = soundEnabled
        engine = AstroHopEngine(store, object : AstroHopFeedback {
            override fun play(sound: AstroHopSound) = sounds.play(sound)

            override fun haptic(haptic: AstroHopHaptic) {
                if (hapticsEnabled) onHaptic?.invoke(haptic)
            }
        })
    }

    fun toggleSound() {
        soundEnabled = !soundEnabled
        store.soundEnabled = soundEnabled
        sounds.isEnabled = soundEnabled
        if (soundEnabled) sounds.play(AstroHopSound.UI_CLICK)
    }

    fun toggleHaptics() {
        hapticsEnabled = !hapticsEnabled
        store.hapticsEnabled = hapticsEnabled
        if (hapticsEnabled) onHaptic?.invoke(AstroHopHaptic.LIGHT)
    }

    fun toggleReduceMotion() {
        reduceMotionOverride = !reduceMotionOverride
        store.reduceMotion = reduceMotionOverride
    }

    /** The screen left the foreground: freeze the run and keep its records. */
    fun onBackgrounded() {
        engine.pauseSilently()
        engine.saveRecords()
        sounds.stopAll()
    }

    fun stopForExit() {
        engine.saveRecords()
        engine.stopForExit()
        sounds.stopAll()
    }

    override fun onCleared() {
        sounds.release()
    }
}
