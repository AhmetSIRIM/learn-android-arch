package com.ahmet.learn.androidarch.molecule

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

/**
 * A tiny launchMolecule: runs [body] as a composition with NO UI and
 * exposes every recomposition's return value as a StateFlow. This is the
 * whole trick of Molecule/Circuit-style presenters, hand-rolled so the
 * moving parts are visible. What the Compose runtime is doing here:
 *
 * 1. SNAPSHOTS. Compose state (mutableStateOf) is written through the
 *    snapshot system, which records which compositions READ which state
 *    objects. A write does not recompose anything by itself; it only marks
 *    readers invalid once apply notifications are delivered. On Android,
 *    AndroidUiDispatcher delivers them every frame; with no UI, nobody
 *    does, so we register a global write observer that schedules
 *    Snapshot.sendApplyNotifications() after each write. Forget this and
 *    state writes silently never propagate; there is no error, just a
 *    presenter frozen at its first value.
 *
 * 2. THE RECOMPOSER is the scheduler: it receives those invalidations and
 *    wants to re-execute the invalid composables, but only ON A FRAME.
 *
 * 3. THE FRAME CLOCK is where UI-less composition differs from UI
 *    composition. Choreographer paces real UIs at 60-120hz; a presenter
 *    has no reason to wait for vsync, so BroadcastFrameClock's
 *    onNewAwaiters callback pumps a synthetic frame the moment anyone
 *    (the Recomposer, or a withFrameNanos caller) asks for one. Frame
 *    time advances by a fake millisecond per frame; nothing here reads
 *    wall time, which is exactly why virtual-time tests work.
 *
 * 4. THE APPLIER is the seam where UI trees normally grow. Composition
 *    demands one, but a presenter emits a VALUE, not nodes, so
 *    [UnitApplier] applies nothing. The return value of [body] rides out
 *    through a StateFlow instead of a widget tree.
 *
 * Divergences from the real Molecule library, on purpose: no
 * RecompositionMode.ContextClock (we always pump immediately), no
 * moleculeFlow cold variant, no dedicated exception handler; the goal is
 * seeing the mechanism, not shipping a library.
 */
fun <T> CoroutineScope.launchComposePresenter(body: @Composable () -> T): StateFlow<T> {
    val frameRequests = Channel<Unit>(Channel.CONFLATED)
    val clock = BroadcastFrameClock {
        // Called under the clock's internal lock: do not send the frame
        // here, just request one and let the pump coroutine deliver it.
        frameRequests.trySend(Unit)
    }
    val recomposer = Recomposer(coroutineContext + clock)

    launch(clock, start = CoroutineStart.UNDISPATCHED) {
        recomposer.runRecomposeAndApplyChanges()
    }
    launch(clock) {
        var frameTimeNanos = 0L
        for (request in frameRequests) {
            frameTimeNanos += 1_000_000L
            clock.sendFrame(frameTimeNanos)
        }
    }

    var applyScheduled = false
    val writeObserver = Snapshot.registerGlobalWriteObserver {
        if (!applyScheduled) {
            applyScheduled = true
            launch {
                applyScheduled = false
                Snapshot.sendApplyNotifications()
            }
        }
    }

    val composition = Composition(UnitApplier, recomposer)
    coroutineContext.job.invokeOnCompletion {
        writeObserver.dispose()
        composition.dispose()
        recomposer.cancel()
    }

    var output: MutableStateFlow<T>? = null
    // Composition.setContent composes synchronously, so output is
    // initialized before this function returns; later recompositions
    // just overwrite the flow's value.
    composition.setContent {
        val value = body()
        val flow = output
        if (flow == null) {
            output = MutableStateFlow(value)
        } else {
            flow.value = value
        }
    }
    return checkNotNull(output) { "setContent must run the initial composition synchronously" }
}

/**
 * Compose insists on an Applier because compositions normally build trees;
 * a presenter builds none. Every operation is a no-op over a Unit "tree".
 */
private object UnitApplier : AbstractApplier<Unit>(Unit) {
    override fun insertTopDown(index: Int, instance: Unit) = Unit
    override fun insertBottomUp(index: Int, instance: Unit) = Unit
    override fun remove(index: Int, count: Int) = Unit
    override fun move(from: Int, to: Int, count: Int) = Unit
    override fun onClear() = Unit
}
