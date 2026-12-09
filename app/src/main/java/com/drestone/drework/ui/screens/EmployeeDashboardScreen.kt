package com.drestone.drework.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.drestone.drework.data.Branch
import com.drestone.drework.data.Company
import com.drestone.drework.data.EmployeeRecord
import com.drestone.drework.data.WorkRequestType
import com.drestone.drework.ui.components.DreWorkCard
import com.drestone.drework.ui.components.DreWorkHeroBanner
import com.drestone.drework.ui.components.EmptyPlaceholderCard
import com.drestone.drework.ui.components.KpiTile
import com.drestone.drework.ui.components.SectionHeading
import com.drestone.drework.ui.components.SelfieThumbImage
import com.drestone.drework.ui.components.StatusPill
import com.drestone.drework.ui.components.SupportTicketCard
import com.drestone.drework.ui.theme.DreAmber
import com.drestone.drework.ui.theme.DreCyan
import com.drestone.drework.ui.theme.DreElectricBlue
import com.drestone.drework.ui.theme.DreEmerald
import com.drestone.drework.ui.theme.DreTextMuted
import com.drestone.drework.util.ExportUtils
import com.drestone.drework.util.GeofenceUtils
import com.drestone.drework.util.LocalDreStrings
import com.drestone.drework.viewmodel.DreWorkWorkspaceState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmployeeDashboardScreen(
    state: DreWorkWorkspaceState,
    isBusy: Boolean,
    currentUid: String,
    onCheckIn: (
        branch: Branch,
        lat: Double,
        lng: Double,
        accuracy: Double,
        mock: Boolean,
        selfieThumb: String,
    ) -> Unit,
    onCheckOut: (
        todayRecordId: String,
        branch: Branch,
        lat: Double,
        lng: Double,
        mock: Boolean,
        selfieThumb: String,
    ) -> Unit,
    onSubmitRequest: (
        type: WorkRequestType,
        targetDate: String,
        leaveType: String?,
        minutes: Long,
        reason: String,
        failureContext: String?,
    ) -> Unit,
    onSubmitTicket: (category: String, subject: String, description: String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalDreStrings.current
    val company: Company = state.activeCompany ?: return
    val employee: EmployeeRecord = state.currentEmployee ?: EmployeeRecord(
        employeeUid = currentUid,
        employeeCode = "EMP-SELF",
        fullName = state.account?.displayName ?: "Employee",
        branchId = state.branches.firstOrNull()?.id ?: "",
        branchName = state.branches.firstOrNull()?.name ?: "Head Office",
    )
    val assignedBranch = state.branches.firstOrNull { it.id == employee.branchId } ?: state.branches.firstOrNull()

    val todayIso = remember { GeofenceUtils.todayDateIso() }
    val myAttendance = remember(state.attendance, currentUid) {
        state.attendance.filter { it.employeeUid == currentUid }
    }
    val todayRecord = remember(myAttendance, todayIso) {
        myAttendance.firstOrNull { it.dateIso == todayIso }
    }
    val myRequests = remember(state.requests, currentUid) {
        state.requests.filter { it.employeeUid == currentUid }
    }
    val myPayslips = remember(state.payslips, currentUid) {
        state.payslips.filter { it.employeeUid == currentUid }
    }
    val myTickets = remember(state.supportTickets, currentUid) {
        state.supportTickets.filter { it.employeeUid == currentUid }
    }

    var showAttendanceModal by remember { mutableStateOf(false) }
    var activeRequestDialog by remember { mutableStateOf<WorkRequestType?>(null) }
    var showSupportDialog by remember { mutableStateOf(false) }

    if (showAttendanceModal && assignedBranch != null) {
        val isCheckOut = todayRecord != null && todayRecord.checkOutIso.isNullOrBlank()
        LiveAttendanceDialog(
            isCheckOut = isCheckOut,
            branch = assignedBranch,
            isSubmitting = isBusy,
            onDismiss = { showAttendanceModal = false },
            onCapturedAndVerified = { lat, lng, acc, mock, thumb ->
                if (isCheckOut && todayRecord != null) {
                    onCheckOut(todayRecord.id, assignedBranch, lat, lng, mock, thumb)
                } else {
                    onCheckIn(assignedBranch, lat, lng, acc, mock, thumb)
                }
                showAttendanceModal = false
            },
            onSubmitCorrectionFallback = { reason, ctx ->
                onSubmitRequest(WorkRequestType.CORRECTION, todayIso, null, 480L, reason, ctx)
                showAttendanceModal = false
            },
        )
    }

    activeRequestDialog?.let { reqType ->
        WorkRequestDialog(
            type = reqType,
            defaultDateIso = todayIso,
            onDismiss = { activeRequestDialog = null },
            onSubmit = { date, leaveType, mins, reason ->
                onSubmitRequest(reqType, date, leaveType, mins, reason, null)
                activeRequestDialog = null
            },
        )
    }

    if (showSupportDialog) {
        SupportTicketDialog(
            onDismiss = { showSupportDialog = false },
            onSubmit = { cat, subj, desc ->
                onSubmitTicket(cat, subj, desc)
                showSupportDialog = false
            },
        )
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        item {
            DreWorkHeroBanner(
                badge = "${employee.employeeCode} • ${employee.department} • ${employee.shiftName}",
                title = "Hello, ${employee.fullName}",
                subtitle = "${company.companyName} • Branch: ${assignedBranch?.name ?: employee.branchName}",
            ) {
                Spacer(modifier = Modifier.height(14.dp))
                when {
                    assignedBranch == null -> {
                        Text(
                            text = "No branch geofence assigned yet. Contact HR.",
                            color = DreCyan,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    todayRecord == null -> {
                        Button(
                            onClick = { showAttendanceModal = true },
                            colors = ButtonDefaults.buttonColors(containerColor = DreEmerald),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("employee_checkin_button"),
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.checkInCta)
                        }
                    }
                    todayRecord.checkOutIso.isNullOrBlank() -> {
                        Text(
                            text = "Checked in at ${todayRecord.checkInIso} (${todayRecord.checkInDistanceMeters.toInt()}m from ${todayRecord.branchName})",
                            color = DreCyan,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { showAttendanceModal = true },
                            colors = ButtonDefaults.buttonColors(containerColor = DreAmber),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("employee_checkout_button"),
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.checkOutCta)
                        }
                    }
                    else -> {
                        Text(
                            text = "Shift Completed • In ${todayRecord.checkInIso} • Out ${todayRecord.checkOutIso} (${todayRecord.workedMinutes / 60}h ${todayRecord.workedMinutes % 60}m)",
                            color = DreCyan,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiTile(
                    label = strings.presentDays,
                    value = myAttendance.size.toString(),
                    accent = DreElectricBlue,
                    icon = Icons.Default.History,
                    modifier = Modifier.weight(1f),
                )
                KpiTile(
                    label = strings.leaveBalance,
                    value = "${employee.paidLeaveBalance.toInt()}d / ${employee.compOffBalance.toInt()} CO",
                    accent = DreEmerald,
                    icon = Icons.Default.EventAvailable,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            SectionHeading(strings.selfService)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { activeRequestDialog = WorkRequestType.LEAVE },
                    modifier = Modifier.testTag("apply_leave_button"),
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.applyLeave)
                }
                OutlinedButton(
                    onClick = { activeRequestDialog = WorkRequestType.COMP_OFF },
                    modifier = Modifier.testTag("apply_compoff_button"),
                ) {
                    Icon(Icons.Default.EventAvailable, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.compOff)
                }
                OutlinedButton(
                    onClick = { activeRequestDialog = WorkRequestType.OVERTIME },
                    modifier = Modifier.testTag("apply_overtime_button"),
                ) {
                    Icon(Icons.Default.MoreTime, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.claimOt)
                }
                OutlinedButton(
                    onClick = { activeRequestDialog = WorkRequestType.CORRECTION },
                    modifier = Modifier.testTag("apply_correction_button"),
                ) {
                    Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.correction)
                }
                OutlinedButton(
                    onClick = { showSupportDialog = true },
                    modifier = Modifier.testTag("open_support_ticket_button"),
                ) {
                    Icon(Icons.Default.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.support)
                }
            }
        }

        item {
            SectionHeading(strings.myPayslips, trailing = "${myPayslips.size} generated")
        }
        if (myPayslips.isEmpty()) {
            item {
                EmptyPlaceholderCard(
                    title = "No Payslips Yet",
                    body = "Once HR/Owner calculates and authorizes monthly payroll, your downloadable PDF payslips appear here. Base Monthly CTC: ${GeofenceUtils.formatCurrencyInr(employee.monthlySalary)}",
                )
            }
        } else {
            items(myPayslips, key = { it.id }) { slip ->
                DreWorkCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(slip.monthLabel, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Net: ${GeofenceUtils.formatCurrencyInr(slip.netSalary)} • Gross: ${GeofenceUtils.formatCurrencyInr(slip.grossSalary)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = DreElectricBlue,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "Payable: ${slip.payableDays}d • OT: ${slip.overtimeHours}h • PF: ${GeofenceUtils.formatCurrencyInr(slip.pfDeduction)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = DreTextMuted,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            StatusPill(slip.payrollStatus)
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = {
                                    ExportUtils.sharePayslipPdf(context, company, slip)
                                        .onFailure { onShowMessage("PDF export failed: ${it.localizedMessage}") }
                                },
                                modifier = Modifier.testTag("download_payslip_${slip.id}"),
                            ) {
                                Icon(Icons.Default.Download, contentDescription = "Download Payslip PDF", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF")
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionHeading(strings.attendanceHistory, trailing = "${myAttendance.size} logs")
        }
        if (myAttendance.isEmpty()) {
            item {
                EmptyPlaceholderCard(
                    title = "No Attendance Recorded",
                    body = "Tap '${strings.checkInCta}' above while inside your office geofence.",
                )
            }
        } else {
            items(myAttendance.take(15), key = { it.id }) { log ->
                DreWorkCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SelfieThumbImage(
                            base64 = log.checkInSelfieThumb,
                            contentDescription = "Check-in selfie for ${log.dateIso}",
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(log.dateIso, style = MaterialTheme.typography.titleMedium)
                                StatusPill(log.status)
                            }
                            Text(
                                "In: ${log.checkInIso} • Out: ${log.checkOutIso ?: "Pending"}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                "${log.branchName} • ${log.checkInDistanceMeters.toInt()}m GPS • ${log.workedMinutes}m worked",
                                style = MaterialTheme.typography.bodyMedium,
                                color = DreTextMuted,
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionHeading(strings.myRequests, trailing = "${myRequests.size}")
        }
        if (myRequests.isNotEmpty()) {
            items(myRequests.take(10), key = { it.id }) { req ->
                DreWorkCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${req.requestType} • ${req.targetDateIso}", style = MaterialTheme.typography.titleMedium)
                            Text(req.reason, style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
                            if (!req.reviewerNote.isNullOrBlank()) {
                                Text("Note: ${req.reviewerNote}", style = MaterialTheme.typography.labelMedium, color = DreElectricBlue)
                            }
                        }
                        StatusPill(req.status)
                    }
                }
            }
        }

        if (myTickets.isNotEmpty()) {
            item {
                SectionHeading(strings.supportTicketsTitle, trailing = "${myTickets.size}")
            }
            items(myTickets, key = { it.id }) { ticket ->
                SupportTicketCard(ticket = ticket)
            }
        }

        item {
            SectionHeading(strings.holidaysAnnouncements)
        }
        items(state.holidays, key = { it.id }) { hol ->
            DreWorkCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(hol.title, style = MaterialTheme.typography.titleMedium)
                        Text("${hol.dateIso} • ${hol.holidayType}", style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
                    }
                    StatusPill(if (hol.paidHoliday) "PAID HOLIDAY" else "UNPAID")
                }
            }
        }
        items(state.announcements, key = { it.id }) { ann ->
            DreWorkCard {
                Text(ann.title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(ann.message, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                Text("${ann.authorName} (${ann.authorRole})", style = MaterialTheme.typography.labelMedium, color = DreTextMuted)
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun WorkRequestDialog(
    type: WorkRequestType,
    defaultDateIso: String,
    onDismiss: () -> Unit,
    onSubmit: (dateIso: String, leaveType: String?, minutes: Long, reason: String) -> Unit,
) {
    var dateIso by remember { mutableStateOf(defaultDateIso) }
    var leaveType by remember { mutableStateOf("PAID") }
    var minutesText by remember { mutableStateOf(if (type == WorkRequestType.OVERTIME) "120" else "480") }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(type.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = dateIso,
                    onValueChange = { dateIso = it },
                    label = { Text("Target Date (YYYY-MM-DD)") },
                    singleLine = true,
                )
                if (type == WorkRequestType.LEAVE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PAID", "SICK", "UNPAID").forEach { lt ->
                            FilterChip(
                                selected = leaveType == lt,
                                onClick = { leaveType = lt },
                                label = { Text(lt) },
                            )
                        }
                    }
                }
                if (type == WorkRequestType.OVERTIME || type == WorkRequestType.CORRECTION) {
                    OutlinedTextField(
                        value = minutesText,
                        onValueChange = { minutesText = it },
                        label = { Text(if (type == WorkRequestType.OVERTIME) "Overtime Minutes" else "Worked Minutes") },
                        singleLine = true,
                    )
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason *") },
                    modifier = Modifier.testTag("request_reason_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        dateIso,
                        if (type == WorkRequestType.LEAVE) leaveType else null,
                        minutesText.toLongOrNull() ?: 0L,
                        reason,
                    )
                },
                enabled = reason.trim().length >= 3,
                modifier = Modifier.testTag("submit_request_confirm"),
            ) {
                Text("Submit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun SupportTicketDialog(
    onDismiss: () -> Unit,
    onSubmit: (category: String, subject: String, description: String) -> Unit,
) {
    var category by remember { mutableStateOf("GPS_ISSUE") }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("DreWork Support Ticket") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("GPS_ISSUE", "PAYROLL", "GENERAL").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject *") },
                    modifier = Modifier.testTag("ticket_subject_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Details *") },
                    modifier = Modifier.testTag("ticket_desc_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(category, subject, description) },
                enabled = subject.trim().length >= 3 && description.trim().length >= 3,
                modifier = Modifier.testTag("ticket_submit_button"),
            ) {
                Text("Send Ticket")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
