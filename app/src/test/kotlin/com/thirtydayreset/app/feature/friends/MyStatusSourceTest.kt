package com.thirtydayreset.app.feature.friends

import com.thirtydayreset.core.data.FakeCheckInRepository
import com.thirtydayreset.core.data.FakeResetRepository
import com.thirtydayreset.core.remote.InMemoryGroupRepository
import com.thirtydayreset.core.remote.MemberState
import com.thirtydayreset.core.remote.MemberStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MyStatusSourceTest {
    private val start = LocalDate.parse("2027-01-02")
    private val reset = FakeResetRepository()
    private val access = MutableStateFlow(true)

    private fun source(now: String = "2027-01-05T12:00:00Z") =
        LocalMyStatusSource(reset, FakeCheckInRepository(), Clock.fixed(Instant.parse(now), ZoneOffset.UTC), access)

    private suspend fun stateWith(
        hasAccess: Boolean,
        now: String = "2027-01-05T12:00:00Z",
    ): MemberState? {
        access.value = hasAccess
        return source(now).statusFor("Sam")?.state
    }

    private suspend fun start() = reset.startPlan(start, unlockMinutes = 15)

    @Test
    fun `without a reset there is nothing to share`() =
        runTest {
            access.value = false
            assertNull(source().statusFor("Sam"))
        }

    @Test
    fun `a running reset reads as paused without access and active again with it`() =
        runTest {
            start()
            assertEquals(MemberState.ACTIVE, stateWith(true))
            assertEquals(MemberState.PAUSED, stateWith(false))
            assertEquals(MemberState.ACTIVE, stateWith(true))
        }

    @Test
    fun `a reset past its last day stays done`() =
        runTest {
            start()
            assertEquals(MemberState.DONE, stateWith(true, "2027-03-01T12:00:00Z"))
            assertEquals(MemberState.DONE, stateWith(false, "2027-03-01T12:00:00Z"))
        }

    @Test
    fun `a completed reset stays done`() =
        runTest {
            start()
            reset.markCompleted(atMs = 5)
            assertEquals(MemberState.DONE, stateWith(true))
            assertEquals(MemberState.DONE, stateWith(false))
        }

    @Test
    fun `keeping blocking reads as done`() =
        runTest {
            start()
            reset.markKeptBlocking()
            assertEquals(MemberState.DONE, stateWith(true))
            assertEquals(MemberState.DONE, stateWith(false))
        }

    @Test
    fun `a paused reset reads as paused either way`() =
        runTest {
            start()
            reset.markPaused()
            assertEquals(MemberState.PAUSED, stateWith(true))
            assertEquals(MemberState.PAUSED, stateWith(false))
        }

    @Test
    fun `an ended reset reads as paused either way`() =
        runTest {
            start()
            reset.markEnded(atMs = 5)
            assertEquals(MemberState.PAUSED, stateWith(true))
            assertEquals(MemberState.PAUSED, stateWith(false))
        }

    @Test
    fun `groups are told about the pause and the return`() =
        runTest {
            start()
            val groups = InMemoryGroupRepository()
            val id = groups.createGroup("Night Owls", MemberStatus("Sam", start.toString(), 1, 0, null, MemberState.ACTIVE))
            val sync = GroupStatusSync(groups, source())
            val mine =
                suspend {
                    groups
                        .observeMembers(id)
                        .first()
                        .single { it.uid == "me" }
                        .status.state
                }

            access.value = false
            sync.publishAll()
            assertEquals(MemberState.PAUSED, mine())

            access.value = true
            sync.publishAll()
            assertEquals(MemberState.ACTIVE, mine())
        }
}
