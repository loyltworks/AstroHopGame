package com.loyltworks.astrohop.game.ui

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import com.loyltworks.astrohop.game.R
import com.loyltworks.astrohop.game.databinding.AstroHopActivityBinding
import com.loyltworks.astrohop.game.engine.AstroHopEngine
import com.loyltworks.astrohop.game.model.AstroHopCause
import com.loyltworks.astrohop.game.model.AstroHopHaptic
import com.loyltworks.astrohop.game.model.AstroHopMode
import com.loyltworks.astrohop.game.model.AstroHopPhase
import com.loyltworks.astrohop.game.model.AstroHopStageDefinition
import com.loyltworks.astrohop.game.viewmodel.AstroHopViewModel
import kotlin.math.roundToInt

/** The whole game screen. Start it with [com.loyltworks.astrohop.game.AstroHop.launch]. */
class AstroHopActivity : AppCompatActivity() {

    private lateinit var binding: AstroHopActivityBinding
    private lateinit var viewModel: AstroHopViewModel
    private lateinit var stageTiles: List<TextView>
    private val engine: AstroHopEngine get() = viewModel.engine

    private var isExiting = false

    // Last values shown, so views are only touched when something changed
    private var shownPhase: AstroHopPhase? = null
    private var shownAltitudeText = ""
    private var shownScore = -1
    private var shownProgress = -1
    private var shownCombo = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            SystemBarStyle.dark(Color.TRANSPARENT),
            SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC

        binding = AstroHopActivityBinding.inflate(layoutInflater)
        setContentView(binding.root)
        viewModel = ViewModelProvider(this)[AstroHopViewModel::class.java]

