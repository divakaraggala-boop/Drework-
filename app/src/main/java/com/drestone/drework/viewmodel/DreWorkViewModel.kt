package com.drestone.drework.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drestone.drework.data.Announcement
import com.drestone.drework.data.AttendanceRecord
import com.drestone.drework.data.AuditLog
import com.drestone.drework.data.Branch
import com.drestone.drework.data.Company
import com.drestone.drework.data.DreWorkRepository
import com.drestone.drework.data.DreWorkWorkflowRepository
import com.drestone.drework.data.EmployeeInvite
import com.drestone.drework.data.EmployeeRecord
import com.drestone.drework.data.Holiday
import com.drestone.drework.data.NotificationItem
import com.drestone.drework.data.Payslip
import com.drestone.drework.data.PlatformLedgerEntry
import com.drestone.drework.data.SaasPlan
import com.drestone.drework.data.Shift
import com.drestone.drework.data.SupportTicket
import com.drestone.drework.data.TelemetryEvent
import com.drestone.drework.data.UserAccount
import com.drestone.drework.data.UserRole
import com.drestone.drework.data.WorkRequest
import com.drestone.drework.data.WorkRequestType
import com.drestone.drework.security.ProductionMonitor
import com.drestone.drework.security.RuntimeHealthMetrics
import com.drestone.drework.util.GeofenceUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class WorkspaceMode(val label: String) {
    EMPLOYEE("Employee"),
    SUPERVISOR("Supervisor"),
    HR("HR Admin"),
    OWNER("Owner"),
    SUPER_ADMIN("Super Admin"),
}

