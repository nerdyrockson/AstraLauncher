package com.gathin.tvhome

import android.graphics.*
import android.view.View

/** Sample only our built-in wave artwork. No screen captures or background rendering. */
@androidx.annotation.RequiresApi(33)
internal class WaveLens {

    private var wasSoft: Boolean = false

    private var previous: Int = 0

    private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val loc: IntArray = IntArray(2)

    private var failed: Boolean = false

    private var shader: RuntimeShader? = null

    internal fun draw(
        c: Canvas,
        owner: View,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        radius: Float,
        units: Float,
    ) {
        if (failed || !c.isHardwareAccelerated()) return
        val root: View? = owner.getRootView().findViewById(R.id.root)
        if (root == null || !(root.getBackground() is BlueWaves) || root.getWidth() == 0) return
        try {
            val wave: BlueWaves = root.getBackground() as BlueWaves
            val variant: Int = wave.variant
            if (shader == null || wasSoft != Liquid.soft || previous != variant) {
                previous = variant
                wasSoft = Liquid.soft
                if (waves == null || cachedVariant != variant) {
                    cachedVariant = variant
                    diffuse = null
                    waves = Bitmap.createBitmap(480, 270, Bitmap.Config.ARGB_8888)
                    val sample: BlueWaves = BlueWaves(variant)
                    sample.setBounds(0, 0, 480, 270)
                    sample.draw(Canvas(waves!!))
                    if (wave.light || variant >= 2)
                        Canvas(waves!!)
                            .drawColor(
                                Liquid.tone(if (wave.light) 0xbf10203a.toInt() else 0x66071328)
                            )
                }
                if (wasSoft && diffuse == null) {
                    val small: Bitmap = Bitmap.createScaledBitmap(waves!!, 48, 27, true)
                    diffuse = Bitmap.createScaledBitmap(small, 480, 270, true)
                }
                shader =
                    RuntimeShader(
                        if (wasSoft)
                            PROGRAM.replace("lens*15.0", "lens*5.0")
                                .replace("0.085*q", "0.035*q")
                                .replace("0.03,0.065,0.09", "0.055,0.052,0.047")
                        else PROGRAM
                    )
                val input: BitmapShader =
                    BitmapShader(
                        if (wasSoft) diffuse!! else waves!!,
                        Shader.TileMode.CLAMP,
                        Shader.TileMode.CLAMP,
                    )
                input.setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
                shader!!.setInputShader("waves", input)
                paint.setShader(shader)
            }
            owner.getLocationInWindow(loc)
            val sx: Float = 480f / root.getWidth()
            val sy: Float = 270f / root.getHeight()
            shader!!.setFloatUniform("origin", (loc[0] + x * units) * sx, (loc[1] + y * units) * sy)
            shader!!.setFloatUniform("scale", sx * units, sy * units)
            shader!!.setFloatUniform("extent", width, height)
            shader!!.setFloatUniform("radius", radius)
            c.save()
            c.translate(x, y)
            c.drawRoundRect(0f, 0f, width, height, radius, radius, paint)
            c.restore()
        } catch (e: RuntimeException) {
            failed = true
            android.util.Log.w("WaveLens", "Using tint only", e)
        }
    }

    companion object {
        private var waves: Bitmap? = null
        private var diffuse: Bitmap? = null

        private var cachedVariant: Int = 0

        private val PROGRAM: String =
            "uniform shader waves; uniform float2 origin; uniform float2 scale;" +
                "uniform float2 extent; uniform float radius;" +
                "half4 main(float2 p){" +
                "float2 q=p-extent*0.5; float2 corner=abs(q)-extent*0.5+radius;" +
                "float2 arc=max(corner,float2(0)); float edge=radius-length(arc)-min(max(corner.x,corner.y),0.0);" +
                "float2 normal=sign(q)*arc/max(length(arc),0.001);" +
                "float lens=1.0-smoothstep(0.0,12.0,edge);" +
                "float2 uv=origin+(p-0.085*q+normal*(lens*15.0))*scale;" +
                "half4 sampleColor=waves.eval(uv);" +
                "return half4(sampleColor.rgb+half3(0.03,0.065,0.09)*half(lens),1.0);}"
    }
}
