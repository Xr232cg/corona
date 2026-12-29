package com.xr232cg.corona.pie

import android.graphics.Path
import android.graphics.RectF
import com.xr232cg.corona.core.model.PieGlobalSettings
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class PieLayoutMetrics(
    val deadR: Float = 0f,
    val l1InnerR: Float = 0f,
    val l1OuterR: Float = 0f,
    val l2InnerR: Float = 0f,
    val l2OuterR: Float = 0f,
    val outerInnerR: Float = 0f,
    val outerOuterR: Float = 0f,
    val outermostR: Float = 0f,
    val ringGapPx: Float = 0f,
    val slotGapPx: Float = 0f,
    val sectorCornerPx: Float = 0f,
    val sliderStrokePx: Float = 0f,
    val totalSweepDeg: Float = 164f,
    val tooltipOffsetPx: Float = 0f
) {
    companion object {
        fun compute(global: PieGlobalSettings, density: Float, hasSliders: Boolean): PieLayoutMetrics {
            val deadR = global.deadZoneRadiusDp * density
            val ringGap = global.ringGapDp * density
            val slotGap = global.slotGapDp * density
            val l1Thickness = global.layer1ThicknessDp * density
            val l2Thickness = global.layer2ThicknessDp * density
            val sliderStroke = global.outerSliderThicknessDp * density
            val sliderBand = maxOf(sliderStroke, 24f * density)

            val l1InnerR = deadR + ringGap * 0.45f
            val l1OuterR = l1InnerR + l1Thickness
            val outerInnerR = l1OuterR + ringGap
            val outerOuterR = outerInnerR + sliderBand
            val l2InnerR = l1OuterR + ringGap
            val l2OuterR = l2InnerR + l2Thickness
            val outermostR = if (hasSliders) maxOf(outerOuterR, l2OuterR) else l2OuterR

            return PieLayoutMetrics(
                deadR = deadR,
                l1InnerR = l1InnerR,
                l1OuterR = l1OuterR,
                l2InnerR = l2InnerR,
                l2OuterR = l2OuterR,
                outerInnerR = outerInnerR,
                outerOuterR = outerOuterR,
                outermostR = outermostR,
                ringGapPx = ringGap,
                slotGapPx = slotGap,
                sectorCornerPx = global.sectorCornerRadiusDp * density,
                sliderStrokePx = sliderStroke,
                totalSweepDeg = global.totalSweepDeg.coerceIn(120f, 190f),
                tooltipOffsetPx = outermostR + 20f * density
            )
        }
    }
}

object PieGeometry {

    private const val DEG_TO_RAD = (PI / 180.0).toFloat()

