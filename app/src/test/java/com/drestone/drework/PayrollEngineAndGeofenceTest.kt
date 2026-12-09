package com.drestone.drework

import com.drestone.drework.data.AttendanceRecord
import com.drestone.drework.data.AttendanceStatus
import com.drestone.drework.data.Company
import com.drestone.drework.data.EmployeeRecord
import com.drestone.drework.data.PayrollEngine
import com.drestone.drework.data.WorkRequest
import com.drestone.drework.data.WorkRequestStatus
import com.drestone.drework.data.WorkRequestType
import com.drestone.drework.util.GeofenceUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PayrollEngineAndGeofenceTest {

    @Test
    fun haversineMeters_exactPointIsZero_andKnownOffsetMatchesRadius() {
        val same = GeofenceUtils.haversineMeters(12.9716, 77.5946, 12.9716, 77.5946)
        assertEquals(0.0, same, 0.01)

        // ~111 meters per 0.001 degree latitude
        val approx111m = GeofenceUtils.haversineMeters(12.9716, 77.5946, 12.9726, 77.5946)
        assertTrue("Expected ~111m but got $approx111m", approx111m in 105.0..118.0)
    }

    @Test
    fun calculatePayslip_computesBasicHraOtStatutoryPfAndLatePenalty() {
        val company = Company(
            id = "cmp_1",
            companyName = "DreWork Mfg",
            payrollDivisor = 26L,
            workHoursPerDay = 8.0,
            overtimeMultiplier = 1.5,
            latePenaltyRule = "HALF_DAY_AFTER_3",
            managerUids = listOf("owner_1"),
        )
        val employee = EmployeeRecord(
            id = "emp_1",
            companyId = "cmp_1",
            employeeUid = "uid_1",
            employeeCode = "EMP-01",
            fullName = "Asha Nair",
            monthlySalary = 26000.0,
            basicPercent = 50.0,
            hraPercent = 20.0,
            allowances = 0.0,
            pfApplicable = true,
            esiApplicable = false,
            professionalTax = 200.0,
        )

        // 22 present + 3 late (= 25 present days total) + 1 paid leave = 26 payable days
        val attendance = (1..22).map { day ->
            AttendanceRecord(
                id = "a_$day",
                employeeUid = "uid_1",
                dateIso = "2026-12-${day.toString().padStart(2, '0')}",
                status = AttendanceStatus.PRESENT.name,
                overtimeMinutes = if (day == 1) 120L else 0L, // 2h OT
            )
        } + (23..25).map { day ->
            AttendanceRecord(
                id = "l_$day",
                employeeUid = "uid_1",
                dateIso = "2026-12-$day",
                status = AttendanceStatus.LATE.name,
            )
        }

        val approvedRequests = listOf(
            WorkRequest(
                id = "req_1",
                employeeUid = "uid_1",
                requestType = WorkRequestType.LEAVE.name,
                leaveType = "PAID",
                targetDateIso = "2026-12-26",
                status = WorkRequestStatus.APPROVED.name,
            )
        )

        val slip = PayrollEngine.calculatePayslip(
            company = company,
            employee = employee,
            monthKey = "2026-12",
            monthLabel = "December 2026",
            attendance = attendance,
            approvedRequests = approvedRequests,
        )

        assertEquals(26.0, slip.payableDays, 0.01)
        assertEquals(2.0, slip.overtimeHours, 0.01)
        assertEquals(13000.0, slip.basicSalary, 0.01)
        // Daily rate = 26000 / 26 = 1000, hourly = 125, 2h * 125 * 1.5 = 375
        assertEquals(375.0, slip.overtimePay, 0.01)
        // Late penalty for 3 lates = half day = 500
        assertEquals(500.0, slip.latePenaltyDeduction, 0.01)
        // PF = min(13000 * 0.12 = 1560, 1800) = 1560
        assertEquals(1560.0, slip.pfDeduction, 0.01)
        assertEquals(200.0, slip.professionalTax, 0.01)
        assertEquals(26375.0, slip.grossSalary, 0.01)
        assertEquals(26375.0 - 1560.0 - 200.0 - 500.0, slip.netSalary, 0.01)
    }

    @Test
    fun calculatePayslip_appliesEsiBelowThreshold() {
        val company = Company(id = "cmp_1", payrollDivisor = 26L, workHoursPerDay = 8.0)
        val employee = EmployeeRecord(
            id = "emp_2",
            employeeUid = "uid_2",
            monthlySalary = 15000.0,
            allowances = 0.0,
            pfApplicable = false,
            esiApplicable = true,
            professionalTax = 200.0,
        )
        val slip = PayrollEngine.calculatePayslip(
            company = company,
            employee = employee,
            monthKey = "2026-12",
            monthLabel = "December 2026",
            attendance = emptyList(),
            approvedRequests = emptyList(),
        )
        // 15000 * 0.0075 = 112.5 -> rounded to 113
        assertEquals(113.0, slip.esiDeduction, 0.01)
    }
}
