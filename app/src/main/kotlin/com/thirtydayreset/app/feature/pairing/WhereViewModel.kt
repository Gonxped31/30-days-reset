package com.thirtydayreset.app.feature.pairing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.thirtydayreset.core.data.KeyRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LocationChip { KitchenDrawer, Hallway, Bookshelf, AnotherRoom, SomewhereElse }

/**
 * ON-05b. A chip and the free-text field are two ways to name the same place: picking a chip clears
 * the field and typing clears the chip, except "Somewhere else", which stays selected while the
 * person describes the place. It has no label of its own.
 */
data class WhereUiState(
    val selectedChip: LocationChip? = null,
    /** The text of the selected chip, set by the screen from its string resources. */
    val chipLabel: String = "",
    val customText: String = "",
    val saving: Boolean = false,
) {
    /** What would be saved: the typed text, else the chip's label, else nothing. */
    val label: String get() = customText.trim().ifEmpty { chipLabel }
    val canContinue: Boolean get() = label.isNotEmpty() && !saving
    val counter: Int get() = customText.length

    companion object {
        const val MAX_LABEL_LENGTH = 30
    }
}

sealed interface WhereEvent {
    /** Saved or skipped: go to the next onboarding step. */
    data object Done : WhereEvent
}

class WhereViewModel(
    private val keys: KeyRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(WhereUiState())
    val state: StateFlow<WhereUiState> = _state.asStateFlow()

    private val _events = Channel<WhereEvent>(Channel.BUFFERED)
    val events: Flow<WhereEvent> = _events.receiveAsFlow()

    fun onChipSelected(
        chip: LocationChip,
        label: String,
    ) {
        _state.update {
            it.copy(
                selectedChip = chip,
                chipLabel = if (chip == LocationChip.SomewhereElse) "" else label,
                customText = "",
            )
        }
    }

    fun onTextChanged(text: String) {
        _state.update {
            it.copy(
                customText = text.take(WhereUiState.MAX_LABEL_LENGTH),
                selectedChip = it.selectedChip.takeIf { chip -> chip == LocationChip.SomewhereElse },
                chipLabel = "",
            )
        }
    }

    fun onContinue() {
        val current = _state.value
        if (!current.canContinue) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            keys.setLocationLabel(current.label)
            _events.send(WhereEvent.Done)
        }
    }

    fun onSkip() {
        _events.trySend(WhereEvent.Done)
    }
}
