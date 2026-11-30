package com.example.simple.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.simple.ui.model.IndustrialStatus
import com.example.simple.ui.model.WorkflowStepState

private data class StatusPalette(
    val container: Color,
    val content: Color,
    val border: Color,
    val symbol: String
)

@Composable
private fun paletteFor(status: IndustrialStatus): StatusPalette {
    val colors = MaterialTheme.colorScheme

    return when (status) {
        IndustrialStatus.NEUTRAL -> StatusPalette(
            container = colors.surfaceVariant,
            content = colors.onSurfaceVariant,
            border = colors.outlineVariant,
            symbol = "○"
        )

        IndustrialStatus.INFO -> StatusPalette(
            container = colors.primaryContainer,
            content = colors.onPrimaryContainer,
            border = colors.primary,
            symbol = "●"
        )

        IndustrialStatus.RUNNING -> StatusPalette(
            container = colors.primaryContainer,
            content = colors.onPrimaryContainer,
            border = colors.primary,
            symbol = "▶"
        )

        IndustrialStatus.SUCCESS -> StatusPalette(
            container = colors.tertiaryContainer,
            content = colors.onTertiaryContainer,
            border = colors.tertiary,
            symbol = "✓"
        )

        IndustrialStatus.WARNING -> StatusPalette(
            container = Color(0xFFFFE8B8),
            content = Color(0xFF5A3A00),
            border = Color(0xFFB56A00),
            symbol = "!"
        )

        IndustrialStatus.ALARM -> StatusPalette(
            container = colors.errorContainer,
            content = colors.onErrorContainer,
            border = colors.error,
            symbol = "!"
        )

        IndustrialStatus.OFFLINE -> StatusPalette(
            container = Color(0xFFE1E4E8),
            content = Color(0xFF30363D),
            border = Color(0xFF6E7781),
            symbol = "×"
        )
    }
}

@Composable
fun IndustrialTopBar(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)? = null,
    trailingContent: @Composable RowScope.() -> Unit = {}
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("戻る")
                }

                Spacer(modifier = Modifier.width(16.dp))
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            trailingContent()
        }
    }
}

@Composable
fun ConnectionBadge(
    name: String,
    connected: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = paletteFor(
        if (connected) IndustrialStatus.SUCCESS else IndustrialStatus.OFFLINE
    )

    Surface(
        modifier = modifier,
        color = palette.container,
        contentColor = palette.content,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Text(
            text = "${palette.symbol} $name ${if (connected) "接続済み" else "未接続"}",
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium
        )
    }
}

@Composable
fun IndustrialSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge
                )

                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            content()
        }
    }
}

@Composable
fun InformationRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueStatus: IndustrialStatus = IndustrialStatus.NEUTRAL
) {
    val palette = paletteFor(valueStatus)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.End,
            color = if (valueStatus == IndustrialStatus.NEUTRAL) {
                MaterialTheme.colorScheme.onSurface
            } else {
                palette.content
            }
        )
    }
}

@Composable
fun StatusBand(
    label: String,
    value: String,
    status: IndustrialStatus,
    modifier: Modifier = Modifier,
    supportingText: String? = null
) {
    val palette = paletteFor(status)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = palette.container,
        contentColor = palette.content,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${palette.symbol} $label",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium
                )

                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (supportingText != null) {
                Text(
                    text = supportingText,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
fun MessagePanel(
    title: String,
    message: String,
    status: IndustrialStatus,
    modifier: Modifier = Modifier,
    fontFamily: FontFamily? = null
) {
    val palette = paletteFor(status)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = palette.container,
        contentColor = palette.content,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "${palette.symbol} $title",
                style = MaterialTheme.typography.titleMedium
            )

            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = fontFamily
            )
        }
    }
}

@Composable
fun WorkflowStepIndicator(
    steps: List<String>,
    currentIndex: Int,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
    ) {
        steps.forEachIndexed { index, label ->
            val state = when {
                index < currentIndex -> WorkflowStepState.COMPLETE
                index == currentIndex -> WorkflowStepState.CURRENT
                else -> WorkflowStepState.UPCOMING
            }

            val status = when (state) {
                WorkflowStepState.COMPLETE -> IndustrialStatus.SUCCESS
                WorkflowStepState.CURRENT -> IndustrialStatus.INFO
                WorkflowStepState.UPCOMING -> IndustrialStatus.NEUTRAL
            }

            val palette = paletteFor(status)

            Surface(
                modifier = Modifier.weight(1f),
                color = palette.container,
                contentColor = palette.content,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, palette.border)
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = if (compact) 8.dp else 12.dp,
                        vertical = if (compact) 7.dp else 10.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.labelMedium
                    )

                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun PrimaryIndustrialButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 56.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        shape = MaterialTheme.shapes.medium
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
fun SecondaryIndustrialButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 50.dp),
        shape = MaterialTheme.shapes.medium
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
fun TableHeader(
    columns: List<Pair<String, Float>>,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            columns.forEachIndexed { index, column ->
                Text(
                    text = column.first,
                    modifier = Modifier.weight(column.second),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = when (index) {
                        0 -> TextAlign.Start
                        columns.lastIndex -> TextAlign.End
                        else -> TextAlign.Center
                    }
                )
            }
        }
    }
}

@Composable
fun SelectableListSurface(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            1.dp,
            if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content
        )
    }
}
