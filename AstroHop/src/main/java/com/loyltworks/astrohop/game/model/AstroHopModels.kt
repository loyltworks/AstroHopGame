package com.loyltworks.astrohop.game.model

enum class AstroHopPhase { STAGE_SELECT, PLAYING, PAUSED, STAGE_CLEARED, GAME_OVER }

sealed class AstroHopMode {
    data class Stage(val index: Int) : AstroHopMode()
    object Endless : AstroHopMode()

    val isEndless: Boolean get() = this is Endless
    val stageIndex: Int? get() = (this as? Stage)?.index
}

enum class AstroHopPlatformKind { SOLID, MOVING, CRUMBLE, SLIPPERY, BLINK }

class AstroHopPlatform(
    val id: Int,
    var x: Float,
    var y: Float,
    val width: Float,
    val kind: AstroHopPlatformKind,
    var vx: Float = 0f,
    val hasSpring: Boolean = false
) {
    var isBroken = false
    var blinkPhase = 0f
    var blinkAlpha = 1f
}

enum class AstroHopHazardKind { BUG, DRONE, PULSING_GATE }

class AstroHopHazard(
    val id: Int,
    var x: Float,
    var y: Float,
    val kind: AstroHopHazardKind,
    var vx: Float = 0f
) {
    val baseY = y
    var phase = 0f
    var gateClosed = true
    var isAlive = true
}

enum class AstroHopPowerUpKind { SPRING, SHIELD, ROCKET }

class AstroHopPowerUp(
    val id: Int,
    val x: Float,
    var y: Float,
    val kind: AstroHopPowerUpKind
) {
    val baseY = y
    var phase = 0f
    var isCollected = false
}

class AstroHopProjectile(val id: Int, val x: Float, var y: Float) {
    var isAlive = true
}

class AstroHopParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val maxLife: Float,
    val color: Int
) {
    var life = maxLife
}

class AstroHopStar(val xFrac: Float, val yFrac: Float, val size: Float)

enum class AstroHopCause { FELL, HAZARD, GATE }

class AstroHopStats {
    var score = 0
    var bestScore = 0
    var altitude = 0
    var targetAltitude = 1200
    var bestAltitude = 0
    var comboStreak = 0

    /** Zero-based index of the highest playable stage; [AstroHopStageDefinition.TOTAL_STAGES] once all are cleared. */
    var highestUnlockedStage = 0
    var isEndlessUnlocked = false
    var isNewBest = false
    var cause = AstroHopCause.FELL

    val comboMultiplier: Int
        get() = when {
            comboStreak >= AstroHopConfig.COMBO_X5_THRESHOLD -> 5
            comboStreak >= AstroHopConfig.COMBO_X3_THRESHOLD -> 3
            comboStreak >= AstroHopConfig.COMBO_X2_THRESHOLD -> 2
            else -> 1
        }

    val progress: Float
        get() = if (targetAltitude <= 0) 0f else (altitude.toFloat() / targetAltitude).coerceAtMost(1f)
}

enum class AstroHopSound {
    UI_CLICK, BOUNCE, SPRING, CRUMBLE, LASER, BLAST, SHIELD, SHIELD_BREAK, ROCKET, STAGE_CLEAR, GAME_OVER
}

enum class AstroHopHaptic { LIGHT, MEDIUM, HEAVY, SUCCESS, ERROR }
