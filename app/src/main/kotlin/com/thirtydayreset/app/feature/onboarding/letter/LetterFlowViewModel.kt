package com.thirtydayreset.app.feature.onboarding.letter

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.core.data.LetterKind
import com.thirtydayreset.core.data.LetterRepository
import com.thirtydayreset.core.data.ProgramDay
import com.thirtydayreset.core.data.ResetRepository
import com.thirtydayreset.core.data.UnlockWindow
import com.thirtydayreset.core.data.isRunning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

/** ON-07: the letter being written. */
internal data class WriteLetterUiState(
    val body: String,
    /** The day the letter is written, shown on the sheet. */
    val today: LocalDate,
    /** Day 30, when the letter opens. */
    val unlockOn: LocalDate,
) {
    val charCount: Int get() = body.length
    val overLimit: Boolean get() = LetterText.isOverLimit(body)
    val canContinue: Boolean get() = LetterText.isLongEnough(body) && !overLimit
}

/** One sentence offered on ON-08. */
internal data class LineOption(
    val full: String,
    /** What the block screen would show: [full], or a trimmed version of a long sentence. */
    val shown: String,
) {
    val isTrimmed: Boolean get() = shown != full
}

/** ON-08: choosing the one line the block screen may show. */
internal data class PickLineUiState(
    val options: List<LineOption>,
    /** Index into [options] of the picked strip, or null while the custom line is picked. */
    val selectedIndex: Int?,
    val customOpen: Boolean,
    val customText: String,
) {
    /** The line to save, or null when nothing usable is picked. */
    val chosenLine: String?
        get() =
            if (selectedIndex == null) {
                customText.trim().takeIf { it.isNotEmpty() }
            } else {
                options.getOrNull(selectedIndex)?.shown
            }

    val canUse: Boolean get() = chosenLine != null
}

/** ON-09: saving the sealed letter. */
internal sealed interface SealUiState {
    data object Sealing : SealUiState

    data class Sealed(
        val unlockOn: LocalDate,
    ) : SealUiState

    data object Failed : SealUiState
}

/**
 * One instance shared by ON-07, ON-08 and ON-09 (scoped to the ON-07 back stack entry), so the
 * letter survives back navigation and rotation. The draft also lives in [SavedStateHandle], so it
 * survives the process being recreated. It is never logged and only leaves this class through
 * [LetterRepository] when sealed.
 */
