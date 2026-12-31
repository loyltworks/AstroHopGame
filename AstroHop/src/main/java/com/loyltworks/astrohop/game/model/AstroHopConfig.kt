package com.loyltworks.astrohop.game.model

/**
 * Tuning constants, 1:1 with `AstroHopConfig.swift`.
 *
 * All distances are logical units (1 unit = 1 pt on a 390 pt wide iPhone). The game view scales
 * the logical playfield to the real screen, so gameplay is the same on every device.
 */
object AstroHopConfig {
    const val LOGICAL_WIDTH = 390f

    /** Shortest playfield allowed; wide windows get a wider field instead of a squashed one. */
    const val MIN_LOGICAL_HEIGHT = 640f

    const val MAX_FRAME_DELTA = 1f / 30f
    const val GRAVITY = 1180f
    const val NORMAL_BOUNCE_VY = -610f
    const val SPRING_BOUNCE_VY = -1140f
    const val ROCKET_VY = -880f
    const val MAX_FALL_SPEED = 920f
    const val PLATFORM_HEIGHT = 16f
    const val FOOT_OFFSET = 26f
    const val MAX_LASER_AMMO = 5
    const val LASER_RECHARGE_SECONDS = 3f
    const val PROJECTILE_SPEED = -820f
    const val ROCKET_DURATION = 2.6f
    const val COMBO_X2_THRESHOLD = 4
    const val COMBO_X3_THRESHOLD = 8
    const val COMBO_X5_THRESHOLD = 14
    const val SPAWN_LOOK_AHEAD = 900f
    const val DRAG_SENSITIVITY = 1.15f
}

/** Colours are opaque ARGB ints. */
class AstroHopPalette(
    val sky: IntArray,
    val platform: Int,
    val accent: Int,
    val isDark: Boolean
)

