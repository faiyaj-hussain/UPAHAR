package com.example.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.ui.theme.Info
import com.example.ui.theme.InfoContainerLight
import com.example.ui.theme.PillShape
import com.example.ui.theme.SoftGreen
import com.example.ui.theme.SoftOrange
import com.example.ui.theme.Success
import com.example.ui.theme.UpaharDimens
import com.example.ui.theme.Warning

enum class StatusChipTone {
    POSITIVE,
    WARNING,
    ERROR,
    INFO,
    NEUTRAL,
}

@Composable
fun UpaharStatusChip(
    label: String,
    tone: StatusChipTone,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val containerColor: Color
    val contentColor: Color
    when (tone) {
        StatusChipTone.POSITIVE -> {
            containerColor = SoftGreen
            contentColor = Success
        }
        StatusChipTone.WARNING -> {
            containerColor = SoftOrange
            contentColor = Warning
        }
        StatusChipTone.ERROR -> {
            containerColor = MaterialTheme.colorScheme.errorContainer
            contentColor = MaterialTheme.colorScheme.error
        }
        StatusChipTone.INFO -> {
            containerColor = InfoContainerLight
            contentColor = Info
        }
        StatusChipTone.NEUTRAL -> {
            containerColor = MaterialTheme.colorScheme.surfaceVariant
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = PillShape,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                horizontal = UpaharDimens.Space12,
                vertical = UpaharDimens.Space4,
            ),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(UpaharDimens.Space4))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
            )
        }
    }
}
