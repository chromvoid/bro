package assistant.mobile.android

import android.animation.ValueAnimator
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import assistant.mobile.design.R as DesignR
import assistant.mobile.ui.PushistikAwakening
import assistant.mobile.ui.PushistikLaunch
import assistant.mobile.ui.TodayPushistik
import java.time.LocalTime

@Composable
internal fun TodayPushistik(launch: PushistikLaunch?, open: () -> Unit) {
    TodayPushistik(launch, open, stringResource(DesignR.string.nav_assistant),
        { ImageBitmap.imageResource(R.drawable.pushistik) }, ValueAnimator::areAnimatorsEnabled)
}

@Composable
internal fun PushistikAwakening(launch: PushistikLaunch) {
    val plum = colorResource(DesignR.color.pushistik_plum)
    val ember = colorResource(DesignR.color.pushistik_ember)
    val lids = painterResource(R.drawable.pushistik_sleep)
    val sheet = ImageBitmap.imageResource(R.drawable.pushistik_wake)
    val halo = if (Build.VERSION.SDK_INT >= 33) remember(ember) { WakeLight(ember) } else null
    val hour = remember { LocalTime.now().hour }
    PushistikAwakening(launch, plum, ember, lids, sheet, hour,
        if (Build.VERSION.SDK_INT >= 33 && halo != null) halo::brush else null)
}

@RequiresApi(33)
private class WakeLight(ember: Color) {
    private val shader = RuntimeShader("""
        uniform float4 pose;
        uniform float3 ember;
        half4 main(float2 point) {
            float2 p = (point - pose.xy) / pose.z;
            float t = pose.w;
            float d = length(p);
            float2 axis = p / max(d, 0.001);
            float rays = 0.5 + 0.5 * sin(11.0 * axis.x + 3.0 * t) * cos(16.0 * axis.y - 5.0 * t);
            float reach = 0.35 + 0.48 * smoothstep(0.0, 0.35, t);
            float rim = exp(-7.0 * abs(d - reach));
            float aura = exp(-1.55 * d * d);
            float energy = min(1.0, aura * (0.62 + rays * 0.32) + rim * 0.31);
            float3 light = ember * float3(1.0, 0.57 + rim * 0.33, 0.28);
            return half4(light * energy, energy);
        }
    """).apply { setFloatUniform("ember", ember.red, ember.green, ember.blue) }
    private val brush = ShaderBrush(shader)

    fun brush(center: Offset, radius: Float, t: Float): Brush {
        shader.setFloatUniform("pose", center.x, center.y, radius, t)
        return brush
    }
}
