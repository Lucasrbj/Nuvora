package bo.nuvora.app.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import bo.nuvora.app.domain.models.LegalValidationStatus
import bo.nuvora.app.domain.models.PeriodStatus
import com.example.R

/**
 * Nuvora Balance Logo: Three vertical geometric modules of ascending height aligned on a common base.
 */
@Composable
fun NuvoraBalanceLogo(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    withNavyBadge: Boolean = true
) {
    val colors = NuvoraThemeTokens.colors
    val logoCd = stringResource(R.string.cd_nuvora_logo)
    val firstBarColor = if (withNavyBadge || colors.isDark) Color.White else NuvoraPrimaryLight
    val secondBarColor = if (withNavyBadge || colors.isDark) NuvoraTechGreenDark else NuvoraSecondaryLight
    val thirdBarColor = if (withNavyBadge || colors.isDark) NuvoraAccentLight else NuvoraAccentLight

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = logoCd }
            .then(
                if (withNavyBadge) {
                    Modifier.background(
                        color = NuvoraPrimaryLight,
                        shape = RoundedCornerShape(size * 0.24f)
                    )
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(if (withNavyBadge) size * 0.64f else size)) {
            val w = this.size.width
            val h = this.size.height
            val barW = w * 0.24f
            val gap = w * 0.14f
            val radius = CornerRadius(barW * 0.25f, barW * 0.25f)

            // Module 1: Organization (50% height)
            val h1 = h * 0.50f
            drawRoundRect(
                color = firstBarColor,
                topLeft = Offset(0f, h - h1),
                size = Size(barW, h1),
                cornerRadius = radius
            )

            // Module 2: Processing & Balance (75% height)
            val h2 = h * 0.75f
            drawRoundRect(
                color = secondBarColor,
                topLeft = Offset(barW + gap, h - h2),
                size = Size(barW, h2),
                cornerRadius = radius
            )

            // Module 3: Financial Results & Control (100% height)
            val h3 = h
            drawRoundRect(
                color = thirdBarColor,
                topLeft = Offset((barW + gap) * 2f, 0f),
                size = Size(barW, h3),
                cornerRadius = radius
            )
        }
    }
}

@Composable
fun NuvoraCard(
    modifier: Modifier = Modifier,
    containerColor: Color = NuvoraThemeTokens.colors.card,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = NuvoraThemeTokens.colors
    val cardModifier = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else {
        modifier
    }

    Card(
        modifier = cardModifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, colors.border),
        elevation = CardDefaults.cardElevation(defaultElevation = if (colors.isDark) 0.dp else 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun NuvoraPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    val finalModifier = modifier
        .heightIn(min = 50.dp)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)

    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = finalModifier,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NuvoraSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    val colors = NuvoraThemeTokens.colors
    val finalModifier = modifier
        .heightIn(min = 48.dp)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = finalModifier,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.border),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NuvoraTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    supportingText: String? = null,
    isError: Boolean = false,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    testTag: String? = null
) {
    val colors = NuvoraThemeTokens.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = if (placeholder.isNotEmpty()) {
            { Text(placeholder, color = colors.textSecondary) }
        } else null,
        supportingText = if (!supportingText.isNullOrBlank()) {
            { Text(supportingText) }
        } else null,
        isError = isError,
        singleLine = singleLine,
        enabled = enabled,
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.primaryAction,
            unfocusedBorderColor = colors.border,
            errorBorderColor = colors.error,
            focusedContainerColor = colors.card,
            unfocusedContainerColor = colors.card
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    )
}

@Composable
fun NuvoraMoneyText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = NuvoraMoneyCardStyle,
    color: Color = NuvoraThemeTokens.colors.textPrimary,
    maxLines: Int = 1
) {
    Text(
        text = text,
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun StatusPill(
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = tint.copy(alpha = 0.14f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = tint,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ValidationBadge(status: LegalValidationStatus, modifier: Modifier = Modifier) {
    val colors = NuvoraThemeTokens.colors
    val tint = when (status) {
        LegalValidationStatus.VERIFICADO -> colors.success
        LegalValidationStatus.PROVISIONAL -> colors.warning
        LegalValidationStatus.REQUIERE_REVISION -> colors.error
        LegalValidationStatus.NO_APLICABLE -> colors.textSecondary
    }
    StatusPill(label = status.label, tint = tint, modifier = modifier)
}

@Composable
fun PeriodStatusBadge(status: PeriodStatus, modifier: Modifier = Modifier) {
    val colors = NuvoraThemeTokens.colors
    val tint = when (status) {
        PeriodStatus.SIN_REGISTRO -> colors.textSecondary
        PeriodStatus.PENDIENTE -> colors.warning
        PeriodStatus.CALCULADO -> colors.techGreen
        PeriodStatus.CERRADO -> colors.primaryAction
    }
    StatusPill(label = status.label, tint = tint, modifier = modifier)
}

@Composable
fun NuvoraEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = NuvoraThemeTokens.colors
    NuvoraCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(colors.surfaceSecondary, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.primaryAction,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            if (actionText != null && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                NuvoraPrimaryButton(
                    text = actionText,
                    onClick = onAction,
                    testTag = "empty_state_action"
                )
            }
        }
    }
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmText: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NuvoraThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) colors.error else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("confirm_dialog_button")
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    val colors = NuvoraThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}
