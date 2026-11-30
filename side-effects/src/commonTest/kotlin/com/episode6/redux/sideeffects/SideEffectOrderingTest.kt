package com.episode6.redux.sideeffects

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.episode6.redux.Action
import com.episode6.redux.StoreFlow
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flow
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test

/**
 * Side effects must receive actions in exactly the order the reducer took them, on any dispatcher.
 *
 * These tests are deterministic: they run the store on a [LifoDispatcher], which always resumes the
 * most recently scheduled coroutine first. A dispatcher owes no ordering between different
 * coroutines (a multi-threaded or unconfined one will interleave them arbitrarily), so last-in
 * first-out is a legal schedule, and it is the one that reverses any ordering that is only held up
 * by "coroutines start in the order they were launched".
 */
class SideEffectOrderingTest {

  private val dispatcher = LifoDispatcher()
  private val scope = CoroutineScope(Job() + dispatcher)
  private val reduced = mutableListOf<Int>()
  private val relayed = List(SIDE_EFFECT_COUNT) { mutableListOf<Int>() }

  private fun createStore(): StoreFlow<Int> = StoreFlow(
    scope = scope,
    initialValue = 0,
    reducer = { action ->
      if (action is Numbered) reduced += action.number
      this
    },
    middlewares = listOf(
      SideEffectMiddleware(
        relayed.map { received ->
          SideEffect {
            flow { actions.collect { if (it is Numbered) received += it.number } }
          }
        }
      )
    ),
  )

  private fun assertRelayedInReducedOrder() {
    scope.cancel()
    assertThat(reduced).isEqualTo(ACTION_NUMBERS)
    relayed.forEach { received -> assertThat(received).isEqualTo(reduced) }
  }

  @Test fun testActionsRelayedInReducedOrder() {
    val store = createStore()
    dispatcher.runUntilIdle() // store loop is running and the side effects are subscribed

    ACTION_NUMBERS.forEach { store.dispatch(Numbered(it)) }
    dispatcher.runUntilIdle()

    assertRelayedInReducedOrder()
  }

  // A guard rather than a reproduction: this one also passes with a relay coroutine per action,
  // because those coroutines all wait for the subscriptions and are then resumed in reverse,
  // which this dispatcher reverses back.
  @Test fun testActionsDispatchedBeforeSubscriptionRelayedInReducedOrder() {
    val store = createStore()

    // nothing has run yet: these are reduced before any side effect has subscribed
    ACTION_NUMBERS.forEach { store.dispatch(Numbered(it)) }
    dispatcher.runUntilIdle()

    assertRelayedInReducedOrder()
  }
}

private const val SIDE_EFFECT_COUNT = 2
private val ACTION_NUMBERS = (1..5).toList()

private data class Numbered(val number: Int) : Action

/**
 * Runs nothing until [runUntilIdle] is called, then always runs the most recently scheduled task.
 */
private class LifoDispatcher : CoroutineDispatcher() {
  private val tasks = ArrayDeque<Runnable>()

  override fun dispatch(context: CoroutineContext, block: Runnable) {
    tasks.addLast(block)
  }

  fun runUntilIdle() {
    while (true) (tasks.removeLastOrNull() ?: return).run()
  }
}