data class DreWorkWorkspaceState(
    val loading: Boolean = true,
    val account: UserAccount? = null,
    val companies: List<Company> = emptyList(),
    val activeCompany: Company? = null,
    val branches: List<Branch> = emptyList(),
    val shifts: List<Shift> = emptyList(),
    val holidays: List<Holiday> = emptyList(),
    val employees: List<EmployeeRecord> = emptyList(),
    val currentEmployee: EmployeeRecord? = null,
    val attendance: List<AttendanceRecord> = emptyList(),
    val requests: List<WorkRequest> = emptyList(),
    val payslips: List<Payslip> = emptyList(),
    val announcements: List<Announcement> = emptyList(),
    val notifications: List<NotificationItem> = emptyList(),
    val supportTickets: List<SupportTicket> = emptyList(),
    val saasPlans: List<SaasPlan> = emptyList(),
    val platformLedger: List<PlatformLedgerEntry> = emptyList(),
    val auditLogs: List<AuditLog> = emptyList(),
    val superAdminCompanies: List<Company> = emptyList(),
    val pendingPersonalInvites: List<EmployeeInvite> = emptyList(),
    val companyEmployeeInvites: List<EmployeeInvite> = emptyList(),
    val telemetryEvents: List<TelemetryEvent> = emptyList(),
    val isSuperAdmin: Boolean = false,
    val error: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class DreWorkViewModel(
    private val repo: DreWorkRepository,
    private val workflowRepo: DreWorkWorkflowRepository,
    private val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String,
    private val userPhotoUrl: String?,
    private val isSuperAdminUser: Boolean,
) : ViewModel() {

    private val _selectedMode = MutableStateFlow(WorkspaceMode.EMPLOYEE)
    val selectedMode: StateFlow<WorkspaceMode> = _selectedMode.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _selectedCompanyId = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            repo.ensureUserAccount(userDisplayName, userEmail, userPhotoUrl)
        }
    }

    private fun <T> Flow<T>.unwrapFirestoreError(defaultValue: T, label: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w("DreWorkVM", "Error observing $label", rootError)
            _statusBanner.value = rootError.localizedMessage ?: "Failed to load $label"
            emit(defaultValue)
        }

    val runtimeMetrics: StateFlow<RuntimeHealthMetrics> = ProductionMonitor.metrics

    private val accountFlow: Flow<UserAccount?> =
        repo.observeUserAccount(currentUserId).unwrapFirestoreError(null, "account")

    private val companiesFlow: Flow<List<Company>> =
        repo.observeUserCompanies(currentUserId).unwrapFirestoreError(emptyList(), "companies")

    private val pendingPersonalInvitesFlow: Flow<List<EmployeeInvite>> =
        repo.observePendingInvitesForEmail(userEmail, currentUserId).unwrapFirestoreError(emptyList(), "pendingInvites")

    private val activeContextFlow: Flow<Triple<UserAccount?, List<Company>, Company?>> =
        combine(accountFlow, companiesFlow, _selectedCompanyId) { acc, companies, pickedId ->
            val targetId = pickedId ?: acc?.companyId
            val active = companies.firstOrNull { it.id == targetId } ?: companies.firstOrNull()
            Triple(acc, companies, active)
        }

    private val tenantDataFlow = combine(activeContextFlow, pendingPersonalInvitesFlow) { ctx, personalInvites ->
        ctx to personalInvites
    }.flatMapLatest { (ctx, personalInvites) ->
        val (acc, companies, active) = ctx
        if (active == null) {
            if (isSuperAdminUser) {
                combine(
                    workflowRepo.observeSaasPlans(currentUserId).unwrapFirestoreError(emptyList(), "plans"),
                    workflowRepo.observeSupportTickets(currentUserId, true, true).unwrapFirestoreError(emptyList(), "tickets"),
                    workflowRepo.observeAllCompaniesForSuperAdmin(currentUserId).unwrapFirestoreError(emptyList(), "allCompanies"),
                    workflowRepo.observePlatformLedger(currentUserId, true).unwrapFirestoreError(emptyList(), "ledger"),
                    workflowRepo.observeTelemetryEvents(currentUserId, true).unwrapFirestoreError(emptyList(), "telemetry"),
                ) { plans, tickets, allCompanies, ledger, telemetry ->
                    DreWorkWorkspaceState(
                        loading = false,
                        account = acc,
                        companies = companies,
                        activeCompany = null,
                        saasPlans = plans.sortedBy { it.monthlyPriceInr },
                        supportTickets = tickets,
                        superAdminCompanies = allCompanies,
                        platformLedger = ledger,
                        telemetryEvents = telemetry.sortedByDescending { it.createdAt?.seconds ?: 0L },
                        pendingPersonalInvites = personalInvites,
                        isSuperAdmin = true,
                    )
                }
            } else {
                flowOf(
                    DreWorkWorkspaceState(
                        loading = false,
                        account = acc,
                        companies = companies,
                        activeCompany = null,
                        pendingPersonalInvites = personalInvites,
                        isSuperAdmin = false,
                    )
                )
            }
        } else {
            val isManager = active.ownerUid == currentUserId || currentUserId in active.managerUids
            val coreFlow = combine(
                repo.observeBranches(active.id, currentUserId).unwrapFirestoreError(emptyList(), "branches"),
                repo.observeShifts(active.id, currentUserId).unwrapFirestoreError(emptyList(), "shifts"),
                repo.observeHolidays(active.id, currentUserId).unwrapFirestoreError(emptyList(), "holidays"),
                repo.observeEmployees(active.id, currentUserId, isManager).unwrapFirestoreError(emptyList(), "employees"),
                repo.observeAttendance(active.id, currentUserId, isManager).unwrapFirestoreError(emptyList(), "attendance"),
            ) { branches, shifts, holidays, employees, attendance ->
                arrayOf<Any?>(branches, shifts, holidays, employees, attendance)
            }

            val workflowFlow = combine(
                repo.observeRequests(active.id, currentUserId, isManager).unwrapFirestoreError(emptyList(), "requests"),
                repo.observePayslips(active.id, currentUserId, isManager).unwrapFirestoreError(emptyList(), "payslips"),
                repo.observeAnnouncements(active.id, currentUserId).unwrapFirestoreError(emptyList(), "announcements"),
                repo.observeNotifications(active.id, currentUserId).unwrapFirestoreError(emptyList(), "notifications"),
                workflowRepo.observeSupportTickets(currentUserId, isSuperAdminUser, isManager).unwrapFirestoreError(emptyList(), "tickets"),
            ) { reqs, slips, anns, notifs, tickets ->
                arrayOf<Any?>(reqs, slips, anns, notifs, tickets)
            }

            val adminFlow = combine(
                workflowRepo.observeSaasPlans(currentUserId).unwrapFirestoreError(emptyList(), "plans"),
                workflowRepo.observePlatformLedger(currentUserId, isSuperAdminUser).unwrapFirestoreError(emptyList(), "ledger"),
                workflowRepo.observeAuditLogs(currentUserId, isSuperAdminUser, isManager).unwrapFirestoreError(emptyList(), "audit"),
                if (isSuperAdminUser) {
                    workflowRepo.observeAllCompaniesForSuperAdmin(currentUserId).unwrapFirestoreError(emptyList(), "allCompanies")
                } else {
                    flowOf(emptyList())
                },
                if (isManager) {
                    repo.observeCompanyEmployeeInvites(currentUserId).unwrapFirestoreError(emptyList(), "companyInvites")
                } else {
                    flowOf(emptyList())
                },
            ) { plans, ledger, audits, allCompanies, companyInvites ->
                arrayOf<Any?>(plans, ledger, audits, allCompanies, companyInvites)
            }

            val telemetryFlow = workflowRepo.observeTelemetryEvents(currentUserId, isSuperAdminUser)
                .unwrapFirestoreError(emptyList(), "telemetry")

            combine(coreFlow, workflowFlow, adminFlow, telemetryFlow) { core, wf, adm, telemetry ->
                @Suppress("UNCHECKED_CAST")
                val branches = core[0] as List<Branch>
                @Suppress("UNCHECKED_CAST")
                val shifts = core[1] as List<Shift>
                @Suppress("UNCHECKED_CAST")
                val holidays = core[2] as List<Holiday>
                @Suppress("UNCHECKED_CAST")
                val employees = core[3] as List<EmployeeRecord>
                @Suppress("UNCHECKED_CAST")
                val attendance = core[4] as List<AttendanceRecord>
                @Suppress("UNCHECKED_CAST")
                val requests = wf[0] as List<WorkRequest>
                @Suppress("UNCHECKED_CAST")
                val payslips = wf[1] as List<Payslip>
                @Suppress("UNCHECKED_CAST")
                val announcements = wf[2] as List<Announcement>
                @Suppress("UNCHECKED_CAST")
                val notifications = wf[3] as List<NotificationItem>
                @Suppress("UNCHECKED_CAST")
                val tickets = wf[4] as List<SupportTicket>
                @Suppress("UNCHECKED_CAST")
                val plans = adm[0] as List<SaasPlan>
                @Suppress("UNCHECKED_CAST")
                val ledger = adm[1] as List<PlatformLedgerEntry>
                @Suppress("UNCHECKED_CAST")
                val audits = adm[2] as List<AuditLog>
                @Suppress("UNCHECKED_CAST")
                val allCompanies = adm[3] as List<Company>
                @Suppress("UNCHECKED_CAST")
                val companyInvites = (adm[4] as List<EmployeeInvite>).filter { it.companyId == active.id }

                val me = employees.firstOrNull { it.employeeUid == currentUserId }
                DreWorkWorkspaceState(
                    loading = false,
                    account = acc,
                    companies = companies,
                    activeCompany = active,
                    branches = branches,
                    shifts = shifts,
                    holidays = holidays,
                    employees = employees,
                    currentEmployee = me,
                    attendance = attendance.sortedByDescending { it.dateIso },
                    requests = requests.sortedByDescending { it.targetDateIso },
                    payslips = payslips.sortedByDescending { it.monthKey },
                    announcements = announcements,
                    notifications = notifications.sortedByDescending { it.createdAt?.seconds ?: 0L },
                    supportTickets = tickets,
                    saasPlans = plans.sortedBy { it.monthlyPriceInr },
                    platformLedger = ledger,
                    auditLogs = audits.sortedByDescending { it.createdAt?.seconds ?: 0L },
                    superAdminCompanies = allCompanies,
                    pendingPersonalInvites = personalInvites,
                    companyEmployeeInvites = companyInvites,
                    telemetryEvents = telemetry.sortedByDescending { it.createdAt?.seconds ?: 0L },
                    isSuperAdmin = isSuperAdminUser,
                )
            }
        }
    }

    val workspaceState: StateFlow<DreWorkWorkspaceState> = tenantDataFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = DreWorkWorkspaceState(loading = true, isSuperAdmin = isSuperAdminUser),
    )

    fun availableModes(state: DreWorkWorkspaceState): List<WorkspaceMode> {
        val role = UserRole.fromRaw(state.currentEmployee?.role ?: state.account?.role)
        val modes = mutableListOf(WorkspaceMode.EMPLOYEE)
        if (role == UserRole.SUPERVISOR || role == UserRole.HR || role == UserRole.OWNER) {
            modes.add(WorkspaceMode.SUPERVISOR)
        }
        if (role == UserRole.HR || role == UserRole.OWNER) {
            modes.add(WorkspaceMode.HR)
        }
        if (role == UserRole.OWNER) {
            modes.add(WorkspaceMode.OWNER)
        }
        if (state.isSuperAdmin) {
            modes.add(WorkspaceMode.SUPER_ADMIN)
        }
        return modes
    }

    fun selectMode(mode: WorkspaceMode) {
        _selectedMode.value = mode
    }

    fun selectCompany(companyId: String) {
        _selectedCompanyId.value = companyId
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showBanner(message: String) {
        _statusBanner.value = message
    }

    private fun launchMutation(successMessage: String? = null, block: suspend () -> Result<Any?>) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = block()
            _isBusy.value = false
            res.onSuccess {
                if (successMessage != null) _statusBanner.value = successMessage
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Action failed."
            }
        }
    }

    fun registerCompany(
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
    ) = launchMutation("Company registered with 14-day business trial & Head Office Geofence!") {
        repo.registerCompanyWithBranch(
            companyName, businessType, address, companyEmail, phone,
            gstin, countryCode, currencyCode,
            branchName, branchLat, branchLng, geofenceRadiusMeters,
            workHoursPerDay, payrollDivisor, overtimeMultiplier, ownerMonthlySalary,
        ).also { result ->
            result.onSuccess { newId ->
                _selectedCompanyId.value = newId
                _selectedMode.value = WorkspaceMode.OWNER
            }
        }
    }

    fun joinByInviteCode(code: String) = launchMutation("Joined workspace successfully!") {
        repo.joinCompanyByInviteCode(code).also { res ->
            res.onSuccess { id ->
                _selectedCompanyId.value = id
                _selectedMode.value = WorkspaceMode.EMPLOYEE
            }
        }
    }

    fun claimPersonalInvite(invite: EmployeeInvite) = launchMutation("Accepted ${invite.role} invitation to ${invite.companyName}!") {
        repo.claimPersonalEmployeeInvite(invite).also { res ->
            res.onSuccess { id ->
                _selectedCompanyId.value = id
                _selectedMode.value = when (UserRole.fromRaw(invite.role)) {
                    UserRole.SUPERVISOR -> WorkspaceMode.SUPERVISOR
                    UserRole.HR -> WorkspaceMode.HR
                    else -> WorkspaceMode.EMPLOYEE
                }
            }
        }
    }

    fun performCheckIn(
        company: Company,
        employee: EmployeeRecord,
        branch: Branch,
        lat: Double,
        lng: Double,
        accuracyMeters: Double,
        mockDetected: Boolean,
        selfieThumbBase64: String,
        onDone: (Result<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.recordCheckIn(company, employee, branch, lat, lng, accuracyMeters, mockDetected, selfieThumbBase64)
            _isBusy.value = false
            res.onSuccess { _statusBanner.value = "Verified GPS & Live Selfie Check-In recorded." }
                .onFailure { _statusBanner.value = it.localizedMessage }
            onDone(res)
        }
    }

    fun performCheckOut(
        company: Company,
        todayRecord: AttendanceRecord,
        branch: Branch,
        lat: Double,
        lng: Double,
        mockDetected: Boolean,
        selfieThumbBase64: String,
        onDone: (Result<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.recordCheckOut(company, todayRecord, branch, lat, lng, mockDetected, selfieThumbBase64)
            _isBusy.value = false
            res.onSuccess { _statusBanner.value = "Verified GPS & Live Selfie Check-Out recorded." }
                .onFailure { _statusBanner.value = it.localizedMessage }
            onDone(res)
        }
    }

    fun submitRequest(
        company: Company,
        employee: EmployeeRecord,
        requestType: WorkRequestType,
        targetDateIso: String = GeofenceUtils.todayDateIso(),
        endDateIso: String? = null,
        leaveType: String? = null,
        requestedMinutes: Long = 0L,
        reason: String,
        failureContext: String? = null,
    ) = launchMutation("${requestType.label} submitted for Supervisor review.") {
        workflowRepo.submitWorkRequest(
            company, employee, requestType, targetDateIso, endDateIso,
            leaveType, requestedMinutes, reason, failureContext,
        )
    }

    fun reviewRequest(
        company: Company,
        request: WorkRequest,
        reviewerName: String,
        reviewerRole: UserRole,
        approve: Boolean,
        note: String,
    ) = launchMutation(if (approve) "Request updated." else "Request declined.") {
        workflowRepo.reviewWorkRequest(company, request, reviewerName, reviewerRole, approve, note)
    }

    fun verifyAttendance(company: Company, record: AttendanceRecord, verifierName: String) =
        launchMutation("Selfie & GPS record verified.") {
            workflowRepo.verifyAttendanceLog(company, record, verifierName)
        }

    fun saveBranch(
        company: Company,
        branchId: String?,
        name: String,
        address: String,
        latitude: Double,
        longitude: Double,
        radiusMeters: Long,
        strictGeofence: Boolean,
    ) = launchMutation("Branch GPS geofence saved.") {
        workflowRepo.saveBranch(company, branchId, name, address, latitude, longitude, radiusMeters, strictGeofence, true)
    }

    fun createShift(
        company: Company,
        name: String,
        shiftType: String,
        startTime: String,
        endTime: String,
        overnight: Boolean,
        breakMinutes: Long,
        gracePeriodMinutes: Long,
    ) = launchMutation("Shift '$name' created.") {
        workflowRepo.createShift(company, name, shiftType, startTime, endTime, overnight, breakMinutes, gracePeriodMinutes)
    }

    fun addHoliday(company: Company, title: String, dateIso: String, holidayType: String) =
        launchMutation("Holiday added to calendar.") {
            workflowRepo.addHoliday(company, title, dateIso, holidayType)
        }

    fun saveEmployee(
        company: Company,
        currentStaffCount: Int,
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
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = workflowRepo.onboardOrUpdateEmployee(
                company = company,
                currentStaffCount = currentStaffCount,
                existingId = existingId,
                fullName = fullName,
                email = email,
                phone = phone,
                department = department,
                team = team,
                designation = designation,
                role = role,
                branch = branch,
                shiftName = shiftName,
                monthlySalary = monthlySalary,
                pfApplicable = pfApplicable,
                esiApplicable = esiApplicable,
                actorName = userDisplayName,
                issuePersonalInvite = true,
            )
            _isBusy.value = false
            res.onSuccess { token ->
                _statusBanner.value = if (token != null) {
                    "Staff profile saved & personal invite $token issued!"
                } else {
                    "Employee profile & salary structure saved."
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Action failed."
            }
        }
    }

    fun issueInviteForStaff(company: Company, emp: EmployeeRecord) =
        launchMutation("Personal invitation issued & ready to share.") {
            workflowRepo.createInviteForExistingEmployee(company, emp, userDisplayName)
        }

    fun revokeInvite(inviteToken: String) =
        launchMutation("Invitation $inviteToken revoked.") {
            workflowRepo.revokeEmployeeInvite(inviteToken)
        }

    fun syncCompanyManagers(company: Company, employees: List<EmployeeRecord>) =
        launchMutation("Manager permissions synchronized across active supervisors & HR.") {
            workflowRepo.syncManagerPermissions(company, employees)
        }

    fun runPayroll(
        company: Company,
        employees: List<EmployeeRecord>,
        attendance: List<AttendanceRecord>,
        requests: List<WorkRequest>,
        authorizeLock: Boolean,
        actorName: String,
    ) = launchMutation(if (authorizeLock) "Monthly payroll authorized & locked!" else "Payroll calculated & HR verified.") {
        workflowRepo.runMonthlyPayroll(company, employees, attendance, requests, authorizeLock, actorName)
    }

    fun updatePayrollPolicy(company: Company, divisor: Long, otMultiplier: Double, graceMins: Long) =
        launchMutation("Payroll & attendance policies updated.") {
            workflowRepo.updateCompanyPayrollPolicy(company, divisor, otMultiplier, graceMins)
        }

    fun postAnnouncement(company: Company, branchId: String, title: String, message: String, authorName: String, authorRole: String) =
        launchMutation("Announcement published.") {
            workflowRepo.postAnnouncement(company, branchId, title, message, authorName, authorRole)
        }

    fun markNotificationRead(companyId: String, notificationId: String) {
        viewModelScope.launch {
            workflowRepo.markNotificationRead(companyId, notificationId)
        }
    }

    fun submitTicket(company: Company, employeeName: String, category: String, subject: String, description: String) =
        launchMutation("Support ticket submitted.") {
            workflowRepo.submitSupportTicket(company, employeeName, category, subject, description)
        }

    fun resolveTicket(ticketId: String, status: String, reply: String) =
        launchMutation("Support ticket updated ($status).") {
            workflowRepo.resolveSupportTicket(ticketId, status, reply)
        }

    fun seedStandardPlans() =
        launchMutation("Standard DreWork SaaS plans published.") {
            workflowRepo.seedStandardSaasPlans(userDisplayName)
        }

    fun saveSaasPlan(planId: String, planName: String, maxEmployees: Long, monthlyPriceInr: Double, features: String, actorName: String) =
        launchMutation("SaaS pricing plan updated.") {
            workflowRepo.seedOrUpdateSaasPlan(planId, planName, maxEmployees, monthlyPriceInr, features, actorName)
        }

    fun checkoutPlan(
        company: Company,
        plan: SaasPlan,
        billingCycle: String,
        paymentMethod: String,
        transactionRef: String,
        gstin: String,
    ) = launchMutation("Plan updated to ${plan.planName} & GST tax invoice generated!") {
        workflowRepo.upgradeCompanyPlan(company, plan, billingCycle, paymentMethod, transactionRef, gstin)
    }

    fun verifyLedgerPayment(ledgerId: String, status: String) =
        launchMutation("Invoice payment marked $status.") {
            workflowRepo.verifyLedgerPayment(ledgerId, status)
        }

    fun toggleCompanyStatus(companyId: String, newStatus: String) =
        launchMutation("Company status set to $newStatus.") {
            workflowRepo.setCompanySubscriptionStatus(companyId, newStatus)
        }
}
