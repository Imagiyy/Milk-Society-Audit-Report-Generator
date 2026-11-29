package com.mpcs.audit.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mpcs.audit.core.ui.R

enum class ScreenHelpTopic(
    val titleRes: Int,
    val whatToEnterRes: Int,
    val whereItPostsRes: Int,
) {
    SOCIETY_LIST(R.string.help_title_society, R.string.help_enter_society, R.string.help_posts_society),
    YEAR_LIST(R.string.help_title_year, R.string.help_enter_year, R.string.help_posts_year),
    YEAR_DASHBOARD(R.string.help_title_dashboard, R.string.help_enter_dashboard, R.string.help_posts_dashboard),
    OPENING(R.string.help_title_opening, R.string.help_enter_opening, R.string.help_posts_opening),
    MILK(R.string.help_title_milk, R.string.help_enter_milk, R.string.help_posts_milk),
    DAYBOOK(R.string.help_title_daybook, R.string.help_enter_daybook, R.string.help_posts_daybook),
    BANK(R.string.help_title_bank, R.string.help_enter_bank, R.string.help_posts_bank),
    UNION(R.string.help_title_union, R.string.help_enter_union, R.string.help_posts_union),
    SCHEDULES(R.string.help_title_schedules, R.string.help_enter_schedules, R.string.help_posts_schedules),
    STOCK_MANUAL(R.string.help_title_stock, R.string.help_enter_stock, R.string.help_posts_stock),
    STATEMENTS(R.string.help_title_statements, R.string.help_enter_statements, R.string.help_posts_statements),
    CHECKS(R.string.help_title_checks, R.string.help_enter_checks, R.string.help_posts_checks),
    REPORT(R.string.help_title_report, R.string.help_enter_report, R.string.help_posts_report),
    SETTINGS(R.string.help_title_settings, R.string.help_enter_settings, R.string.help_posts_settings),
    ;

    companion object {
        fun fromWorkspaceSection(section: WorkspaceSection?): ScreenHelpTopic = when (section) {
            null -> YEAR_DASHBOARD
            WorkspaceSection.OPENING -> OPENING
            WorkspaceSection.MILK -> MILK
            WorkspaceSection.DAYBOOK -> DAYBOOK
            WorkspaceSection.BANK -> BANK
            WorkspaceSection.UNION -> UNION
            WorkspaceSection.SCHEDULES -> SCHEDULES
            WorkspaceSection.STOCK_MANUAL -> STOCK_MANUAL
            WorkspaceSection.STATEMENTS -> STATEMENTS
            WorkspaceSection.CHECKS -> CHECKS
            WorkspaceSection.REPORT -> REPORT
        }
    }
}

/**
 * Accessible (>=48dp) contextual Help (`?`) button displaying localized guidance for each screen:
 * what data to enter and where entries post across schedules and statements (Section 3A.8 / Phase 6C).
 */
@Composable
fun ScreenHelpIconButton(
    topic: ScreenHelpTopic,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }

    IconButton(
        onClick = { open = true },
        modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
            contentDescription = stringResource(R.string.help_btn_desc),
        )
    }

    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(text = stringResource(topic.titleRes)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.help_what_to_enter_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(topic.whatToEnterRes),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(R.string.help_where_it_posts_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(topic.whereItPostsRes),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { open = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(text = stringResource(R.string.close))
                }
            },
        )
    }
}

