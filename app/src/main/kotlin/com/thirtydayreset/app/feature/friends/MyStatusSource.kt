package com.thirtydayreset.app.feature.friends

import com.thirtydayreset.core.data.CheckInRepository
import com.thirtydayreset.core.data.ProgramDay
import com.thirtydayreset.core.data.ProgressCalculator
import com.thirtydayreset.core.data.ResetRepository
import com.thirtydayreset.core.data.ResetStatus
import com.thirtydayreset.core.remote.MemberState
import com.thirtydayreset.core.remote.MemberStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import java.time.Clock

/**
 * The one place that turns private local progress into the few fields a group may see
 * ([MemberStatus]). Nothing else crosses from `:core:data` to `:core:remote`: no letter, no apps,
 * no notes, no moods. The display name is chosen per group, so it is passed in.
 */
fun interface MyStatusSource {
    /** Null when there is no reset to share (never started). */
    suspend fun statusFor(displayName: String): MemberStatus?
}

class LocalMyStatusSource(
    private val reset: ResetRepository,
    private val checkIns: CheckInRepository,
    private val clock: Clock,
    /** False in letters-only mode: a running reset then reads as paused. */
    private val access: StateFlow<Boolean> = MutableStateFlow(true),
) : MyStatusSource {
    override suspend fun statusFor(displayName: String): MemberStatus? {
        val plan = reset.getPlan() ?: return null
        val moods = checkIns.observeAll().first()
        val today = ProgramDay.dateOf(clock.instant(), clock.zone)
        val progress = ProgressCalculator.compute(plan.startDate, moods, today, plan.lengthDays)
        val lastCheckIn =
            moods.keys
                .filter { it >= plan.startDate }
                .maxOrNull()
                ?.let { checkIns.get(it)?.checkedInAt }
        val state =
            when (plan.status) {
                ResetStatus.ACTIVE ->
                    when {
                        progress.finished -> MemberState.DONE
                        access.value -> MemberState.ACTIVE
                        else -> MemberState.PAUSED
                    }
                ResetStatus.COMPLETED, ResetStatus.KEPT_BLOCKING -> MemberState.DONE
                // The wire format has no "ended" value yet, so a reset the person ended reads as paused.
                ResetStatus.PAUSED, ResetStatus.ENDED -> MemberState.PAUSED
            }
        return MemberStatus(
            displayName = displayName,
            startDate = plan.startDate.toString(),
            currentDay = progress.currentDay,
            daysKept = progress.daysKept,
            lastCheckInEpochMs = lastCheckIn,
            state = state,
        )
    }
}
