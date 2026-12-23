package com.thirtydayreset.app.feature.friends

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.feature.home.HomeIcons
import com.thirtydayreset.app.feature.home.MainTab
import com.thirtydayreset.app.feature.home.MainTabBar
import com.thirtydayreset.app.feature.home.PaperCard
import com.thirtydayreset.app.feature.home.rememberTimeText
import com.thirtydayreset.app.feature.paywall.PaywallIcons
import com.thirtydayreset.app.feature.settings.InfoBanner
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.designsystem.ResetShape
import com.thirtydayreset.core.designsystem.ResetTheme
import com.thirtydayreset.core.designsystem.ThemeMode
import java.time.Instant
import java.time.LocalDate

/** What the screen asks its host to do besides sending events to the view model. */
data class FriendsActions(
    val onOpenTab: (MainTab) -> Unit,
    val onStartGroup: () -> Unit,
    val onJoinWithCode: () -> Unit,
    val onCopyCode: (String) -> Unit,
    val onShareInvite: (code: String, groupName: String) -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FriendsScreen(
    state: FriendsUiState,
    snackbarHostState: SnackbarHostState,
    actions: FriendsActions,
    onEvent: (FriendsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val inGroups = state as? FriendsUiState.InGroups
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { FriendsTopBar(showMenu = inGroups != null, onEvent = onEvent) },
        bottomBar = { MainTabBar(selected = MainTab.FRIENDS, onSelect = actions.onOpenTab) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { inner ->
        PullToRefreshBox(
            // The skeleton is the progress, so the indicator only follows the finger.
            isRefreshing = false,
            onRefresh = { onEvent(FriendsEvent.Retry) },
            modifier = Modifier.fillMaxSize().padding(inner),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier =
                    Modifier
                        .widthIn(max = ResetTheme.spacing.contentMaxWidth)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = ResetTheme.spacing.screenMargin, vertical = ResetTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md),
            ) {
                when (state) {
                    FriendsUiState.Loading -> LoadingFriends()
                    FriendsUiState.Empty -> EmptyFriends(actions)
                    FriendsUiState.Offline -> InfoBanner(stringResource(R.string.fr06_offline_no_time), PaywallIcons.CloudOff)
                    FriendsUiState.Error ->
                        Text(
                            stringResource(R.string.fr06_error),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    is FriendsUiState.InGroups -> GroupContent(state, actions, onEvent)
                }
            }
        }
    }
    if (inGroups != null) FriendsSheetHost(inGroups, actions, onEvent)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FriendsTopBar(
    showMenu: Boolean,
    onEvent: (FriendsEvent) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    TopAppBar(
        title = { Text(stringResource(R.string.fr06_title), modifier = Modifier.semantics { heading() }) },
        actions = {
            if (showMenu) {
                Box {
                    IconButton(onClick = { open = true }) {
                        Icon(FriendsIcons.More, contentDescription = stringResource(R.string.fr06_menu))
                    }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.fr06_menu_rename)) },
                            onClick = {
                                open = false
                                onEvent(FriendsEvent.OpenRename)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.fr06_menu_leave), color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                open = false
                                onEvent(FriendsEvent.AskLeave)
                            },
                        )
                    }
                }
            }
        },
    )
}

/** FR-01. */
@Composable
private fun EmptyFriends(actions: FriendsActions) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = ResetTheme.spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md),
    ) {
        val tb = stringResource(R.string.fr01_illustration_tb)
        Row(
            modifier = Modifier.semantics { contentDescription = tb },
            horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm),
        ) {
            repeat(2) {
                Icon(HomeIcons.Today, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(72.dp))
            }
        }
        Text(
            stringResource(R.string.fr01_heading),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.fr01_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(onClick = actions.onStartGroup, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.fr01_start))
        }
        FilledTonalButton(onClick = actions.onJoinWithCode, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.fr01_join))
        }
    }
}

@Composable
private fun OfflineBanner(notice: OfflineNotice) {
    val text =
        notice.lastUpdate?.let { stringResource(R.string.fr06_offline, rememberTimeText(it.toEpochMilli())) }
            ?: stringResource(R.string.fr06_offline_no_time)
    InfoBanner(text, PaywallIcons.CloudOff)
}

