package com.thirtydayreset.app.feature.friends

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.feature.settings.SettingsScaffold
import com.thirtydayreset.core.designsystem.ResetTheme
import com.thirtydayreset.core.designsystem.ThemeMode
import com.thirtydayreset.core.remote.InviteCode
import com.thirtydayreset.core.remote.InvitePreview
import java.time.LocalDate

/** FR-02. */
@Composable
internal fun CreateGroupScreen(
    state: CreateGroupUiState,
    onGroupName: (String) -> Unit,
    onMyName: (String) -> Unit,
    onCreate: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsScaffold(title = stringResource(R.string.fr02_title), onBack = onBack, modifier = modifier) {
        Text(
            stringResource(R.string.fr02_heading),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.fr02_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NameField(
            value = state.groupName,
            onChange = onGroupName,
            label = stringResource(R.string.fr02_group_label),
            placeholder = stringResource(R.string.fr02_group_hint),
            max = GROUP_NAME_MAX,
        )
        NameField(
            value = state.myName,
            onChange = onMyName,
            label = stringResource(R.string.fr02_name_label),
            placeholder = stringResource(R.string.fr02_name_hint),
            max = DISPLAY_NAME_MAX,
        )
        if (state.failed) {
            Text(stringResource(R.string.fr02_error), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        Button(onClick = onCreate, enabled = state.canCreate, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(if (state.creating) R.string.fr02_creating else R.string.fr02_create))
        }
        PrivacyRule()
    }
}

@Composable
private fun NameField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    placeholder: String,
    max: Int,
    helper: String? = null,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        supportingText = {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(helper.orEmpty(), modifier = Modifier.weight(1f))
                Text(stringResource(R.string.fr02_counter, value.length, max))
            }
        },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** FR-03. */
@Composable
internal fun InviteScreen(
    groupName: String,
    code: String,
    expiresOn: LocalDate?,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onNewCode: () -> Unit,
    onDone: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SettingsScaffold(
        title = stringResource(R.string.fr03_title),
        onBack = null,
        modifier = modifier,
        snackbarHostState = snackbarHostState,
    ) {
        Text(
            pluralStringResource(R.plurals.fr03_body, GroupDetail.MAX_MEMBERS - 1, groupName, GroupDetail.MAX_MEMBERS - 1),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        InviteCodeCard(code = code, expiresOn = expiresOn, onCopy = onCopy, onShare = onShare, onNewCode = onNewCode)
        Button(onClick = onShare, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.fr03_share_primary))
        }
        NoteRow(FriendsIcons.Clock, stringResource(R.string.fr03_note_codes))
        PrivacyRule()
        TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.fr03_done)) }
    }
}

/** FR-04 (code entry) and FR-05 (preview), one screen that swaps its content. */
@Composable
internal fun JoinScreen(
    state: JoinUiState,
    onCode: (String) -> Unit,
    onMyName: (String) -> Unit,
    onCheck: () -> Unit,
    onJoin: () -> Unit,
    onBack: () -> Unit,
    onBackToFriends: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val preview = state.preview
    if (preview == null) {
        SettingsScaffold(title = stringResource(R.string.fr04_title), onBack = onBack, modifier = modifier) {
            EnterCode(state, onCode, onCheck, onBackToFriends)
        }
    } else {
        SettingsScaffold(title = stringResource(R.string.fr04_title), onBack = onBack, modifier = modifier) {
            JoinPreview(state, preview, onMyName, onJoin, onBackToFriends)
        }
    }
}

