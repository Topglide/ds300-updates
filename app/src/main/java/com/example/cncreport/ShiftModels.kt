package com.example.cncreport

import kotlin.math.roundToInt

data class PartEntity(
    val id: String = "",
    val name: String = "",
    val pieceTimeMin: Double = 0.0,
    val setupTimeMin: Double = 0.0
)

data class ReportRow(
    val part: PartEntity,
    val pieceCount: Double = 0.0,
    val setupCount: Double = 0.0
) {
    val totalPieceMin: Double
        get() = part.pieceTimeMin * pieceCount

    val totalSetupMin: Double
        get() = part.setupTimeMin * setupCount

    val totalNormHours: Double
        get() = (totalPieceMin + totalSetupMin) / 60.0
}

data class ShiftItemRecord(
    val partName: String = "",
    val pieceTimeMin: Double = 0.0,
    val setupTimeMin: Double = 0.0,
    val pieceCount: Double = 0.0,
    val setupCount: Double = 0.0
) {
    val totalPieceMin: Double
        get() = pieceTimeMin * pieceCount

    val totalSetupMin: Double
        get() = setupTimeMin * setupCount
}

data class ShiftEntry(
    val id: String = "",
    val monthKey: String = "",
    val dateLabel: String = "",
    val linkNumber: Int = 1,
    val shiftHours: Double = 11.25,
    val itemsSummary: String = "",
    val items: List<ShiftItemRecord> = emptyList(),
    val totalPieceMin: Double = 0.0,
    val totalSetupMin: Double = 0.0,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val totalNormHours: Double
        get() = if (items.isNotEmpty()) {
            items.sumOf { it.totalPieceMin + it.totalSetupMin } / 60.0
        } else {
            (totalPieceMin + totalSetupMin) / 60.0
        }

    val shiftPercent: Int
        get() = if (shiftHours > 0.0) {
            ((totalNormHours / shiftHours) * 100.0).roundToInt()
        } else 0
}

data class ShiftSummary(
    val totalPieceMin: Double,
    val totalSetupMin: Double,
    val totalNormHours: Double,
    val shiftPercent: Int
)

data class BrigadeDashboard(
    val totalShifts: Int,
    val totalNormHours: Double,
    val monthlyPlanHours: Double,
    val remainingPlanHours: Double,
    val monthPlanPercent: Int,
    val currentPacePercent: Int
)

fun calculateReport(rows: List<ReportRow>, shiftHours: Double): ShiftSummary {
    val pieceMin = rows.sumOf { it.totalPieceMin }
    val setupMin = rows.sumOf { it.totalSetupMin }
    val normHours = (pieceMin + setupMin) / 60.0
    val percent = if (shiftHours > 0.0) {
        ((normHours / shiftHours) * 100.0).roundToInt()
    } else 0
    return ShiftSummary(
        totalPieceMin = pieceMin,
        totalSetupMin = setupMin,
        totalNormHours = normHours,
        shiftPercent = percent
    )
}

fun calculateBrigadeDashboard(
    entries: List<ShiftEntry>,
    monthlyPlanHours: Double
): BrigadeDashboard {
    val totalShifts = entries.size
    val totalNormHours = entries.sumOf { it.totalNormHours }
    val safePlan = if (monthlyPlanHours > 0.0) monthlyPlanHours else 675.0
    val remaining = (safePlan - totalNormHours).coerceAtLeast(0.0)
    val planPercent = ((totalNormHours / safePlan) * 100.0).roundToInt()
    val pacePercent = if (totalShifts > 0) {
        entries.map { it.shiftPercent }.average().roundToInt()
    } else 0

    return BrigadeDashboard(
        totalShifts = totalShifts,
        totalNormHours = totalNormHours,
        monthlyPlanHours = safePlan,
        remainingPlanHours = remaining,
        monthPlanPercent = planPercent,
        currentPacePercent = pacePercent
    )
}