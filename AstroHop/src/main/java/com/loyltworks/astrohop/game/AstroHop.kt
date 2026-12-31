package com.loyltworks.astrohop.game

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.loyltworks.astrohop.game.ui.AstroHopActivity

/**
 * Entry point for host apps:
 * ```
 * AstroHop.launch(this)
 * ```
 * Every Back button in the game finishes its screen and returns to the caller.
 */
object AstroHop {
    @JvmStatic
    fun createIntent(context: Context): Intent = Intent(context, AstroHopActivity::class.java)

    @JvmStatic
    fun launch(context: Context) {
        val intent = createIntent(context)
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
