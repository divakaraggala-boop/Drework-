package com.drestone.drework.data

import com.drestone.drework.security.ProductionMonitor
import com.drestone.drework.util.GeofenceUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToLong

class DreWorkWorkflowRepository(private val db: FirebaseFirestore) {

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Google Sign-In required.")

    private fun <T> safeSnapshotError(
        path: String,
        uid: String,
    ): suspend kotlinx.coroutines.flow.FlowCollector<T>.(Throwable) -> Unit = { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw error
    }

    fun observeSupportTickets(
        uid: String,
        isSuperAdmin: Boolean,
        isManager: Boolean,
    ): Flow<List<SupportTicket>> = flow {
        require(uid.isNotBlank())
        val path = "support_tickets"
        val query = db.collection("support_tickets").let {
            when {
                isSuperAdmin -> it
                isManager -> it.whereArrayContains("managerUids", uid)
                else -> it.whereEqualTo("employeeUid", uid)
            }
        }
        emitAll(
            query.snapshots()
                .map { it.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    fun observeAllCompaniesForSuperAdmin(uid: String): Flow<List<Company>> = flow {
        require(uid.isNotBlank())
        val path = "companies"
        emitAll(
            db.collection("companies")
                .snapshots()
                .map { it.toObjects(Company::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    fun observeSaasPlans(uid: String): Flow<List<SaasPlan>> = flow {
        require(uid.isNotBlank())
        val path = "saas_plans"
        emitAll(
            db.collection("saas_plans")
                .snapshots()
                .map { it.toObjects(SaasPlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    fun observePlatformLedger(uid: String, isSuperAdmin: Boolean): Flow<List<PlatformLedgerEntry>> = flow {
        require(uid.isNotBlank())
        val path = "platform_ledger"
        val query = db.collection("platform_ledger").let {
            if (isSuperAdmin) it else it.whereEqualTo("ownerUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { it.toObjects(PlatformLedgerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    fun observeAuditLogs(uid: String, isSuperAdmin: Boolean, isManager: Boolean): Flow<List<AuditLog>> = flow {
        require(uid.isNotBlank())
        val path = "audit_logs"
        val query = db.collection("audit_logs").let {
            when {
                isSuperAdmin -> it
                isManager -> it.whereArrayContains("managerUids", uid)
                else -> it.whereEqualTo("actorUid", uid)
            }
        }
        emitAll(
            query.snapshots()
                .map { it.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    fun observeTelemetryEvents(uid: String, isSuperAdmin: Boolean): Flow<List<TelemetryEvent>> = flow {
        require(uid.isNotBlank())
        val path = "telemetry_events"
        val query = db.collection("telemetry_events").let {
            if (isSuperAdmin) it else it.whereEqualTo("actorUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { it.toObjects(TelemetryEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    suspend fun submitWorkRequest(
        company: Company,
        employee: EmployeeRecord,
        requestType: WorkRequestType,
        targetDateIso: String,
        endDateIso: String?,
        leaveType: String?,
        requestedMinutes: Long,
        reason: String,
        failureContext: String?,
    ): Result<Unit> {
        val reqId = "req_${UUID.randomUUID().toString().take(8)}"
        val path = "companies/${company.id}/requests/$reqId"
        return try {
            val uid = requireUserId()
            require(reason.trim().length >= 3) { "Please provide a short reason (at least 3 characters)." }
            val payload = mapOf(
                "companyId" to company.id,
                "employeeUid" to uid,
                "employeeCode" to employee.employeeCode,
                "employeeName" to employee.fullName,
                "branchId" to employee.branchId,
                "branchName" to employee.branchName,
                "requestType" to requestType.name,
                "targetDateIso" to targetDateIso,
                "endDateIso" to endDateIso?.takeIf { it.isNotBlank() },
                "leaveType" to leaveType?.takeIf { it.isNotBlank() },
                "requestedMinutes" to requestedMinutes.coerceIn(0L, 1440L),
                "reason" to reason.trim().take(500),
                "failureContext" to failureContext?.take(300),
                "status" to WorkRequestStatus.PENDING_SUPERVISOR.name,
                "managerUids" to company.managerUids,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            db.collection("companies").document(company.id).collection("requests").document(reqId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewWorkRequest(
        company: Company,
        request: WorkRequest,
        reviewerName: String,
        reviewerRole: UserRole,
        approve: Boolean,
        note: String,
    ): Result<Unit> {
        val path = "companies/${company.id}/requests/${request.id}"
        return try {
            val uid = requireUserId()
            val nextStatus = when {
                !approve -> WorkRequestStatus.REJECTED.name
                reviewerRole == UserRole.SUPERVISOR && request.status == WorkRequestStatus.PENDING_SUPERVISOR.name ->
                    WorkRequestStatus.PENDING_HR.name
                else -> WorkRequestStatus.APPROVED.name
            }

            val updates = mutableMapOf<String, Any>(
                "status" to nextStatus,
                "reviewerNote" to note.trim().ifBlank { if (approve) "Approved by $reviewerName" else "Declined" }.take(300),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (reviewerRole == UserRole.SUPERVISOR) {
                updates["supervisorActionBy"] = reviewerName.take(120)
            } else {
                updates["hrActionBy"] = reviewerName.take(120)
            }

            db.collection("companies").document(company.id)
                .collection("requests").document(request.id)
                .update(updates)
                .await()

            if (nextStatus == WorkRequestStatus.APPROVED.name && request.requestType == WorkRequestType.CORRECTION.name) {
                val attId = "${request.employeeUid}_${request.targetDateIso}"
                val attRef = db.collection("companies").document(company.id).collection("attendance").document(attId)
                val snap = attRef.get().await()
                val mins = if (request.requestedMinutes > 0) request.requestedMinutes else 480L
                if (snap.exists()) {
                    attRef.update(
                        mapOf(
                            "status" to AttendanceStatus.CORRECTED.name,
                            "workedMinutes" to mins,
                            "auditTrail" to "Corrected via Request ${request.id} by $reviewerName ($note)",
                            "verifiedBySupervisor" to true,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                } else {
                    attRef.set(
                        mapOf(
                            "companyId" to company.id,
                            "employeeUid" to request.employeeUid,
                            "employeeCode" to request.employeeCode,
                            "employeeName" to request.employeeName,
                            "branchId" to request.branchId,
                            "branchName" to request.branchName,
                            "shiftName" to "General Shift",
                            "dateIso" to request.targetDateIso,
                            "status" to AttendanceStatus.CORRECTED.name,
                            "checkInIso" to "09:00:00",
                            "checkOutIso" to "18:00:00",
                            "checkInLat" to 0.0,
                            "checkInLng" to 0.0,
                            "checkInDistanceMeters" to 0.0,
                            "checkInAccuracyMeters" to 0.0,
                            "checkInMockDetected" to false,
                            "checkInSelfieThumb" to "CORRECTED",
                            "workedMinutes" to mins,
                            "overtimeMinutes" to 0L,
                            "auditTrail" to "Manual Audited Attendance by $reviewerName: ${request.reason}",
                            "verifiedBySupervisor" to true,
                            "managerUids" to company.managerUids,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }

            db.collection("audit_logs").document("aud_${UUID.randomUUID().toString().take(8)}").set(
                mapOf(
                    "companyId" to company.id,
                    "actorUid" to uid,
                    "actorName" to reviewerName.take(120),
                    "actorRole" to reviewerRole.name,
                    "action" to "REQUEST_$nextStatus",
                    "details" to "${request.requestType} for ${request.employeeName} (${request.targetDateIso}) -> $nextStatus",
                    "managerUids" to company.managerUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun verifyAttendanceLog(
        company: Company,
        record: AttendanceRecord,
        verifierName: String,
    ): Result<Unit> {
        val path = "companies/${company.id}/attendance/${record.id}"
        return try {
            requireUserId()
            db.collection("companies").document(company.id)
                .collection("attendance").document(record.id)
                .update(
                    mapOf(
                        "verifiedBySupervisor" to true,
                        "auditTrail" to "${record.auditTrail} | Verified by $verifierName",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveBranch(
        company: Company,
        branchId: String?,
        name: String,
        address: String,
        latitude: Double,
        longitude: Double,
        radiusMeters: Long,
        strictGeofence: Boolean,
        requireLiveSelfie: Boolean,
    ): Result<Unit> {
        val id = branchId ?: "br_${UUID.randomUUID().toString().take(8)}"
        val path = "companies/${company.id}/branches/$id"
        return try {
            requireUserId()
            val ref = db.collection("companies").document(company.id).collection("branches").document(id)
            if (branchId == null) {
                ref.set(
                    mapOf(
                        "companyId" to company.id,
                        "name" to name.trim().take(120),
                        "address" to address.trim().take(250),
                        "latitude" to latitude,
                        "longitude" to longitude,
                        "geofenceRadiusMeters" to radiusMeters.coerceIn(50L, 5000L),
                        "requireLiveSelfie" to requireLiveSelfie,
                        "strictGeofence" to strictGeofence,
                        "managerUids" to company.managerUids,
                        "memberUids" to company.memberUids,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to name.trim().take(120),
                        "address" to address.trim().take(250),
                        "latitude" to latitude,
                        "longitude" to longitude,
                        "geofenceRadiusMeters" to radiusMeters.coerceIn(50L, 5000L),
                        "requireLiveSelfie" to requireLiveSelfie,
                        "strictGeofence" to strictGeofence,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createShift(
        company: Company,
        name: String,
        shiftType: String,
        startTime: String,
        endTime: String,
        overnight: Boolean,
        breakMinutes: Long,
        gracePeriodMinutes: Long,
    ): Result<Unit> {
        val id = "sh_${UUID.randomUUID().toString().take(8)}"
        val path = "companies/${company.id}/shifts/$id"
        return try {
            requireUserId()
            db.collection("companies").document(company.id).collection("shifts").document(id).set(
                mapOf(
                    "companyId" to company.id,
                    "name" to name.trim().take(100),
                    "shiftType" to shiftType,
                    "startTime" to startTime,
                    "endTime" to endTime,
                    "overnight" to overnight,
                    "breakMinutes" to breakMinutes.coerceIn(0L, 240L),
                    "gracePeriodMinutes" to gracePeriodMinutes.coerceIn(0L, 120L),
                    "weeklyOffDays" to listOf("SUN"),
                    "overtimeAfterMinutes" to 510L,
                    "managerUids" to company.managerUids,
                    "memberUids" to company.memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addHoliday(company: Company, title: String, dateIso: String, holidayType: String): Result<Unit> {
        val id = "hol_${UUID.randomUUID().toString().take(8)}"
        val path = "companies/${company.id}/holidays/$id"
        return try {
            requireUserId()
            db.collection("companies").document(company.id).collection("holidays").document(id).set(
                mapOf(
                    "companyId" to company.id,
                    "title" to title.trim().take(120),
                    "dateIso" to dateIso.trim(),
                    "holidayType" to holidayType,
                    "paidHoliday" to true,
                    "managerUids" to company.managerUids,
                    "memberUids" to company.memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun onboardOrUpdateEmployee(
        company: Company,
        currentStaffCount: Int = 0,
        existingId: String?,
        fullName: String,
        email: String,
        phone: String,
        department: String,
        team: String,
        designation: String,
        role: UserRole,
        branch: Branch,
        shiftName: String,
        monthlySalary: Double,
        pfApplicable: Boolean,
        esiApplicable: Boolean,
        actorName: String = "HR Admin",
        issuePersonalInvite: Boolean = true,
    ): Result<String?> {
        val docId = existingId ?: "emp_${UUID.randomUUID().toString().take(8)}"
        val path = "companies/${company.id}/employees/$docId"
        return try {
            val uid = requireUserId()
            if (existingId == null && currentStaffCount >= company.employeeCountCap) {
                return Result.failure(
                    IllegalStateException(
                        "Plan seat cap reached (${company.employeeCountCap} staff on ${company.subscriptionPlan}). Upgrade plan in Owner Billing."
                    )
                )
            }
            val cleanEmail = email.trim().lowercase().take(160)
            val inviteToken = if (existingId == null && issuePersonalInvite) {
                "INV-${UUID.randomUUID().toString().take(6).uppercase()}"
            } else null

            val ref = db.collection("companies").document(company.id).collection("employees").document(docId)
            if (existingId == null) {
                val payload = mutableMapOf<String, Any>(
                    "companyId" to company.id,
                    "employeeUid" to "pending_${UUID.randomUUID().toString().take(8)}",
                    "employeeCode" to "EMP-${(100..999).random()}",
                    "fullName" to fullName.trim().take(120),
                    "email" to cleanEmail,
                    "phone" to phone.trim().take(40),
                    "department" to department.trim().take(80),
                    "team" to team.trim().take(80),
                    "designation" to designation.trim().take(80),
                    "role" to role.name,
                    "branchId" to branch.id,
                    "branchName" to branch.name,
                    "shiftId" to "default",
                    "shiftName" to shiftName,
                    "monthlySalary" to monthlySalary.coerceAtLeast(0.0),
                    "basicPercent" to 50.0,
                    "hraPercent" to 20.0,
                    "allowances" to 3000.0,
                    "pfApplicable" to pfApplicable,
                    "esiApplicable" to esiApplicable,
                    "professionalTax" to 200.0,
                    "tdsMonthly" to 0.0,
                    "paidLeaveBalance" to 12.0,
                    "compOffBalance" to 0.0,
                    "employmentStatus" to "ACTIVE",
                    "managerUids" to company.managerUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (inviteToken != null) payload["inviteToken"] = inviteToken
                ref.set(payload).await()

                if (inviteToken != null && role != UserRole.OWNER && role != UserRole.UNASSIGNED) {
                    val expiresAt = System.currentTimeMillis() + 7L * 86_400_000L
                    db.collection("employee_invites").document(inviteToken).set(
                        mapOf(
                            "inviteToken" to inviteToken,
                            "companyId" to company.id,
                            "companyName" to company.companyName,
                            "employeeDocId" to docId,
                            "invitedEmail" to cleanEmail,
                            "fullName" to fullName.trim().take(120),
                            "role" to role.name,
                            "branchId" to branch.id,
                            "branchName" to branch.name,
                            "shiftName" to shiftName,
                            "department" to department.trim().take(80),
                            "designation" to designation.trim().take(80),
                            "status" to "PENDING",
                            "invitedByUid" to uid,
                            "invitedByName" to actorName.take(120),
                            "expiresAtEpochMs" to expiresAt,
                            "managerUids" to company.managerUids,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            } else {
                ref.update(
                    mapOf(
                        "fullName" to fullName.trim().take(120),
                        "phone" to phone.trim().take(40),
                        "department" to department.trim().take(80),
                        "team" to team.trim().take(80),
                        "designation" to designation.trim().take(80),
                        "role" to role.name,
                        "branchId" to branch.id,
                        "branchName" to branch.name,
                        "shiftName" to shiftName,
                        "monthlySalary" to monthlySalary.coerceAtLeast(0.0),
                        "pfApplicable" to pfApplicable,
                        "esiApplicable" to esiApplicable,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(inviteToken)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createInviteForExistingEmployee(
        company: Company,
        emp: EmployeeRecord,
        actorName: String,
    ): Result<String> {
        val token = "INV-${UUID.randomUUID().toString().take(6).uppercase()}"
        var path = "employee_invites/$token"
        return try {
            val uid = requireUserId()
            val roleName = if (emp.role in listOf("SUPERVISOR", "HR", "EMPLOYEE")) emp.role else "EMPLOYEE"
            val expiresAt = System.currentTimeMillis() + 7L * 86_400_000L
            db.collection("employee_invites").document(token).set(
                mapOf(
                    "inviteToken" to token,
                    "companyId" to company.id,
                    "companyName" to company.companyName,
                    "employeeDocId" to emp.id,
                    "invitedEmail" to emp.email.trim().lowercase(),
                    "fullName" to emp.fullName.take(120),
                    "role" to roleName,
                    "branchId" to emp.branchId,
                    "branchName" to emp.branchName,
                    "shiftName" to emp.shiftName,
                    "department" to emp.department,
                    "designation" to emp.designation,
                    "status" to "PENDING",
                    "invitedByUid" to uid,
                    "invitedByName" to actorName.take(120),
                    "expiresAtEpochMs" to expiresAt,
                    "managerUids" to company.managerUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            path = "companies/${company.id}/employees/${emp.id}"
            db.collection("companies").document(company.id).collection("employees").document(emp.id).update(
                mapOf(
                    "inviteToken" to token,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeEmployeeInvite(inviteToken: String): Result<Unit> {
        val path = "employee_invites/$inviteToken"
        return try {
            requireUserId()
            db.collection("employee_invites").document(inviteToken).update(
                mapOf(
                    "status" to "REVOKED",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncManagerPermissions(company: Company, employees: List<EmployeeRecord>): Result<Int> {
        var path = "companies/${company.id}"
        return try {
            requireUserId()
            val promotedUids = employees
                .filter { !it.employeeUid.startsWith("pending_") && it.role in listOf("OWNER", "HR", "SUPERVISOR") }
                .map { it.employeeUid }
                .plus(company.ownerUid)
                .distinct()
            db.collection("companies").document(company.id).update(
                mapOf(
                    "managerUids" to promotedUids,
                    "onboardingCompleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(promotedUids.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun runMonthlyPayroll(
        company: Company,
        employees: List<EmployeeRecord>,
        attendance: List<AttendanceRecord>,
        requests: List<WorkRequest>,
        authorizeLock: Boolean,
        actorName: String,
    ): Result<Int> {
        val monthKey = GeofenceUtils.currentMonthKey()
        val monthLabel = GeofenceUtils.currentMonthLabel()
        var path = "companies/${company.id}/payslips"
        return try {
            requireUserId()
            var processed = 0
            for (emp in employees.filter { it.employmentStatus == "ACTIVE" }) {
                val slip = PayrollEngine.calculatePayslip(
                    company = company,
                    employee = emp,
                    monthKey = monthKey,
                    monthLabel = monthLabel,
                    attendance = attendance,
                    approvedRequests = requests,
                )
                val status = if (authorizeLock) PayrollLockStatus.LOCKED_AUTHORIZED.name else PayrollLockStatus.HR_VERIFIED.name
                val docId = "${emp.id}_$monthKey"
                val ref = db.collection("companies").document(company.id).collection("payslips").document(docId)
                path = ref.path
                val existing = ref.get().await()
                val dataMap = mapOf(
                    "companyId" to company.id,
                    "employeeUid" to emp.employeeUid,
                    "employeeCode" to emp.employeeCode,
                    "employeeName" to emp.fullName,
                    "department" to emp.department,
                    "designation" to emp.designation,
                    "monthKey" to monthKey,
                    "monthLabel" to monthLabel,
                    "payableDays" to slip.payableDays,
                    "presentDays" to slip.presentDays,
                    "absentDays" to slip.absentDays,
                    "paidLeaveDays" to slip.paidLeaveDays,
                    "unpaidLeaveDays" to slip.unpaidLeaveDays,
                    "overtimeHours" to slip.overtimeHours,
                    "basicSalary" to slip.basicSalary,
                    "hraAmount" to slip.hraAmount,
                    "allowancesAmount" to slip.allowancesAmount,
                    "overtimePay" to slip.overtimePay,
                    "incentiveBonus" to slip.incentiveBonus,
                    "grossSalary" to slip.grossSalary,
                    "pfDeduction" to slip.pfDeduction,
                    "esiDeduction" to slip.esiDeduction,
                    "professionalTax" to slip.professionalTax,
                    "tdsDeduction" to slip.tdsDeduction,
                    "advanceDeduction" to slip.advanceDeduction,
                    "latePenaltyDeduction" to slip.latePenaltyDeduction,
                    "netSalary" to slip.netSalary,
                    "payrollStatus" to status,
                    "authorizedBy" to if (authorizeLock) actorName else null,
                    "managerUids" to company.managerUids,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                if (existing.exists()) {
                    ref.update(dataMap - setOf("companyId", "employeeUid", "employeeCode", "employeeName", "department", "designation", "monthKey", "monthLabel", "managerUids")).await()
                } else {
                    ref.set(dataMap + ("createdAt" to FieldValue.serverTimestamp())).await()
                }
                processed++
            }
            Result.success(processed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCompanyPayrollPolicy(
        company: Company,
        divisor: Long,
        otMultiplier: Double,
        graceMins: Long,
    ): Result<Unit> {
        val path = "companies/${company.id}"
        return try {
            requireUserId()
            db.collection("companies").document(company.id).update(
                mapOf(
                    "payrollDivisor" to divisor,
                    "overtimeMultiplier" to otMultiplier.coerceIn(1.0, 3.0),
                    "lateGraceMinutes" to graceMins.coerceIn(0L, 120L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun postAnnouncement(company: Company, branchId: String, title: String, message: String, authorName: String, authorRole: String): Result<Unit> {
        val id = "ann_${UUID.randomUUID().toString().take(8)}"
        val path = "companies/${company.id}/announcements/$id"
        return try {
            val uid = requireUserId()
            db.collection("companies").document(company.id).collection("announcements").document(id).set(
                mapOf(
                    "companyId" to company.id,
                    "branchId" to branchId,
                    "title" to title.trim().take(120),
                    "message" to message.trim().take(600),
                    "authorUid" to uid,
                    "authorName" to authorName.take(120),
                    "authorRole" to authorRole.take(32),
                    "managerUids" to company.managerUids,
                    "memberUids" to company.memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(companyId: String, notificationId: String): Result<Unit> {
        val path = "companies/$companyId/notifications/$notificationId"
        return try {
            requireUserId()
            db.collection("companies").document(companyId).collection("notifications").document(notificationId)
                .update(mapOf("unread" to false, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitSupportTicket(
        company: Company,
        employeeName: String,
        category: String,
        subject: String,
        description: String,
    ): Result<Unit> {
        val id = "tkt_${UUID.randomUUID().toString().take(8)}"
        val path = "support_tickets/$id"
        return try {
            val uid = requireUserId()
            db.collection("support_tickets").document(id).set(
                mapOf(
                    "companyId" to company.id,
                    "companyName" to company.companyName,
                    "employeeUid" to uid,
                    "employeeName" to employeeName.take(120),
                    "category" to category,
                    "subject" to subject.trim().take(140),
                    "description" to description.trim().take(800),
                    "priority" to "MEDIUM",
                    "status" to "OPEN",
                    "managerUids" to company.managerUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun resolveSupportTicket(ticketId: String, status: String, reply: String): Result<Unit> {
        val path = "support_tickets/$ticketId"
        return try {
            requireUserId()
            db.collection("support_tickets").document(ticketId).update(
                mapOf(
                    "status" to status,
                    "adminReply" to reply.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun seedOrUpdateSaasPlan(
        planId: String,
        planName: String,
        maxEmployees: Long,
        monthlyPriceInr: Double,
        featuresSummary: String,
        actorName: String,
    ): Result<Unit> {
        val path = "saas_plans/$planId"
        return try {
            requireUserId()
            val ref = db.collection("saas_plans").document(planId)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "planName" to planName.take(80),
                        "maxEmployees" to maxEmployees,
                        "monthlyPriceInr" to monthlyPriceInr,
                        "featuresSummary" to featuresSummary.take(400),
                        "active" to true,
                        "updatedBy" to actorName.take(120),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "planName" to planName.take(80),
                        "maxEmployees" to maxEmployees,
                        "monthlyPriceInr" to monthlyPriceInr,
                        "featuresSummary" to featuresSummary.take(400),
                        "active" to true,
                        "updatedBy" to actorName.take(120),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun seedStandardSaasPlans(actorName: String): Result<Unit> {
        val presets = listOf(
            Triple("STARTER_250", "Starter 250", Triple(250L, 2999.0, "Up to 250 staff, Multi-Branch GPS Geofence, Live Selfie & Indian Payroll")),
            Triple("GROWTH_2500", "Growth 2,500", Triple(2500L, 14999.0, "Up to 2,500 staff, Multi-Tier Approvals, DreAI Analytics & Priority SLA")),
            Triple("ENTERPRISE_25K", "Enterprise 25K+", Triple(25000L, 49999.0, "25,000+ Enterprise Scale, Custom Branches/Shifts, Dedicated Account Manager")),
        )
        var path = "saas_plans"
        return try {
            requireUserId()
            for ((planId, planName, spec) in presets) {
                path = "saas_plans/$planId"
                val ref = db.collection("saas_plans").document(planId)
                val snap = ref.get().await()
                val base = mapOf(
                    "planName" to planName,
                    "maxEmployees" to spec.first,
                    "monthlyPriceInr" to spec.second,
                    "featuresSummary" to spec.third,
                    "active" to true,
                    "updatedBy" to actorName.take(120),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (snap.exists()) ref.update(base).await()
                else ref.set(base + ("createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun upgradeCompanyPlan(
        company: Company,
        plan: SaasPlan,
        billingCycle: String = "MONTHLY",
        paymentMethod: String = "UPI",
        transactionRef: String = "",
        gstin: String = "",
    ): Result<Unit> {
        val ledgerId = "inv_${UUID.randomUUID().toString().take(8)}"
        var path = "companies/${company.id}"
        return try {
            val uid = requireUserId()
            val annual = billingCycle.equals("ANNUAL", ignoreCase = true)
            val subtotal = if (annual) (plan.monthlyPriceInr * 12 * 0.85).roundToLong().toDouble() else plan.monthlyPriceInr
            val gst = (subtotal * 0.18).roundToLong().toDouble()
            val total = subtotal + gst
            val daysAhead = if (annual) 365L else 30L
            val nextDateIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis() + daysAhead * 86_400_000L))
            val paymentStatus = if (paymentMethod == "NEFT_PO") "PENDING_VERIFICATION" else "PAID"
            val txRef = transactionRef.trim().ifBlank { "TXN-${UUID.randomUUID().toString().take(8).uppercase()}" }

            db.collection("companies").document(company.id).update(
                mapOf(
                    "subscriptionPlan" to plan.planName,
                    "employeeCountCap" to plan.maxEmployees,
                    "subscriptionStatus" to "ACTIVE",
                    "billingCycle" to if (annual) "ANNUAL" else "MONTHLY",
                    "gstin" to gstin.trim().uppercase().take(24),
                    "nextBillingDateIso" to nextDateIso,
                    "onboardingCompleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            path = "platform_ledger/$ledgerId"
            db.collection("platform_ledger").document(ledgerId).set(
                mapOf(
                    "companyId" to company.id,
                    "companyName" to company.companyName,
                    "ownerUid" to uid,
                    "planName" to plan.planName,
                    "subtotalInr" to subtotal,
                    "gstAmountInr" to gst,
                    "amountInr" to total,
                    "invoiceNumber" to "DRW-INV-${(10000..99999).random()}",
                    "billingCycle" to if (annual) "ANNUAL" else "MONTHLY",
                    "paymentMethod" to paymentMethod.take(32),
                    "transactionRef" to txRef.take(80),
                    "gstin" to gstin.trim().uppercase().take(24),
                    "paymentStatus" to paymentStatus,
                    "billingMonth" to GeofenceUtils.currentMonthLabel(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            ProductionMonitor.recordOperationalEvent(
                company.id,
                "SUBSCRIPTION_CHECKOUT",
                "Plan ${plan.planName} ($billingCycle via $paymentMethod, ₹${total.toLong()}, $paymentStatus)",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun verifyLedgerPayment(ledgerId: String, status: String): Result<Unit> {
        val path = "platform_ledger/$ledgerId"
        return try {
            requireUserId()
            db.collection("platform_ledger").document(ledgerId).update(
                mapOf(
                    "paymentStatus" to status,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setCompanySubscriptionStatus(companyId: String, status: String): Result<Unit> {
        val path = "companies/$companyId"
        return try {
            requireUserId()
            db.collection("companies").document(companyId).update(
                mapOf(
                    "subscriptionStatus" to status,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