        applyInsets()
        bindHud()
        bindStageSelect()
        bindPause()
        bindResultCard()
        refreshSettings()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = exitGame()
        })

        binding.gameView.attach(engine, { viewModel.reduceMotion }, ::render)
        render()
    }

    override fun onStart() {
        super.onStart()
        viewModel.onHaptic = ::performHaptic
    }

    override fun onResume() {
        super.onResume()
        viewModel.systemReduceMotion =
            Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        if (!isExiting) binding.gameView.start()
    }

    override fun onPause() {
        binding.gameView.stop()
        if (!isExiting) {
            viewModel.onBackgrounded()
            render()
        }
        super.onPause()
    }

    override fun onStop() {
        viewModel.onHaptic = null
        super.onStop()
    }

    /** Every Back control ends here: stops the loop and audio, then returns to the host app. */
    private fun exitGame() {
        if (isExiting) return
        isExiting = true
        binding.gameView.stop()
        viewModel.stopForExit()
        finish()
    }

    // region Setup

    private fun applyInsets() {
        val stageSelectTop = binding.stageSelect.root.paddingTop
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            binding.hud.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            binding.stageSelect.root.setPadding(bars.left, bars.top + stageSelectTop, bars.right, bars.bottom)
            binding.pause.root.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            binding.result.root.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    /** Runs a game command and shows its effect right away. */
    private fun View.onTap(action: () -> Unit) = setOnClickListener {
        if (!isExiting) {
            action()
            render()
        }
    }

    private fun bindHud() {
        binding.backButton.setOnClickListener { exitGame() }
        binding.muteButton.setOnClickListener {
            viewModel.toggleSound()
            refreshSettings()
        }
        binding.pauseButton.onTap { engine.openPause() }
        binding.laserRing.onTap { engine.fireLaser() }
    }

    private fun bindStageSelect() = with(binding.stageSelect) {
        stageTiles = listOf(
            stage1.root, stage2.root, stage3.root, stage4.root, stage5.root,
            stage6.root, stage7.root, stage8.root, stage9.root, stage10.root
        )
        stageTiles.forEachIndexed { index, tile ->
            tile.setOnClickListener {
                engine.selectStage(index)
                refreshStageSelect()
            }
        }
        endlessButton.setOnClickListener {
            engine.selectEndless()
            refreshStageSelect()
        }
        launchButton.onTap { engine.launchSelected() }
        stageSelectBackButton.setOnClickListener { exitGame() }
    }

    private fun bindPause() = with(binding.pause) {
        soundSwitch.setOnCheckedChangeListener { _, checked ->
            if (checked != viewModel.soundEnabled) viewModel.toggleSound()
            refreshSettings()
        }
        hapticsSwitch.setOnCheckedChangeListener { _, checked ->
            if (checked != viewModel.hapticsEnabled) viewModel.toggleHaptics()
        }
        reduceMotionSwitch.setOnCheckedChangeListener { _, checked ->
            if (checked != viewModel.reduceMotionOverride) viewModel.toggleReduceMotion()
        }
        resumeButton.onTap { engine.resumeGame() }
        pauseStagesButton.onTap { engine.returnToStageSelect() }
        pauseExitButton.setOnClickListener { exitGame() }
    }

    private fun bindResultCard() = with(binding.result) {
        resultBackButton.setOnClickListener { exitGame() }
        resultPrimaryButton.onTap {
            when (engine.phase) {
                AstroHopPhase.STAGE_CLEARED -> engine.advanceToNextStage()
                AstroHopPhase.GAME_OVER -> engine.launchSelected()
                else -> Unit
            }
        }
        resultStagesButton.onTap { engine.returnToStageSelect() }
    }

    // endregion

    // region Rendering

    /** Called every frame and after every command. */
    private fun render() {
        if (isExiting) return
        val phase = engine.phase
        if (phase != shownPhase) {
            shownPhase = phase
            showPhase(phase)
        }
        if (phase == AstroHopPhase.PLAYING || phase == AstroHopPhase.PAUSED) renderHud()
    }

    private fun showPhase(phase: AstroHopPhase) {
        val inRun = phase == AstroHopPhase.PLAYING || phase == AstroHopPhase.PAUSED
        val hasModal = phase == AstroHopPhase.PAUSED ||
            phase == AstroHopPhase.STAGE_CLEARED || phase == AstroHopPhase.GAME_OVER

        binding.altitudeCapsule.showIf(inRun)
        binding.scoreCapsule.showIf(inRun)
        binding.laserRing.showIf(phase == AstroHopPhase.PLAYING)
        binding.comboChip.visibility = View.GONE
        shownCombo = 1
        binding.stageSelect.root.showIf(phase == AstroHopPhase.STAGE_SELECT)

        // One modal at a time, by construction: each belongs to one phase
        binding.pause.root.showIf(phase == AstroHopPhase.PAUSED)
        binding.result.root.showIf(phase == AstroHopPhase.STAGE_CLEARED || phase == AstroHopPhase.GAME_OVER)
        val behindModal = if (hasModal) View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        else View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        binding.hud.importantForAccessibility = behindModal
        binding.gameView.importantForAccessibility = behindModal
        binding.gameView.setEdgeDragProtected(phase == AstroHopPhase.PLAYING)

        when (phase) {
            AstroHopPhase.STAGE_SELECT -> refreshStageSelect()
            AstroHopPhase.PLAYING -> Unit
            AstroHopPhase.PAUSED -> popIn(binding.pause.pauseCard)
            AstroHopPhase.STAGE_CLEARED -> {
                bindStageCleared()
                popIn(binding.result.resultCard)
            }
            AstroHopPhase.GAME_OVER -> {
                bindGameOver()
                popIn(binding.result.resultCard)
            }
        }
    }

    private fun renderHud() {
        val stats = engine.stats
        val altitudeText = if (engine.selectedMode.isEndless) {
            getString(R.string.astro_hop_hud_endless)
        } else {
            getString(
                R.string.astro_hop_hud_altitude,
                engine.currentStage.stageNumber, stats.altitude, stats.targetAltitude
            )
        }
        if (altitudeText != shownAltitudeText) {
            shownAltitudeText = altitudeText
            binding.altitudeText.text = altitudeText
        }
        val progress = (stats.progress * binding.altitudeProgress.max).roundToInt()
        if (progress != shownProgress) {
            shownProgress = progress
            binding.altitudeProgress.progress = progress
        }
        if (stats.score != shownScore) {
            shownScore = stats.score
            binding.scoreText.text = stats.score.toString()
        }
        binding.laserRing.setCharge(engine.laserAmmo, engine.rechargeFraction)

        val combo = if (engine.phase == AstroHopPhase.PLAYING) stats.comboMultiplier else 1
        if (combo != shownCombo) {
            binding.comboChip.showIf(combo >= 2)
            if (combo >= 2) {
                binding.comboChip.text = getString(R.string.astro_hop_combo, combo)
                if (combo > shownCombo) popIn(binding.comboChip)
            }
            shownCombo = combo
        }
    }

    private fun refreshStageSelect() = with(binding.stageSelect) {
        val stats = engine.stats
        val stage = engine.currentStage
        val endless = engine.selectedMode.isEndless
        stageInfoText.text = getString(R.string.astro_hop_stage_info, stage.name, stage.targetAltitude)
        bestText.text = getString(R.string.astro_hop_best, stats.bestScore, stats.bestAltitude)
        stageTiles.forEachIndexed { index, tile ->
            val unlocked = index <= stats.highestUnlockedStage
            val selected = engine.selectedMode == AstroHopMode.Stage(index)
            tile.text = if (unlocked) (index + 1).toString() else getString(R.string.astro_hop_lock)
            tile.contentDescription = getString(
                if (unlocked) R.string.astro_hop_stage_number else R.string.astro_hop_stage_locked, index + 1
            )
            tile.isEnabled = unlocked
            tile.isSelected = selected
            tile.background = tileBackground(index, unlocked, selected)
        }
        endlessButton.isEnabled = stats.isEndlessUnlocked
        endlessButton.isSelected = endless
        endlessButton.setText(
            if (stats.isEndlessUnlocked) R.string.astro_hop_endless else R.string.astro_hop_endless_locked
        )
        launchButton.text = if (endless) getString(R.string.astro_hop_launch_endless)
        else getString(R.string.astro_hop_launch_stage, stage.stageNumber)
    }

    private fun tileBackground(index: Int, unlocked: Boolean, selected: Boolean) = GradientDrawable().apply {
        val density = resources.displayMetrics.density
        val tint = AstroHopStageDefinition.forIndex(index).palette.platform
        cornerRadius = 12 * density
        setColor(
            when {
                !unlocked -> Color.WHITE.withAlpha(0.10f)
                selected -> tint.withAlpha(0.95f)
                else -> tint.withAlpha(0.45f)
            }
        )
        if (selected) setStroke((2.4f * density).roundToInt(), accentColor(R.color.astro_hop_amber))
        else setStroke(density.roundToInt(), Color.WHITE.withAlpha(0.28f))
    }

    private fun bindStageCleared() = with(binding.result) {
        val stats = engine.stats
        val number = engine.currentStage.stageNumber
        val isLast = number == AstroHopStageDefinition.TOTAL_STAGES
        resultTitle.text = if (isLast) getString(R.string.astro_hop_galaxy_cleared)
        else getString(R.string.astro_hop_stage_cleared, number)
        resultSubtitle.text = getString(R.string.astro_hop_cleared_summary, stats.score, stats.altitude)
        resultPrimaryButton.setText(if (isLast) R.string.astro_hop_play_endless else R.string.astro_hop_next_stage)
        setResultAccent(R.color.astro_hop_mint, R.drawable.astro_hop_card_mint)
    }

    private fun bindGameOver() = with(binding.result) {
        val stats = engine.stats
        val cause = getString(
            when (stats.cause) {
                AstroHopCause.FELL -> R.string.astro_hop_cause_fell
                AstroHopCause.HAZARD -> R.string.astro_hop_cause_hazard
                AstroHopCause.GATE -> R.string.astro_hop_cause_gate
            }
        )
        resultTitle.setText(R.string.astro_hop_game_over)
        resultSubtitle.text = getString(R.string.astro_hop_game_over_summary, cause, stats.score, stats.bestScore)
        resultPrimaryButton.setText(R.string.astro_hop_try_again)
        setResultAccent(R.color.astro_hop_coral, R.drawable.astro_hop_card_coral)
    }

    private fun setResultAccent(colorRes: Int, cardRes: Int) = with(binding.result) {
        val accent = accentColor(colorRes)
        resultTitle.setTextColor(accent)
        resultPrimaryButton.backgroundTintList = ColorStateList.valueOf(accent)
        resultCard.setBackgroundResource(cardRes)
    }

    private fun refreshSettings() {
        val sound = viewModel.soundEnabled
        binding.muteButton.setImageResource(
            if (sound) R.drawable.astro_hop_ic_sound_on else R.drawable.astro_hop_ic_sound_off
        )
        binding.muteButton.contentDescription =
            getString(if (sound) R.string.astro_hop_mute else R.string.astro_hop_unmute)
        binding.pause.soundSwitch.isChecked = sound
        binding.pause.hapticsSwitch.isChecked = viewModel.hapticsEnabled
        binding.pause.reduceMotionSwitch.isChecked = viewModel.reduceMotionOverride
    }

    private fun popIn(view: View) {
        view.animate().cancel()
        if (viewModel.reduceMotion) {
            view.scaleX = 1f
            view.scaleY = 1f
            return
        }
        view.scaleX = 0.85f
        view.scaleY = 0.85f
        view.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(OvershootInterpolator()).start()
    }

    // endregion

    private fun performHaptic(haptic: AstroHopHaptic) {
        val hasResultTypes = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        binding.root.performHapticFeedback(
            when (haptic) {
                AstroHopHaptic.LIGHT -> HapticFeedbackConstants.KEYBOARD_TAP
                AstroHopHaptic.MEDIUM -> HapticFeedbackConstants.VIRTUAL_KEY
                AstroHopHaptic.HEAVY -> HapticFeedbackConstants.LONG_PRESS
                AstroHopHaptic.SUCCESS ->
                    if (hasResultTypes) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS
                AstroHopHaptic.ERROR ->
                    if (hasResultTypes) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
            }
        )
    }

    private fun View.showIf(shown: Boolean) {
        visibility = if (shown) View.VISIBLE else View.GONE
    }

    private fun Int.withAlpha(alpha: Float): Int = (this and 0xFFFFFF) or ((alpha * 255).roundToInt() shl 24)

    private fun accentColor(id: Int): Int = ContextCompat.getColor(this, id)
}
