package com.serenetype.keyboard.ime

import com.serenetype.keyboard.data.BottomSideButtonAction
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object KeyboardIcons {

    private val stroke = SolidColor(Color.Black)


    val Return: ImageVector by lazy {
        ImageVector.Builder("Return", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.6f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(19f, 6f)
                verticalLineTo(12.2f)
                curveTo(19f, 14.3f, 17.3f, 16f, 15.2f, 16f)
                horizontalLineTo(5.5f)
                moveTo(9.5f, 11.8f)
                lineTo(5f, 16f)
                lineTo(9.5f, 20.2f)
            }
        }.build()
    }

    val Backspace: ImageVector by lazy {
        ImageVector.Builder("Backspace", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.4f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9.4f, 5.5f)
                horizontalLineTo(18.5f)
                curveTo(19.88f, 5.5f, 21f, 6.62f, 21f, 8f)
                verticalLineTo(16f)
                curveTo(21f, 17.38f, 19.88f, 18.5f, 18.5f, 18.5f)
                horizontalLineTo(9.4f)
                lineTo(3.2f, 12f)
                close()
                moveTo(12.4f, 9.6f)
                lineTo(17f, 14.4f)
                moveTo(17f, 9.6f)
                lineTo(12.4f, 14.4f)
            }
        }.build()
    }

    val SelectAll: ImageVector by lazy {
        ImageVector.Builder("SelectAll", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.35f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 8.5f); verticalLineTo(6.5f); curveTo(4f, 5.12f, 5.12f, 4f, 6.5f, 4f); horizontalLineTo(8.5f)
                moveTo(15.5f, 4f); horizontalLineTo(17.5f); curveTo(18.88f, 4f, 20f, 5.12f, 20f, 6.5f); verticalLineTo(8.5f)
                moveTo(20f, 15.5f); verticalLineTo(17.5f); curveTo(20f, 18.88f, 18.88f, 20f, 17.5f, 20f); horizontalLineTo(15.5f)
                moveTo(8.5f, 20f); horizontalLineTo(6.5f); curveTo(5.12f, 20f, 4f, 18.88f, 4f, 17.5f); verticalLineTo(15.5f)
                moveTo(8.5f, 10.2f); horizontalLineTo(15.5f)
                moveTo(8.5f, 13.8f); horizontalLineTo(13.5f)
            }
        }.build()
    }

    val Copy: ImageVector by lazy {
        ImageVector.Builder("Copy", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.35f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9.5f, 8.5f)
                horizontalLineTo(18f)
                curveTo(19.38f, 8.5f, 20.5f, 9.62f, 20.5f, 11f)
                verticalLineTo(18f)
                curveTo(20.5f, 19.38f, 19.38f, 20.5f, 18f, 20.5f)
                horizontalLineTo(9.5f)
                curveTo(8.12f, 20.5f, 7f, 19.38f, 7f, 18f)
                verticalLineTo(11f)
                curveTo(7f, 9.62f, 8.12f, 8.5f, 9.5f, 8.5f)
                close()
                moveTo(15.2f, 5.5f)
                verticalLineTo(5.2f)
                curveTo(15.2f, 4.0f, 14.2f, 3.2f, 13f, 3.2f)
                horizontalLineTo(6f)
                curveTo(4.62f, 3.2f, 3.5f, 4.32f, 3.5f, 5.7f)
                verticalLineTo(13.5f)
                curveTo(3.5f, 14.7f, 4.4f, 15.6f, 5.5f, 15.6f)
            }
        }.build()
    }

    val Paste: ImageVector by lazy {
        ImageVector.Builder("Paste", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.35f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(8.5f, 5f)
                horizontalLineTo(6.8f)
                curveTo(5.53f, 5f, 4.5f, 6.03f, 4.5f, 7.3f)
                verticalLineTo(18.2f)
                curveTo(4.5f, 19.47f, 5.53f, 20.5f, 6.8f, 20.5f)
                horizontalLineTo(17.2f)
                curveTo(18.47f, 20.5f, 19.5f, 19.47f, 19.5f, 18.2f)
                verticalLineTo(7.3f)
                curveTo(19.5f, 6.03f, 18.47f, 5f, 17.2f, 5f)
                horizontalLineTo(15.5f)
                moveTo(9.5f, 3.2f)
                horizontalLineTo(14.5f)
                curveTo(15.05f, 3.2f, 15.5f, 3.65f, 15.5f, 4.2f)
                verticalLineTo(6f)
                curveTo(15.5f, 6.55f, 15.05f, 7f, 14.5f, 7f)
                horizontalLineTo(9.5f)
                curveTo(8.95f, 7f, 8.5f, 6.55f, 8.5f, 6f)
                verticalLineTo(4.2f)
                curveTo(8.5f, 3.65f, 8.95f, 3.2f, 9.5f, 3.2f)
                close()
                moveTo(12f, 10.5f); lineTo(12f, 16.5f)
                moveTo(9.2f, 13.8f); lineTo(12f, 16.5f); lineTo(14.8f, 13.8f)
            }
        }.build()
    }

    val Clipboard: ImageVector by lazy {
        ImageVector.Builder("Clipboard", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.35f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(8.5f, 5f)
                horizontalLineTo(6.8f)
                curveTo(5.53f, 5f, 4.5f, 6.03f, 4.5f, 7.3f)
                verticalLineTo(18.2f)
                curveTo(4.5f, 19.47f, 5.53f, 20.5f, 6.8f, 20.5f)
                horizontalLineTo(17.2f)
                curveTo(18.47f, 20.5f, 19.5f, 19.47f, 19.5f, 18.2f)
                verticalLineTo(7.3f)
                curveTo(19.5f, 6.03f, 18.47f, 5f, 17.2f, 5f)
                horizontalLineTo(15.5f)
                moveTo(9.5f, 3.2f)
                horizontalLineTo(14.5f)
                curveTo(15.05f, 3.2f, 15.5f, 3.65f, 15.5f, 4.2f)
                verticalLineTo(6f)
                curveTo(15.5f, 6.55f, 15.05f, 7f, 14.5f, 7f)
                horizontalLineTo(9.5f)
                curveTo(8.95f, 7f, 8.5f, 6.55f, 8.5f, 6f)
                verticalLineTo(4.2f)
                curveTo(8.5f, 3.65f, 8.95f, 3.2f, 9.5f, 3.2f)
                close()
                moveTo(8.5f, 11.2f); lineTo(15.5f, 11.2f)
                moveTo(8.5f, 14.8f); lineTo(13.5f, 14.8f)
            }
        }.build()
    }

    val Emoji: ImageVector by lazy {
        ImageVector.Builder("Emoji", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.35f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3.4f)
                arcTo(8.6f, 8.6f, 0f, true, true, 11.99f, 3.4f)
                close()
                moveTo(9f, 9.2f); verticalLineTo(10.5f)
                moveTo(15f, 9.2f); verticalLineTo(10.5f)
                moveTo(8.5f, 14.1f)
                curveTo(9.4f, 15.7f, 10.7f, 16.5f, 12f, 16.5f)
                curveTo(13.3f, 16.5f, 14.6f, 15.7f, 15.5f, 14.1f)
            }
        }.build()
    }

    val ShiftOutline: ImageVector by lazy {
        ImageVector.Builder("ShiftOutline", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.45f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3.8f)
                lineTo(4.2f, 12.2f)
                horizontalLineTo(8.8f)
                verticalLineTo(19.2f)
                horizontalLineTo(15.2f)
                verticalLineTo(12.2f)
                horizontalLineTo(19.8f)
                close()
            }
        }.build()
    }

    val ShiftFilled: ImageVector by lazy {
        ImageVector.Builder("ShiftFilled", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = stroke, stroke = stroke, strokeLineWidth = 1.6f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 4f)
                lineTo(4.5f, 12.2f)
                horizontalLineTo(9f)
                verticalLineTo(19f)
                horizontalLineTo(15f)
                verticalLineTo(12.2f)
                horizontalLineTo(19.5f)
                close()
            }
        }.build()
    }

    val CapsLockFilled: ImageVector by lazy {
        ImageVector.Builder("CapsLockFilled", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = stroke, stroke = stroke, strokeLineWidth = 1.5f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3.2f)
                lineTo(4.6f, 11f)
                horizontalLineTo(9f)
                verticalLineTo(16f)
                horizontalLineTo(15f)
                verticalLineTo(11f)
                horizontalLineTo(19.4f)
                close()
                moveTo(8.5f, 19f)
                horizontalLineTo(15.5f)
                verticalLineTo(20.6f)
                horizontalLineTo(8.5f)
                close()
            }
        }.build()
    }

    val CheckCircle: ImageVector by lazy {
        ImageVector.Builder("CheckCircle", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.35f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3.4f)
                arcTo(8.6f, 8.6f, 0f, true, true, 11.99f, 3.4f)
                close()
                moveTo(8.4f, 12.2f)
                lineTo(10.9f, 14.7f)
                lineTo(15.8f, 9.6f)
            }
        }.build()
    }

    fun returnIcon(): ImageVector = Return

    fun backspaceIcon(): ImageVector = Backspace

    fun emojiIcon(): ImageVector = Emoji

    val Mic: ImageVector by lazy {
        ImageVector.Builder("Mic", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.25f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3.2f)
                curveTo(10.34f, 3.2f, 9f, 4.54f, 9f, 6.2f)
                verticalLineTo(11.4f)
                curveTo(9f, 13.06f, 10.34f, 14.4f, 12f, 14.4f)
                curveTo(13.66f, 14.4f, 15f, 13.06f, 15f, 11.4f)
                verticalLineTo(6.2f)
                curveTo(15f, 4.54f, 13.66f, 3.2f, 12f, 3.2f)
                close()
                moveTo(6.2f, 11.2f)
                curveTo(6.2f, 14.4f, 8.8f, 17.0f, 12f, 17.0f)
                curveTo(15.2f, 17.0f, 17.8f, 14.4f, 17.8f, 11.2f)
                moveTo(12f, 17.0f)
                verticalLineTo(20.6f)
                moveTo(8.8f, 20.6f)
                horizontalLineTo(15.2f)
            }
        }.build()
    }

    val Globe: ImageVector by lazy {
        ImageVector.Builder("Globe", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.15f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 3.4f)
                arcTo(8.6f, 8.6f, 0f, true, true, 11.99f, 3.4f)
                close()
                moveTo(3.8f, 12f)
                horizontalLineTo(20.2f)
                moveTo(12f, 3.4f)
                curveTo(14.5f, 6.0f, 15.6f, 8.9f, 15.6f, 12f)
                curveTo(15.6f, 15.1f, 14.5f, 18.0f, 12f, 20.6f)
                curveTo(9.5f, 18.0f, 8.4f, 15.1f, 8.4f, 12f)
                curveTo(8.4f, 8.9f, 9.5f, 6.0f, 12f, 3.4f)
            }
        }.build()
    }

    val KeyboardHide: ImageVector by lazy {
        ImageVector.Builder("KeyboardHide", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4.5f, 5.2f)
                horizontalLineTo(19.5f)
                curveTo(20.6f, 5.2f, 21.5f, 6.1f, 21.5f, 7.2f)
                verticalLineTo(13.8f)
                curveTo(21.5f, 14.9f, 20.6f, 15.8f, 19.5f, 15.8f)
                horizontalLineTo(4.5f)
                curveTo(3.4f, 15.8f, 2.5f, 14.9f, 2.5f, 13.8f)
                verticalLineTo(7.2f)
                curveTo(2.5f, 6.1f, 3.4f, 5.2f, 4.5f, 5.2f)
                close()
                moveTo(6.2f, 8.8f); horizontalLineTo(7.8f)
                moveTo(11.2f, 8.8f); horizontalLineTo(12.8f)
                moveTo(16.2f, 8.8f); horizontalLineTo(17.8f)
                moveTo(8.5f, 12.4f); horizontalLineTo(15.5f)
                moveTo(9.2f, 18.5f); lineTo(12f, 21.2f); lineTo(14.8f, 18.5f)
            }
        }.build()
    }

    val Settings: ImageVector by lazy {
        ImageVector.Builder("Settings", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.15f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 8.8f)
                arcTo(3.2f, 3.2f, 0f, true, true, 11.99f, 8.8f)
                close()
                moveTo(12f, 3.3f); verticalLineTo(5.1f)
                moveTo(12f, 18.9f); verticalLineTo(20.7f)
                moveTo(3.3f, 12f); horizontalLineTo(5.1f)
                moveTo(18.9f, 12f); horizontalLineTo(20.7f)
                moveTo(5.85f, 5.85f); lineTo(7.15f, 7.15f)
                moveTo(16.85f, 16.85f); lineTo(18.15f, 18.15f)
                moveTo(18.15f, 5.85f); lineTo(16.85f, 7.15f)
                moveTo(7.15f, 16.85f); lineTo(5.85f, 18.15f)
                moveTo(12f, 5.1f)
                arcTo(6.9f, 6.9f, 0f, true, true, 11.99f, 5.1f)
                close()
            }
        }.build()
    }

    val Cut: ImageVector by lazy {
        ImageVector.Builder("Cut", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6.5f, 15.2f)
                arcTo(2.4f, 2.4f, 0f, true, true, 6.49f, 15.2f)
                close()
                moveTo(17.5f, 15.2f)
                arcTo(2.4f, 2.4f, 0f, true, true, 17.49f, 15.2f)
                close()
                moveTo(8.3f, 15.5f); lineTo(17.5f, 5.2f)
                moveTo(15.7f, 15.5f); lineTo(6.5f, 5.2f)
            }
        }.build()
    }

    val Undo: ImageVector by lazy {
        ImageVector.Builder("Undo", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.3f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(8.5f, 6.2f); lineTo(4.5f, 10.2f); lineTo(8.5f, 14.2f)
                moveTo(4.8f, 10.2f)
                horizontalLineTo(14.5f)
                curveTo(17.5f, 10.2f, 19.6f, 12.2f, 19.6f, 15f)
                curveTo(19.6f, 17.8f, 17.5f, 19.6f, 14.5f, 19.6f)
                horizontalLineTo(11f)
            }
        }.build()
    }

    val Redo: ImageVector by lazy {
        ImageVector.Builder("Redo", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.3f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(15.5f, 6.2f); lineTo(19.5f, 10.2f); lineTo(15.5f, 14.2f)
                moveTo(19.2f, 10.2f)
                horizontalLineTo(9.5f)
                curveTo(6.5f, 10.2f, 4.4f, 12.2f, 4.4f, 15f)
                curveTo(4.4f, 17.8f, 6.5f, 19.6f, 9.5f, 19.6f)
                horizontalLineTo(13f)
            }
        }.build()
    }

    val TextEdit: ImageVector by lazy {
        ImageVector.Builder("TextEdit", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 4f); verticalLineTo(20f)
                moveTo(9.4f, 6.6f); lineTo(12f, 4f); lineTo(14.6f, 6.6f)
                moveTo(9.4f, 17.4f); lineTo(12f, 20f); lineTo(14.6f, 17.4f)
                moveTo(4f, 12f); horizontalLineTo(20f)
                moveTo(6.6f, 9.4f); lineTo(4f, 12f); lineTo(6.6f, 14.6f)
                moveTo(17.4f, 9.4f); lineTo(20f, 12f); lineTo(17.4f, 14.6f)
            }
        }.build()
    }

    val More: ImageVector by lazy {
        ImageVector.Builder("More", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.8f, strokeLineCap = StrokeCap.Round) {
                moveTo(6.5f, 12f); lineTo(6.51f, 12f)
                moveTo(12f, 12f); lineTo(12.01f, 12f)
                moveTo(17.5f, 12f); lineTo(17.51f, 12f)
            }
        }.build()
    }

    val Translate: ImageVector by lazy {
        ImageVector.Builder("Translate", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5.8f, 4f)
                horizontalLineTo(13.4f)
                curveTo(14.84f, 4f, 16f, 5.16f, 16f, 6.6f)
                verticalLineTo(11.4f)
                curveTo(16f, 12.84f, 14.84f, 14f, 13.4f, 14f)
                horizontalLineTo(8.2f)
                lineTo(5f, 16.4f)
                verticalLineTo(14f)
                curveTo(4.06f, 13.66f, 3.4f, 12.66f, 3.4f, 11.4f)
                verticalLineTo(6.6f)
                curveTo(3.4f, 5.16f, 4.46f, 4f, 5.8f, 4f)
                close()
                moveTo(18.6f, 9.8f)
                curveTo(19.7f, 9.8f, 20.6f, 10.7f, 20.6f, 11.8f)
                verticalLineTo(15.8f)
                curveTo(20.6f, 16.78f, 20.04f, 17.6f, 19.2f, 17.95f)
                verticalLineTo(20.4f)
                lineTo(16.2f, 18.2f)
                horizontalLineTo(11.4f)
                curveTo(10.45f, 18.2f, 9.65f, 17.6f, 9.35f, 16.75f)
                moveTo(7.2f, 7.8f); horizontalLineTo(12.2f)
                moveTo(7.2f, 10.7f); horizontalLineTo(10.2f)
            }
        }.build()
    }

    fun globeIcon(): ImageVector = Globe

    fun bottomSideIcon(action: BottomSideButtonAction): ImageVector? = when (action) {
        BottomSideButtonAction.EMOJI -> Emoji
        BottomSideButtonAction.LANGUAGE -> Globe
        BottomSideButtonAction.VOICE -> Mic
        BottomSideButtonAction.CLIPBOARD -> Clipboard
        BottomSideButtonAction.SELECT_ALL -> SelectAll
        BottomSideButtonAction.COPY -> Copy
        BottomSideButtonAction.PASTE -> Paste
        BottomSideButtonAction.CUT -> Cut
        BottomSideButtonAction.UNDO -> Undo
        BottomSideButtonAction.REDO -> Redo
        BottomSideButtonAction.FLOATING -> FloatingWindow
        BottomSideButtonAction.SPLIT -> SplitKeyboard
        BottomSideButtonAction.ONE_HANDED -> OneHanded
        BottomSideButtonAction.TEXT_EDIT -> TextEdit
        BottomSideButtonAction.SEARCH_PASTE -> Paste
        BottomSideButtonAction.TRANSLATE -> Translate
        BottomSideButtonAction.HIDE_KEYBOARD -> KeyboardHide
        BottomSideButtonAction.SETTINGS -> Settings
        BottomSideButtonAction.OFF -> null
    }

    fun shiftIcon(shiftState: Int): ImageVector = when (shiftState) {
        2 -> CapsLockFilled
        1 -> ShiftFilled
        else -> ShiftOutline
    }

    val FloatingWindow: ImageVector by lazy {
        ImageVector.Builder("FloatingWindow", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(4f, 6.5f)
                curveTo(4f, 5.12f, 5.12f, 4f, 6.5f, 4f)
                horizontalLineTo(17.5f)
                curveTo(18.88f, 4f, 20f, 5.12f, 20f, 6.5f)
                verticalLineTo(15.5f)
                curveTo(20f, 16.88f, 18.88f, 18f, 17.5f, 18f)
                horizontalLineTo(6.5f)
                curveTo(5.12f, 18f, 4f, 16.88f, 4f, 15.5f)
                close()
                moveTo(9f, 20.5f)
                horizontalLineTo(15f)
            }
        }.build()
    }

    val SplitKeyboard: ImageVector by lazy {
        ImageVector.Builder("SplitKeyboard", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 7f)
                curveTo(3.5f, 5.9f, 4.4f, 5f, 5.5f, 5f)
                horizontalLineTo(9.5f)
                verticalLineTo(19f)
                horizontalLineTo(5.5f)
                curveTo(4.4f, 19f, 3.5f, 18.1f, 3.5f, 17f)
                close()
                moveTo(14.5f, 5f)
                horizontalLineTo(18.5f)
                curveTo(19.6f, 5f, 20.5f, 5.9f, 20.5f, 7f)
                verticalLineTo(17f)
                curveTo(20.5f, 18.1f, 19.6f, 19f, 18.5f, 19f)
                horizontalLineTo(14.5f)
                close()
            }
        }.build()
    }

    val OneHanded: ImageVector by lazy {
        ImageVector.Builder("OneHanded", 24.dp, 24.dp, 24f, 24f).apply {
            path(stroke = stroke, strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3.5f, 7f)
                curveTo(3.5f, 5.9f, 4.4f, 5f, 5.5f, 5f)
                horizontalLineTo(18.5f)
                curveTo(19.6f, 5f, 20.5f, 5.9f, 20.5f, 7f)
                verticalLineTo(17f)
                curveTo(20.5f, 18.1f, 19.6f, 19f, 18.5f, 19f)
                horizontalLineTo(5.5f)
                curveTo(4.4f, 19f, 3.5f, 18.1f, 3.5f, 17f)
                close()
                moveTo(8.8f, 5f)
                verticalLineTo(19f)
                moveTo(5.6f, 12f)
                horizontalLineTo(6.8f)
            }
        }.build()
    }

    fun topBarIcon(id: String): ImageVector = when (id) {
        "EMOJI" -> Emoji
        "CLIPBOARD" -> Clipboard
        "SELECT_ALL" -> SelectAll
        "COPY" -> Copy
        "PASTE" -> Paste
        "CUT" -> Cut
        "UNDO" -> Undo
        "REDO" -> Redo
        "FLOATING" -> FloatingWindow
        "SPLIT" -> SplitKeyboard
        "ONE_HANDED" -> OneHanded
        "TEXT_EDIT" -> TextEdit
        "TRANSLATE" -> Translate
        "VOICE" -> Mic
        else -> More
    }
}
