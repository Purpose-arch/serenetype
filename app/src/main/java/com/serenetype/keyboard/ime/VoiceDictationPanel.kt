package com.serenetype.keyboard.ime
import com.serenetype.keyboard.data.cdDeleteWord
import com.serenetype.keyboard.data.cdDictate
import com.serenetype.keyboard.data.cdKeyboard
import com.serenetype.keyboard.data.cdStopDictation
import com.serenetype.keyboard.data.cdClose
import com.serenetype.keyboard.data.*

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.voiceExternalBtn
import com.serenetype.keyboard.data.voiceImportModelBtn
import com.serenetype.keyboard.data.voiceListeningLabel
import com.serenetype.keyboard.data.voiceLoadingModelLabel
import com.serenetype.keyboard.data.voiceNoModelTitle
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion
import com.serenetype.keyboard.voice.VoiceEngineState

@Composable
private fun TactileVoiceButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pressedScale: Float = 0.90f,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = SereneMotion.PressSpring,
        label = "VoiceBtnScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (isPressed) 0.80f else 1f,
        animationSpec = SereneMotion.PressSpring,
        label = "VoiceBtnAlpha"
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
internal fun IosDictationTopBar(
    engineState: VoiceEngineState,
    showNoModelPrompt: Boolean,
    palette: KeyboardPalette,
    heightDp: Dp = 44.dp,
    modifier: Modifier = Modifier,
    onStop: () -> Unit,
    onRetry: (() -> Unit)? = null,
    onDismissNoModel: () -> Unit,
    onOpenModelImport: () -> Unit,
    onUseExternalVoice: () -> Unit,
) {
    val s = LocalAppStrings.current
    if (showNoModelPrompt) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(heightDp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = s.voiceNoModelTitle(),
                color = palette.secondaryText,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            TactileVoiceButton(
                onClick = onOpenModelImport,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.accent)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                pressedScale = 0.93f
            ) {
                Text(
                    text = s.voiceImportModelBtn(),
                    color = palette.accentText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
            TactileVoiceButton(
                onClick = onUseExternalVoice,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.funcKeyBackground)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                pressedScale = 0.93f
            ) {
                Text(
                    text = s.voiceExternalBtn(),
                    color = palette.keyText,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
            TactileVoiceButton(
                onClick = onDismissNoModel,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(palette.funcKeyBackground),
                pressedScale = 0.88f
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = LocalAppStrings.current.cdClose,
                    tint = palette.keyText,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        return
    }

    val rms = (engineState as? VoiceEngineState.Listening)?.rms ?: 0f
    val isLoading = engineState is VoiceEngineState.LoadingModel || engineState is VoiceEngineState.Processing
    val isProcessing = engineState is VoiceEngineState.Processing
    val errorState = engineState as? VoiceEngineState.Error
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when {
            errorState != null -> {
                val msg = s.voiceErrorLocalized(errorState.message)
                Text(
                    text = msg,
                    color = palette.secondaryText,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (onRetry != null) {
                    TactileVoiceButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.accent)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        pressedScale = 0.93f
                    ) {
                        Text(
                            text = s.voiceRetryBtn(),
                            color = palette.accentText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
                TactileVoiceButton(
                    onClick = onUseExternalVoice,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.funcKeyBackground)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    pressedScale = 0.93f
                ) {
                    Text(
                        text = s.voiceSystemFallbackBtn(),
                        color = palette.keyText,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
            }
            isLoading || isProcessing -> {
                Text(
                    text = s.voiceLoadingModelLabel(),
                    color = palette.secondaryText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            else -> {
                IosDictationWaveform(
                    rms = rms,
                    accentColor = palette.accent,
                    isActive = engineState is VoiceEngineState.Listening,
                    height = 28.dp,
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        TactileVoiceButton(
            onClick = onStop,
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(palette.accent),
            pressedScale = 0.88f
        ) {
            Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = LocalAppStrings.current.cdStopDictation,
                tint = palette.accentText,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
internal fun Ios15VoiceOverlay(
    engineState: VoiceEngineState,
    palette: KeyboardPalette,
    heightDp: Dp,
    onStopAndReturn: () -> Unit,
    onTogglePause: () -> Unit,
    onDeleteLastWord: () -> Unit,
    onLightHaptic: () -> Unit,
    onHaptic: () -> Unit,
) {
    val s = LocalAppStrings.current
    val rms = (engineState as? VoiceEngineState.Listening)?.rms ?: 0f
    val isListening = engineState is VoiceEngineState.Listening
    val isLoading = engineState is VoiceEngineState.LoadingModel || engineState is VoiceEngineState.Processing
    val errorMsg = (engineState as? VoiceEngineState.Error)?.message

    val haloScale by animateFloatAsState(
        targetValue = if (isListening) 1.0f + rms * 0.42f else 1.0f,
        animationSpec = SereneMotion.PressSpring,
        label = "Ios15MicHalo"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = when {
                errorMsg != null -> s.voiceErrorLocalized(errorMsg)
                isLoading -> s.voiceLoadingModelLabel()
                else -> s.voiceListeningLabel()
            },
            color = palette.secondaryText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )

        IosDictationWaveform(
            rms = rms,
            accentColor = palette.accent,
            isActive = isListening,
            height = 68.dp,
            compact = false,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TactileVoiceButton(
                onClick = {
                    onLightHaptic()
                    onStopAndReturn()
                },
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.funcKeyBackground.copy(alpha = 0.5f)),
                pressedScale = 0.88f
            ) {
                Icon(
                    imageVector = Icons.Rounded.Keyboard,
                    contentDescription = LocalAppStrings.current.cdKeyboard,
                    tint = palette.keyText,
                    modifier = Modifier.size(24.dp)
                )
            }

            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .graphicsLayer {
                            scaleX = haloScale
                            scaleY = haloScale
                            alpha = if (isListening) 0.24f else 0f
                        }
                        .clip(CircleShape)
                        .background(palette.accent)
                )
                TactileVoiceButton(
                    onClick = {
                        onLightHaptic()
                        onTogglePause()
                    },
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(if (isListening) palette.accent else palette.funcKeyBackground),
                    pressedScale = 0.90f
                ) {
                    Icon(
                        imageVector = KeyboardIcons.Mic,
                        contentDescription = LocalAppStrings.current.cdDictate,
                        tint = if (isListening) palette.accentText else palette.keyText,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            TactileVoiceButton(
                onClick = {
                    onHaptic()
                    onDeleteLastWord()
                },
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(palette.funcKeyBackground.copy(alpha = 0.5f)),
                pressedScale = 0.88f
            ) {
                Icon(
                    imageVector = KeyboardIcons.backspaceIcon(),
                    contentDescription = LocalAppStrings.current.cdDeleteWord,
                    tint = palette.keyText,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