/** Skeleton rows, static so there is nothing to reduce for reduced motion. */
@Composable
private fun LoadingFriends() {
    PaperCard {
        repeat(3) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.md),
            ) {
                Box(Modifier.size(40.dp).background(ResetTheme.colors.skeleton, CircleShape))
                Box(Modifier.weight(1f).height(16.dp).background(ResetTheme.colors.skeleton, MaterialTheme.shapes.small))
            }
        }
    }
}

/** FR-06. */
@Composable
private fun GroupContent(
    state: FriendsUiState.InGroups,
    actions: FriendsActions,
    onEvent: (FriendsEvent) -> Unit,
) {
    val group = state.selected
    state.offline?.let { OfflineBanner(it) }
    if (state.groups.size > 1) GroupSwitcher(state, onEvent)
    // Members not on this phone yet are on the way, unless offline.
    val loaded = group.members.isNotEmpty()
    if (!loaded && state.offline == null) LoadingFriends()
    if (loaded) Text(groupLine(group), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

    if (group.isSolo) {
        InviteCodeCard(
            code = group.inviteCode,
            expiresOn = group.inviteExpiresOn,
            title = stringResource(R.string.fr06_waiting_title),
            subtitle = stringResource(R.string.fr06_waiting_body),
            large = true,
            onCopy = { actions.onCopyCode(group.inviteCode) },
            onShare = { actions.onShareInvite(group.inviteCode, group.name) },
            onNewCode = { onEvent(FriendsEvent.GetNewCode) },
        )
    }

    if (loaded) {
        PaperCard {
            Column(modifier = Modifier.selectableGroup()) {
                group.members.forEach { row ->
                    MemberRowItem(row = row, onSendEncouragement = { onEvent(FriendsEvent.OpenCheer(row.uid)) })
                }
            }
        }
    }

    if (loaded && !group.isSolo && !group.isFull) {
        InviteCodeCard(
            code = group.inviteCode,
            expiresOn = group.inviteExpiresOn,
            title = stringResource(R.string.fr06_invite_more),
            onCopy = { actions.onCopyCode(group.inviteCode) },
            onShare = { actions.onShareInvite(group.inviteCode, group.name) },
            onNewCode = { onEvent(FriendsEvent.GetNewCode) },
        )
    }

    if (state.canAddGroup) {
        TextButton(onClick = { onEvent(FriendsEvent.OpenAddGroup) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Icon(FriendsIcons.Add, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                stringResource(R.string.fr06_add_another),
                modifier = Modifier.weight(1f).padding(start = ResetTheme.spacing.xs),
                textAlign = TextAlign.Start,
            )
            Text(stringResource(R.string.fr06_add_count, state.groups.size), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    PrivacyRule()
}

@Composable
private fun groupLine(group: GroupDetail): String =
    when {
        group.isSolo -> stringResource(R.string.fr06_group_line_solo, group.name)
        group.isFull -> stringResource(R.string.fr06_group_line_full, group.name)
        else -> stringResource(R.string.fr06_group_line, group.name, group.members.size)
    }

@Composable
private fun GroupSwitcher(
    state: FriendsUiState.InGroups,
    onEvent: (FriendsEvent) -> Unit,
) {
    val label = stringResource(R.string.fr06_switcher_tb, state.groups.size, GroupDetail.MAX_GROUPS)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScrollRow().semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xs),
    ) {
        state.groups.forEach { chip ->
            val selected = chip.id == state.selected.id
            FilterChip(
                selected = selected,
                onClick = { onEvent(FriendsEvent.SelectGroup(chip.id)) },
                label = { Text(chip.name, maxLines = 1) },
                leadingIcon = if (selected) ({ Icon(Glyphs.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }) else null,
                modifier = Modifier.heightIn(min = 36.dp),
            )
        }
    }
}

@Composable
private fun Modifier.horizontalScrollRow(): Modifier = this.then(Modifier.horizontalScroll(rememberScrollState()))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FriendsSheetHost(
    state: FriendsUiState.InGroups,
    actions: FriendsActions,
    onEvent: (FriendsEvent) -> Unit,
) {
    when (val sheet = state.sheet) {
        FriendsSheet.None -> Unit
        FriendsSheet.AddGroup ->
            ModalBottomSheet(
                onDismissRequest = { onEvent(FriendsEvent.CloseSheet) },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                shape = ResetShape.BottomSheet,
                containerColor = ResetTheme.colors.sheetContainer,
            ) { AddGroupSheet(state.groups.size, actions, onEvent) }
        is FriendsSheet.Cheer ->
            ModalBottomSheet(
                onDismissRequest = { onEvent(FriendsEvent.CloseSheet) },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                shape = ResetShape.BottomSheet,
                containerColor = ResetTheme.colors.sheetContainer,
            ) { CheerSheet(sheet, onEvent) }
        is FriendsSheet.Rename ->
            ModalBottomSheet(
                onDismissRequest = { onEvent(FriendsEvent.CloseSheet) },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                shape = ResetShape.BottomSheet,
                containerColor = ResetTheme.colors.sheetContainer,
            ) { RenameSheet(sheet, onEvent) }
        FriendsSheet.ConfirmLeave ->
            AlertDialog(
                onDismissRequest = { onEvent(FriendsEvent.CloseSheet) },
                title = { Text(stringResource(R.string.fr08_title, state.selected.name)) },
                text = { Text(stringResource(R.string.fr08_body)) },
                dismissButton = {
                    TextButton(
                        onClick = { onEvent(FriendsEvent.CloseSheet) },
                    ) { Text(stringResource(R.string.fr08_cancel)) }
                },
                confirmButton = {
                    TextButton(onClick = { onEvent(FriendsEvent.ConfirmLeave) }) {
                        Text(stringResource(R.string.fr08_leave), color = MaterialTheme.colorScheme.error)
                    }
                },
            )
    }
}

/** FR-09. */
@Composable
internal fun AddGroupSheet(
    groupCount: Int,
    actions: FriendsActions,
    onEvent: (FriendsEvent) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .padding(
                    horizontal = ResetTheme.spacing.screenMargin,
                ).padding(bottom = ResetTheme.spacing.md)
                .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm),
    ) {
        Text(stringResource(R.string.fr09_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text(
            stringResource(R.string.fr09_body, groupCount),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SheetOption(stringResource(R.string.fr09_start), stringResource(R.string.fr09_start_body)) {
            onEvent(FriendsEvent.CloseSheet)
            actions.onStartGroup()
        }
        SheetOption(stringResource(R.string.fr09_join), stringResource(R.string.fr09_join_body)) {
            onEvent(FriendsEvent.CloseSheet)
            actions.onJoinWithCode()
        }
        PrivacyRule(text = stringResource(R.string.fr09_footnote))
        TextButton(onClick = { onEvent(FriendsEvent.CloseSheet) }, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(R.string.fr09_cancel))
        }
    }
}

@Composable
private fun SheetOption(
    title: String,
    body: String,
    onClick: () -> Unit,
) {
    PaperCard(onClick = onClick) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** FR-07. */
@Composable
internal fun CheerSheet(
    sheet: FriendsSheet.Cheer,
    onEvent: (FriendsEvent) -> Unit,
) {
    val presets =
        listOf(R.string.fr07_preset_0, R.string.fr07_preset_1, R.string.fr07_preset_2, R.string.fr07_preset_3)
    Column(
        modifier =
            Modifier
                .padding(
                    horizontal = ResetTheme.spacing.screenMargin,
                ).padding(bottom = ResetTheme.spacing.md)
                .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm),
    ) {
        Text(
            stringResource(R.string.fr07_title, sheet.toName),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xs)) {
            presets.forEachIndexed { id, res ->
                val chosen = sheet.selectedPreset == id
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (chosen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = chosen,
                                enabled = !sheet.sentToday,
                                role = Role.RadioButton,
                                onClick = { onEvent(FriendsEvent.PickPreset(id)) },
                            ),
                ) {
                    Row(
                        modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = ResetTheme.spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = chosen, onClick = null, modifier = Modifier.padding(ResetTheme.spacing.xs))
                        Text(
                            stringResource(res),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = ResetTheme.spacing.xs),
                        )
                    }
                }
            }
        }
        Button(
            onClick = { onEvent(FriendsEvent.SendCheer) },
            enabled = sheet.selectedPreset != null && !sheet.sentToday && !sheet.sending,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(stringResource(if (sheet.sentToday) R.string.fr07_sent_today else R.string.fr07_send))
        }
        if (sheet.failed) {
            Text(stringResource(R.string.fr07_error), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Text(
            stringResource(R.string.fr07_delivery, sheet.toName),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.fr07_footnote),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun RenameSheet(
    sheet: FriendsSheet.Rename,
    onEvent: (FriendsEvent) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .padding(
                    horizontal = ResetTheme.spacing.screenMargin,
                ).padding(bottom = ResetTheme.spacing.md)
                .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm),
    ) {
        Text(
            stringResource(R.string.fr06_rename_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        OutlinedTextField(
            value = sheet.draft,
            onValueChange = { onEvent(FriendsEvent.RenameText(it)) },
            label = { Text(stringResource(R.string.fr02_group_label)) },
            singleLine = true,
            supportingText = { Text(stringResource(R.string.fr02_counter, sheet.draft.length, GROUP_NAME_MAX)) },
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { onEvent(FriendsEvent.SaveRename) },
            enabled = sheet.draft.isNotBlank(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text(stringResource(R.string.fr06_rename_save)) }
    }
}

private fun sampleRows(): List<MemberRow> =
    listOf(
        MemberRow("me", "Sam", true, 9, 8, MemberBadge.CHECKED_IN),
        MemberRow("a", "Ada", false, 9, 7, MemberBadge.NOT_YET),
        MemberRow("b", "Jonas", false, 9, 7, MemberBadge.MISSED_YESTERDAY),
        MemberRow("c", "Mina", false, 30, 26, MemberBadge.DONE),
    )

private fun sampleState(groups: Int = 2) =
    FriendsUiState.InGroups(
        groups = List(groups) { GroupChip("g$it", if (it == 0) "Night Owls" else "Cousins") },
        selected = GroupDetail("g0", "Night Owls", sampleRows(), "K7M2QX", LocalDate.of(2027, 1, 9)),
        canAddGroup = groups < 3,
    )

private val previewActions = FriendsActions({}, {}, {}, {}, { _, _ -> })

@Preview(name = "Friends, empty, day", heightDp = 800)
@Composable
private fun EmptyPreview() {
    ResetTheme(themeMode = ThemeMode.Day) { FriendsScreen(FriendsUiState.Empty, SnackbarHostState(), previewActions, {}) }
}

@Preview(name = "Friends, group, night", heightDp = 1200)
@Composable
private fun GroupPreview() {
    ResetTheme(themeMode = ThemeMode.Night) { FriendsScreen(sampleState(), SnackbarHostState(), previewActions, {}) }
}

@Preview(name = "Friends, cheer sheet")
@Composable
private fun CheerPreview() {
    ResetTheme(themeMode = ThemeMode.Day) { CheerSheet(FriendsSheet.Cheer("b", "Jonas", selectedPreset = 1), {}) }
}

private class ConnectionStates : PreviewParameterProvider<FriendsUiState> {
    override val values =
        sequenceOf(
            FriendsUiState.Loading,
            sampleState().copy(offline = OfflineNotice(Instant.EPOCH)),
            FriendsUiState.Offline,
            FriendsUiState.Error,
        )
}

@Preview(name = "Friends, states, day", heightDp = 1200)
@Preview(name = "Friends, states, night", heightDp = 1200, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StatesPreview(
    @PreviewParameter(ConnectionStates::class) state: FriendsUiState,
) {
    ResetTheme { FriendsScreen(state, SnackbarHostState(), previewActions, {}) }
}
