package com.serenetype.keyboard.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SereneOssIntegrationsTest {
    @Test
    fun liquidPillPhysics_liftsAndSettlesToFlat() {
        val pill = SereneLiquidPillPhysics(initialIndex = 0)
        pill.stepPx = 88f
        assertTrue(pill.isFlat)

        pill.moveTo(index = 2)
        assertFalse(pill.isFlat)

        var now = 0.0
        var active = true
        var sawLift = false
        var steps = 0
        while (active && steps < 300) {
            val dt = 1.0 / 60.0
            now += dt
            active = pill.step(dtSeconds = dt, nowSeconds = now)
            if (pill.liftX > 0.2f || pill.liftY > 0.2f) sawLift = true
            steps++
        }

        assertTrue("Pill should lift during travel", sawLift)
        assertTrue("Pill should return to flat state when settled", pill.isFlat)
        assertEquals(2f, pill.position, 0.01f)
        assertEquals(0f, pill.liftX, 0.001f)
        assertEquals(0f, pill.liftY, 0.001f)
    }

    @Test
    fun liquidPillPhysics_instantMoveSnapsWithoutLift() {
        val pill = SereneLiquidPillPhysics(initialIndex = 0)
        pill.moveTo(index = 3, instant = true)
        assertTrue(pill.isFlat)
        assertEquals(3f, pill.position, 0.0001f)
        assertEquals(0f, pill.deviation, 0.0001f)
    }

    @Test
    fun shapeCache_reusesSingletonInstancesForDefaultRadii() {
        val topA = SereneShapeCache.listShape(index = 0, count = 3, outerRadius = 24.dp)
        val topB = SereneShapeCache.listShape(index = 0, count = 5, outerRadius = 24.dp)
        assertSame(topA, topB)

        val midA = SereneShapeCache.listShape(index = 1, count = 4, outerRadius = 24.dp)
        val midB = SereneShapeCache.listShape(index = 2, count = 4, outerRadius = 24.dp)
        assertSame(midA, midB)

        val gridA = SereneShapeCache.gridShape(index = 0, count = 4, columns = 2, outerRadius = 16.dp)
        val gridB = SereneShapeCache.gridShape(index = 0, count = 6, columns = 2, outerRadius = 16.dp)
        assertSame(gridA, gridB)
    }
}
