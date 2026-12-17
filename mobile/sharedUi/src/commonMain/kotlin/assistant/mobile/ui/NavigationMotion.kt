package assistant.mobile.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.navigation3.scene.Scene
import assistant.mobile.design.ui.NavigationMotion

enum class SceneMotion { Tab, Detail }

private const val MotionKey = "bro.motion"
private val motionEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private const val OwnerKey = "bro.tab"

fun Destination.sceneMotion(): SceneMotion = when {
    isTopLevel() && (primarySection() != null || pluginInstallation() != null) -> SceneMotion.Tab
    else -> SceneMotion.Detail
}

internal fun SceneMotion.metadata(owner: FamilyScreen) = mapOf(MotionKey to this, OwnerKey to owner)

private fun Scene<*>.motion() = entries.single().metadata.getValue(MotionKey) as SceneMotion

fun transitionMotion(from: SceneMotion, to: SceneMotion, back: Boolean, switchingTabs: Boolean = false): SceneMotion =
    if (switchingTabs) SceneMotion.Tab else if (back) from else to

internal fun sceneTransition(
    from: Scene<*>, to: Scene<*>, back: Boolean, predictive: Boolean = false,
): ContentTransform {
    val changedTab = from.entries.single().metadata[OwnerKey] != to.entries.single().metadata[OwnerKey]
    val motion = transitionMotion(from.motion(), to.motion(), back, changedTab)
    // Seek a continuous slide on system back, even between roots. A seekable fade
    // would leave a blank screen when the user holds the gesture halfway.
    if (motion == SceneMotion.Tab && !predictive) {
        return fadeIn(tween(NavigationMotion.TabEnterMs, NavigationMotion.TabExitMs, motionEasing)) togetherWith
            fadeOut(tween(NavigationMotion.TabExitMs, easing = motionEasing))
    }
    val duration = if (back) NavigationMotion.BackMs else NavigationMotion.DetailMs
    val easing = if (predictive) LinearEasing else motionEasing
    val enter = slideInHorizontally(tween(duration, easing = easing)) { if (back) -it / 5 else it }
    val exit = slideOutHorizontally(tween(duration, easing = easing)) { if (back) it else -it / 5 }
    return enter togetherWith exit
}
