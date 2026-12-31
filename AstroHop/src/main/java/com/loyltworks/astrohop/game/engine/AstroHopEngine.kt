package com.loyltworks.astrohop.game.engine

import com.loyltworks.astrohop.game.data.AstroHopStore
import com.loyltworks.astrohop.game.model.AstroHopCause
import com.loyltworks.astrohop.game.model.AstroHopConfig
import com.loyltworks.astrohop.game.model.AstroHopHaptic
import com.loyltworks.astrohop.game.model.AstroHopHazard
import com.loyltworks.astrohop.game.model.AstroHopHazardKind
import com.loyltworks.astrohop.game.model.AstroHopMode
import com.loyltworks.astrohop.game.model.AstroHopParticle
import com.loyltworks.astrohop.game.model.AstroHopPhase
import com.loyltworks.astrohop.game.model.AstroHopPlatform
import com.loyltworks.astrohop.game.model.AstroHopPlatformKind
import com.loyltworks.astrohop.game.model.AstroHopPowerUp
import com.loyltworks.astrohop.game.model.AstroHopPowerUpKind
import com.loyltworks.astrohop.game.model.AstroHopProjectile
import com.loyltworks.astrohop.game.model.AstroHopSound
import com.loyltworks.astrohop.game.model.AstroHopStageDefinition
import com.loyltworks.astrohop.game.model.AstroHopStar
import com.loyltworks.astrohop.game.model.AstroHopStats
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Where the engine sends sound and vibration cues. */
interface AstroHopFeedback {
    fun play(sound: AstroHopSound)
    fun haptic(haptic: AstroHopHaptic)
}

/**
 * The game itself: physics, collisions, spawning, camera, combo and progression.
 *
 * Port of the simulation half of `AstroHopVM.swift`. It has no Android dependencies, so it runs in
 * plain JUnit tests. Main thread only. Y grows downwards and climbing makes Y negative, as on iOS.
 */
