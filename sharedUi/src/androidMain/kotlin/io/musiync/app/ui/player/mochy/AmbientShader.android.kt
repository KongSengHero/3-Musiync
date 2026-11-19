// Ported from Mochy Music (GPLv3): ui/player/flagship/AmbientBackdrop.kt (its AGSL shader)
package io.musiync.app.ui.player.mochy

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb

internal actual fun createAmbientShader(): AmbientShader? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) AgslAmbientShader() else null

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class AgslAmbientShader : AmbientShader {
    private val shader = RuntimeShader(AmbientShaderSource)
    // the same shader every frame, only its numbers change, so drawing allocates nothing
    private val brush = ShaderBrush(shader)

    override fun brush(
        width: Float,
        height: Float,
        time: Float,
        seamLeft: Color,
        seamRight: Color,
        deep: Color,
        accent: Color,
    ): Brush {
        shader.setFloatUniform("resolution", width, height)
        shader.setFloatUniform("time", time)
        shader.setColorUniform("seamLeft", seamLeft.toArgb())
        shader.setColorUniform("seamRight", seamRight.toArgb())
        shader.setColorUniform("deep", deep.toArgb())
        shader.setColorUniform("accent", accent.toArgb())
        return brush
    }
}

// four soft colour pools drifting on slow loops, blended by closeness into one smooth field, a touch darker at the bottom
private const val AmbientShaderSource = """
uniform float2 resolution;
uniform float time;
layout(color) uniform half4 seamLeft;
layout(color) uniform half4 seamRight;
layout(color) uniform half4 deep;
layout(color) uniform half4 accent;

const float TAU = 6.2831853;

float pool(float2 p, float2 centre, float spread) {
    float2 d = p - centre;
    return exp(-dot(d, d) * spread);
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / resolution;
    float aspect = resolution.y / max(resolution.x, 1.0);
    float2 p = float2(uv.x, uv.y * aspect);
    float w = TAU / 50.0;
    float t = time;

    float2 a = float2(0.22 + 0.16 * sin(t * w + 0.4), (0.58 + 0.07 * cos(t * w * 2.0)) * aspect);
    float2 b = float2(0.80 + 0.14 * cos(t * w + 1.3), (0.62 + 0.08 * sin(t * w * 2.0 + 0.7)) * aspect);
    float2 c = float2(0.48 + 0.24 * cos(t * w * 3.0 + 2.1), (0.92 + 0.06 * sin(t * w + 1.9)) * aspect);
    float2 d = float2(0.62 + 0.22 * sin(t * w * 2.0 + 3.4), (0.78 + 0.10 * cos(t * w * 3.0 + 0.4)) * aspect);

    float wa = pool(p, a, 3.2);
    float wb = pool(p, b, 3.2);
    float wc = pool(p, c, 2.4);
    float wd = pool(p, d, 4.0) * 0.8;
    float sum = wa + wb + wc + wd + 0.0001;
    float3 col = (float3(seamLeft.rgb) * wa + float3(seamRight.rgb) * wb + float3(deep.rgb) * wc + float3(accent.rgb) * wd) / sum;

    col *= 1.0 - 0.16 * smoothstep(0.6, 1.0, uv.y);
    float grain = fract(sin(dot(fragCoord, float2(12.9898, 78.233))) * 43758.5453);
    col += (grain - 0.5) / 255.0;
    return half4(half3(col), 1.0);
}
"""
