// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlin.coroutines.coroutineContext

/**
 * A position a finger moves directly and that otherwise glides on its own.
 *
 * An Animatable only moves from a coroutine, and one that has just taken over from a fling waits
 * for it to let go: whatever the finger did meanwhile was worked out from the old position and
 * lost. Here the finger's share is set on the spot and the glide is simply cut off.
 */
@Stable
class Glide {
    var value by mutableFloatStateOf(0f)
        private set

    var gliding by mutableStateOf(false)
        private set

    private var owner: Job? = null

    fun set(position: Float) {
        owner?.cancel()
        owner = null
        if (gliding) gliding = false
        value = position
    }

    suspend fun glideTo(target: Float, spec: AnimationSpec<Float>, velocity: Float = 0f) = own {
        animate(value, target, velocity, spec) { v, _ -> value = v }
    }

    /** Lets go at [velocity] and returns the speed left if an end stopped it, or zero. */
    suspend fun fling(velocity: Float, decay: DecayAnimationSpec<Float>, min: Float, max: Float): Float {
        var left = 0f
        own {
            AnimationState(value, velocity).animateDecay(decay) {
                val at = this.value
                this@Glide.value = at.coerceIn(min, max)
                if (at < min || at > max) {
                    left = this.velocity
                    cancelAnimation()
                }
            }
        }
        return left
    }

    private suspend fun own(block: suspend () -> Unit) = coroutineScope {
        owner?.cancel()
        val job = coroutineContext[Job]
        owner = job
        gliding = true
        try {
            block()
        } finally {
            if (owner === job) {
                owner = null
                gliding = false
            }
        }
    }
}
