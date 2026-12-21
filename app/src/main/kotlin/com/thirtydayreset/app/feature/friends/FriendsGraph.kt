package com.thirtydayreset.app.feature.friends

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.thirtydayreset.app.BuildConfig
import com.thirtydayreset.app.R
import com.thirtydayreset.app.ResetApp
import com.thirtydayreset.app.feature.home.navigateToTab
import com.thirtydayreset.app.navigation.Routes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Friends tab (FR-01, FR-06 and its sheets) and the screens it opens: FR-02, FR-03, FR-04 with FR-05. */
fun NavGraphBuilder.friendsGraph(navController: NavController) {
    composable(Routes.FRIENDS) {
        val context = LocalContext.current
        val resources = LocalResources.current
        val viewModel: FriendsViewModel =
            viewModel(factory = FriendsViewModel.factory(context.applicationContext as ResetApp))
        val state by viewModel.state.collectAsStateWithLifecycle()
        val snackbar = remember { SnackbarHostState() }
        LifecycleResumeEffect(viewModel) {
            viewModel.onResume()
            onPauseOrDispose { }
        }
        val copied = resources.getString(R.string.fr03_copied)
        val newCode = resources.getString(R.string.fr03_new_ready)
        LaunchedEffect(viewModel) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    FriendsEffect.NewCodeReady -> snackbar.showSnackbar(newCode)
                    is FriendsEffect.CheerSent -> snackbar.showSnackbar(resources.getString(R.string.fr07_sent, effect.toName))
                }
            }
        }
        val scope = rememberCoroutineScope()
        FriendsScreen(
            state = state,
            snackbarHostState = snackbar,
            actions =
                FriendsActions(
                    onOpenTab = navController::navigateToTab,
                    onStartGroup = { navController.navigate(Routes.FRIENDS_CREATE) },
                    onJoinWithCode = { navController.navigate(Routes.friendsJoin()) },
                    onCopyCode = { code ->
                        context.copyToClipboard(code)
                        scope.launchSnackbar(snackbar, copied)
                    },
                    onShareInvite = { code, name -> context.shareInvite(code, name) },
                ),
            onEvent = viewModel::onEvent,
        )
    }
    composable(Routes.FRIENDS_CREATE) {
        val context = LocalContext.current
        val viewModel: CreateGroupViewModel = viewModel(factory = CreateGroupViewModel.factory(context.applicationContext as ResetApp))
        val state by viewModel.state.collectAsStateWithLifecycle()
        CreateGroupScreen(
            state = state,
            onGroupName = viewModel::onGroupName,
            onMyName = viewModel::onMyName,
            onCreate = {
                viewModel.create { groupId ->
                    navController.navigate(Routes.friendsInvite(groupId)) { popUpTo(Routes.FRIENDS) }
                }
            },
            onBack = { navController.popBackStack() },
        )
    }
    composable(
        route = Routes.FRIENDS_INVITE,
        arguments = listOf(navArgument(Routes.ARG_GROUP_ID) { type = NavType.StringType }),
    ) { entry ->
        val context = LocalContext.current
        val resources = LocalResources.current
        val groupId = checkNotNull(entry.arguments?.getString(Routes.ARG_GROUP_ID))
        val viewModel: InviteViewModel =
            viewModel(factory = InviteViewModel.factory(context.applicationContext as ResetApp, groupId))
        val state by viewModel.state.collectAsStateWithLifecycle()
        val snackbar = remember { SnackbarHostState() }
        val copied = resources.getString(R.string.fr03_copied)
        val newCode = resources.getString(R.string.fr03_new_ready)
        val scope = rememberCoroutineScope()
        state?.let { invite ->
            InviteScreen(
                groupName = invite.groupName,
                code = invite.code,
                expiresOn = invite.expiresOn,
                onCopy = {
                    context.copyToClipboard(invite.code)
                    scope.launchSnackbar(snackbar, copied)
                },
                onShare = { context.shareInvite(invite.code, invite.groupName) },
                onNewCode = {
                    viewModel.newCode()
                    scope.launchSnackbar(snackbar, newCode)
                },
                onDone = { navController.popBackStack(Routes.FRIENDS, inclusive = false) },
                snackbarHostState = snackbar,
            )
        }
    }
    composable(
        route = Routes.FRIENDS_JOIN,
        arguments =
            listOf(
                navArgument(Routes.ARG_CODE) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(Routes.ARG_INVITER) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
    ) { entry ->
        val context = LocalContext.current
        val code = entry.arguments?.getString(Routes.ARG_CODE)
        val inviter = entry.arguments?.getString(Routes.ARG_INVITER)
        val viewModel: JoinViewModel =
            viewModel(factory = JoinViewModel.factory(context.applicationContext as ResetApp, code, inviter))
        val state by viewModel.state.collectAsStateWithLifecycle()
        val backToFriends = { navController.popBackStack(Routes.FRIENDS, inclusive = false) }
        JoinScreen(
            state = state,
            onCode = viewModel::onCode,
            onMyName = viewModel::onMyName,
            onCheck = viewModel::check,
            onJoin = { viewModel.join(onJoined = { backToFriends() }) },
            onBack = { if (state.preview != null) viewModel.backToCode() else navController.popBackStack() },
            onBackToFriends = { backToFriends() },
        )
    }
}

private fun CoroutineScope.launchSnackbar(
    host: SnackbarHostState,
    message: String,
) {
    launch { host.showSnackbar(message) }
}

private fun Context.copyToClipboard(code: String) {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.fr03_code_label), code))
}

/** Share text: "Join my group: {link} (code {code})". The link carries only the code. */
private fun Context.shareInvite(
    code: String,
    groupName: String,
) {
    val link = "https://${BuildConfig.INVITE_HOST}/join/$code"
    val send =
        Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, getString(R.string.fr03_share_text, link, code))
            .putExtra(Intent.EXTRA_SUBJECT, groupName)
    startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
