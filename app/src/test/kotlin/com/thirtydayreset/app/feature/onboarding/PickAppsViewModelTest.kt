package com.thirtydayreset.app.feature.onboarding

import androidx.compose.ui.graphics.ImageBitmap
import com.thirtydayreset.app.feature.onboarding.apps.AppCatalog
import com.thirtydayreset.app.feature.onboarding.apps.LaunchableApp
import com.thirtydayreset.app.feature.onboarding.apps.LaunchableAppSource
import com.thirtydayreset.app.feature.onboarding.apps.PickAppsViewModel
import com.thirtydayreset.core.data.FakeBlockedAppRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PickAppsViewModelTest {
    private class FakeSource(
        private val gate: CompletableDeferred<AppCatalog>,
    ) : LaunchableAppSource {
        override suspend fun load(): AppCatalog = gate.await()

        override suspend fun icon(packageName: String): ImageBitmap? = null
    }

    private val catalog =
        AppCatalog.build(
            listOf(
                LaunchableApp("com.zhiliaoapp.musically", "TikTok"),
                LaunchableApp("a.calc", "Calculator"),
                LaunchableApp("a.cam", "Camera"),
            ),
            ownPackage = "own",
            homePackage = null,
        )
    private val gate = CompletableDeferred<AppCatalog>()
    private val blocked = FakeBlockedAppRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = PickAppsViewModel(FakeSource(gate), blocked)

    @Test
    fun `shows loading until the apps are read`() =
        runTest(UnconfinedTestDispatcher()) {
            val vm = viewModel()
            vm.state.launchIn(backgroundScope)
            assertTrue(vm.state.value.loading)
            gate.complete(catalog)
            assertFalse(vm.state.value.loading)
            assertEquals(
                listOf("TikTok"),
                vm.state.value.suggested
                    .map { it.label },
            )
            assertEquals(
                listOf("Calculator", "Camera"),
                vm.state.value.all
                    .map { it.label },
            )
        }

    @Test
    fun `picking saves the app and unpicking removes it`() =
        runTest(UnconfinedTestDispatcher()) {
            val vm = viewModel()
            vm.state.launchIn(backgroundScope)
            gate.complete(catalog)

            vm.onToggle("a.cam")
            assertEquals(setOf("a.cam"), blocked.observePackages().first())
            assertEquals(
                "Camera",
                blocked
                    .observeApps()
                    .first()
                    .single()
                    .label,
            )
            assertEquals(1, vm.state.value.pickedCount)
            assertTrue(vm.state.value.canContinue)

            vm.onToggle("a.cam")
            assertTrue(blocked.observePackages().first().isEmpty())
            assertFalse(vm.state.value.canContinue)
        }

    @Test
    fun `earlier picks are shown as picked`() =
        runTest(UnconfinedTestDispatcher()) {
            blocked.add("a.calc", "Calculator")
            val vm = viewModel()
            vm.state.launchIn(backgroundScope)
            gate.complete(catalog)
            assertEquals(
                listOf(true, false),
                vm.state.value.all
                    .map { it.picked },
            )
        }

    @Test
    fun `searching replaces the sections with results`() =
        runTest(UnconfinedTestDispatcher()) {
            val vm = viewModel()
            vm.state.launchIn(backgroundScope)
            gate.complete(catalog)

            vm.onQueryChange("ca")
            assertTrue(vm.state.value.searching)
            assertTrue(
                vm.state.value.suggested
                    .isEmpty() &&
                    vm.state.value.all
                        .isEmpty(),
            )
            assertEquals(
                listOf("Calculator", "Camera"),
                vm.state.value.results
                    .map { it.label },
            )

            vm.onQueryChange("zzz")
            assertTrue(
                vm.state.value.results
                    .isEmpty(),
            )

            vm.onQueryChange("")
            assertFalse(vm.state.value.searching)
        }

    @Test
    fun `eight or more picks show the gentle note`() =
        runTest(UnconfinedTestDispatcher()) {
            val many = (1..9).map { LaunchableApp("app.p$it", "App $it") }
            val vm = viewModel()
            vm.state.launchIn(backgroundScope)
            gate.complete(AppCatalog.build(many, ownPackage = "own", homePackage = null))
            many.take(7).forEach { vm.onToggle(it.packageName) }
            assertFalse(vm.state.value.showManyNote)
            vm.onToggle(many[7].packageName)
            assertTrue(vm.state.value.showManyNote)
        }

    @Test
    fun `toggling before the apps are loaded does nothing`() =
        runTest(UnconfinedTestDispatcher()) {
            val vm = viewModel()
            vm.onToggle("a.cam")
            assertTrue(blocked.observePackages().first().isEmpty())
        }
}
