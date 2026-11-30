{% include readme_index.html %}

### SideEffects

<sup>Module: [`com.episode6.redux:side-effects:{{ site.version }}`]({{ site.docsDir }}/side-effects/com.episode6.redux.sideeffects/index.html)</sup>

SideEffects offer a way to include managed async operations in a StoreFlow. A `SideEffect` is a functional interface
that runs with a receiver of `SideEffectContext`. The primary input is `actions: Flow<Action>` which represents every
action dispatched to the StoreFlow, and the output is a new `Flow<Action>` where each emission will subsequently be
dispatched back into the StoreFlow

```kotlin
fun interface SideEffect<State : Any?> {
  // using a receiver (with named member) helps limit the verbosity of side-effects
  // while forcing usage of actions and currentState() to be explicit
  fun SideEffectContext<State>.act(): Flow<Action>
}

interface SideEffectContext<State : Any?> {
  val actions: Flow<Action> // primary input for a side
  suspend fun currentState(): State // returns the current state of the StoreFlow at the time its called
}
```

In our traffic light example, we can add a few side-effects to turn it into a state-machine that runs indefinitely...

```kotlin
fun setGreenEffect() = SideEffect<TrafficLightState> {
  actions.filterInstanceOf<SetGreenLight>() // it's good practice for a side-effect to only responds to a single action type
    .filter { it.value } // we only care when turning the green light on
    .transformLatest {
      delay(30.seconds)
      emit(SetGreenLight(false))
      emit(SetYellowLight(true))
    }
}

fun setYellowEffect() = SideEffect<TrafficLightState> {
  actions.filterInstanceOf<SetYellowLight>()
    .filter { it.value }
    .transformLatest {
      delay(10.seconds)
      emit(SetYellowLight(false))
      emit(SetRedLight(true))
    }
}

fun setRedEffect() = SideEffect<TrafficLightState> {
  actions.filterInstanceOf<SetRedLight>()
    .filter { it.value }
    .transformLatest {
      delay(40.seconds)
      emit(SetRedLight(false))
      emit(SetGreenLight(true))
    }
}
```

We then update our previous creator function to include a `SideEffectMiddleware` with these new side effects

```kotlin
fun trafficLightStore(scope: CoroutineScope) = StoreFlow(
  scope = scope,
  initialState = TrafficLightState(),
  reducer = TrafficLightState::reduce,
  middlewares = listOf(
    SideEffectMiddleware(
      setGreenEffect(),
      setYellowEffect(),
      setRedEffect(),
    )
  )
).also { it.dispatch(SetRedLight(true)) } // fire off the first action to kick off the side-effects
```

#### Ordering guarantees

- A side effect receives an action only after the reducer has processed it, so `currentState()` already reflects that action (and possibly later ones).
- Side effects receive every action in exactly the order the reducer took them, on any dispatcher.
- No action is relayed until every side effect is collecting `actions`, so actions dispatched right after the store is created are not missed. The relay waits for exactly one collector per side effect, so each side effect should collect `actions` once and keep collecting it: one that collects `actions` twice, or stops collecting, stalls the relay for all side effects. To react to several action types in one side effect, branch inside a single collection of `actions` (or split into several side effects) rather than merging several flows that each collect it, e.g. `merge(actions.filterIsInstance<A>(), actions.filterIsInstance<B>())`.
- A slow side effect never blocks the store: actions keep being reduced and queue up for the side effects.

### SideEffects in DI

Using a dependency injection framework with multi-binding support can help limit the verbosity of side effects, while
still allowing them to maintain their own dependencies and be individually testable. For example,
with [dagger2](https://dagger.dev/) we can define our SideEffects directly in a `@Module` (or split across several
modules).

```kotlin
@Module object SideEffectModule {
  
  @Provides @IntoSet fun sideEffect1(someDependency: SomeDependency) = SideEffect<TrafficLightState> {
    actions.filterIsInstance<SomeAction>().transformLatest { /* do work */ }
  }

  @Provides @IntoSet fun sideEffect2(someDependency: SomeDependency2) = SideEffect<TrafficLightState> {
    actions.filterIsInstance<SomeAction2>().transformLatest { /* do work */ }
  }

  // etc
}

// We then define a factory for our StoreFlow and inject the Set<SideEffect>
class StoreFactory @Inject constructor(
  val sideEffects: Set<@JvmSuppressWildcards SideEffect<TrafficLightState>>,
) {
  fun create(scope: CoroutineScope): StoreFlow<TrafficLightState> = StoreFlow(
    scope = scope,
    initialValue = TrafficLightState(),
    reducer = TrafficLightState::reduce,
    middlewares = listOf(SideEffectMiddleware(sideEffects))
  )
}
```
In the above example we no longer need to pass each SideEffect into the SideEffectMiddleware manually, but we can still write unit tests for each SideEffect individually by directly calling the `SideEffectModule.sideEffect*` methods.
