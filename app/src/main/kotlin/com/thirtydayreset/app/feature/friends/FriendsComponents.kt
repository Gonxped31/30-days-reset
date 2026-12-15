package com.thirtydayreset.app.feature.friends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thirtydayreset.app.R
import com.thirtydayreset.app.feature.home.HomeIcons
import com.thirtydayreset.app.feature.home.IconTextRow
import com.thirtydayreset.app.feature.home.PaperCard
import com.thirtydayreset.app.ui.Glyphs
import com.thirtydayreset.core.designsystem.ResetShape
import com.thirtydayreset.core.designsystem.ResetTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** "Friends see your day and days kept. Never your letter or apps." with the eye icon. */
@Composable
internal fun PrivacyRule(
    modifier: Modifier = Modifier,
    text: String = stringResource(R.string.fr_privacy_rule),
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            FriendsIcons.Eye,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Avatar: the first letter of the name on a calm tint. Decorative, so TalkBack skips it. */
@Composable
internal fun Avatar(
    name: String,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.size(44.dp), shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.clearAndSetSemantics { }) {
            Text(
                text = name.trim().take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

/** Status badge: icon and a word, never colour alone (design-system.md). */
@Composable
internal fun Badge(
    icon: ImageVector,
    text: String,
    done: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val container = if (done) colors.secondaryContainer else colors.surface
    val content = if (done) colors.onSecondaryContainer else colors.onSurfaceVariant
    Surface(
        modifier = modifier,
        shape = ResetShape.Chip,
        color = container,
        border = if (done) null else androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = ResetTheme.spacing.sm, vertical = ResetTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xxs),
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, color = content)
        }
    }
}

/** One member (FR-06). The whole row is one TalkBack node. */
@Composable
internal fun MemberRowItem(
    row: MemberRow,
    onSendEncouragement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = if (row.isMe) stringResource(R.string.fr06_you, row.name) else row.name
    val sub = stringResource(R.string.fr06_day_kept, row.day, row.daysKept)
    val badgeText = badgeText(row.badge)
    val spoken =
        if (row.badge == MemberBadge.MISSED_YESTERDAY && !row.isMe) {
            stringResource(R.string.fr06_row_tb_missed, row.name, row.day, row.daysKept)
        } else {
            stringResource(R.string.fr06_row_tb, title, row.day, row.daysKept, badgeText)
        }
    Column(modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = spoken }) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm),
        ) {
            Avatar(row.name)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (row.badge != MemberBadge.MISSED_YESTERDAY) {
                Badge(badgeIcon(row.badge), badgeText, done = row.badge == MemberBadge.CHECKED_IN || row.badge == MemberBadge.DONE)
            }
        }
        if (row.badge == MemberBadge.MISSED_YESTERDAY) {
            Row(
                modifier = Modifier.padding(start = 44.dp + ResetTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xs),
            ) {
                Icon(
                    HomeIcons.Moon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    stringResource(R.string.fr06_missed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!row.isMe) {
                OutlinedButton(
                    onClick = onSendEncouragement,
                    modifier = Modifier.padding(start = 44.dp + ResetTheme.spacing.sm).heightIn(min = 40.dp),
                ) { Text(stringResource(R.string.fr06_send_encouragement), style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

@Composable
private fun badgeText(badge: MemberBadge): String =
    stringResource(
        when (badge) {
            MemberBadge.CHECKED_IN -> R.string.fr06_badge_checked_in
            MemberBadge.NOT_YET -> R.string.fr06_badge_not_yet
            MemberBadge.DONE -> R.string.fr06_badge_done
            MemberBadge.PAUSED -> R.string.fr06_badge_paused
            MemberBadge.MISSED_YESTERDAY -> R.string.fr06_missed
        },
    )

private fun badgeIcon(badge: MemberBadge): ImageVector =
    when (badge) {
        MemberBadge.CHECKED_IN, MemberBadge.DONE -> Glyphs.Check
        MemberBadge.NOT_YET -> FriendsIcons.Clock
        MemberBadge.PAUSED -> FriendsIcons.Pause
        MemberBadge.MISSED_YESTERDAY -> HomeIcons.Moon
    }

/** Spaces the code for reading aloud: "K7M2QX" -> "K7M 2QX". */
internal fun displayCode(code: String): String = if (code.length == 6) "${code.take(3)} ${code.drop(3)}" else code

internal fun formatExpiry(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))

/** The invite code card (FR-03 and the FR-06 invite card). [large] is the solo "Waiting for friends" variant. */
@Composable
internal fun InviteCodeCard(
    code: String,
    expiresOn: LocalDate?,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onNewCode: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.fr03_code_label),
    subtitle: String? = null,
    large: Boolean = false,
) {
    PaperCard(modifier = modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (expiresOn != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.xxs),
                modifier = Modifier.padding(top = ResetTheme.spacing.xxs),
            ) {
                Icon(
                    FriendsIcons.Clock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    stringResource(R.string.fr03_expires, formatExpiry(expiresOn)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val codeDescription = stringResource(R.string.fr03_code_tb, code.toList().joinToString(" "))
        Text(
            text = displayCode(code),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = if (large) ResetTheme.spacing.md else ResetTheme.spacing.sm)
                    .semantics { contentDescription = codeDescription },
            textAlign = TextAlign.Center,
            style = if (large) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 4.sp,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(ResetTheme.spacing.sm), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onCopy, modifier = Modifier.heightIn(min = 40.dp)) {
                Icon(FriendsIcons.Copy, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.fr03_copy), modifier = Modifier.padding(start = ResetTheme.spacing.xs))
            }
            FilledTonalButton(onClick = onShare, modifier = Modifier.heightIn(min = 40.dp)) {
                Icon(FriendsIcons.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.fr03_share_small), modifier = Modifier.padding(start = ResetTheme.spacing.xs))
            }
        }
        TextButton(onClick = onNewCode, modifier = Modifier.heightIn(min = ResetTheme.spacing.minTouchTarget)) {
            Icon(FriendsIcons.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.fr03_new_code), modifier = Modifier.padding(start = ResetTheme.spacing.xs))
        }
    }
}

/** A line with an icon, used for the notes under the invite card. */
@Composable
internal fun NoteRow(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
) {
    IconTextRow(icon = icon, title = text, modifier = modifier, iconTint = MaterialTheme.colorScheme.onSurfaceVariant)
}