    /**
     * Builds a smooth 4-corner rounded annular sector path in [outPath] with zero heap allocations.
     */
    fun buildRoundedSectorPath(
        outPath: Path,
        tempOval: RectF,
        cx: Float,
        cy: Float,
        innerR: Float,
        outerR: Float,
        startDeg: Float,
        endDeg: Float,
        gapPx: Float,
        cornerR: Float
    ) {
        outPath.rewind()
        val thickness = outerR - innerR
        if (thickness <= 2f || endDeg <= startDeg) return

        // Convert linear gapPx into angular inset at each radius
        val outerGapDeg = if (outerR > 1f) Math.toDegrees(asin((gapPx * 0.5f / outerR).coerceIn(0f, 0.45f).toDouble())).toFloat() else 0f
        val innerGapDeg = if (innerR > 1f) Math.toDegrees(asin((gapPx * 0.5f / innerR).coerceIn(0f, 0.45f).toDouble())).toFloat() else 0f

        val oStart = startDeg + outerGapDeg
        val oEnd = endDeg - outerGapDeg
        val iStart = startDeg + innerGapDeg
        val iEnd = endDeg - innerGapDeg
        if (oEnd <= oStart + 0.5f || iEnd <= iStart + 0.5f) return

        val maxCornerR = min(
            thickness * 0.44f,
            min(
                outerR * (oEnd - oStart) * DEG_TO_RAD * 0.34f,
                innerR * (iEnd - iStart) * DEG_TO_RAD * 0.34f
            )
        ).coerceAtLeast(0f)
        val r = min(cornerR, maxCornerR)

        if (r <= 0.8f) {
            tempOval.set(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
            outPath.arcTo(tempOval, oStart, oEnd - oStart, true)
            tempOval.set(cx - innerR, cy - innerR, cx + innerR, cy + innerR)
            outPath.arcTo(tempOval, iEnd, -(iEnd - iStart), false)
            outPath.close()
            return
        }

        val oInsetDeg = Math.toDegrees(asin((r / (outerR - r)).coerceIn(0f, 0.45f).toDouble())).toFloat()
        val iInsetDeg = Math.toDegrees(asin((r / (innerR + r)).coerceIn(0f, 0.45f).toDouble())).toFloat()

        // Outer-start corner anchor (on radial side)
        val osX = cx + cos(oStart * DEG_TO_RAD) * (outerR - r)
        val osY = cy + sin(oStart * DEG_TO_RAD) * (outerR - r)
        val osArcX = cx + cos((oStart + oInsetDeg) * DEG_TO_RAD) * outerR
        val osArcY = cy + sin((oStart + oInsetDeg) * DEG_TO_RAD) * outerR
        val osCtrlX = cx + cos(oStart * DEG_TO_RAD) * outerR
        val osCtrlY = cy + sin(oStart * DEG_TO_RAD) * outerR

        // Outer-end corner
        val oeArcX = cx + cos((oEnd - oInsetDeg) * DEG_TO_RAD) * outerR
        val oeArcY = cy + sin((oEnd - oInsetDeg) * DEG_TO_RAD) * outerR
        val oeX = cx + cos(oEnd * DEG_TO_RAD) * (outerR - r)
        val oeY = cy + sin(oEnd * DEG_TO_RAD) * (outerR - r)
        val oeCtrlX = cx + cos(oEnd * DEG_TO_RAD) * outerR
        val oeCtrlY = cy + sin(oEnd * DEG_TO_RAD) * outerR

        // Inner-end corner
        val ieX = cx + cos(iEnd * DEG_TO_RAD) * (innerR + r)
        val ieY = cy + sin(iEnd * DEG_TO_RAD) * (innerR + r)
        val ieArcX = cx + cos((iEnd - iInsetDeg) * DEG_TO_RAD) * innerR
        val ieArcY = cy + sin((iEnd - iInsetDeg) * DEG_TO_RAD) * innerR
        val ieCtrlX = cx + cos(iEnd * DEG_TO_RAD) * innerR
        val ieCtrlY = cy + sin(iEnd * DEG_TO_RAD) * innerR

        // Inner-start corner
        val isArcX = cx + cos((iStart + iInsetDeg) * DEG_TO_RAD) * innerR
        val isArcY = cy + sin((iStart + iInsetDeg) * DEG_TO_RAD) * innerR
        val isX = cx + cos(iStart * DEG_TO_RAD) * (innerR + r)
        val isY = cy + sin(iStart * DEG_TO_RAD) * (innerR + r)
        val isCtrlX = cx + cos(iStart * DEG_TO_RAD) * innerR
        val isCtrlY = cy + sin(iStart * DEG_TO_RAD) * innerR

        outPath.moveTo(osX, osY)
        outPath.quadTo(osCtrlX, osCtrlY, osArcX, osArcY)

        tempOval.set(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
        val oSweep = (oEnd - oInsetDeg) - (oStart + oInsetDeg)
        if (oSweep > 0.2f) {
            outPath.arcTo(tempOval, oStart + oInsetDeg, oSweep, false)
        } else {
            outPath.lineTo(oeArcX, oeArcY)
        }
        outPath.quadTo(oeCtrlX, oeCtrlY, oeX, oeY)
        outPath.lineTo(ieX, ieY)
        outPath.quadTo(ieCtrlX, ieCtrlY, ieArcX, ieArcY)

        tempOval.set(cx - innerR, cy - innerR, cx + innerR, cy + innerR)
        val iSweep = (iEnd - iInsetDeg) - (iStart + iInsetDeg)
        if (iSweep > 0.2f) {
            outPath.arcTo(tempOval, iEnd - iInsetDeg, -iSweep, false)
        } else {
            outPath.lineTo(isArcX, isArcY)
        }
        outPath.quadTo(isCtrlX, isCtrlY, isX, isY)
        outPath.close()
    }
}