internal class LetterFlowViewModel(
    private val savedState: SavedStateHandle,
    private val reset: ResetRepository,
    private val letters: LetterRepository,
    private val clock: Clock,
    private val zone: () -> ZoneId,
    /** The pre-filled first line, for the month the letter opens in. */
    private val greeting: (LocalDate) -> String,
    /** Runs the letter and plan writes as one, so neither is saved without the other. */
    private val transaction: suspend (suspend () -> Pair<Long, LocalDate>) -> Pair<Long, LocalDate> = { it() },
) : ViewModel() {
    private val today = programDay()
    private val unlockOn = today.plusDays(LAST_DAY_OFFSET)

    /** Kept with the draft: a new month must not turn the old greeting into a line to pick. */
    private val greetingLine: String = savedState[KEY_GREETING] ?: greeting(unlockOn).also { savedState[KEY_GREETING] = it }

    private val body = savedState.getStateFlow(KEY_BODY, "$greetingLine\n\n")
    private val selectedIndex = savedState.getStateFlow(KEY_SELECTED, 0)
    private val customOpen = savedState.getStateFlow(KEY_CUSTOM_OPEN, false)
    private val customText = savedState.getStateFlow(KEY_CUSTOM_TEXT, "")

    val writeState: StateFlow<WriteLetterUiState> =
        body
            .map { WriteLetterUiState(it, today, unlockOn) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, WriteLetterUiState(body.value, today, unlockOn))

    val lineState: StateFlow<PickLineUiState> =
        combine(body, selectedIndex, customOpen, customText) { text, index, open, custom ->
            val options = LetterText.sentences(text, skip = greetingLine).map { LineOption(it, LetterText.shown(it)) }
            val customPicked = open || options.isEmpty()
            PickLineUiState(
                options = options,
                selectedIndex = if (customPicked) null else index.coerceIn(0, options.lastIndex),
                customOpen = customPicked,
                customText = custom,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, PickLineUiState(emptyList(), 0, false, ""))

    private val _sealState = MutableStateFlow<SealUiState>(SealUiState.Sealing)
    val sealState: StateFlow<SealUiState> = _sealState.asStateFlow()

    private var sealedSnapshot: Pair<String, String>? = null
    private var sealing = false

    fun onBodyChange(text: String) {
        savedState[KEY_BODY] = text
    }

    /** A prompt chip was tapped. */
    fun onStarter(starter: String) {
        savedState[KEY_BODY] = LetterText.withStarter(body.value, starter)
    }

    fun onSelectLine(index: Int) {
        savedState[KEY_SELECTED] = index
        savedState[KEY_CUSTOM_OPEN] = false
    }

    fun onWriteOwnLine() {
        savedState[KEY_CUSTOM_OPEN] = true
    }

    fun onCustomLineChange(text: String) {
        savedState[KEY_CUSTOM_TEXT] = text.take(LetterText.MAX_CUSTOM_LINE_CHARS)
        savedState[KEY_CUSTOM_OPEN] = true
    }

    /** "…edit" on a long sentence: moves it, shortened to fit, into the custom field. */
    fun onEditLongLine(index: Int) {
        val option = lineState.value.options.getOrNull(index) ?: return
        savedState[KEY_CUSTOM_TEXT] = LetterText.editSeed(option.full)
        savedState[KEY_CUSTOM_OPEN] = true
    }

    /**
     * Saves the letter and, unless a reset is running, starts 30 days today. Safe to call again, also
     * days later on a restored screen: a letter this flow already sealed keeps its date and its reset.
     */
    fun seal() {
        if (sealing) return
        val line = lineState.value.chosenLine
        val text = body.value.trim()
        if (line == null || text.isEmpty()) {
            _sealState.value = SealUiState.Failed
            return
        }
        val snapshot = text to line
        if (_sealState.value is SealUiState.Sealed && snapshot == sealedSnapshot) return

        sealing = true
        _sealState.value = SealUiState.Sealing
        viewModelScope.launch {
            try {
                val (id, opensOn) =
                    transaction {
                        val today = programDay()
                        val plan = reset.getPlan()
                        val running = plan?.takeIf { it.isRunning(today) }
                        val unlockDate = (running?.startDate ?: today).plusDays(LAST_DAY_OFFSET)
                        // The stored letter is this flow's own when its id was kept. When it was lost: before the
                        // first plan any letter is, and with a reset running only one with the same text.
                        val own =
                            letters.get(LetterKind.DAY1)?.takeIf {
                                plan == null || it.id == savedState.get<Long>(KEY_LETTER_ID) || (running != null && it.body == text)
                            }
                        if (own != null && plan != null) {
                            // Saved together with its reset, so both stay. Only an edit is written.
                            if (own.body != text || own.blockScreenLines != listOf(line)) {
                                letters.rewrite(own.id, text, own.unlockOn, listOf(line))
                            }
                            return@transaction own.id to own.unlockOn
                        }
                        val id =
                            own?.id?.also { letters.rewrite(it, text, unlockDate, listOf(line)) }
                                ?: letters.save(LetterKind.DAY1, text, unlockDate, listOf(line))
                        if (running == null) reset.startPlan(today, plan?.unlockMinutes ?: UnlockWindow.DEFAULT_MINUTES)
                        id to unlockDate
                    }
                savedState[KEY_LETTER_ID] = id
                sealedSnapshot = snapshot
                _sealState.value = SealUiState.Sealed(opensOn)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _sealState.value = SealUiState.Failed
            } finally {
                sealing = false
            }
        }
    }

    private fun programDay(): LocalDate = ProgramDay.dateOf(clock.instant(), zone())

    private companion object {
        /** Day 1 is the start date, so day 30 is 29 days later. */
        const val LAST_DAY_OFFSET = 29L
        const val KEY_BODY = "body"
        const val KEY_GREETING = "greeting"
        const val KEY_LETTER_ID = "letterId"
        const val KEY_SELECTED = "selected"
        const val KEY_CUSTOM_OPEN = "customOpen"
        const val KEY_CUSTOM_TEXT = "customText"
    }
}
