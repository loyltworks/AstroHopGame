package com.loyltworks.astrohop.game.ui

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.loyltworks.astrohop.game.engine.AstroHopEngine
import com.loyltworks.astrohop.game.model.AstroHopConfig
import com.loyltworks.astrohop.game.model.AstroHopHazard
import com.loyltworks.astrohop.game.model.AstroHopHazardKind
import com.loyltworks.astrohop.game.model.AstroHopPalette
import com.loyltworks.astrohop.game.model.AstroHopPlatform
import com.loyltworks.astrohop.game.model.AstroHopPlatformKind
import com.loyltworks.astrohop.game.model.AstroHopPowerUpKind

/**
 * Draws one frame as vectors, no image assets. Same shapes, sizes and layer order as `drawWorld`
 * in `AstroHopView.swift`. The canvas must already be scaled to logical units.
 */
class AstroHopRenderer {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val sky = Paint()
    private val rect = RectF()
    private val flame = Path().apply {
        moveTo(-10f, 18f)
        lineTo(10f, 18f)
        lineTo(0f, 40f)
        close()
    }
    private var skyPalette: AstroHopPalette? = null
    private var skyHeight = 0f

    fun draw(canvas: Canvas, engine: AstroHopEngine) {
        val width = engine.canvasWidth
        val height = engine.canvasHeight
        val palette = engine.currentStage.palette
        val top = engine.cameraTopY

        drawSky(canvas, palette, width, height)
        drawStars(canvas, engine, width, height)

        for (p in engine.platforms) {
            val y = p.y - top
            if (y > -40f && y < height + 40f) drawPlatform(canvas, p, y, palette)
        }
        for (item in engine.powerUps) {
            if (item.isCollected) continue
            val y = item.y - top
            val color = if (item.kind == AstroHopPowerUpKind.SHIELD) CYAN else AMBER
            rect.set(item.x - 12f, y - 12f, item.x + 12f, y + 12f)
            canvas.drawOval(rect, fill(color, 0.32f))
            canvas.drawOval(rect, stroke(color, 2.5f))
        }
        for (h in engine.hazards) {
            if (h.isAlive) drawHazard(canvas, h, h.y - top)
        }
        for (shot in engine.projectiles) {
            if (!shot.isAlive) continue
            val y = shot.y - top
            roundRect(canvas, shot.x - 3.5f, y - 12f, 7f, 22f, 3.5f, fill(CYAN))
        }

        drawPlayer(canvas, engine, engine.playerY - top)

        for (p in engine.particles) {
            canvas.drawCircle(p.x, p.y - top, p.radius, fill(p.color, (p.life / p.maxLife).coerceIn(0f, 1f)))
        }
    }

    private fun drawSky(canvas: Canvas, palette: AstroHopPalette, width: Float, height: Float) {
        if (palette !== skyPalette || height != skyHeight) {
            sky.shader = LinearGradient(0f, 0f, 0f, height, palette.sky, null, Shader.TileMode.CLAMP)
            skyPalette = palette
            skyHeight = height
        }
        canvas.drawRect(0f, 0f, width, height, sky)
    }

    private fun drawStars(canvas: Canvas, engine: AstroHopEngine, width: Float, height: Float) {
        val paint = fill(WHITE, 0.55f)
        for (s in engine.stars) {
            var y = (s.yFrac * height - engine.cameraTopY * 0.14f) % height
            if (y < 0f) y += height
            val r = s.size * 0.5f
            canvas.drawCircle(s.xFrac * width + r, y + r, r, paint)
        }
    }

    private fun drawPlatform(canvas: Canvas, p: AstroHopPlatform, y: Float, palette: AstroHopPalette) {
        val color = when (p.kind) {
            AstroHopPlatformKind.SOLID -> palette.platform
            AstroHopPlatformKind.MOVING -> CYAN
            AstroHopPlatformKind.CRUMBLE -> ORANGE
            AstroHopPlatformKind.SLIPPERY -> ICE
            AstroHopPlatformKind.BLINK -> VIOLET
        }
        val left = p.x - p.width * 0.5f
        val h = AstroHopConfig.PLATFORM_HEIGHT
        roundRect(canvas, left, y, p.width, h, 8f, fill(color, p.blinkAlpha))
        roundRect(canvas, left, y, p.width, h, 8f, stroke(WHITE, 1.4f, 0.45f * p.blinkAlpha))
        if (p.hasSpring) roundRect(canvas, p.x - 12f, y - 9f, 24f, 9f, 4f, fill(AMBER))
    }

