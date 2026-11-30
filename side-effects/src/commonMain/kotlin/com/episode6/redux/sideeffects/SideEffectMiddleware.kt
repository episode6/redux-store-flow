package com.episode6.redux.sideeffects

import com.episode6.redux.Action
import com.episode6.redux.Middleware
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * Returns a [Middleware] that passes actions to the supplied [sideEffects], then dispatches
 * their returned [Action]s back into the [com.episode6.redux.StoreFlow]
 *
 * Each action reaches the [sideEffects] after it has been reduced, and in exactly the order the
 * actions were reduced, regardless of the dispatcher the store runs on.
 */
@Suppress("FunctionName")
public fun <State : Any?> SideEffectMiddleware(vararg sideEffects: SideEffect<State>): Middleware<State> =
  SideEffectMiddleware(sideEffects.toList())


/**
 * Returns a [Middleware] that passes actions to the supplied [sideEffects], then dispatches
 * their returned [Action]s back into the [com.episode6.redux.StoreFlow]
 *
 * Each action reaches the [sideEffects] after it has been reduced, and in exactly the order the
 * actions were reduced, regardless of the dispatcher the store runs on.
 */
@Suppress("FunctionName")
public fun <State : Any?> SideEffectMiddleware(sideEffects: Collection<SideEffect<State>>): Middleware<State> =
  Middleware { store, next ->
    val sideEffectCount = sideEffects.size
    val actionRelay = MutableSharedFlow<Action>()
    val context = SideEffectContextImpl(actionRelay.asSharedFlow(), store)
    sideEffects.forEach {
      launch { it.actWith(context).collect(store::dispatch) }
    }

    // A single coroutine relays every action, so side effects receive them in exactly the order
    // the reducer took them, whatever the dispatcher. (A coroutine per action only holds that
    // order where coroutines happen to start in the order they were launched.) The unlimited
    // channel keeps a slow side effect from ever blocking or suspending the store.
    val reducedActions = Channel<Action>(capacity = UNLIMITED)
    launch {
      for (action in reducedActions) {
        actionRelay.awaitSubscriptionCount(sideEffectCount)
        actionRelay.emit(action)
      }
    }

    return@Middleware { action ->
      next(action)
      reducedActions.trySend(action)
    }
  }

private class SideEffectContextImpl<State>(
  override val actions: Flow<Action>,
  private val state: Flow<State>,
) : SideEffectContext<State> {
  override suspend fun currentState(): State = state.first()
}

private fun <State> SideEffect<State>.actWith(context: SideEffectContext<State>): Flow<Action> = with(context) { act() }
private suspend fun MutableSharedFlow<*>.awaitSubscriptionCount(count: Int) {
  subscriptionCount.filter { it == count }.first()
}
