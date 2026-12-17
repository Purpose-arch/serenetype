package com.serenetype.keyboard.ime

import androidx.compose.animation.core.SpringSpec
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.PanelAnim
import com.serenetype.keyboard.theme.SereneMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImeLifecycleAndMotionTest {

    @Test
    fun panelResizeIsCriticallyDampedAndUnified() {
        val spec = SereneMotion.PanelResize
        assertEquals(1.0f, spec.dampingRatio, 0.001f)
        assertTrue(spec.stiffness >= 450f)

        val cfg = KeyboardConfig(
            clipboardPanelAnim = PanelAnim.FADE,
            symEnterAnim = com.serenetype.keyboard.data.SymEnterAnim.FADE,
        )
        val groupTransform = SereneMotion.panelGroupTransition(PanelGroup.CLIPBOARD, PanelGroup.KEYS, cfg)
        val keysTransform = SereneMotion.keysLayerTransition(KeyboardLayer.LETTERS, KeyboardLayer.SYM1, cfg)

        assertTrue(groupTransform.sizeTransform != null)
        assertTrue(keysTransform.sizeTransform != null)
        val groupSpec = groupTransform.sizeTransform!!.createAnimationSpec(
            initialSize = androidx.compose.ui.unit.IntSize(100, 200),
            targetSize = androidx.compose.ui.unit.IntSize(100, 300),
        )
        val keysSpec = keysTransform.sizeTransform!!.createAnimationSpec(
            initialSize = androidx.compose.ui.unit.IntSize(100, 200),
            targetSize = androidx.compose.ui.unit.IntSize(100, 300),
        )
        assertTrue(groupSpec is SpringSpec)
        assertTrue(keysSpec is SpringSpec)
        assertEquals(spec, groupSpec)
        assertEquals(spec, keysSpec)
    }

    @Test
    fun panelResizeRespectsAnimationOffPreset() {
        val cfg = KeyboardConfig(animPreset = com.serenetype.keyboard.data.AnimationPreset.OFF)
        val groupTransform = SereneMotion.panelGroupTransition(PanelGroup.CLIPBOARD, PanelGroup.KEYS, cfg)
        val keysTransform = SereneMotion.keysLayerTransition(KeyboardLayer.LETTERS, KeyboardLayer.SYM1, cfg)
        assertTrue(groupTransform.sizeTransform != null)
        assertTrue(keysTransform.sizeTransform != null)
    }

    @Test
    fun clipboardEditBarTransitionIsSmoothAndProperlyLayered() {
        val soft = SereneMotion.SoftResize
        assertEquals(1.0f, soft.dampingRatio, 0.001f)
        assertTrue(soft.stiffness < SereneMotion.PanelResize.stiffness)

        val enter = SereneMotion.clipboardEditBarTransition(entering = true)
        val exit = SereneMotion.clipboardEditBarTransition(entering = false)
        assertEquals(1f, enter.targetContentZIndex, 0.001f)
        assertEquals(-1f, exit.targetContentZIndex, 0.001f)
        assertTrue(enter.sizeTransform != null)
        assertTrue(exit.sizeTransform != null)
        val enterSizeSpec = enter.sizeTransform!!.createAnimationSpec(
            initialSize = androidx.compose.ui.unit.IntSize(300, 40),
            targetSize = androidx.compose.ui.unit.IntSize(300, 150),
        )
        val exitSizeSpec = exit.sizeTransform!!.createAnimationSpec(
            initialSize = androidx.compose.ui.unit.IntSize(300, 150),
            targetSize = androidx.compose.ui.unit.IntSize(300, 40),
        )
        assertEquals(soft, enterSizeSpec)
        assertEquals(soft, exitSizeSpec)
    }
}
