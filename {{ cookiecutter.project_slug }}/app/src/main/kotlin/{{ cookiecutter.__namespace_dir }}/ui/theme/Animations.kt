package {{ cookiecutter.namespace }}.ui.theme

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.TransformOrigin
import androidx.navigation3.scene.Scene
import androidx.navigationevent.NavigationEvent

// Values of material3 HorizontalSharedAxisNavigationTransitions (1.6.0-alpha01).
private const val SlideFraction = 0.2f
private const val PredictiveBackScale = 0.85f
private const val PivotFractionXRightEdge = 0.5f
private const val PivotFractionXDefault = 0.9f
private val FadeSpec = tween<Float>(durationMillis = 90, delayMillis = 50, easing = LinearEasing)

@Immutable
class NavigationTransitionSpecs<T : Any>(
    val push: AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform,
    val pop: AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform,
    val predictivePop: AnimatedContentTransitionScope<Scene<T>>.(Int) -> ContentTransform,
)

@Composable
fun <T : Any> rememberNavigationTransitionSpecs(): NavigationTransitionSpecs<T> {
    return remember {
        NavigationTransitionSpecs(
            push = {
                ContentTransform(
                    targetContentEnter = slideInHorizontally { (it * SlideFraction).toInt() } + fadeIn(FadeSpec),
                    initialContentExit = slideOutHorizontally { (-it * SlideFraction).toInt() } + fadeOut(FadeSpec)
                )
            },
            pop = {
                ContentTransform(
                    targetContentEnter = slideInHorizontally { (-it * SlideFraction).toInt() } + fadeIn(FadeSpec),
                    initialContentExit = slideOutHorizontally { (it * SlideFraction).toInt() } + fadeOut(FadeSpec)
                )
            },
            predictivePop = { edge ->
                val enter = slideInHorizontally { (-it * SlideFraction).toInt() } + fadeIn(FadeSpec)
                val exit = when (edge) {
                    NavigationEvent.EDGE_LEFT, NavigationEvent.EDGE_RIGHT -> scaleOut(
                        targetScale = PredictiveBackScale,
                        transformOrigin = TransformOrigin(
                            pivotFractionX = if (edge == NavigationEvent.EDGE_RIGHT) PivotFractionXRightEdge else PivotFractionXDefault,
                            pivotFractionY = 0.5f,
                        ),
                    ) + fadeOut(FadeSpec)

                    // 3-button back: same as regular pop exit
                    else -> slideOutHorizontally { (it * SlideFraction).toInt() } + fadeOut(FadeSpec)
                }
                ContentTransform(
                    targetContentEnter = enter,
                    initialContentExit = exit
                )
            }
        )
    }
}
