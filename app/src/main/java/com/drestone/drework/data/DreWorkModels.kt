package com.drestone.drework.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val label: String) {
    EMPLOYEE("Employee"),
    SUPERVISOR("Supervisor"),
    HR("HR Admin"),
    OWNER("Company Owner"),
    UNASSIGNED("Unassigned");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: EMPLOYEE
    }
}

enum class AttendanceStatus(val label: String) {
    PRESENT("Present"),
    LATE("Late Arrival"),
    EARLY_DEPARTURE("Early Departure"),
    HALF_DAY("Half Day"),
    ABSENT("Absent"),
    PAID_LEAVE("Paid Leave"),
    UNPAID_LEAVE("Unpaid Leave"),
    WEEKLY_OFF("Weekly Off"),
    PUBLIC_HOLIDAY("Public Holiday"),
    HOLIDAY_WORKING("Holiday Working"),
    OVERTIME("Overtime"),
    MISSING_CHECKOUT("Missing Check-Out"),
    CORRECTED("Corrected Attendance");

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: PRESENT
    }
}

enum class WorkRequestType(val label: String) {
    LEAVE("Leave Application"),
    COMP_OFF("Comp-Off Claim"),
    OVERTIME("Overtime Claim"),
    CORRECTION("Attendance Correction");

    companion object {
        fun fromRaw(raw: String?): WorkRequestType =
            entries.firstOrNull { it.name == raw } ?: CORRECTION
    }
}

enum class WorkRequestStatus(val label: String) {
    PENDING_SUPERVISOR("Pending Supervisor"),
    PENDING_HR("Pending HR"),
    APPROVED("Approved"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): WorkRequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING_SUPERVISOR
    }
}

enum class PayrollLockStatus(val label: String) {
    DRAFT("Draft"),
    HR_VERIFIED("HR Verified"),
    LOCKED_AUTHORIZED("Authorized & Locked");

