package com.drestone.drework.data

import kotlin.math.max
import kotlin.math.roundToLong

object PayrollEngine {

    fun calculatePayslip(
        company: Company,
        employee: EmployeeRecord,
        monthKey: String,
        monthLabel: String,
        attendance: List<AttendanceRecord>,
        approvedRequests: List<WorkRequest>,
        incentiveBonus: Double = 0.0,
        advanceDeduction: Double = 0.0,
    ): Payslip {
        val monthAttendance = attendance.filter {
            it.employeeUid == employee.employeeUid && it.dateIso.startsWith(monthKey)
        }
        val monthRequests = approvedRequests.filter {
            it.employeeUid == employee.employeeUid &&
                it.status == WorkRequestStatus.APPROVED.name &&
                it.targetDateIso.startsWith(monthKey)
        }

        val divisor = company.payrollDivisor.coerceIn(26L, 30L).toDouble()
        val fullPresent = monthAttendance.count {
            it.status in listOf(
                AttendanceStatus.PRESENT.name,
                AttendanceStatus.LATE.name,
                AttendanceStatus.EARLY_DEPARTURE.name,
                AttendanceStatus.OVERTIME.name,
                AttendanceStatus.CORRECTED.name,
                AttendanceStatus.HOLIDAY_WORKING.name,
            )
        }.toDouble()
        val halfDays = monthAttendance.count { it.status == AttendanceStatus.HALF_DAY.name } * 0.5
        val lateCount = monthAttendance.count { it.status == AttendanceStatus.LATE.name }
        val paidLeaves = monthRequests.count {
            it.requestType == WorkRequestType.LEAVE.name && it.leaveType != "UNPAID"
        }.toDouble() + monthRequests.count { it.requestType == WorkRequestType.COMP_OFF.name }
        val unpaidLeaves = monthRequests.count {
            it.requestType == WorkRequestType.LEAVE.name && it.leaveType == "UNPAID"
        }.toDouble()

        val recordedPresentDays = fullPresent + halfDays
        // If payroll is generated mid-month or right after onboarding, honor recorded logs or minimum active cycle
        val effectivePresent = if (recordedPresentDays == 0.0 && monthAttendance.isEmpty()) divisor else recordedPresentDays
        val payableDays = (effectivePresent + paidLeaves).coerceIn(0.0, divisor)
        val absentDays = max(0.0, divisor - payableDays - unpaidLeaves)

        val scaleFactor = if (divisor > 0) payableDays / divisor else 1.0
        val monthlyBase = employee.monthlySalary
        val basicFull = monthlyBase * (employee.basicPercent / 100.0)
        val hraFull = monthlyBase * (employee.hraPercent / 100.0)
        val allowancesFull = max(0.0, monthlyBase - basicFull - hraFull + employee.allowances)

        val earnedBasic = roundRupees(basicFull * scaleFactor)
        val earnedHra = roundRupees(hraFull * scaleFactor)
        val earnedAllowances = roundRupees(allowancesFull * scaleFactor)

        val otMinutesFromLogs = monthAttendance.sumOf { it.overtimeMinutes }
        val otMinutesFromClaims = monthRequests
            .filter { it.requestType == WorkRequestType.OVERTIME.name }
            .sumOf { it.requestedMinutes }
        val totalOtHours = (otMinutesFromLogs + otMinutesFromClaims) / 60.0

        val dailyRate = monthlyBase / divisor
        val hourlyRate = dailyRate / company.workHoursPerDay.coerceAtLeast(1.0)
        val overtimePay = roundRupees(totalOtHours * hourlyRate * company.overtimeMultiplier)

        val latePenalty = if (company.latePenaltyRule == "HALF_DAY_AFTER_3" && lateCount >= 3) {
            roundRupees((lateCount / 3) * (dailyRate * 0.5))
        } else {
            0.0
        }

        val grossSalary = roundRupees(earnedBasic + earnedHra + earnedAllowances + overtimePay + incentiveBonus)

        val pfDeduction = if (employee.pfApplicable) {
            roundRupees(minOf(earnedBasic * 0.12, 1800.0))
        } else 0.0
        val esiDeduction = if (employee.esiApplicable && grossSalary <= 21000.0) {
            roundRupees(grossSalary * 0.0075)
        } else 0.0
        val profTax = if (grossSalary > 10000.0) employee.professionalTax else 0.0
        val tds = employee.tdsMonthly

        val totalDeductions = pfDeduction + esiDeduction + profTax + tds + advanceDeduction + latePenalty
        val netSalary = max(0.0, roundRupees(grossSalary - totalDeductions))

        return Payslip(
            companyId = company.id,
            employeeUid = employee.employeeUid,
            employeeCode = employee.employeeCode,
            employeeName = employee.fullName,
            department = employee.department,
            designation = employee.designation,
            monthKey = monthKey,
            monthLabel = monthLabel,
            payableDays = payableDays,
            presentDays = effectivePresent,
            absentDays = absentDays,
            paidLeaveDays = paidLeaves,
            unpaidLeaveDays = unpaidLeaves,
            overtimeHours = (totalOtHours * 10).roundToLong() / 10.0,
            basicSalary = earnedBasic,
            hraAmount = earnedHra,
            allowancesAmount = earnedAllowances,
            overtimePay = overtimePay,
            incentiveBonus = roundRupees(incentiveBonus),
            grossSalary = grossSalary,
            pfDeduction = pfDeduction,
            esiDeduction = esiDeduction,
            professionalTax = profTax,
            tdsDeduction = tds,
            advanceDeduction = roundRupees(advanceDeduction),
            latePenaltyDeduction = latePenalty,
            netSalary = netSalary,
            payrollStatus = PayrollLockStatus.DRAFT.name,
            managerUids = company.managerUids,
        )
    }

    private fun roundRupees(value: Double): Double = value.roundToLong().toDouble()
}