class AstroHopStageDefinition(
    val index: Int,
    val name: String,
    val targetAltitude: Int,
    val palette: AstroHopPalette,
    val gapMin: Float,
    val gapMax: Float,
    val widthMin: Float,
    val widthMax: Float,
    val movingChance: Float,
    val crumbleChance: Float,
    val slipperyChance: Float,
    val blinkChance: Float,
    val bugChance: Float,
    val droneChance: Float,
    val gateChance: Float,
    val springChance: Float,
    val shieldChance: Float,
    val rocketChance: Float
) {
    val stageNumber: Int get() = index + 1

    companion object {
        const val TOTAL_STAGES = 10

        /** Adds full alpha to a 0xRRGGBB literal. */
        private val Int.rgb: Int get() = this or (0xFF shl 24)

        val stages: List<AstroHopStageDefinition> = listOf(
            AstroHopStageDefinition(
                index = 0, name = "Sky Launch", targetAltitude = 1200,
                palette = AstroHopPalette(intArrayOf(0x38BDF8.rgb, 0xBAE6FD.rgb, 0xFEF3C7.rgb), platform = 0x10B981.rgb, accent = 0x22D3EE.rgb, isDark = false),
                gapMin = 56f, gapMax = 84f, widthMin = 74f, widthMax = 96f,
                movingChance = 0.08f, crumbleChance = 0.08f, slipperyChance = 0f, blinkChance = 0f,
                bugChance = 0f, droneChance = 0f, gateChance = 0f,
                springChance = 0.14f, shieldChance = 0.05f, rocketChance = 0.03f
            ),
            AstroHopStageDefinition(
                index = 1, name = "Cloudline", targetAltitude = 1600,
                palette = AstroHopPalette(intArrayOf(0x0EA5E9.rgb, 0x7DD3FC.rgb, 0xFDE68A.rgb), platform = 0x34D399.rgb, accent = 0x34D399.rgb, isDark = false),
                gapMin = 60f, gapMax = 92f, widthMin = 68f, widthMax = 90f,
                movingChance = 0.14f, crumbleChance = 0.12f, slipperyChance = 0f, blinkChance = 0f,
                bugChance = 0f, droneChance = 0f, gateChance = 0f,
                springChance = 0.12f, shieldChance = 0.06f, rocketChance = 0.03f
            ),
            AstroHopStageDefinition(
                index = 2, name = "Stratosphere", targetAltitude = 2000,
                palette = AstroHopPalette(intArrayOf(0x0284C7.rgb, 0x38BDF8.rgb, 0xC4B5FD.rgb), platform = 0x22D3EE.rgb, accent = 0xFBBF24.rgb, isDark = true),
                gapMin = 64f, gapMax = 98f, widthMin = 64f, widthMax = 86f,
                movingChance = 0.18f, crumbleChance = 0.14f, slipperyChance = 0f, blinkChance = 0f,
                bugChance = 0.09f, droneChance = 0f, gateChance = 0f,
                springChance = 0.11f, shieldChance = 0.06f, rocketChance = 0.03f
            ),
            AstroHopStageDefinition(
                index = 3, name = "Sunset Orbit", targetAltitude = 2400,
                palette = AstroHopPalette(intArrayOf(0x7C2D12.rgb, 0xEA580C.rgb, 0xFDE68A.rgb), platform = 0xFBBF24.rgb, accent = 0xFBBF24.rgb, isDark = true),
                gapMin = 68f, gapMax = 102f, widthMin = 60f, widthMax = 82f,
                movingChance = 0.20f, crumbleChance = 0.15f, slipperyChance = 0f, blinkChance = 0f,
                bugChance = 0.12f, droneChance = 0f, gateChance = 0f,
                springChance = 0.10f, shieldChance = 0.06f, rocketChance = 0.03f
            ),
            AstroHopStageDefinition(
                index = 4, name = "Meteor Belt", targetAltitude = 2800,
                palette = AstroHopPalette(intArrayOf(0x1E1B4B.rgb, 0x4C1D95.rgb, 0xFB7185.rgb), platform = 0xA78BFA.rgb, accent = 0xFB7185.rgb, isDark = true),
                gapMin = 70f, gapMax = 106f, widthMin = 58f, widthMax = 78f,
                movingChance = 0.22f, crumbleChance = 0.16f, slipperyChance = 0f, blinkChance = 0f,
                bugChance = 0.10f, droneChance = 0.09f, gateChance = 0f,
                springChance = 0.09f, shieldChance = 0.06f, rocketChance = 0.03f
            ),
            AstroHopStageDefinition(
                index = 5, name = "Neon Nebula", targetAltitude = 3300,
                palette = AstroHopPalette(intArrayOf(0x0F172A.rgb, 0x312E81.rgb, 0x22D3EE.rgb), platform = 0x22D3EE.rgb, accent = 0x22D3EE.rgb, isDark = true),
                gapMin = 72f, gapMax = 110f, widthMin = 56f, widthMax = 76f,
                movingChance = 0.22f, crumbleChance = 0.14f, slipperyChance = 0.14f, blinkChance = 0f,
                bugChance = 0.09f, droneChance = 0.11f, gateChance = 0f,
                springChance = 0.09f, shieldChance = 0.06f, rocketChance = 0.03f
            ),
            AstroHopStageDefinition(
                index = 6, name = "Pulse Sector", targetAltitude = 3800,
                palette = AstroHopPalette(intArrayOf(0x020617.rgb, 0x1E3A8A.rgb, 0x0EA5E9.rgb), platform = 0x38BDF8.rgb, accent = 0x34D399.rgb, isDark = true),
                gapMin = 74f, gapMax = 112f, widthMin = 54f, widthMax = 74f,
                movingChance = 0.22f, crumbleChance = 0.14f, slipperyChance = 0.14f, blinkChance = 0f,
                bugChance = 0.08f, droneChance = 0.10f, gateChance = 0.08f,
                springChance = 0.09f, shieldChance = 0.06f, rocketChance = 0.03f
            ),
            AstroHopStageDefinition(
                index = 7, name = "Ghost Drift", targetAltitude = 4400,
                palette = AstroHopPalette(intArrayOf(0x090D16.rgb, 0x3B0764.rgb, 0x6366F1.rgb), platform = 0x818CF8.rgb, accent = 0xA78BFA.rgb, isDark = true),
                gapMin = 76f, gapMax = 114f, widthMin = 52f, widthMax = 72f,
                movingChance = 0.20f, crumbleChance = 0.14f, slipperyChance = 0.12f, blinkChance = 0.14f,
                bugChance = 0.08f, droneChance = 0.11f, gateChance = 0.09f,
                springChance = 0.08f, shieldChance = 0.06f, rocketChance = 0.03f
            ),
            AstroHopStageDefinition(
                index = 8, name = "Void Climb", targetAltitude = 5000,
                palette = AstroHopPalette(intArrayOf(0x020617.rgb, 0x0F172A.rgb, 0x9F1239.rgb), platform = 0xFB7185.rgb, accent = 0xFB7185.rgb, isDark = true),
                gapMin = 78f, gapMax = 118f, widthMin = 50f, widthMax = 68f,
                movingChance = 0.22f, crumbleChance = 0.14f, slipperyChance = 0.12f, blinkChance = 0.16f,
                bugChance = 0.09f, droneChance = 0.12f, gateChance = 0.10f,
                springChance = 0.08f, shieldChance = 0.06f, rocketChance = 0.03f
            ),
            AstroHopStageDefinition(
                index = 9, name = "Star Gauntlet", targetAltitude = 5800,
                palette = AstroHopPalette(intArrayOf(0x020617.rgb, 0x312E81.rgb, 0xF59E0B.rgb), platform = 0xFBBF24.rgb, accent = 0xFBBF24.rgb, isDark = true),
                gapMin = 80f, gapMax = 120f, widthMin = 48f, widthMax = 66f,
                movingChance = 0.24f, crumbleChance = 0.14f, slipperyChance = 0.14f, blinkChance = 0.18f,
                bugChance = 0.10f, droneChance = 0.13f, gateChance = 0.11f,
                springChance = 0.08f, shieldChance = 0.07f, rocketChance = 0.03f
            )
        )

        fun forIndex(index: Int): AstroHopStageDefinition = stages[index.coerceIn(0, stages.lastIndex)]
    }
}