class AstroHopEngine(
    private val store: AstroHopStore,
    private val feedback: AstroHopFeedback,
    private val random: Random = Random.Default
) {
    var phase = AstroHopPhase.STAGE_SELECT
        private set
    var selectedMode: AstroHopMode = AstroHopMode.Stage(0)
        private set
    val stats = AstroHopStats()

    // Player
    var playerX = 195f
        internal set
    var playerY = 580f
        internal set
    var playerVY = 0f
        internal set
    var squashX = 1f
        private set
    var squashY = 1f
        private set
    var hasShield = false
        internal set
    var rocketRemaining = 0f
        internal set
    var invulnRemaining = 0f
        internal set

    // Laser
    var laserAmmo = AstroHopConfig.MAX_LASER_AMMO
        private set
    private var laserRechargeElapsed = 0f

    // World
    var cameraTopY = 0f
        private set
    val platforms = ArrayList<AstroHopPlatform>()
    val hazards = ArrayList<AstroHopHazard>()
    val powerUps = ArrayList<AstroHopPowerUp>()
    val projectiles = ArrayList<AstroHopProjectile>()
    val particles = ArrayList<AstroHopParticle>()
    val stars: List<AstroHopStar> = List(42) {
        AstroHopStar(
            xFrac = rand(0.04f, 0.96f),
            yFrac = rand(0.02f, 0.98f),
            size = rand(1.8f, 4f)
        )
    }

    var canvasWidth = AstroHopConfig.LOGICAL_WIDTH
        private set
    var canvasHeight = 780f
        private set

    private var worldStartY = 600f
    private var highestPlatformY = 600f
    private var nextId = 1
    private var lastTickNanos: Long? = null
    private var lastLandedId: Int? = null
    private var comboBonusMilestone = 0
    private var lastDragX: Float? = null

    val currentStage: AstroHopStageDefinition
        get() = AstroHopStageDefinition.forIndex(selectedMode.stageIndex ?: (stats.altitude / 500))

    val rechargeFraction: Float
        get() = if (laserAmmo >= AstroHopConfig.MAX_LASER_AMMO) 1f
        else min(1f, laserRechargeElapsed / AstroHopConfig.LASER_RECHARGE_SECONDS)

    init {
        val total = AstroHopStageDefinition.TOTAL_STAGES
        val unlocked = store.unlockedStage.coerceIn(0, total)
        stats.bestScore = store.bestScore
        stats.bestAltitude = store.bestAltitude
        stats.highestUnlockedStage = unlocked
        stats.isEndlessUnlocked = unlocked >= total
        selectedMode = AstroHopMode.Stage(min(unlocked, total - 1))
        resetWorld()
    }

    // region Commands

    fun updateCanvasSize(width: Float, height: Float) {
        if (width <= 0f || height <= 0f) return
        if (abs(canvasWidth - width) > 2f || abs(canvasHeight - height) > 2f) {
            canvasWidth = width
            canvasHeight = height
            if (phase == AstroHopPhase.STAGE_SELECT) resetWorld()
        }
    }

    fun selectStage(index: Int) {
        if (index !in 0 until AstroHopStageDefinition.TOTAL_STAGES || index > stats.highestUnlockedStage) return
        feedback.play(AstroHopSound.UI_CLICK)
        selectedMode = AstroHopMode.Stage(index)
        resetWorld()
    }

    fun selectEndless() {
        if (!stats.isEndlessUnlocked) return
        feedback.play(AstroHopSound.UI_CLICK)
        selectedMode = AstroHopMode.Endless
        resetWorld()
    }

    fun launchSelected() {
        feedback.play(AstroHopSound.SPRING)
        resetWorld()
        phase = AstroHopPhase.PLAYING
        playerVY = AstroHopConfig.NORMAL_BOUNCE_VY
        lastTickNanos = null
    }

    fun openPause() {
        if (phase != AstroHopPhase.PLAYING) return
        feedback.play(AstroHopSound.UI_CLICK)
        pauseSilently()
    }

    /** Pause without a click sound, for when the app goes to the background. */
    fun pauseSilently() {
        if (phase == AstroHopPhase.PLAYING) phase = AstroHopPhase.PAUSED
        lastTickNanos = null
        lastDragX = null
    }

    fun resumeGame() {
        if (phase != AstroHopPhase.PAUSED) return
        feedback.play(AstroHopSound.UI_CLICK)
        phase = AstroHopPhase.PLAYING
        lastTickNanos = null
    }

    fun returnToStageSelect() {
        feedback.play(AstroHopSound.UI_CLICK)
        phase = AstroHopPhase.STAGE_SELECT
        resetWorld()
        lastTickNanos = null
    }

    fun advanceToNextStage() {
        feedback.play(AstroHopSound.UI_CLICK)
        val index = selectedMode.stageIndex
        selectedMode = if (index != null && index + 1 < AstroHopStageDefinition.TOTAL_STAGES) {
            AstroHopMode.Stage(index + 1)
        } else {
            AstroHopMode.Endless
        }
        launchSelected()
    }

    fun stopForExit() {
        lastTickNanos = null
        phase = AstroHopPhase.STAGE_SELECT
    }

    fun handleDragChanged(x: Float) {
        if (phase != AstroHopPhase.PLAYING) return
        val previous = lastDragX
        lastDragX = x
        if (previous == null) return
        var nx = playerX + (x - previous) * AstroHopConfig.DRAG_SENSITIVITY
        if (nx < 0f) nx += canvasWidth
        if (nx > canvasWidth) nx -= canvasWidth
        playerX = nx
    }

    fun handleDragEnded() {
        lastDragX = null
    }

    fun fireLaser() {
        if (phase != AstroHopPhase.PLAYING || laserAmmo <= 0) return
        laserAmmo -= 1
        projectiles.add(AstroHopProjectile(allocId(), playerX, playerY - 26f))
        feedback.play(AstroHopSound.LASER)
        feedback.haptic(AstroHopHaptic.LIGHT)
    }

    // endregion

    // region Simulation

    /** Advances to [frameTimeNanos]; the first call after a start or resume only sets the clock. */
    fun step(frameTimeNanos: Long, reduceMotion: Boolean) {
        val last = lastTickNanos
        lastTickNanos = frameTimeNanos
        if (last == null) return
        val dt = ((frameTimeNanos - last) / 1_000_000_000f).coerceIn(0f, AstroHopConfig.MAX_FRAME_DELTA)
        if (dt > 0f) advance(dt, reduceMotion)
    }

    internal fun advance(dt: Float, reduceMotion: Boolean) {
        stepParticles(dt)
        if (phase != AstroHopPhase.PLAYING) return

        stepLaserRecharge(dt)

        if (invulnRemaining > 0f) invulnRemaining = max(0f, invulnRemaining - dt)
        if (rocketRemaining > 0f) {
            rocketRemaining = max(0f, rocketRemaining - dt)
            playerVY = AstroHopConfig.ROCKET_VY
        }

        val prevFootY = playerY + AstroHopConfig.FOOT_OFFSET
        if (rocketRemaining <= 0f) {
            playerVY = min(AstroHopConfig.MAX_FALL_SPEED, playerVY + AstroHopConfig.GRAVITY * dt)
        }
        playerY += playerVY * dt

        stepPlatforms(dt)
        if (playerVY > 0f && rocketRemaining <= 0f) {
            bounceOnPlatform(prevFootY, playerY + AstroHopConfig.FOOT_OFFSET, reduceMotion)
        }

        // Recover squash-and-stretch smoothly
        squashX += (1f - squashX) * min(1f, dt * 10f)
        squashY += (1f - squashY) * min(1f, dt * 10f)

        stepPowerUps(dt)
        stepProjectiles(dt, reduceMotion)
        if (stepHazards(dt, reduceMotion)) return

        // Upward-only camera
        val anchor = canvasHeight * 0.42f
        if (playerY < cameraTopY + anchor) cameraTopY = playerY - anchor

        updateRecords()

        if (!selectedMode.isEndless && stats.altitude >= stats.targetAltitude) {
            clearStage()
            return
        }

        if (playerY > cameraTopY + canvasHeight + 64f) {
            endRun(AstroHopCause.FELL)
            return
        }

        generateAhead(cameraTopY - AstroHopConfig.SPAWN_LOOK_AHEAD)
        val cullY = cameraTopY + canvasHeight + 120f
        platforms.removeAll { it.y > cullY }
        hazards.removeAll { !it.isAlive || it.y > cullY }
        powerUps.removeAll { it.isCollected || it.y > cullY }
        projectiles.removeAll { !it.isAlive }
    }

    private fun stepLaserRecharge(dt: Float) {
        if (laserAmmo < AstroHopConfig.MAX_LASER_AMMO) {
            laserRechargeElapsed += dt
            if (laserRechargeElapsed >= AstroHopConfig.LASER_RECHARGE_SECONDS) {
                laserRechargeElapsed -= AstroHopConfig.LASER_RECHARGE_SECONDS
                laserAmmo += 1
            }
        } else {
            laserRechargeElapsed = 0f
        }
    }

    private fun stepPlatforms(dt: Float) {
        for (p in platforms) {
            if (p.kind == AstroHopPlatformKind.MOVING && !p.isBroken) {
                val minX = 16f + p.width * 0.5f
                val maxX = canvasWidth - 16f - p.width * 0.5f
                p.x += p.vx * dt
                if (p.x < minX) { p.x = minX; p.vx = abs(p.vx) }
                if (p.x > maxX) { p.x = maxX; p.vx = -abs(p.vx) }
            }
            if (p.kind == AstroHopPlatformKind.BLINK) {
                p.blinkPhase += dt
                p.blinkAlpha = if (sin(p.blinkPhase * 2.2f) > -0.35f) 1f else 0.14f
            }
            if (p.isBroken) p.y += 280f * dt
        }
    }

    private fun bounceOnPlatform(prevFootY: Float, currFootY: Float, reduceMotion: Boolean) {
        for (p in platforms) {
            if (p.isBroken) continue
            if (p.kind == AstroHopPlatformKind.BLINK && p.blinkAlpha < 0.5f) continue
            val reach = p.width * 0.5f + 14f
            // Also test the wrapped positions, so a ledge at one edge catches a player at the other
            val hitX = abs(playerX - p.x) <= reach ||
                abs(playerX - canvasWidth - p.x) <= reach ||
                abs(playerX + canvasWidth - p.x) <= reach
            if (!hitX || prevFootY > p.y + 12f || currFootY < p.y - 4f) continue

            playerY = p.y - AstroHopConfig.FOOT_OFFSET
            scoreLanding(p)

            when {
                p.hasSpring -> {
                    playerVY = AstroHopConfig.SPRING_BOUNCE_VY
                    invulnRemaining = max(invulnRemaining, 0.9f)
                    if (!reduceMotion) { squash(0.76f, 1.28f); spawnParticles(p.x, p.y, 10, AMBER) }
                    feedback.play(AstroHopSound.SPRING)
                    feedback.haptic(AstroHopHaptic.MEDIUM)
                }
                p.kind == AstroHopPlatformKind.CRUMBLE -> {
                    p.isBroken = true
                    playerVY = AstroHopConfig.NORMAL_BOUNCE_VY
                    if (!reduceMotion) { squash(1.24f, 0.78f); spawnParticles(p.x, p.y, 8, ORANGE) }
                    feedback.play(AstroHopSound.CRUMBLE)
                    feedback.haptic(AstroHopHaptic.LIGHT)
                }
                p.kind == AstroHopPlatformKind.SLIPPERY -> {
                    playerVY = AstroHopConfig.NORMAL_BOUNCE_VY * 0.88f
                    if (!reduceMotion) { squash(1.18f, 0.84f); spawnParticles(playerX, p.y, 6, CYAN) }
                    feedback.play(AstroHopSound.BOUNCE)
                }
                else -> {
                    playerVY = AstroHopConfig.NORMAL_BOUNCE_VY
                    if (!reduceMotion) squash(1.22f, 0.80f)
                    feedback.play(AstroHopSound.BOUNCE)
                    feedback.haptic(AstroHopHaptic.LIGHT)
                }
            }
            return
        }
    }

    private fun scoreLanding(p: AstroHopPlatform) {
        if (p.id == lastLandedId) {
            stats.comboStreak = 0
            comboBonusMilestone = 0
            return
        }
        lastLandedId = p.id
        stats.comboStreak += 1
        stats.score += 10 * stats.comboMultiplier
        // Every 8 ledges in a row grants one bonus shot
        val milestone = stats.comboStreak / AstroHopConfig.COMBO_X3_THRESHOLD
        if (milestone > comboBonusMilestone) {
            comboBonusMilestone = milestone
            if (laserAmmo < AstroHopConfig.MAX_LASER_AMMO) laserAmmo += 1
        }
    }

    private fun stepPowerUps(dt: Float) {
        for (item in powerUps) {
            if (item.isCollected) continue
            item.phase += dt * 3.4f
            item.y = item.baseY + sin(item.phase) * 4f
            if (hypot(playerX - item.x, playerY - item.y) >= 34f) continue
            item.isCollected = true
            stats.score += 50 * stats.comboMultiplier
            when (item.kind) {
                AstroHopPowerUpKind.SHIELD -> {
                    hasShield = true
                    feedback.play(AstroHopSound.SHIELD)
                }
                AstroHopPowerUpKind.ROCKET -> {
                    rocketRemaining = AstroHopConfig.ROCKET_DURATION
                    feedback.play(AstroHopSound.ROCKET)
                }
                AstroHopPowerUpKind.SPRING -> {
                    playerVY = AstroHopConfig.SPRING_BOUNCE_VY
                    feedback.play(AstroHopSound.SPRING)
                }
            }
            feedback.haptic(AstroHopHaptic.MEDIUM)
        }
    }

    private fun stepProjectiles(dt: Float, reduceMotion: Boolean) {
        for (shot in projectiles) {
            if (!shot.isAlive) continue
            shot.y += AstroHopConfig.PROJECTILE_SPEED * dt
            if (shot.y < cameraTopY - 40f) {
                shot.isAlive = false
                continue
            }
            for (h in hazards) {
                if (!h.isAlive || abs(shot.x - h.x) >= 28f || abs(shot.y - h.y) >= 24f) continue
                shot.isAlive = false
                h.isAlive = false
                stats.score += 60 * stats.comboMultiplier
                if (!reduceMotion) spawnParticles(h.x, h.y, 12, CORAL)
                feedback.play(AstroHopSound.BLAST)
                feedback.haptic(AstroHopHaptic.MEDIUM)
                break
            }
        }
    }

    /** Returns true when a hazard ended the run. */
    private fun stepHazards(dt: Float, reduceMotion: Boolean): Boolean {
        for (h in hazards) {
            if (!h.isAlive) continue
            h.phase += dt * 2.5f
            when (h.kind) {
                AstroHopHazardKind.DRONE -> {
                    h.x += h.vx * dt
                    if (h.x < 30f) { h.x = 30f; h.vx = abs(h.vx) }
                    if (h.x > canvasWidth - 30f) { h.x = canvasWidth - 30f; h.vx = -abs(h.vx) }
                }
                AstroHopHazardKind.PULSING_GATE -> {
                    h.gateClosed = sin(h.phase * 1.1f) > -0.1f
                    if (!h.gateClosed) continue
                }
                AstroHopHazardKind.BUG -> h.y = h.baseY + sin(h.phase) * 5f
            }

            val halfWidth = if (h.kind == AstroHopHazardKind.PULSING_GATE) 48f else 22f
            if (abs(playerX - h.x) >= halfWidth || abs(playerY - h.y) >= 24f) continue

            if (rocketRemaining > 0f || invulnRemaining > 0f) {
                h.isAlive = false
                stats.score += 40
                feedback.play(AstroHopSound.BLAST)
            } else if (hasShield) {
                hasShield = false
                invulnRemaining = 1f
                h.isAlive = false
                stats.comboStreak = 0
                comboBonusMilestone = 0
                if (!reduceMotion) spawnParticles(playerX, playerY, 14, CYAN)
                feedback.play(AstroHopSound.SHIELD_BREAK)
                feedback.haptic(AstroHopHaptic.HEAVY)
            } else {
                endRun(if (h.kind == AstroHopHazardKind.PULSING_GATE) AstroHopCause.GATE else AstroHopCause.HAZARD)
                return true
            }
        }
        return false
    }

    private fun updateRecords() {
        val altitude = max(0, (worldStartY - playerY).toInt())
        if (altitude > stats.altitude) {
            stats.altitude = altitude
            if (altitude > stats.bestAltitude) stats.bestAltitude = altitude
        }
        if (stats.score > stats.bestScore) {
            stats.bestScore = stats.score
            stats.isNewBest = true
        }
    }

    /**
     * Writes records to storage. iOS does this on every frame that beats a record; here it happens
     * when a run ends, is paused or is left, which avoids 60 disk writes a second.
     */
    fun saveRecords() {
        if (stats.bestScore > store.bestScore) store.bestScore = stats.bestScore
        if (stats.bestAltitude > store.bestAltitude) store.bestAltitude = stats.bestAltitude
    }

    private fun clearStage() {
        selectedMode.stageIndex?.let { index ->
            val total = AstroHopStageDefinition.TOTAL_STAGES
            val unlocked = max(stats.highestUnlockedStage, min(total, index + 1))
            stats.highestUnlockedStage = unlocked
            stats.isEndlessUnlocked = unlocked >= total
            store.unlockedStage = unlocked
        }
        saveRecords()
        phase = AstroHopPhase.STAGE_CLEARED
        feedback.play(AstroHopSound.STAGE_CLEAR)
        feedback.haptic(AstroHopHaptic.SUCCESS)
    }

    private fun endRun(cause: AstroHopCause) {
        stats.cause = cause
        updateRecords()
        saveRecords()
        phase = AstroHopPhase.GAME_OVER
        feedback.play(AstroHopSound.GAME_OVER)
        feedback.haptic(AstroHopHaptic.ERROR)
    }

    // endregion

    // region World building

    private fun resetWorld() {
        saveRecords()
        stats.altitude = 0
        stats.score = 0
        stats.comboStreak = 0
        stats.targetAltitude = currentStage.targetAltitude
        stats.isNewBest = false
        platforms.clear()
        hazards.clear()
        powerUps.clear()
        projectiles.clear()
        particles.clear()
        hasShield = false
        rocketRemaining = 0f
        invulnRemaining = 0f
        laserAmmo = AstroHopConfig.MAX_LASER_AMMO
        laserRechargeElapsed = 0f
        comboBonusMilestone = 0
        lastDragX = null
        squash(1f, 1f)
        cameraTopY = 0f
        worldStartY = canvasHeight * 0.78f
        playerX = canvasWidth * 0.5f
        playerY = worldStartY - AstroHopConfig.FOOT_OFFSET
        playerVY = -440f

        val starter = AstroHopPlatform(allocId(), playerX, worldStartY, 128f, AstroHopPlatformKind.SOLID)
        platforms.add(starter)
        lastLandedId = starter.id
        highestPlatformY = worldStartY
        generateAhead(cameraTopY - AstroHopConfig.SPAWN_LOOK_AHEAD)
    }

    private fun generateAhead(targetY: Float) {
        val def = currentStage
        while (highestPlatformY > targetY) {
            val gap = rand(def.gapMin, def.gapMax)
            val y = highestPlatformY - gap
            val w = rand(def.widthMin, def.widthMax)
            val x = rand(18f + w * 0.5f, max(20f + w * 0.5f, canvasWidth - 18f - w * 0.5f))
            val kind = pickPlatformKind(def)

            val vx = if (kind == AstroHopPlatformKind.MOVING) randomSign() * 78f else 0f
            val canHoldSpring = kind == AstroHopPlatformKind.SOLID || kind == AstroHopPlatformKind.MOVING
            val hasSpring = canHoldSpring && rand(0f, 1f) < def.springChance
            platforms.add(AstroHopPlatform(allocId(), x, y, w, kind, vx, hasSpring))

            if (!hasSpring && kind == AstroHopPlatformKind.SOLID) {
                val roll = rand(0f, 1f)
                if (roll < def.rocketChance) {
                    powerUps.add(AstroHopPowerUp(allocId(), x, y - 28f, AstroHopPowerUpKind.ROCKET))
                } else if (roll < def.rocketChance + def.shieldChance) {
                    powerUps.add(AstroHopPowerUp(allocId(), x, y - 28f, AstroHopPowerUpKind.SHIELD))
                }
            }

            if (worldStartY - y > 260f) spawnHazard(def, y - gap * 0.5f)
            highestPlatformY = y
        }
    }

    private fun pickPlatformKind(def: AstroHopStageDefinition): AstroHopPlatformKind {
        val roll = rand(0f, 1f)
        val crumble = def.crumbleChance
        val moving = crumble + def.movingChance
        val slippery = moving + def.slipperyChance
        val blink = slippery + def.blinkChance
        return when {
            roll < crumble -> AstroHopPlatformKind.CRUMBLE
            roll < moving -> AstroHopPlatformKind.MOVING
            roll < slippery -> AstroHopPlatformKind.SLIPPERY
            roll < blink -> AstroHopPlatformKind.BLINK
            else -> AstroHopPlatformKind.SOLID
        }
    }

    private fun spawnHazard(def: AstroHopStageDefinition, y: Float) {
        val roll = rand(0f, 1f)
        val gate = def.gateChance
        val drone = gate + def.droneChance
        val bug = drone + def.bugChance
        when {
            roll < gate ->
                hazards.add(AstroHopHazard(allocId(), canvasWidth * 0.5f, y, AstroHopHazardKind.PULSING_GATE))
            roll < drone ->
                hazards.add(
                    AstroHopHazard(
                        allocId(), rand(60f, canvasWidth - 60f), y, AstroHopHazardKind.DRONE, vx = randomSign() * 86f
                    )
                )
            roll < bug ->
                hazards.add(AstroHopHazard(allocId(), rand(50f, canvasWidth - 50f), y, AstroHopHazardKind.BUG))
        }
    }

    private fun spawnParticles(x: Float, y: Float, count: Int, color: Int) {
        repeat(count) {
            val angle = rand(0f, TWO_PI)
            val speed = rand(45f, 185f)
            particles.add(
                AstroHopParticle(
                    x, y, cos(angle) * speed, sin(angle) * speed,
                    radius = rand(2f, 4.5f), maxLife = rand(0.25f, 0.52f), color = color
                )
            )
        }
    }

    private fun stepParticles(dt: Float) {
        for (p in particles) {
            p.life -= dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy += 200f * dt
        }
        particles.removeAll { it.life <= 0f }
    }

    // endregion

    private fun squash(x: Float, y: Float) {
        squashX = x
        squashY = y
    }

    private fun allocId(): Int = nextId++

    private fun rand(from: Float, to: Float): Float = from + random.nextFloat() * (to - from)

    private fun randomSign(): Float = if (random.nextBoolean()) 1f else -1f

    private companion object {
        const val TWO_PI = (PI * 2).toFloat()
        val AMBER = 0xFFFBBF24.toInt()
        val ORANGE = 0xFFFB923C.toInt()
        val CYAN = 0xFF22D3EE.toInt()
        val CORAL = 0xFFFB7185.toInt()
    }
}