@Composable
private fun EnterCode(
    state: JoinUiState,
    onCode: (String) -> Unit,
    onCheck: () -> Unit,
    onBackToFriends: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Text(stringResource(R.string.fr04_heading), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    Text(
        stringResource(R.string.fr04_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    CodeBoxes(code = state.code, hasError = state.problem != null, onCode = onCode, onDone = onCheck, focus = focus)
    Text(
        stringResource(R.string.fr04_helper),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    state.problem?.let { problem ->
        Text(problemText(problem, state.inviter), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    }
    val problem = state.problem
    when (problem) {
        JoinProblem.EXPIRED, JoinProblem.FULL, JoinProblem.TOO_MANY_GROUPS, JoinProblem.ALREADY_MEMBER ->
            FilledTonalButton(onClick = onBackToFriends, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.fr04_back_to_friends))
            }
        else ->
            Button(onClick = onCheck, enabled = state.canCheck, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(
                    stringResource(
                        when {
                            state.checking -> R.string.fr04_checking
                            problem == JoinProblem.INVALID -> R.string.fr04_try_again
                            else -> R.string.fr04_join
                        },
                    ),
                )
            }
    }
}

@Composable
private fun problemText(
    problem: JoinProblem,
    inviter: String?,
): String =
    if (problem == JoinProblem.EXPIRED && inviter != null) {
        stringResource(R.string.fr04_expired_named, inviter)
    } else {
        stringResource(problemRes(problem))
    }

private fun problemRes(problem: JoinProblem): Int =
    when (problem) {
        JoinProblem.INVALID -> R.string.fr04_invalid
        JoinProblem.EXPIRED -> R.string.fr04_expired
        JoinProblem.FULL -> R.string.fr04_full
        JoinProblem.TOO_MANY_GROUPS -> R.string.fr04_too_many
        JoinProblem.ALREADY_MEMBER -> R.string.fr04_already
        JoinProblem.FAILED -> R.string.fr05_error
    }

/** Six boxes drawn over one hidden text field, so pasting, backspace and the keyboard just work. */
@Composable
private fun CodeBoxes(
    code: String,
    hasError: Boolean,
    onCode: (String) -> Unit,
    onDone: () -> Unit,
    focus: FocusRequester,
) {
    BasicTextField(
        value = code,
        onValueChange = onCode,
        singleLine = true,
        keyboardOptions =
            KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = Modifier.focusRequester(focus),
        decorationBox = {
            Row(horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xs), modifier = Modifier.fillMaxWidth()) {
                repeat(InviteCode.LENGTH) { index ->
                    val outline = if (hasError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(if (index == code.length.coerceAtMost(InviteCode.LENGTH - 1)) 2.dp else 1.dp, outline),
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = code.getOrNull(index)?.toString().orEmpty(),
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun JoinPreview(
    state: JoinUiState,
    preview: InvitePreview,
    onMyName: (String) -> Unit,
    onJoin: () -> Unit,
    onBackToFriends: () -> Unit,
) {
    state.inviter?.let { name ->
        Text(
            stringResource(R.string.fr05_invited, name),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.tertiary,
        )
    }
    Text(
        stringResource(R.string.fr05_title, preview.groupName),
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.semantics { heading() },
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm)) {
        Icon(
            com.thirtydayreset.app.feature.home.HomeIcons.People,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            pluralStringResource(R.plurals.fr05_people, preview.memberCount, preview.memberCount),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    NameField(
        value = state.myName,
        onChange = onMyName,
        label = stringResource(R.string.fr05_name_label),
        placeholder = stringResource(R.string.fr02_name_hint),
        max = DISPLAY_NAME_MAX,
        helper = stringResource(R.string.fr05_name_helper),
        imeAction = ImeAction.Done,
        onDone = onJoin,
    )
    PrivacyRule(text = stringResource(R.string.fr05_privacy))
    state.problem?.let {
        Text(problemText(it, state.inviter), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    }
    Button(onClick = onJoin, enabled = state.canJoin, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(stringResource(R.string.fr05_join))
    }
    TextButton(onClick = onBackToFriends, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(stringResource(R.string.fr05_not_now))
    }
}

@Preview(name = "FR-02")
@Composable
private fun CreatePreview() {
    ResetTheme(themeMode = ThemeMode.Day) { CreateGroupScreen(CreateGroupUiState("Night Owls", "Sam"), {}, {}, {}, {}) }
}

@Preview(name = "FR-04 error")
@Composable
private fun CodePreview() {
    ResetTheme(themeMode = ThemeMode.Night) {
        JoinScreen(JoinUiState(code = "K7M2Q", problem = JoinProblem.INVALID), {}, {}, {}, {}, {}, {})
    }
}

@Preview(name = "FR-05")
@Composable
private fun PreviewPreview() {
    ResetTheme(themeMode = ThemeMode.Day) {
        JoinScreen(JoinUiState(code = "K7M2QX", preview = InvitePreview("g", "Night Owls", 3, 0L), myName = "Sam"), {}, {}, {}, {}, {}, {})
    }
}

@Preview(name = "FR-05 from link, day")
@Composable
private fun LinkPreviewDay() {
    ResetTheme(themeMode = ThemeMode.Day) {
        JoinScreen(
            JoinUiState(code = "K7M2QX", preview = InvitePreview("g", "Night Owls", 3, 0L), inviter = "Ada"),
            {},
            {},
            {},
            {},
            {},
            {},
        )
    }
}

@Preview(name = "FR-05 from link, night")
@Composable
private fun LinkPreviewNight() {
    ResetTheme(themeMode = ThemeMode.Night) {
        JoinScreen(
            JoinUiState(code = "K7M2QX", preview = InvitePreview("g", "Night Owls", 3, 0L), inviter = "Ada"),
            {},
            {},
            {},
            {},
            {},
            {},
        )
    }
}

@Preview(name = "FR-04 link expired, day")
@Composable
private fun LinkExpiredDay() {
    ResetTheme(themeMode = ThemeMode.Day) {
        JoinScreen(JoinUiState(code = "K7M2QX", problem = JoinProblem.EXPIRED, inviter = "Ada"), {}, {}, {}, {}, {}, {})
    }
}

@Preview(name = "FR-04 link expired, night")
@Composable
private fun LinkExpiredNight() {
    ResetTheme(themeMode = ThemeMode.Night) {
        JoinScreen(JoinUiState(code = "K7M2QX", problem = JoinProblem.EXPIRED, inviter = "Ada"), {}, {}, {}, {}, {}, {})
    }
}
