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

class DreWorkRepository(private val db: FirebaseFirestore) {

    init {
        ProductionMonitor.attachFirestore(db)
    }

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

    fun observeUserAccount(uid: String): Flow<UserAccount?> = flow {
        require(uid.isNotBlank())
        val path = "user_accounts/$uid"
        emitAll(
            db.collection("user_accounts").document(uid)
                .snapshots()
                .map { it.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    fun observeUserCompanies(uid: String): Flow<List<Company>> = flow {
        require(uid.isNotBlank())
        val path = "companies"
        emitAll(
            db.collection("companies")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { it.toObjects(Company::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    fun observeBranches(companyId: String, uid: String): Flow<List<Branch>> = flow {
        require(companyId.isNotBlank() && uid.isNotBlank())
        val path = "companies/$companyId/branches"
        emitAll(
            db.collection("companies").document(companyId).collection("branches")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { it.toObjects(Branch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    fun observeShifts(companyId: String, uid: String): Flow<List<Shift>> = flow {
        require(companyId.isNotBlank() && uid.isNotBlank())
        val path = "companies/$companyId/shifts"
        emitAll(
            db.collection("companies").document(companyId).collection("shifts")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { it.toObjects(Shift::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    fun observeHolidays(companyId: String, uid: String): Flow<List<Holiday>> = flow {
        require(companyId.isNotBlank() && uid.isNotBlank())
        val path = "companies/$companyId/holidays"
        emitAll(
            db.collection("companies").document(companyId).collection("holidays")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { it.toObjects(Holiday::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    fun observeEmployees(companyId: String, uid: String, isManager: Boolean): Flow<List<EmployeeRecord>> = flow {
        require(companyId.isNotBlank() && uid.isNotBlank())
        val path = "companies/$companyId/employees"
        val query = db.collection("companies").document(companyId).collection("employees").let {
            if (isManager) it.whereArrayContains("managerUids", uid) else it.whereEqualTo("employeeUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { it.toObjects(EmployeeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    fun observeAttendance(companyId: String, uid: String, isManager: Boolean): Flow<List<AttendanceRecord>> = flow {
        require(companyId.isNotBlank() && uid.isNotBlank())
        val path = "companies/$companyId/attendance"
        val query = db.collection("companies").document(companyId).collection("attendance").let {
            if (isManager) it.whereArrayContains("managerUids", uid) else it.whereEqualTo("employeeUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { it.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    fun observeRequests(companyId: String, uid: String, isManager: Boolean): Flow<List<WorkRequest>> = flow {
        require(companyId.isNotBlank() && uid.isNotBlank())
        val path = "companies/$companyId/requests"
        val query = db.collection("companies").document(companyId).collection("requests").let {
            if (isManager) it.whereArrayContains("managerUids", uid) else it.whereEqualTo("employeeUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { it.toObjects(WorkRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    fun observePayslips(companyId: String, uid: String, isManager: Boolean): Flow<List<Payslip>> = flow {
        require(companyId.isNotBlank() && uid.isNotBlank())
        val path = "companies/$companyId/payslips"
        val query = db.collection("companies").document(companyId).collection("payslips").let {
            if (isManager) it.whereArrayContains("managerUids", uid) else it.whereEqualTo("employeeUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { it.toObjects(Payslip::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    fun observeAnnouncements(companyId: String, uid: String): Flow<List<Announcement>> = flow {
        require(companyId.isNotBlank() && uid.isNotBlank())
        val path = "companies/$companyId/announcements"
        emitAll(
            db.collection("companies").document(companyId).collection("announcements")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { it.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    fun observeNotifications(companyId: String, uid: String): Flow<List<NotificationItem>> = flow {
        require(companyId.isNotBlank() && uid.isNotBlank())
        val path = "companies/$companyId/notifications"
        emitAll(
            db.collection("companies").document(companyId).collection("notifications")
                .whereEqualTo("recipientUid", uid)
                .snapshots()
                .map { it.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    fun observePendingInvitesForEmail(email: String, uid: String): Flow<List<EmployeeInvite>> = flow {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "employee_invites"
        emitAll(
            db.collection("employee_invites")
                .whereEqualTo("invitedEmail", cleanEmail)
                .snapshots()
                .map { snap ->
                    snap.toObjects(EmployeeInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "PENDING" }
                }
                .catch(safeSnapshotError(path, uid))
        )
    }

    fun observeCompanyEmployeeInvites(uid: String): Flow<List<EmployeeInvite>> = flow {
        require(uid.isNotBlank())
        val path = "employee_invites"
        emitAll(
            db.collection("employee_invites")
                .whereArrayContains("managerUids", uid)
                .snapshots()
                .map { it.toObjects(EmployeeInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch(safeSnapshotError(path, uid))
        )
    }

    suspend fun ensureUserAccount(displayName: String, email: String, photoUrl: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "user_accounts/$uid"
        return try {
            val docRef = db.collection("user_accounts").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.ifBlank { "DreWork Member" }.take(120),
                    "email" to email.ifBlank { "member@drework.app" }.take(160),
                    "photoUrl" to photoUrl?.take(500),
                    "role" to "UNASSIGNED",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun registerCompanyWithBranch(
        companyName: String,
        businessType: String,
        address: String,
        companyEmail: String,
        phone: String,
        gstin: String = "",
        countryCode: String = "IN",
        currencyCode: String = "INR",
        branchName: String,
        branchLat: Double,
        branchLng: Double,
        geofenceRadiusMeters: Long,
        workHoursPerDay: Double,
        payrollDivisor: Long,
        overtimeMultiplier: Double,
        ownerMonthlySalary: Double,
    ): Result<String> {
        var path = "companies"
        return try {
            val uid = requireUserId()
            val user = auth.currentUser!!
            val companyId = "cmp_${UUID.randomUUID().toString().take(8)}"
            val branchId = "br_${UUID.randomUUID().toString().take(8)}"
            val shiftId = "sh_${UUID.randomUUID().toString().take(8)}"
            val holidayId = "hol_${UUID.randomUUID().toString().take(8)}"
            val inviteCode = "DRW-${(1000..9999).random()}"
            val trialEndsMs = System.currentTimeMillis() + 14L * 86_400_000L
            val nextBillIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(trialEndsMs))

            val companyRef = db.collection("companies").document(companyId)
            path = companyRef.path
            companyRef.set(
                mapOf(
                    "companyName" to companyName.trim().take(120),
                    "businessType" to businessType.trim().take(80),
                    "registeredAddress" to address.trim().take(250),
                    "companyEmail" to companyEmail.trim().take(160),
                    "phoneNumber" to phone.trim().take(40),
                    "ownerUid" to uid,
                    "ownerName" to (user.displayName ?: "Owner").take(120),
                    "employeeCountCap" to 250L,
                    "workingDays" to listOf("MON", "TUE", "WED", "THU", "FRI", "SAT"),
                    "workHoursPerDay" to workHoursPerDay.coerceIn(4.0, 16.0),
                    "payrollDivisor" to payrollDivisor,
                    "overtimeMultiplier" to overtimeMultiplier.coerceIn(1.0, 3.0),
                    "lateGraceMinutes" to 15L,
                    "latePenaltyRule" to "HALF_DAY_AFTER_3",
                    "earlyLeaveMinutes" to 15L,
                    "subscriptionPlan" to "TRIAL_14D",
                    "subscriptionStatus" to "TRIAL",
                    "inviteCode" to inviteCode,
                    "gstin" to gstin.trim().uppercase().take(24),
                    "countryCode" to countryCode.trim().uppercase().take(8),
                    "currencyCode" to currencyCode.trim().uppercase().take(8),
                    "billingCycle" to "TRIAL",
                    "trialEndsAtEpochMs" to trialEndsMs,
                    "nextBillingDateIso" to nextBillIso,
                    "onboardingCompleted" to false,
                    "managerUids" to listOf(uid),
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            val branchRef = companyRef.collection("branches").document(branchId)
            path = branchRef.path
            branchRef.set(
                mapOf(
                    "companyId" to companyId,
                    "name" to branchName.trim().take(120),
                    "address" to address.trim().take(250),
                    "latitude" to branchLat,
                    "longitude" to branchLng,
                    "geofenceRadiusMeters" to geofenceRadiusMeters.coerceIn(50L, 5000L),
                    "requireLiveSelfie" to true,
                    "strictGeofence" to true,
                    "managerUids" to listOf(uid),
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            companyRef.collection("shifts").document(shiftId).set(
                mapOf(
                    "companyId" to companyId,
                    "name" to "General Shift",
                    "shiftType" to "GENERAL",
                    "startTime" to "09:00",
                    "endTime" to "18:00",
                    "overnight" to false,
                    "breakMinutes" to 60L,
                    "gracePeriodMinutes" to 15L,
                    "weeklyOffDays" to listOf("SUN"),
                    "overtimeAfterMinutes" to (workHoursPerDay * 60).toLong(),
                    "managerUids" to listOf(uid),
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            companyRef.collection("holidays").document(holidayId).set(
                mapOf(
                    "companyId" to companyId,
                    "title" to "Republic Day",
                    "dateIso" to "2027-01-26",
                    "holidayType" to "PUBLIC",
                    "paidHoliday" to true,
                    "managerUids" to listOf(uid),
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            companyRef.collection("employees").document(uid).set(
                mapOf(
                    "companyId" to companyId,
                    "employeeUid" to uid,
                    "employeeCode" to "EMP-001",
                    "fullName" to (user.displayName ?: "Company Owner").take(120),
                    "email" to (user.email ?: "").take(160),
                    "phone" to phone.trim().take(40),
                    "department" to "Executive",
                    "team" to "Leadership",
                    "designation" to "Managing Director",
                    "role" to UserRole.OWNER.name,
                    "branchId" to branchId,
                    "branchName" to branchName.trim().take(120),
                    "shiftId" to shiftId,
                    "shiftName" to "General Shift",
                    "monthlySalary" to ownerMonthlySalary.coerceAtLeast(0.0),
                    "basicPercent" to 50.0,
                    "hraPercent" to 20.0,
                    "allowances" to 5000.0,
                    "pfApplicable" to true,
                    "esiApplicable" to false,
                    "professionalTax" to 200.0,
                    "tdsMonthly" to 0.0,
                    "paidLeaveBalance" to 18.0,
                    "compOffBalance" to 0.0,
                    "employmentStatus" to "ACTIVE",
                    "managerUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            db.collection("company_invites").document(inviteCode).set(
                mapOf(
                    "companyId" to companyId,
                    "companyName" to companyName.trim().take(120),
                    "ownerUid" to uid,
                    "defaultBranchId" to branchId,
                    "defaultBranchName" to branchName.trim().take(120),
                    "managerUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            db.collection("user_accounts").document(uid).update(
                mapOf(
                    "companyId" to companyId,
                    "employeeDocId" to uid,
                    "role" to UserRole.OWNER.name,
                    "branchId" to branchId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            db.collection("audit_logs").document("aud_${UUID.randomUUID().toString().take(8)}").set(
                mapOf(
                    "companyId" to companyId,
                    "actorUid" to uid,
                    "actorName" to (user.displayName ?: "Owner").take(120),
                    "actorRole" to UserRole.OWNER.name,
                    "action" to "COMPANY_REGISTERED",
                    "details" to "Registered $companyName ($businessType) with branch $branchName (${geofenceRadiusMeters}m geofence).",
                    "managerUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            Result.success(companyId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinCompanyByInviteCode(inviteCodeInput: String): Result<String> {
        val code = inviteCodeInput.trim().uppercase()
        var path = "employee_invites/$code"
        return try {
            val uid = requireUserId()
            val user = auth.currentUser!!
            require(code.length >= 4) { "Invalid invite code or personal token." }

            // Check Personal Employee Invite first (INV-XXXXXX)
            val personalSnap = db.collection("employee_invites").document(code).get().await()
            val personalInvite = personalSnap.toObject(EmployeeInvite::class.java)
            if (personalInvite != null) {
                return claimPersonalEmployeeInvite(personalInvite)
            }

            // Fallback to Company Invite Code (DRW-XXXX)
            path = "company_invites/$code"
            val inviteSnap = db.collection("company_invites").document(code).get().await()
            val invite = inviteSnap.toObject(CompanyInvite::class.java)
                ?: return Result.failure(IllegalArgumentException("No company or invitation found for $code."))

            val companyRef = db.collection("companies").document(invite.companyId)
            path = companyRef.path
            companyRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            companyRef.collection("branches").document(invite.defaultBranchId).update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            val empCode = "EMP-${(100..999).random()}"
            companyRef.collection("employees").document(uid).set(
                mapOf(
                    "companyId" to invite.companyId,
                    "employeeUid" to uid,
                    "employeeCode" to empCode,
                    "fullName" to (user.displayName ?: "Employee").take(120),
                    "email" to (user.email ?: "").take(160),
                    "phone" to "",
                    "department" to "Operations",
                    "team" to "General",
                    "designation" to "Team Member",
                    "role" to UserRole.EMPLOYEE.name,
                    "branchId" to invite.defaultBranchId,
                    "branchName" to invite.defaultBranchName,
                    "shiftId" to "default",
                    "shiftName" to "General Shift",
                    "monthlySalary" to 0.0,
                    "basicPercent" to 50.0,
                    "hraPercent" to 20.0,
                    "allowances" to 0.0,
                    "pfApplicable" to true,
                    "esiApplicable" to false,
                    "professionalTax" to 200.0,
                    "tdsMonthly" to 0.0,
                    "paidLeaveBalance" to 12.0,
                    "compOffBalance" to 0.0,
                    "employmentStatus" to "ACTIVE",
                    "managerUids" to invite.managerUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            db.collection("user_accounts").document(uid).update(
                mapOf(
                    "companyId" to invite.companyId,
                    "employeeDocId" to uid,
                    "role" to UserRole.EMPLOYEE.name,
                    "branchId" to invite.defaultBranchId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            ProductionMonitor.recordOperationalEvent(invite.companyId, "INVITE_CODE_JOINED", "Employee joined via company invite $code")
            Result.success(invite.companyId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun claimPersonalEmployeeInvite(invite: EmployeeInvite): Result<String> {
        var path = "employee_invites/${invite.inviteToken}"
        return try {
            val uid = requireUserId()
            val user = auth.currentUser!!
            require(invite.status == "PENDING") { "Invitation ${invite.inviteToken} is no longer pending (${invite.status})." }
            if (invite.expiresAtEpochMs > 0 && System.currentTimeMillis() > invite.expiresAtEpochMs) {
                return Result.failure(IllegalStateException("Invitation ${invite.inviteToken} has expired. Ask HR to resend."))
            }

            val companyRef = db.collection("companies").document(invite.companyId)
            path = companyRef.path
            companyRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            companyRef.collection("branches").document(invite.branchId).update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            val empRef = companyRef.collection("employees").document(invite.employeeDocId)
            path = empRef.path
            empRef.update(
                mapOf(
                    "employeeUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            path = "employee_invites/${invite.inviteToken}"
            db.collection("employee_invites").document(invite.inviteToken).update(
                mapOf(
                    "status" to "ACCEPTED",
                    "acceptedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            path = "user_accounts/$uid"
            db.collection("user_accounts").document(uid).update(
                mapOf(
                    "companyId" to invite.companyId,
                    "employeeDocId" to invite.employeeDocId,
                    "role" to invite.role,
                    "branchId" to invite.branchId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            db.collection("audit_logs").document("aud_${UUID.randomUUID().toString().take(8)}").set(
                mapOf(
                    "companyId" to invite.companyId,
                    "actorUid" to uid,
                    "actorName" to (user.displayName ?: invite.fullName).take(120),
                    "actorRole" to invite.role,
                    "action" to "EMPLOYEE_INVITE_CLAIMED",
                    "details" to "${invite.fullName} claimed personal invite ${invite.inviteToken} (${invite.role} at ${invite.branchName}).",
                    "managerUids" to invite.managerUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            ProductionMonitor.recordOperationalEvent(invite.companyId, "PERSONAL_INVITE_CLAIMED", "Claimed ${invite.inviteToken} as ${invite.role}")
            Result.success(invite.companyId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordCheckIn(
        company: Company,
        employee: EmployeeRecord,
        branch: Branch,
        lat: Double,
        lng: Double,
        accuracyMeters: Double,
        mockDetected: Boolean,
        selfieThumbBase64: String,
    ): Result<Unit> {
        val dateIso = GeofenceUtils.todayDateIso()
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required"))
        val attendanceId = "${uid}_$dateIso"
        val path = "companies/${company.id}/attendance/$attendanceId"
        return try {
            if (company.subscriptionStatus == "SUSPENDED") {
                return Result.failure(IllegalStateException("Company subscription is suspended. Contact your Owner or DreWork Billing."))
            }
            val distance = GeofenceUtils.haversineMeters(lat, lng, branch.latitude, branch.longitude)
            if (mockDetected) {
                ProductionMonitor.recordMockGpsAttempt(company.id)
                return Result.failure(IllegalStateException("Suspicious mock GPS detected. Check-in blocked."))
            }
            if (branch.strictGeofence && distance > branch.geofenceRadiusMeters) {
                ProductionMonitor.recordGeofenceBlock(company.id, distance, branch.geofenceRadiusMeters)
                return Result.failure(
                    IllegalStateException(
                        "Outside ${branch.name} geofence (${distance.toInt()}m away; max ${branch.geofenceRadiusMeters}m). Check-in blocked."
                    )
                )
            }
            if (selfieThumbBase64.length < 16) {
                return Result.failure(IllegalStateException("Live camera selfie is required for check-in."))
            }

            val docRef = db.collection("companies").document(company.id)
                .collection("attendance").document(attendanceId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                return Result.failure(IllegalStateException("Already checked in today ($dateIso). Duplicate check-in blocked."))
            }

            val nowIso = GeofenceUtils.nowTimeIso()
            val status = if (nowIso > "09:15:00") AttendanceStatus.LATE.name else AttendanceStatus.PRESENT.name
            docRef.set(
                mapOf(
                    "companyId" to company.id,
                    "employeeUid" to uid,
                    "employeeCode" to employee.employeeCode,
                    "employeeName" to employee.fullName,
                    "branchId" to branch.id,
                    "branchName" to branch.name,
                    "shiftName" to employee.shiftName,
                    "dateIso" to dateIso,
                    "status" to status,
                    "checkInIso" to nowIso,
                    "checkInLat" to lat,
                    "checkInLng" to lng,
                    "checkInDistanceMeters" to distance,
                    "checkInAccuracyMeters" to accuracyMeters,
                    "checkInMockDetected" to false,
                    "checkInSelfieThumb" to selfieThumbBase64,
                    "workedMinutes" to 0L,
                    "overtimeMinutes" to 0L,
                    "auditTrail" to "GPS Verified Check-In at $nowIso (${distance.toInt()}m from ${branch.name})",
                    "verifiedBySupervisor" to false,
                    "managerUids" to company.managerUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            notifyManagers(
                company = company,
                title = "Live Check-In: ${employee.fullName}",
                body = "${employee.fullName} checked in at ${branch.name} (${distance.toInt()}m).",
                category = "ATTENDANCE",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordCheckOut(
        company: Company,
        todayRecord: AttendanceRecord,
        branch: Branch,
        lat: Double,
        lng: Double,
        mockDetected: Boolean,
        selfieThumbBase64: String,
    ): Result<Unit> {
        val path = "companies/${company.id}/attendance/${todayRecord.id}"
        return try {
            val uid = requireUserId()
            check(todayRecord.employeeUid == uid) { "Cannot check out another employee." }
            if (!todayRecord.checkOutIso.isNullOrBlank()) {
                return Result.failure(IllegalStateException("Already checked out for ${todayRecord.dateIso}."))
            }
            if (mockDetected) {
                ProductionMonitor.recordMockGpsAttempt(company.id)
                return Result.failure(IllegalStateException("Suspicious mock GPS detected. Check-out blocked."))
            }
            val distance = GeofenceUtils.haversineMeters(lat, lng, branch.latitude, branch.longitude)
            if (branch.strictGeofence && distance > branch.geofenceRadiusMeters) {
                ProductionMonitor.recordGeofenceBlock(company.id, distance, branch.geofenceRadiusMeters)
                return Result.failure(
                    IllegalStateException(
                        "Outside ${branch.name} geofence (${distance.toInt()}m away; max ${branch.geofenceRadiusMeters}m). Check-out blocked."
                    )
                )
            }
            val nowIso = GeofenceUtils.nowTimeIso()
            val workedMins = estimateMinutesWorked(todayRecord.checkInIso, nowIso)
            val standardMins = (company.workHoursPerDay * 60).toLong()
            val otMins = (workedMins - standardMins).coerceAtLeast(0L)
            val updatedStatus = when {
                otMins >= 30L -> AttendanceStatus.OVERTIME.name
                workedMins in 1L..240L -> AttendanceStatus.HALF_DAY.name
                else -> todayRecord.status
            }

            db.collection("companies").document(company.id)
                .collection("attendance").document(todayRecord.id)
                .update(
                    mapOf(
                        "checkOutIso" to nowIso,
                        "checkOutLat" to lat,
                        "checkOutLng" to lng,
                        "checkOutDistanceMeters" to distance,
                        "checkOutSelfieThumb" to selfieThumbBase64,
                        "workedMinutes" to workedMins,
                        "overtimeMinutes" to otMins,
                        "status" to updatedStatus,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()

            notifyManagers(
                company = company,
                title = "Live Check-Out: ${todayRecord.employeeName}",
                body = "Checked out at $nowIso (${workedMins / 60}h ${workedMins % 60}m worked).",
                category = "ATTENDANCE",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun estimateMinutesWorked(inIso: String, outIso: String): Long {
        return try {
            val inParts = inIso.split(":").map { it.toInt() }
            val outParts = outIso.split(":").map { it.toInt() }
            val inM = inParts[0] * 60 + inParts[1]
            var outM = outParts[0] * 60 + outParts[1]
            if (outM < inM) outM += 24 * 60
            (outM - inM).toLong().coerceIn(1L, 1440L)
        } catch (_: Exception) {
            480L
        }
    }

    private suspend fun notifyManagers(
        company: Company,
        title: String,
        body: String,
        category: String,
    ) {
        company.managerUids.distinct().take(5).forEach { managerUid ->
            val nId = "ntf_${UUID.randomUUID().toString().take(8)}"
            db.collection("companies").document(company.id)
                .collection("notifications").document(nId)
                .set(
                    mapOf(
                        "companyId" to company.id,
                        "recipientUid" to managerUid,
                        "title" to title.take(140),
                        "body" to body.take(500),
                        "category" to category,
                        "unread" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
        }
    }
}
