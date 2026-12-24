package com.serenetype.keyboard.ime

import java.util.Locale

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import com.serenetype.keyboard.data.KeyboardLayouts
import com.serenetype.keyboard.gesture.GlidePoint
import com.serenetype.keyboard.gesture.KeyGeometry
import com.serenetype.keyboard.input.ActivePointer
import com.serenetype.keyboard.input.KeyDetector
import com.serenetype.keyboard.input.PointerTrackerQueue
import com.serenetype.keyboard.input.TypingTimeRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

internal class UnifiedGridMutableState {
    var gridRootOrigin by mutableStateOf(Offset.Zero)
    var gridAltsKey by mutableStateOf<String?>(null)
    var gridAltsSelectedIdx by mutableIntStateOf(0)
    var gridAltsTouchRootX by mutableFloatStateOf(Float.NaN)
    var glidePointerId by mutableStateOf<PointerId?>(null)
    var isGliding by mutableStateOf(false)
    var glideTrailVersion by mutableIntStateOf(0)
    var glideStartKeyId by mutableStateOf("")
    var glideCrossedSecondKey by mutableStateOf(false)
}

internal fun Modifier.unifiedGridPointerInput(
    keyDetector: KeyDetector,
    pointerQueue: PointerTrackerQueue,
    state: UnifiedGridMutableState,
    pressedKeyCounts: SnapshotStateMap<String, Int>,
    previewController: KeyPreviewController,
    typingRecorder: TypingTimeRecorder,
    scope: CoroutineScope,
    altHintMap: Map<String, String>,
    glidePoints: ArrayList<Offset>,
    glideTimestamps: ArrayList<Long>,
    glideTrailController: GlideTrailController,
    rootWidthPx: Float,
    altCellPx: Float,
    altGapPx: Float,
    altPadPx: Float,
    altMarginPx: Float,
    flickUpPx: Float,
    edgeGuardPx: Float,
    edgeSwipeCancelPx: Float,
    latestShiftStateProvider: () -> Int,
    latestSmartAlphaProvider: () -> Float,
    latestInstantCommitProvider: () -> Boolean,
    latestKeyFlicksProvider: () -> Boolean,
    latestAltDelayMsProvider: () -> Long,
    latestPriorsProvider: () -> Map<Char, Float>,
    latestBiasXProvider: (Char) -> Float,
    latestBiasYProvider: (Char) -> Float,
    latestOnActivePointersChanged: (Int) -> Unit,
    latestOnHaptic: () -> Unit,
    latestGlideActiveProvider: () -> Boolean,
    latestOnGlideSwipe: (List<GlidePoint>, Map<Char, KeyGeometry>, Float) -> Unit,
    latestOnCharWithPos: (String, Float?, Float?) -> Unit,
    latestOnTapEffect: (Float, Float) -> Unit = { _, _ -> },
    commitPointerKey: (ActivePointer, Offset) -> Unit,
    releaseVisualForPointer: (ActivePointer) -> Unit,
): Modifier = this.pointerInput(keyDetector, pointerQueue) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            val nowMs = SystemClock.uptimeMillis()
            for (change in event.changes) {
                if (change.changedToDown() && !change.isConsumed) {
                    val rootPos = state.gridRootOrigin + change.position
                    if (pointerQueue.isNoiseTap(rootPos, nowMs, keyDetector.avgKeyWidthPx)) {
                        continue
                    }
                    val best = keyDetector.detectKey(
                        rootPos = rootPos,
                        priors = latestPriorsProvider(),
                        alphaWeight = latestSmartAlphaProvider(),
                        biasXProvider = latestBiasXProvider,
                        biasYProvider = latestBiasYProvider
                    ) ?: continue

                    val (bestKey, rect) = best
                    val label = if (latestShiftStateProvider() > 0) bestKey.uppercase(Locale.ROOT) else bestKey
                    typingRecorder.onKeyInput(nowMs)
                    latestOnTapEffect(rootPos.x, rootPos.y)

                    pressedKeyCounts[bestKey] = (pressedKeyCounts[bestKey] ?: 0) + 1
                    previewController.show(
                        pointerId = change.id,
                        label = label,
                        centerX = rect.center.x,
                        topY = rect.top
                    )

                    val alts = KeyboardLayouts.altChars[bestKey.lowercase(Locale.ROOT)].orEmpty()
                    val glideActive = latestGlideActiveProvider()
                    val instant = latestInstantCommitProvider() && alts.isEmpty() && !glideActive
                    val ptr = ActivePointer(
                        pointerId = change.id,
                        keyId = bestKey,
                        label = label,
                        rect = rect,
                        downTimeMs = nowMs,
                        downPos = rootPos,
                        lastPos = rootPos
                    )
                    val wasEmpty = pointerQueue.activeCount == 0
                    pointerQueue.add(ptr)
                    latestOnActivePointersChanged(pointerQueue.activeCount)
                    if (glideActive && wasEmpty && !instant) {
                        state.glidePointerId = change.id
                        state.isGliding = false
                        state.glideStartKeyId = bestKey
                        state.glideCrossedSecondKey = false
                        glidePoints.clear()
                        glidePoints.add(rootPos)
                        glideTimestamps.clear()
                        glideTimestamps.add(nowMs)
                    } else {
                        if (state.isGliding) state.glideTrailVersion++
                        state.isGliding = false
                        state.glideStartKeyId = ""
                        state.glideCrossedSecondKey = false
                        glideTrailController.onEnd(glidePoints)
                        glidePoints.clear()
                        glideTimestamps.clear()
                        state.glidePointerId = null
                    }

                    if (instant) {
                        commitPointerKey(ptr, rootPos)
                    } else if (alts.isNotEmpty()) {
                        ptr.holdJob = scope.launch {
                            delay(latestAltDelayMsProvider())
                            ptr.altsTriggered = true
                            if (!ptr.visualReleased) {
                                ptr.visualReleased = true
                                val c = (pressedKeyCounts[ptr.keyId] ?: 1) - 1
                                if (c <= 0) pressedKeyCounts.remove(ptr.keyId) else pressedKeyCounts[ptr.keyId] = c
                            }
                            previewController.hideImmediate(change.id)
                            state.gridAltsTouchRootX = ptr.lastPos.x
                            state.gridAltsSelectedIdx = computeAltPopupIndex(
                                touchRootX = ptr.lastPos.x,
                                anchorCenterX = ptr.rect.center.x,
                                itemCount = alts.size,
                                cellPx = altCellPx,
                                gapPx = altGapPx,
                                padPx = altPadPx,
                                containerWidthPx = rootWidthPx,
                                marginPx = altMarginPx
                            )
                            state.gridAltsKey = ptr.keyId
                            latestOnHaptic()
                        }
                    }
                } else if (change.pressed) {
                    val ptr = pointerQueue.find(change.id) ?: continue
                    val rootPos = state.gridRootOrigin + change.position
                    if (ptr.altsTriggered) {
                        state.gridAltsTouchRootX = rootPos.x
                        val alts = KeyboardLayouts.altChars[ptr.keyId.lowercase(Locale.ROOT)].orEmpty()
                        if (alts.isNotEmpty()) {
                            val popupTopY = ptr.rect.top - altCellPx * 1.55f
                            val cancelMarginPx = altCellPx * 1.10f
                            val isCancelled = rootPos.y < (popupTopY - cancelMarginPx) ||
                                rootPos.y > (ptr.rect.bottom + cancelMarginPx)
                            val idx = if (isCancelled) {
                                -1
                            } else {
                                computeAltPopupIndex(
                                    touchRootX = rootPos.x,
                                    anchorCenterX = ptr.rect.center.x,
                                    itemCount = alts.size,
                                    cellPx = altCellPx,
                                    gapPx = altGapPx,
                                    padPx = altPadPx,
                                    containerWidthPx = rootWidthPx,
                                    marginPx = altMarginPx
                                )
                            }
                            if (idx != state.gridAltsSelectedIdx) {
                                state.gridAltsSelectedIdx = idx
                                if (idx >= 0) latestOnHaptic()
                            }
                        }
                        continue
                    }
                    if (ptr.committed) continue
                    ptr.lastPos = rootPos
                    val glideActive = latestGlideActiveProvider()
                    // Edge back-gesture guard: cancel if started at extreme edge and swiped inward horizontally
                    val startedAtEdge = ptr.downPos.x <= edgeGuardPx || (rootWidthPx > 0f && ptr.downPos.x >= rootWidthPx - edgeGuardPx)
                    if (!glideActive && startedAtEdge && abs(rootPos.x - ptr.downPos.x) > edgeSwipeCancelPx &&
                        abs(rootPos.y - ptr.downPos.y) < flickUpPx
                    ) {
                        releaseVisualForPointer(ptr)
                        pointerQueue.remove(change.id)
                        latestOnActivePointersChanged(pointerQueue.activeCount)
                        continue
                    }
                    // Quick upward flick commits primary alt-char immediately
                    if (!glideActive && latestKeyFlicksProvider() && (rootPos.y - ptr.downPos.y) <= -flickUpPx &&
                        (nowMs - ptr.downTimeMs) <= 220L
                    ) {
                        val flickAlt = altHintMap[ptr.keyId]
                        if (flickAlt != null) {
                            ptr.holdJob?.cancel()
                            ptr.committed = true
                            val outAlt = if (latestShiftStateProvider() > 0) flickAlt.uppercase(Locale.ROOT) else flickAlt
                            typingRecorder.markActivity(nowMs)
                            latestOnCharWithPos(outAlt, null, null)
                            latestOnHaptic()
                            releaseVisualForPointer(ptr)
                            continue
                        }
                    }
                    if (glideActive && pointerQueue.activeCount == 1 && change.id == state.glidePointerId) {
                        val lastPt = glidePoints.lastOrNull()
                        val shouldAdd = if (lastPt == null) {
                            true
                        } else {
                            val ddx = rootPos.x - lastPt.x
                            val ddy = rootPos.y - lastPt.y
                            ddx * ddx + ddy * ddy >= 16f
                        }
                        if (shouldAdd) {
                            glidePoints.add(rootPos)
                            glideTimestamps.add(nowMs)
                            if (state.isGliding) {
                                state.glideTrailVersion++
                                glideTrailController.onMove(rootPos.x, rootPos.y)
                            }
                        }
                        val tdx = rootPos.x - ptr.downPos.x
                        val tdy = rootPos.y - ptr.downPos.y
                        val travelSq = tdx * tdx + tdy * tdy
                        val avgW = keyDetector.avgKeyWidthPx
                        val minThreshold = (avgW * 1.12f).coerceAtLeast(36f)
                        val crossThreshold = avgW * 0.55f
                        if (!state.glideCrossedSecondKey && travelSq > crossThreshold * crossThreshold) {
                            val curHover = keyDetector.detectKey(
                                rootPos = rootPos,
                                priors = emptyMap(),
                                alphaWeight = 0f,
                                biasXProvider = { 0f },
                                biasYProvider = { 0f }
                            )
                            if (curHover != null && curHover.first != state.glideStartKeyId) {
                                state.glideCrossedSecondKey = true
                            }
                        }
                        val strongTravel = (avgW * 1.45f).coerceAtLeast(48f)
                        if (!state.isGliding && travelSq > minThreshold * minThreshold && (state.glideCrossedSecondKey || travelSq > strongTravel * strongTravel)) {
                            state.isGliding = true
                            state.glideTrailVersion++
                            ptr.holdJob?.cancel()
                            releaseVisualForPointer(ptr)
                        }
                    } else if (state.isGliding) {
                        state.isGliding = false
                        state.glideTrailVersion++
                        state.glideStartKeyId = ""
                        state.glideCrossedSecondKey = false
                        glideTrailController.onEnd(glidePoints)
                        glidePoints.clear()
                        glideTimestamps.clear()
                        state.glidePointerId = null
                    }
                    if (state.isGliding && change.id == state.glidePointerId) {
                        continue
                    }
                    if (keyDetector.isMajorEnoughMove(ptr.rect, rootPos)) {
                        val moved = keyDetector.detectKey(
                            rootPos = rootPos,
                            priors = emptyMap(),
                            alphaWeight = 0f,
                            biasXProvider = latestBiasXProvider,
                            biasYProvider = latestBiasYProvider
                        )
                        if (moved != null && moved.first != ptr.keyId) {
                            ptr.holdJob?.cancel()
                            if (!ptr.visualReleased) {
                                val oldC = (pressedKeyCounts[ptr.keyId] ?: 1) - 1
                                if (oldC <= 0) pressedKeyCounts.remove(ptr.keyId) else pressedKeyCounts[ptr.keyId] = oldC
                            }
                            ptr.visualReleased = false
                            ptr.keyId = moved.first
                            ptr.rect = moved.second
                            ptr.label = if (latestShiftStateProvider() > 0) moved.first.uppercase(Locale.ROOT) else moved.first
                            pressedKeyCounts[ptr.keyId] = (pressedKeyCounts[ptr.keyId] ?: 0) + 1
                            previewController.show(
                                pointerId = change.id,
                                label = ptr.label,
                                centerX = ptr.rect.center.x,
                                topY = ptr.rect.top
                            )
                            val newAlts = KeyboardLayouts.altChars[ptr.keyId.lowercase(Locale.ROOT)].orEmpty()
                            if (newAlts.isNotEmpty()) {
                                ptr.holdJob = scope.launch {
                                    delay(latestAltDelayMsProvider())
                                    ptr.altsTriggered = true
                                    if (!ptr.visualReleased) {
                                        ptr.visualReleased = true
                                        val c = (pressedKeyCounts[ptr.keyId] ?: 1) - 1
                                        if (c <= 0) pressedKeyCounts.remove(ptr.keyId) else pressedKeyCounts[ptr.keyId] = c
                                    }
                                    previewController.hideImmediate(change.id)
                                    state.gridAltsTouchRootX = ptr.lastPos.x
                                    state.gridAltsSelectedIdx = computeAltPopupIndex(
                                        touchRootX = ptr.lastPos.x,
                                        anchorCenterX = ptr.rect.center.x,
                                        itemCount = newAlts.size,
                                        cellPx = altCellPx,
                                        gapPx = altGapPx,
                                        padPx = altPadPx,
                                        containerWidthPx = rootWidthPx,
                                        marginPx = altMarginPx
                                    )
                                    state.gridAltsKey = ptr.keyId
                                    latestOnHaptic()
                                }
                            }
                        }
                    }
                } else if (!change.pressed) {
                    val rootPos = state.gridRootOrigin + change.position
                    val notCancelled = !change.isConsumed
                    if (notCancelled) {
                        pointerQueue.recordUp(rootPos, nowMs)
                        pointerQueue.releaseOlderThan(change.id) { older ->
                            releaseVisualForPointer(older)
                            if (older.altsTriggered) {
                                val alts = KeyboardLayouts.altChars[older.keyId.lowercase(Locale.ROOT)].orEmpty()
                                val rawAlt = alts.getOrNull(state.gridAltsSelectedIdx)
                                if (rawAlt != null) {
                                    val outAlt = if (latestShiftStateProvider() > 0) rawAlt.uppercase(Locale.ROOT) else rawAlt
                                    latestOnCharWithPos(outAlt, null, null)
                                }
                                if (state.gridAltsKey == older.keyId) state.gridAltsKey = null
                            } else {
                                commitPointerKey(older, older.lastPos)
                            }
                        }
                    }
                    val ptr = pointerQueue.remove(change.id)
                    latestOnActivePointersChanged(pointerQueue.activeCount)
                    if (ptr != null) {
                        releaseVisualForPointer(ptr)
                        if (!notCancelled) {
                            if (change.id == state.glidePointerId) {
                                state.isGliding = false
                                glidePoints.clear()
                                glideTimestamps.clear()
                                state.glidePointerId = null
                            }
                            if (state.gridAltsKey == ptr.keyId) state.gridAltsKey = null
                        } else if (ptr.altsTriggered) {
                            val alts = KeyboardLayouts.altChars[ptr.keyId.lowercase(Locale.ROOT)].orEmpty()
                            val rawAlt = alts.getOrNull(state.gridAltsSelectedIdx)
                            if (rawAlt != null) {
                                val outAlt = if (latestShiftStateProvider() > 0) rawAlt.uppercase(Locale.ROOT) else rawAlt
                                latestOnCharWithPos(outAlt, null, null)
                            }
                            state.gridAltsKey = null
                        } else if (state.isGliding && change.id == state.glidePointerId) {
                            val tdx = rootPos.x - ptr.downPos.x
                            val tdy = rootPos.y - ptr.downPos.y
                            val totalTravelSq = tdx * tdx + tdy * tdy
                            val tapCancelDist = keyDetector.avgKeyWidthPx * 1.55f
                            if (!state.glideCrossedSecondKey && totalTravelSq < tapCancelDist * tapCancelDist) {
                                commitPointerKey(ptr, ptr.downPos)
                            } else {
                                ptr.committed = true
                                val lastPt = glidePoints.lastOrNull()
                                val needLast = if (lastPt == null) {
                                    true
                                } else {
                                    val ldx = rootPos.x - lastPt.x
                                    val ldy = rootPos.y - lastPt.y
                                    ldx * ldx + ldy * ldy >= 1f
                                }
                                if (needLast) {
                                    glidePoints.add(rootPos)
                                    glideTimestamps.add(nowMs)
                                }
                                val count = glidePoints.size
                                if (count >= 2) {
                                    val pts = ArrayList<GlidePoint>(count)
                                    val tsSize = glideTimestamps.size
                                    for (idx in 0 until count) {
                                        val off = glidePoints[idx]
                                        val ts = if (idx < tsSize) glideTimestamps[idx] else nowMs
                                        pts.add(GlidePoint(off.x, off.y, ts))
                                    }
                                    val geomMap = HashMap<Char, KeyGeometry>(40)
                                    keyDetector.getAllBounds().forEach { (k, r) ->
                                        if (k.length == 1 && k[0].isLetter()) {
                                            val ch = k[0].lowercaseChar()
                                            val bx = latestBiasXProvider(ch).coerceIn(-r.width * 0.25f, r.width * 0.25f)
                                            val by = latestBiasYProvider(ch).coerceIn(-r.height * 0.25f, r.height * 0.25f)
                                            geomMap[ch] = KeyGeometry(ch, r.center.x + bx, r.center.y + by, r.width, r.height)
                                        }
                                    }
                                    latestOnGlideSwipe(pts, geomMap, keyDetector.avgKeyWidthPx)
                                }
                            }
                            state.isGliding = false
                            state.glideTrailVersion++
                            state.glideStartKeyId = ""
                            state.glideCrossedSecondKey = false
                            glideTrailController.onEnd(glidePoints)
                            glidePoints.clear()
                            glideTimestamps.clear()
                            state.glidePointerId = null
                        } else if (!ptr.committed) {
                            val w = ptr.rect.width.coerceAtLeast(1f)
                            val h = ptr.rect.height.coerceAtLeast(1f)
                            val inBounds = rootPos.x in (ptr.rect.left - w * 0.45f)..(ptr.rect.right + w * 0.45f) &&
                                rootPos.y in (ptr.rect.top - h * 0.6f)..(ptr.rect.bottom + h * 0.6f)
                            if (inBounds) {
                                commitPointerKey(ptr, rootPos)
                            }
                        }
                    }
                }
            }
        }
    }
}