    companion object {
        fun fromRaw(raw: String?): PayrollLockStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val companyId: String? = null,
    val employeeDocId: String? = null,
    val role: String = "UNASSIGNED",
    val branchId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Company(
    @DocumentId val id: String = "",
    val companyName: String = "",
    val businessType: String = "",
    val registeredAddress: String = "",
    val companyEmail: String = "",
    val phoneNumber: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val employeeCountCap: Long = 250L,
    val workingDays: List<String> = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT"),
    val workHoursPerDay: Double = 8.5,
    val payrollDivisor: Long = 26L,
    val overtimeMultiplier: Double = 1.5,
    val lateGraceMinutes: Long = 15L,
    val latePenaltyRule: String = "HALF_DAY_AFTER_3",
    val earlyLeaveMinutes: Long = 15L,
    val subscriptionPlan: String = "TRIAL_14D",
    val subscriptionStatus: String = "TRIAL",
    val inviteCode: String = "",
    val gstin: String = "",
    val countryCode: String = "IN",
    val currencyCode: String = "INR",
    val billingCycle: String = "TRIAL",
    val trialEndsAtEpochMs: Long = 0L,
    val nextBillingDateIso: String = "",
    val onboardingCompleted: Boolean = false,
    val managerUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CompanyInvite(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val companyName: String = "",
    val ownerUid: String = "",
    val defaultBranchId: String = "",
    val defaultBranchName: String = "",
    val managerUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class EmployeeInvite(
    @DocumentId val id: String = "",
    val inviteToken: String = "",
    val companyId: String = "",
    val companyName: String = "",
    val employeeDocId: String = "",
    val invitedEmail: String = "",
    val fullName: String = "",
    val role: String = "EMPLOYEE",
    val branchId: String = "",
    val branchName: String = "",
    val shiftName: String = "General Shift",
    val department: String = "Operations",
    val designation: String = "Associate",
    val status: String = "PENDING",
    val invitedByUid: String = "",
    val invitedByName: String = "",
    val acceptedByUid: String? = null,
    val expiresAtEpochMs: Long = 0L,
    val managerUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Branch(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val name: String = "",
    val address: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val geofenceRadiusMeters: Long = 100L,
    val requireLiveSelfie: Boolean = true,
    val strictGeofence: Boolean = true,
    val managerUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Shift(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val name: String = "",
    val shiftType: String = "GENERAL",
    val startTime: String = "09:00",
    val endTime: String = "18:00",
    val overnight: Boolean = false,
    val breakMinutes: Long = 60L,
    val gracePeriodMinutes: Long = 15L,
    val weeklyOffDays: List<String> = listOf("SUN"),
    val overtimeAfterMinutes: Long = 510L,
    val managerUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Holiday(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val title: String = "",
    val dateIso: String = "",
    val holidayType: String = "PUBLIC",
    val paidHoliday: Boolean = true,
    val managerUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class EmployeeRecord(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val employeeUid: String = "",
    val employeeCode: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val department: String = "Operations",
    val team: String = "Core",
    val designation: String = "Associate",
    val role: String = "EMPLOYEE",
    val branchId: String = "",
    val branchName: String = "",
    val shiftId: String = "",
    val shiftName: String = "General Shift",
    val inviteToken: String? = null,
    val monthlySalary: Double = 0.0,
    val basicPercent: Double = 50.0,
    val hraPercent: Double = 20.0,
    val allowances: Double = 3000.0,
    val pfApplicable: Boolean = true,
    val esiApplicable: Boolean = false,
    val professionalTax: Double = 200.0,
    val tdsMonthly: Double = 0.0,
    val paidLeaveBalance: Double = 12.0,
    val compOffBalance: Double = 0.0,
    val employmentStatus: String = "ACTIVE",
    val managerUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val employeeUid: String = "",
    val employeeCode: String = "",
    val employeeName: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val shiftName: String = "",
    val dateIso: String = "",
    val status: String = "PRESENT",
    val checkInIso: String = "",
    val checkOutIso: String? = null,
    val checkInLat: Double = 0.0,
    val checkInLng: Double = 0.0,
    val checkInDistanceMeters: Double = 0.0,
    val checkInAccuracyMeters: Double = 0.0,
    val checkInMockDetected: Boolean = false,
    val checkInSelfieThumb: String = "",
    val checkOutLat: Double? = null,
    val checkOutLng: Double? = null,
    val checkOutDistanceMeters: Double? = null,
    val checkOutSelfieThumb: String? = null,
    val workedMinutes: Long = 0L,
    val overtimeMinutes: Long = 0L,
    val auditTrail: String = "",
    val verifiedBySupervisor: Boolean = false,
    val managerUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WorkRequest(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val employeeUid: String = "",
    val employeeCode: String = "",
    val employeeName: String = "",
    val branchId: String = "",
    val branchName: String = "",
    val requestType: String = "LEAVE",
    val targetDateIso: String = "",
    val endDateIso: String? = null,
    val leaveType: String? = null,
    val requestedMinutes: Long = 0L,
    val reason: String = "",
    val failureContext: String? = null,
    val status: String = "PENDING_SUPERVISOR",
    val supervisorActionBy: String? = null,
    val hrActionBy: String? = null,
    val reviewerNote: String? = null,
    val managerUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Payslip(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val employeeUid: String = "",
    val employeeCode: String = "",
    val employeeName: String = "",
    val department: String = "",
    val designation: String = "",
    val monthKey: String = "",
    val monthLabel: String = "",
    val payableDays: Double = 0.0,
    val presentDays: Double = 0.0,
    val absentDays: Double = 0.0,
    val paidLeaveDays: Double = 0.0,
    val unpaidLeaveDays: Double = 0.0,
    val overtimeHours: Double = 0.0,
    val basicSalary: Double = 0.0,
    val hraAmount: Double = 0.0,
    val allowancesAmount: Double = 0.0,
    val overtimePay: Double = 0.0,
    val incentiveBonus: Double = 0.0,
    val grossSalary: Double = 0.0,
    val pfDeduction: Double = 0.0,
    val esiDeduction: Double = 0.0,
    val professionalTax: Double = 0.0,
    val tdsDeduction: Double = 0.0,
    val advanceDeduction: Double = 0.0,
    val latePenaltyDeduction: Double = 0.0,
    val netSalary: Double = 0.0,
    val payrollStatus: String = "DRAFT",
    val authorizedBy: String? = null,
    val managerUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val branchId: String = "ALL",
    val title: String = "",
    val message: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorRole: String = "",
    val managerUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val recipientUid: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "ATTENDANCE",
    val unread: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val companyName: String = "",
    val employeeUid: String = "",
    val employeeName: String = "",
    val category: String = "GENERAL",
    val subject: String = "",
    val description: String = "",
    val priority: String = "MEDIUM",
    val status: String = "OPEN",
    val adminReply: String? = null,
    val managerUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SaasPlan(
    @DocumentId val id: String = "",
    val planName: String = "",
    val maxEmployees: Long = 250L,
    val monthlyPriceInr: Double = 0.0,
    val featuresSummary: String = "",
    val active: Boolean = true,
    val updatedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PlatformLedgerEntry(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val companyName: String = "",
    val ownerUid: String = "",
    val planName: String = "",
    val subtotalInr: Double = 0.0,
    val gstAmountInr: Double = 0.0,
    val amountInr: Double = 0.0,
    val invoiceNumber: String = "",
    val billingCycle: String = "MONTHLY",
    val paymentMethod: String = "UPI",
    val transactionRef: String = "",
    val gstin: String = "",
    val paymentStatus: String = "PAID",
    val billingMonth: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val action: String = "",
    val details: String = "",
    val managerUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TelemetryEvent(
    @DocumentId val id: String = "",
    val companyId: String = "PLATFORM",
    val actorUid: String = "",
    val eventType: String = "",
    val severity: String = "INFO",
    val message: String = "",
    val latencyMs: Long = 0L,
    val appVersion: String = "1.0",
    val osApi: Int = 36,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
