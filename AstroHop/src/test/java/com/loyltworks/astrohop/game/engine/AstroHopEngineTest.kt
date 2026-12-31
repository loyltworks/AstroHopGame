package com.loyltworks.astrohop.game.engine

import com.loyltworks.astrohop.game.data.AstroHopStore
import com.loyltworks.astrohop.game.model.AstroHopCause
import com.loyltworks.astrohop.game.model.AstroHopConfig
import com.loyltworks.astrohop.game.model.AstroHopHaptic
import com.loyltworks.astrohop.game.model.AstroHopHazard
import com.loyltworks.astrohop.game.model.AstroHopHazardKind
import com.loyltworks.astrohop.game.model.AstroHopMode
import com.loyltworks.astrohop.game.model.AstroHopPhase
import com.loyltworks.astrohop.game.model.AstroHopPlatform
import com.loyltworks.astrohop.game.model.AstroHopPlatformKind
import com.loyltworks.astrohop.game.model.AstroHopPowerUp
import com.loyltworks.astrohop.game.model.AstroHopPowerUpKind
import com.loyltworks.astrohop.game.model.AstroHopSound
import com.loyltworks.astrohop.game.model.AstroHopStageDefinition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class AstroHopEngineTest {

    private class MemoryStore : AstroHopStore {
        override var bestScore = 0
        override var bestAltitude = 0
        override var unlockedStage = 0
        override var soundEnabled = true
        override var hapticsEnabled = true
        override var reduceMotion = false
    }

    private object Silent : AstroHopFeedback {
        override fun play(sound: AstroHopSound) = Unit
        override fun haptic(haptic: AstroHopHaptic) = Unit
    }

    private val store = MemoryStore()
    private fun engine(seed: Int = 1) = AstroHopEngine(store, Silent, Random(seed))
    private val dt = 1f / 60f

    /** A running game with nothing in the world except what the test adds. */
    private fun emptyRun() = engine().apply {
        launchSelected()
        platforms.clear()
        hazards.clear()
        powerUps.clear()
    }

    private fun AstroHopEngine.dropOnto(platform: AstroHopPlatform) {
        platforms.clear()
        platforms.add(platform)
        playerX = platform.x
        playerY = platform.y - AstroHopConfig.FOOT_OFFSET - 2f
        playerVY = 300f
        advance(dt, false)
    }

    private fun ledge(id: Int, kind: AstroHopPlatformKind = AstroHopPlatformKind.SOLID, spring: Boolean = false) =
        AstroHopPlatform(id, 200f, 500f, 90f, kind, hasSpring = spring)

    @Test
    fun fallsAndEndsRunWithoutLedges() {
        val e = emptyRun()
        repeat(600) { if (e.phase == AstroHopPhase.PLAYING) { e.platforms.clear(); e.powerUps.clear(); e.advance(dt, false) } }
        assertEquals(AstroHopPhase.GAME_OVER, e.phase)
        assertEquals(AstroHopCause.FELL, e.stats.cause)
    }

    @Test
    fun bounceVelocityDependsOnLedge() {
        val e = emptyRun()
        e.dropOnto(ledge(1001))
        assertEquals(AstroHopConfig.NORMAL_BOUNCE_VY, e.playerVY, 0.01f)
        e.dropOnto(ledge(1002, spring = true))
        assertEquals(AstroHopConfig.SPRING_BOUNCE_VY, e.playerVY, 0.01f)
        e.dropOnto(ledge(1003, AstroHopPlatformKind.SLIPPERY))
        assertEquals(AstroHopConfig.NORMAL_BOUNCE_VY * 0.88f, e.playerVY, 0.01f)
        val crumble = ledge(1004, AstroHopPlatformKind.CRUMBLE)
        e.dropOnto(crumble)
        assertTrue(crumble.isBroken)
    }

    @Test
    fun comboGrowsOnNewLedgesGivesBonusShotAndResetsOnRepeat() {
        val e = emptyRun()
        e.fireLaser()
        repeat(7) { e.dropOnto(ledge(2000 + it)) }
        assertEquals(2, e.stats.comboMultiplier)
        assertEquals(4, e.laserAmmo)
        e.dropOnto(ledge(2007))
        assertEquals(3, e.stats.comboMultiplier)
        assertEquals(5, e.laserAmmo)
        e.dropOnto(ledge(2007))
        assertEquals(1, e.stats.comboMultiplier)
    }

    @Test
    fun laserRechargesOneShotEveryThreeSeconds() {
        val e = emptyRun()
        repeat(6) { e.fireLaser() }
        assertEquals(0, e.laserAmmo)
        repeat(170) { e.playerY = 400f; e.playerVY = 0f; e.advance(dt, false) }
        assertEquals(0, e.laserAmmo)
        repeat(12) { e.playerY = 400f; e.playerVY = 0f; e.advance(dt, false) }
        assertEquals(1, e.laserAmmo)
    }

    @Test
    fun shieldAbsorbsOneHitThenHazardEndsRun() {
        val e = emptyRun()
        fun bug() = AstroHopHazard(3000, e.playerX, e.playerY, AstroHopHazardKind.BUG)
        e.hasShield = true
        e.hazards.add(bug())
        e.advance(dt, false)
        assertEquals(AstroHopPhase.PLAYING, e.phase)
        assertFalse(e.hasShield)
        e.invulnRemaining = 0f
        e.hazards.add(bug())
        e.advance(dt, false)
        assertEquals(AstroHopPhase.GAME_OVER, e.phase)
        assertEquals(AstroHopCause.HAZARD, e.stats.cause)
    }

    @Test
    fun laserDestroysHazardAndRocketFliesUp() {
        val e = emptyRun()
        e.hazards.add(AstroHopHazard(3001, e.playerX, e.playerY - 60f, AstroHopHazardKind.DRONE))
        e.fireLaser()
        repeat(5) { e.advance(dt, false) }
        assertTrue(e.hazards.isEmpty())
        assertEquals(60, e.stats.score)

        e.powerUps.add(AstroHopPowerUp(3002, e.playerX, e.playerY, AstroHopPowerUpKind.ROCKET))
        e.advance(dt, false)
        e.advance(dt, false)
        assertEquals(AstroHopConfig.ROCKET_VY, e.playerVY, 0.01f)
    }

    @Test
    fun dragWrapsAroundScreen() {
        val e = emptyRun()
        e.playerX = 5f
        e.handleDragChanged(100f)
        e.handleDragChanged(90f)
        assertEquals(5f - 11.5f + 390f, e.playerX, 0.01f)
    }

    @Test
    fun pauseFreezesTheRunAndTheClock() {
        val e = engine()
        e.launchSelected()
        e.step(1_000_000_000, false)
        e.step(1_016_000_000, false)
        e.openPause()
        val y = e.playerY
        e.step(5_000_000_000, false)
        assertEquals(y, e.playerY, 0f)
        e.resumeGame()
        e.step(90_000_000_000, false)
        assertEquals(y, e.playerY, 0f)
    }

    @Test
    fun lockedStagesCannotBeSelected() {
        val e = engine()
        e.selectStage(3)
        assertEquals(AstroHopMode.Stage(0), e.selectedMode)
        e.selectEndless()
        assertFalse(e.selectedMode.isEndless)
    }

    /** Plays every stage with a simple bot, which also proves the generated levels can be climbed. */
    @Test
    fun botClearsAllStagesAndUnlocksEndless() {
        val e = engine(seed = 42)
        for (stage in 0 until AstroHopStageDefinition.TOTAL_STAGES) {
            assertEquals(stage, store.unlockedStage)
            e.selectStage(stage)
            var attempts = 0
            while (e.phase != AstroHopPhase.STAGE_CLEARED) {
                assertTrue("Stage ${stage + 1} not cleared in 400 tries", attempts++ < 400)
                e.launchSelected()
                e.playToEnd()
            }
            assertTrue(e.stats.altitude >= AstroHopStageDefinition.forIndex(stage).targetAltitude)
            e.returnToStageSelect()
        }
        assertEquals(10, store.unlockedStage)
        assertTrue(e.stats.isEndlessUnlocked)
        assertTrue(store.bestAltitude >= 5800)

        e.selectEndless()
        e.launchSelected()
        assertTrue(e.selectedMode.isEndless)
        e.playToEnd()
        assertEquals(AstroHopPhase.GAME_OVER, e.phase)
    }

    private fun AstroHopEngine.playToEnd() {
        var frames = 0
        while (phase == AstroHopPhase.PLAYING && frames++ < 60 * 600) {
            // Aim for the highest solid ledge below the feet once falling, or within jump reach while rising
            val feet = playerY + AstroHopConfig.FOOT_OFFSET
            val apex = if (playerVY < 0) feet - playerVY * playerVY / (2 * AstroHopConfig.GRAVITY) else feet
            val target = platforms.filter { !it.isBroken && it.blinkAlpha > 0.5f && it.y > apex + 6f }.minByOrNull { it.y }
            if (target != null) {
                val move = (target.x - playerX).coerceIn(-9f, 9f)
                handleDragEnded()
                handleDragChanged(0f)
                handleDragChanged(move / AstroHopConfig.DRAG_SENSITIVITY)
            }
            if (hazards.any { it.isAlive && abs(it.x - playerX) < 26f && playerY - it.y in 0f..260f } && projectiles.isEmpty()) {
                fireLaser()
            }
            advance(dt, false)
        }
    }
}
