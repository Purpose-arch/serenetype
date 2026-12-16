package com.serenetype.keyboard.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.RenderQualityMode
import com.serenetype.keyboard.data.labelFor
import com.serenetype.keyboard.data.liveTestBarPlaceholder
import com.serenetype.keyboard.data.renderQualitySub
import com.serenetype.keyboard.data.renderQualityTitle
import com.serenetype.keyboard.theme.SereneMotion

@Composable
internal fun LiveKeyboardTestBar(
    visible: Boolean,
    text: String,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalAppStrings.current
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(SereneMotion.AppleResize) + fadeIn(),
        exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            GlassTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = s.liveTestBarPlaceholder(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun RenderQualitySettingsCard(
    selectedMode: RenderQualityMode,
    onSelect: (RenderQualityMode) -> Unit,
) {
    val s = LocalAppStrings.current
    Surface(
        shape = SereneTokens.OuterShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(s.renderQualityTitle(), fontWeight = FontWeight.Medium)
            Text(
                text = s.renderQualitySub(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LiquidGlassSegmentedRow(
                items = RenderQualityMode.entries,
                selectedItem = selectedMode,
                labelProvider = { s.labelFor(it) },
                onSelect = onSelect,
            )
        }
    }
}

@Composable
internal fun SereneSnackbarHost(hostState: SnackbarHostState) {
    SnackbarHost(hostState = hostState) { data: SnackbarData ->
        Box(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(
                    0.85.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    CircleShape,
                )
                .padding(horizontal = 18.dp, vertical = 11.dp),
        ) {
            Text(
                text = data.visuals.message,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}
