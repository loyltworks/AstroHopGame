package com.loyltworks.astrohop.game.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.loyltworks.astrohop.game.R
import com.loyltworks.astrohop.game.model.AstroHopConfig

/** Round fire button: recharge arc, bolt icon and one pip per laser shot. */
class AstroHopLaserRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4.5f
        strokeCap = Paint.Cap.ROUND
    }
    private val arc = RectF(-33f, -33f, 33f, 33f)

    // 14 x 18 bolt centred on (0, -6)
    private val bolt = Path().apply {
        moveTo(2f, -15f)
        lineTo(-7f, -4.5f)
        lineTo(-1f, -4.5f)
        lineTo(-2.5f, 3f)
        lineTo(7f, -8f)
        lineTo(0.8f, -8f)
        close()
    }

    private var ammo = -1
    private var fraction = 1f

    init {
        isClickable = true
        isFocusable = true
        setCharge(AstroHopConfig.MAX_LASER_AMMO, 1f)
    }

    fun setCharge(ammo: Int, rechargeFraction: Float) {
        if (ammo == this.ammo && rechargeFraction == fraction) return
        if (ammo != this.ammo) {
            contentDescription = resources.getQuantityString(R.plurals.astro_hop_fire_laser, ammo, ammo)
        }
        this.ammo = ammo
        fraction = rechargeFraction
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        // Drawn on a 72-unit square, matching the 72 dp size in the layout
        val scale = minOf(width, height) / 72f
        canvas.scale(scale, scale)

        fill.color = 0xC21E1B4B.toInt()
        canvas.drawCircle(0f, 0f, 33f, fill)
        ring.color = 0x38FFFFFF
        canvas.drawCircle(0f, 0f, 33f, ring)
        ring.color = (if (ammo == 0) 0xFFFB7185 else 0xFF22D3EE).toInt()
        if (fraction >= 1f) canvas.drawCircle(0f, 0f, 33f, ring)
        else if (fraction > 0f) canvas.drawArc(arc, -90f, 360f * fraction, false, ring)

        fill.color = (if (ammo > 0) 0xFFFBBF24 else 0x73FFFFFF).toInt()
        canvas.drawPath(bolt, fill)

        val pips = AstroHopConfig.MAX_LASER_AMMO
        for (i in 0 until pips) {
            fill.color = if (i < ammo) 0xFF34D399.toInt() else 0x38FFFFFF
            canvas.drawCircle((i - (pips - 1) / 2f) * 8.5f, 11f, 2.75f, fill)
        }
        canvas.restore()
    }
}
