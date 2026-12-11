package com.thirtydayreset.app.feature.settings

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest

internal class FakeSettingsClock(
    var now: Long = 1_000_000_000_000L,
    var elapsed: Long = 5_000_000L,
    var boot: Int = 7,
) : SettingsClock {
    override fun nowMs(): Long = now

    override fun elapsedMs(): Long = elapsed

    override fun bootCount(): Int = boot

    fun advance(ms: Long) {
        now += ms
        elapsed += ms
    }
}

/** Ticker that emits once, then whenever [tick] is called. */
internal class ManualTicker {
    private val flow = MutableSharedFlow<Unit>(replay = 1).also { it.tryEmit(Unit) }
    val ticks: Flow<Unit> get() = flow

    fun tick() {
        flow.tryEmit(Unit)
    }
}

internal val OneTick: Flow<Unit> = flowOf(Unit)

/** Runs view model code on an unconfined test dispatcher, like Dispatchers.Main. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class MainDispatcherTest {
    @BeforeTest
    fun setUpMain() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDownMain() {
        Dispatchers.resetMain()
    }
}

/** Keeps a WhileSubscribed state flow collecting for the rest of the test. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun <T> TestScope.keepActive(flow: Flow<T>) {
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { } }
}
