package com.mpcs.audit.core.ui.components

import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.LocaleSpan
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mpcs.audit.core.model.bilingual.AppLanguage
import com.mpcs.audit.core.model.bilingual.BilingualText
import com.mpcs.audit.core.model.domain.CheckStatus
import com.mpcs.audit.core.model.types.Money
import com.mpcs.audit.core.ui.R
import com.mpcs.audit.core.ui.locale.LocalAppLanguage
import com.mpcs.audit.core.ui.theme.AuditPalette
import java.util.Locale

/**
 * Renders Tamil and/or English text according to [LocalAppLanguage].
 * In BILINGUAL mode, Tamil appears first and English appears on line 2 in smaller secondary text.
 */
@Composable
fun BilingualLabel(
    textEn: String,
    textTa: String,
    modifier: Modifier = Modifier,
    language: AppLanguage = LocalAppLanguage.current,
    primaryStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    secondaryStyle: TextStyle = MaterialTheme.typography.bodySmall,
    primaryColor: Color = MaterialTheme.colorScheme.onSurface,
    secondaryColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val bilingual = BilingualText(en = textEn, ta = textTa).normalized()
    val primary = bilingual.primary(language)
    val secondary = bilingual.secondary(language)

    val accessibilityText = buildTalkBackDescription(bilingual, language)

    Column(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = accessibilityText
        },
    ) {
        Text(
            text = primary,
            style = primaryStyle,
            color = primaryColor,
        )
        if (secondary != null) {
            Text(
                text = secondary,
                style = secondaryStyle,
                color = secondaryColor,
            )
        }
    }
}

private fun buildTalkBackDescription(bilingual: BilingualText, language: AppLanguage): String {
    return when (language) {
        AppLanguage.TA -> bilingual.primary(AppLanguage.TA)
        AppLanguage.EN -> bilingual.primary(AppLanguage.EN)
        AppLanguage.BILINGUAL -> {
            val sb = SpannableStringBuilder()
            if (bilingual.ta.isNotBlank()) {
                val start = sb.length
                sb.append(bilingual.ta)
                sb.setSpan(LocaleSpan(Locale.forLanguageTag("ta-IN")), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            if (bilingual.en.isNotBlank()) {
                if (sb.isNotEmpty()) sb.append(", ")
                val start = sb.length
                sb.append(bilingual.en)
                sb.setSpan(LocaleSpan(Locale.ENGLISH), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            sb.toString()
        }
    }
}

/**
 * Quick language toggle (`த | EN | த+EN`) for the top app bar of every screen (Section 3A.1).
 */
@Composable
fun TopBarLanguageToggle(
    current: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
    onDarkBackground: Boolean = false,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val options = listOf(
            AppLanguage.TA to R.string.lang_toggle_ta,
            AppLanguage.EN to R.string.lang_toggle_en,
            AppLanguage.BILINGUAL to R.string.lang_toggle_bi,
        )
        val chipColors = if (onDarkBackground) {
            FilterChipDefaults.filterChipColors(
                containerColor = Color.White.copy(alpha = 0.14f),
                labelColor = Color.White,
                selectedContainerColor = AuditPalette.GoldHighlight,
                selectedLabelColor = AuditPalette.TextPrimary,
            )
        } else {
            FilterChipDefaults.filterChipColors(
                containerColor = Color.White,
                labelColor = AuditPalette.PrimaryBlue,
                selectedContainerColor = AuditPalette.PrimaryBlue,
                selectedLabelColor = Color.White,
            )
        }
        options.forEach { (lang, labelRes) ->
            val selected = current == lang
            FilterChip(
                selected = selected,
                onClick = { onSelect(lang) },
                colors = chipColors,
                label = {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            )
        }
    }
}

@Composable
fun LiveCheckStatusBadge(
    status: CheckStatus,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val (bg, textRes) = when (status) {
        CheckStatus.PASS -> AuditPalette.StatusPassGreen to R.string.badge_all_pass
        CheckStatus.WARNING -> AuditPalette.StatusWarnAmber to R.string.badge_warnings
        CheckStatus.FAIL -> AuditPalette.StatusFailRed to R.string.badge_blocked
    }
    val badgeLabel = stringResource(textRes)
    Surface(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .semantics(mergeDescendants = true) {
                contentDescription = badgeLabel
            }
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        color = bg,
    ) {
        Text(
            text = badgeLabel,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
        )
    }
}

/**
 * Persistent bottom footer showing Society code, year label, recalculation indicator,
 * check badge, and Export action (Section 6).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersistentAuditFooter(
    societyCode: String,
    yearLabel: String,
    checkStatus: CheckStatus,
    isRecalculating: Boolean,
    onBadgeClick: () -> Unit,
    onExportClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.White,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            if (isRecalculating) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f, fill = true).defaultMinSize(minWidth = 88.dp)) {
                    @Suppress("HardcodedText")
                    Text(
                        text = "$societyCode · $yearLabel",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    if (isRecalculating) {
                        Text(
                            text = stringResource(R.string.recalculating),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                LiveCheckStatusBadge(
                    status = checkStatus,
                    onClick = onBadgeClick,
                )
                Button(
                    onClick = onExportClick,
                    enabled = checkStatus != CheckStatus.FAIL,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(text = stringResource(R.string.export_report))
                }
            }
        }
    }
}

/**
 * Bilingual text field normalizing saved text to Unicode NFC (Section 3A.4).
 */
@Composable
fun TamilSafeTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    supportingText: String? = null,
    singleLine: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(BilingualText.normalizeNfc(it)) },
        label = { Text(text = label) },
        modifier = modifier.fillMaxWidth(),
        isError = isError,
        supportingText = supportingText?.let { msg -> { Text(text = msg) } },
        singleLine = singleLine,
        textStyle = MaterialTheme.typography.bodyLarge,
    )
}

/**
 * Monetary input field accepting Western (0-9) and Tamil numerals (௦-௯) plus comma/decimal tolerance.
 */
@Composable
fun MoneyAmountField(
    rawText: String,
    onRawTextChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
) {
    val parsed = Money.parseOrNull(rawText)
    OutlinedTextField(
        value = rawText,
        onValueChange = onRawTextChange,
        enabled = enabled,
        label = { Text(text = label) },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        isError = isError || (rawText.isNotBlank() && parsed == null),
        supportingText = supportingText?.let { msg -> { Text(text = msg) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            textAlign = TextAlign.End,
            fontWeight = FontWeight.Medium,
        ),
    )
}

