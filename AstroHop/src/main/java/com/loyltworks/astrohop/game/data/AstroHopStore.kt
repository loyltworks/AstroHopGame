package com.loyltworks.astrohop.game.data

import android.content.Context
import android.content.SharedPreferences

/** Everything Astro Hop remembers between runs. Local only: no network, no login. */
interface AstroHopStore {
    var bestScore: Int
    var bestAltitude: Int

    /** Zero-based highest unlocked stage; 10 means Endless is unlocked. */
    var unlockedStage: Int
    var soundEnabled: Boolean
    var hapticsEnabled: Boolean
    var reduceMotion: Boolean
}

/** SharedPreferences version, using the same key names as the iOS game. */
class AstroHopPrefsStore(context: Context) : AstroHopStore {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("astro_hop_prefs", Context.MODE_PRIVATE)

    override var bestScore: Int
        get() = prefs.getInt("ah_best_score_v2", 0)
        set(value) = prefs.edit().putInt("ah_best_score_v2", value).apply()

    override var bestAltitude: Int
        get() = prefs.getInt("ah_best_alt_v2", 0)
        set(value) = prefs.edit().putInt("ah_best_alt_v2", value).apply()

    override var unlockedStage: Int
        get() = prefs.getInt("ah_unlocked_stage_v2", 0)
        set(value) = prefs.edit().putInt("ah_unlocked_stage_v2", value).apply()

    override var soundEnabled: Boolean
        get() = prefs.getBoolean("astro_hop_sound_enabled", true)
        set(value) = prefs.edit().putBoolean("astro_hop_sound_enabled", value).apply()

    override var hapticsEnabled: Boolean
        get() = prefs.getBoolean("ah_haptics_v2", true)
        set(value) = prefs.edit().putBoolean("ah_haptics_v2", value).apply()

    override var reduceMotion: Boolean
        get() = prefs.getBoolean("ah_reduce_motion_v2", false)
        set(value) = prefs.edit().putBoolean("ah_reduce_motion_v2", value).apply()
}
