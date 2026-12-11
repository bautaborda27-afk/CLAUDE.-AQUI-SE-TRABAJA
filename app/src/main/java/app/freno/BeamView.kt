package app.freno

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator

/** Un haz de sol rasante sobre negro, que se mueve despacio. Lo que importa queda en la luz. */
class BeamView @JvmOverloads constructor(c: Context, a: AttributeSet? = null) : View(c, a) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var shift = 0f
    private val anim = ValueAnimator.ofFloat(-1f, 1f).apply {
        duration = 14_000; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE
        interpolator = AccelerateDecelerateInterpolator()
        addUpdateListener { shift = it.animatedValue as Float; invalidate() }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val reduced = android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        if (!reduced) anim.start()
    }

    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val hh = height.toFloat()
        if (w == 0f) return
        val dx = shift * w * 0.08f
        val sun = 0xF2CF94
        paint.shader = LinearGradient(
            dx + w * 0.05f, 0f, dx + w * 0.85f, hh * 0.55f,
            intArrayOf(0x00000000, (0x30 shl 24) or sun, (0x10 shl 24) or sun, 0x00000000),
            floatArrayOf(0.35f, 0.47f, 0.56f, 0.66f), Shader.TileMode.CLAMP
        )
        cv.drawRect(0f, 0f, w, hh, paint)
    }
}
