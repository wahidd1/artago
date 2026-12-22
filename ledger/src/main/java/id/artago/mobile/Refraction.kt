package id.artago.mobile

import android.graphics.RuntimeShader
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

// Each effect samples only the current control's layer. No screen capture or backdrop blur.
@RequiresApi(33)
internal object Refraction {
    private const val PROGRAM = """
        uniform shader surface;
        uniform float2 touch;
        uniform float2 extent;
        uniform float2 travel;
        uniform float radius;
        uniform float strength;
        uniform float phase;

        half4 main(float2 xy) {
            // Android may evaluate a runtime effect beyond the source layer.
            // Clamping those coordinates repeats the edge texels across the window.
            if (xy.x < 0.0 || xy.y < 0.0 || xy.x >= extent.x || xy.y >= extent.y) {
                return half4(0.0);
            }
            float2 delta = xy - touch;
            float dist = length(delta);
            float2 normal = delta / max(dist, 1.0);
            float t = dist / radius;
            float falloff = 1.0 - smoothstep(0.0, 1.35, t);
            float ring = t - phase * 1.25;
            float crest = exp(-ring * ring * 95.0) * (1.0 - phase);
            float lens = (0.095 * t - 0.052 * crest) * radius;
            float2 shift = (normal * lens + travel * radius * 0.038) * falloff * strength;
            float2 edge = min(xy, extent - xy);
            float fade = smoothstep(0.0, 1.0 + length(shift), min(edge.x, edge.y));
            half4 pixel = surface.eval(xy - shift * fade);
            float glint = pow(max(0.0, dot(normal, float2(-0.48, -0.877))), 4.0);
            float light = (crest * (0.15 + 0.36 * glint) + glint * falloff * 0.18) * strength;
            pixel.rgb = mix(pixel.rgb, half3(0.86, 1.0, 1.0) * pixel.a, half(light));
            return pixel;
        }
    """

    // The platform snapshots uniforms in createRuntimeShaderEffect on the UI thread.
    private val shader by lazy {
        runCatching { RuntimeShader(PROGRAM) }.onFailure {
            android.util.Log.w("ArtagoGlass", "Using canvas reflections", it)
        }.getOrNull()
    }

    fun effect(w: Float, h: Float, point: Offset, pull: Offset, radius: Float,
               strength: Float, phase: Float): RenderEffect? {
        val program = shader ?: return null
        program.setFloatUniform("touch", point.x, point.y)
        program.setFloatUniform("extent", w, h)
        program.setFloatUniform("travel", pull.x, pull.y)
        program.setFloatUniform("radius", radius)
        program.setFloatUniform("strength", strength)
        program.setFloatUniform("phase", phase)
        return android.graphics.RenderEffect.createRuntimeShaderEffect(program, "surface").asComposeRenderEffect()
    }
}