    private fun drawHazard(canvas: Canvas, h: AstroHopHazard, y: Float) {
        if (h.kind == AstroHopHazardKind.PULSING_GATE) {
            val alpha = if (h.gateClosed) 0.92f else 0.18f
            roundRect(canvas, h.x - 48f, y - 9f, 96f, 18f, 7f, fill(CORAL, alpha))
            roundRect(canvas, h.x - 48f, y - 9f, 96f, 18f, 7f, stroke(WHITE, 1.8f, alpha))
            return
        }
        val color = if (h.kind == AstroHopHazardKind.DRONE) DRONE else CORAL
        roundRect(canvas, h.x - 17f, y - 14f, 34f, 28f, 12f, fill(color))
        roundRect(canvas, h.x - 17f, y - 14f, 34f, 28f, 12f, stroke(INK, 2f))
        canvas.drawCircle(h.x - 5f, y - 2f, 3f, fill(WHITE))
        canvas.drawCircle(h.x + 5f, y - 2f, 3f, fill(WHITE))
    }

    /** Mini-astronaut with squash-and-stretch. */
    private fun drawPlayer(canvas: Canvas, engine: AstroHopEngine, y: Float) {
        canvas.save()
        canvas.translate(engine.playerX, y)
        canvas.scale(engine.squashX, engine.squashY)

        if (engine.hasShield) {
            rect.set(-28f, -32f, 28f, 30f)
            canvas.drawOval(rect, fill(CYAN, 0.20f))
            canvas.drawOval(rect, stroke(SHIELD_EDGE, 2.2f))
        }
        if (engine.rocketRemaining > 0f) canvas.drawPath(flame, fill(ORANGE))

        // Body
        roundRect(canvas, -14f, -2f, 28f, 22f, 10f, fill(WHITE))
        roundRect(canvas, -14f, -2f, 28f, 22f, 10f, stroke(SLATE, 1.8f))
        // Helmet
        roundRect(canvas, -17f, -24f, 34f, 27f, 13.5f, fill(WHITE))
        roundRect(canvas, -17f, -24f, 34f, 27f, 13.5f, stroke(SLATE, 1.8f))
        // Visor and glowing eyes
        roundRect(canvas, -12f, -18f, 24f, 15f, 7f, fill(INK))
        rect.set(-7.5f, -13f, -2.5f, -7.5f)
        canvas.drawOval(rect, fill(EYES))
        rect.set(2.5f, -13f, 7.5f, -7.5f)
        canvas.drawOval(rect, fill(EYES))

        canvas.restore()
    }

    private fun roundRect(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, radius: Float, paint: Paint) {
        rect.set(x, y, x + w, y + h)
        canvas.drawRoundRect(rect, radius, radius, paint)
    }

    private fun fill(color: Int, alpha: Float = 1f): Paint {
        fill.color = color
        fill.alpha = (alpha * 255f).toInt()
        return fill
    }

    private fun stroke(color: Int, width: Float, alpha: Float = 1f): Paint {
        stroke.color = color
        stroke.alpha = (alpha * 255f).toInt()
        stroke.strokeWidth = width
        return stroke
    }

    private companion object {
        val WHITE = 0xFFFFFFFF.toInt()
        val INK = 0xFF0F172A.toInt()
        val SLATE = 0xFF334155.toInt()
        val CYAN = 0xFF22D3EE.toInt()
        val AMBER = 0xFFFBBF24.toInt()
        val ORANGE = 0xFFFB923C.toInt()
        val ICE = 0xFFA5F3FC.toInt()
        val VIOLET = 0xFFA78BFA.toInt()
        val CORAL = 0xFFFB7185.toInt()
        val DRONE = 0xFFF97316.toInt()
        val SHIELD_EDGE = 0xFF7DD3FC.toInt()
        val EYES = 0xFF67E8F9.toInt()
    }
}
