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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.drestone.drework.data.Branch
import com.drestone.drework.data.Company
import com.drestone.drework.data.EmployeeRecord
import com.drestone.drework.data.SupportTicket
import com.drestone.drework.data.UserRole
import com.drestone.drework.data.WorkRequest
import com.drestone.drework.data.WorkRequestStatus
import com.drestone.drework.ui.components.DreWorkCard
import com.drestone.drework.ui.components.DreWorkHeroBanner
import com.drestone.drework.ui.components.EmptyPlaceholderCard
import com.drestone.drework.ui.components.KpiTile
import com.drestone.drework.ui.components.SectionHeading
import com.drestone.drework.ui.components.SelfieThumbImage
import com.drestone.drework.ui.components.StatusPill
import com.drestone.drework.ui.components.SupportTicketCard
import com.drestone.drework.ui.theme.DreAmber
import com.drestone.drework.ui.theme.DreElectricBlue
import com.drestone.drework.ui.theme.DreEmerald
import com.drestone.drework.ui.theme.DreRose
import com.drestone.drework.ui.theme.DreTextMuted
import com.drestone.drework.util.ExportUtils
import com.drestone.drework.util.GeofenceUtils
import com.drestone.drework.viewmodel.DreWorkWorkspaceState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HrDashboardScreen(
    state: DreWorkWorkspaceState,
    isBusy: Boolean,
    onSaveEmployee: (
        existingId: String?,
        name: String,
        email: String,
        phone: String,
        dept: String,
        team: String,
        designation: String,
        role: UserRole,
        branch: Branch,
        shiftName: String,
        salary: Double,
        pf: Boolean,
        esi: Boolean,
    ) -> Unit,
    onIssueInvite: (EmployeeRecord) -> Unit,
    onRevokeInvite: (inviteToken: String) -> Unit,
    onReviewRequest: (WorkRequest, Boolean, String) -> Unit,
    onRunPayrollHrVerify: () -> Unit,
    onReplyTicket: (ticketId: String, status: String, reply: String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val company: Company = state.activeCompany ?: return
    var attendanceFilter by remember { mutableStateOf("ALL") }
    var editingEmployee by remember { mutableStateOf<EmployeeRecord?>(null) }
    var showEmployeeDialog by remember { mutableStateOf(false) }
    var replyingTicket by remember { mutableStateOf<SupportTicket?>(null) }

    val hrQueue = remember(state.requests) {
        state.requests.filter {
            it.status == WorkRequestStatus.PENDING_HR.name || it.status == WorkRequestStatus.PENDING_SUPERVISOR.name
        }
    }
    val filteredAttendance = remember(state.attendance, attendanceFilter) {
        when (attendanceFilter) {
            "LATE" -> state.attendance.filter { it.status == "LATE" }
            "MISSING" -> state.attendance.filter { it.checkOutIso.isNullOrBlank() }
            "CORRECTED" -> state.attendance.filter { it.status == "CORRECTED" }
            else -> state.attendance
        }
    }
    val seatRatio = remember(state.employees.size, company.employeeCountCap) {
        if (company.employeeCountCap <= 0L) 0f
        else (state.employees.size.toFloat() / company.employeeCountCap.toFloat()).coerceIn(0f, 1f)
    }

    if (showEmployeeDialog && state.branches.isNotEmpty()) {
        EmployeeEditorDialog(
            existing = editingEmployee,
            branches = state.branches,
            shifts = state.shifts.map { it.name }.ifEmpty { listOf("General Shift") },
            onDismiss = { showEmployeeDialog = false },
            onSave = { name, email, phone, dept, team, desig, role, branch, shiftName, salary, pf, esi ->
                onSaveEmployee(editingEmployee?.id, name, email, phone, dept, team, desig, role, branch, shiftName, salary, pf, esi)
                showEmployeeDialog = false
            },
        )
    }

    replyingTicket?.let { tkt ->
        HrTicketReplyDialog(
            ticket = tkt,
            onDismiss = { replyingTicket = null },
            onSubmit = { status, reply ->
                onReplyTicket(tkt.id, status, reply)
                replyingTicket = null
            },
        )
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        item {
            DreWorkHeroBanner(
                badge = "HR OPERATIONS • INVITE CODE ${company.inviteCode}",
                title = "People, Invites & Payroll Prep",
                subtitle = "${company.companyName} • ${state.employees.size}/${company.employeeCountCap} seats used (${company.subscriptionPlan})",
            ) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { seatRatio },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = if (seatRatio >= 0.95f) DreAmber else DreEmerald,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            editingEmployee = null
                            showEmployeeDialog = true
                        },
                        enabled = state.employees.size < company.employeeCountCap,
                        modifier = Modifier.weight(1f).testTag("hr_onboard_employee_btn"),
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.employees.size >= company.employeeCountCap) "Seat Cap Full" else "Invite Staff")
                    }
                    OutlinedButton(
                        onClick = {
                            ExportUtils.exportAttendanceCsv(context, company.companyName, filteredAttendance)
                                .onFailure { onShowMessage("CSV export failed: ${it.localizedMessage}") }
                        },
                        modifier = Modifier.weight(1f).testTag("hr_export_csv_btn"),
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export CSV")
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiTile("Staff Count", state.employees.size.toString(), DreElectricBlue, Icons.Default.Groups, Modifier.weight(1f))
                KpiTile("HR Approvals", hrQueue.size.toString(), DreAmber, Icons.Default.FactCheck, Modifier.weight(1f))
                KpiTile(
                    "Monthly Payroll",
                    GeofenceUtils.formatCurrencyInr(state.payslips.sumOf { it.netSalary }),
                    DreEmerald,
                    Icons.Default.AccountBalanceWallet,
                    Modifier.weight(1f),
                )
            }
        }

        item {
            SectionHeading("Team Invitations", trailing = "${state.companyEmployeeInvites.size} issued")
        }
        if (state.companyEmployeeInvites.isEmpty()) {
            item {
                EmptyPlaceholderCard(
                    title = "No Personal Invitations Issued Yet",
                    body = "Tap 'Invite Staff' above to create a role-bound INV-XXXXXX token. Staff see it automatically on login.",
                )
            }
        } else {
            items(state.companyEmployeeInvites, key = { it.id }) { inv ->
                DreWorkCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${inv.fullName} • ${inv.inviteToken}", style = MaterialTheme.typography.titleMedium)
                            Text("${inv.invitedEmail} • ${inv.role} (${inv.branchName})", style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
                        }
                        StatusPill(inv.status)
                    }
                    if (inv.status == "PENDING") {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    ExportUtils.shareEmployeeInvite(
                                        context = context,
                                        companyName = company.companyName,
                                        inviteCodeOrToken = inv.inviteToken,
                                        roleLabel = inv.role,
                                        branchName = inv.branchName,
                                        invitedEmail = inv.invitedEmail,
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("share_invite_${inv.inviteToken}"),
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share Invite")
                            }
                            OutlinedButton(
                                onClick = { onRevokeInvite(inv.inviteToken) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = DreRose),
                                modifier = Modifier.weight(1f).testTag("revoke_invite_${inv.inviteToken}"),
                            ) { Text("Revoke") }
                        }
                    }
                }
            }
        }

        item {
            DreWorkCard {
                Text("Automated Monthly Payroll Run", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Computes earned Basic/HRA/Allowances (${company.payrollDivisor}-day divisor), OT (${company.overtimeMultiplier}x), PF/ESI/PT/TDS & Late penalties.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DreTextMuted,
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onRunPayrollHrVerify,
                    enabled = !isBusy && state.employees.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().testTag("hr_calculate_payroll_btn"),
                ) {
                    Text("Calculate & HR-Verify Monthly Payroll")
                }
            }
        }

        item {
            SectionHeading("Final HR Approval Queue", trailing = "${hrQueue.size} pending")
        }
        if (hrQueue.isEmpty()) {
            item {
                EmptyPlaceholderCard("No Pending HR Approvals", "Leave, Comp-Off, Overtime, and Correction requests awaiting HR appear here.")
            }
        } else {
            items(hrQueue, key = { it.id }) { req ->
                DreWorkCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${req.employeeName} • ${req.requestType}", style = MaterialTheme.typography.titleMedium)
                        StatusPill(req.status)
                    }
                    Text("${req.targetDateIso} • ${req.branchName}", style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
                    Text(req.reason, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onReviewRequest(req, true, "Final HR Approval") },
                            modifier = Modifier.weight(1f).testTag("hr_approve_${req.id}"),
                        ) { Text("Final Approve") }
                        OutlinedButton(
                            onClick = { onReviewRequest(req, false, "Declined by HR") },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DreRose),
                            modifier = Modifier.weight(1f).testTag("hr_reject_${req.id}"),
                        ) { Text("Reject") }
                    }
                }
            }
        }

        item {
            SectionHeading("Employee Directory & Salary Structures", trailing = "${state.employees.size}")
        }
        items(state.employees, key = { it.id }) { emp ->
            DreWorkCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${emp.fullName} (${emp.employeeCode})", style = MaterialTheme.typography.titleMedium)
                        Text("${emp.role} • ${emp.department} • ${emp.branchName}", style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
                        Text(
                            "CTC: ${GeofenceUtils.formatCurrencyInr(emp.monthlySalary)}/mo • PF: ${if (emp.pfApplicable) "Yes" else "No"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = DreElectricBlue,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = {
                                editingEmployee = emp
                                showEmployeeDialog = true
                            },
                            modifier = Modifier.testTag("edit_emp_${emp.id}"),
                        ) { Text("Edit") }
                        if (emp.employeeUid.startsWith("pending_") && emp.role != "OWNER") {
                            TextButton(
                                onClick = { onIssueInvite(emp) },
                                modifier = Modifier.testTag("reissue_invite_${emp.id}"),
                            ) { Text("Send Invite") }
                        }
                    }
                }
            }
        }

        if (state.supportTickets.isNotEmpty()) {
            item {
                SectionHeading("Company Support Triage", trailing = "${state.supportTickets.size}")
            }
            items(state.supportTickets, key = { it.id }) { ticket ->
                Column {
                    SupportTicketCard(ticket = ticket)
                    if (ticket.status != "RESOLVED") {
                        TextButton(
                            onClick = { replyingTicket = ticket },
                            modifier = Modifier.testTag("hr_reply_ticket_${ticket.id}"),
                        ) {
                            Text("Reply / Resolve Ticket")
                        }
                    }
                }
            }
        }

        item {
            SectionHeading("GPS & Selfie Audit Logs", trailing = "${filteredAttendance.size}")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL", "LATE", "MISSING", "CORRECTED").forEach { f ->
                    FilterChip(
                        selected = attendanceFilter == f,
                        onClick = { attendanceFilter = f },
                        label = { Text(f) },
                    )
                }
            }
        }
        items(filteredAttendance.take(20), key = { it.id }) { rec ->
            DreWorkCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SelfieThumbImage(rec.checkInSelfieThumb, "Audit selfie ${rec.employeeName}")
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${rec.employeeName} (${rec.dateIso})", style = MaterialTheme.typography.titleMedium)
                            StatusPill(rec.status)
                        }
                        Text("${rec.branchName} • In ${rec.checkInIso} (${rec.checkInDistanceMeters.toInt()}m)", style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
                        Text(rec.auditTrail, style = MaterialTheme.typography.labelMedium, color = DreTextMuted)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun EmployeeEditorDialog(
    existing: EmployeeRecord?,
    branches: List<Branch>,
    shifts: List<String>,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        email: String,
        phone: String,
        dept: String,
        team: String,
        designation: String,
        role: UserRole,
        branch: Branch,
        shiftName: String,
        salary: Double,
        pf: Boolean,
        esi: Boolean,
    ) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.fullName ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var dept by remember { mutableStateOf(existing?.department ?: "Operations") }
    var team by remember { mutableStateOf(existing?.team ?: "Core") }
    var designation by remember { mutableStateOf(existing?.designation ?: "Associate") }
    var role by remember { mutableStateOf(UserRole.fromRaw(existing?.role)) }
    var selectedBranch by remember { mutableStateOf(branches.firstOrNull { it.id == existing?.branchId } ?: branches.first()) }
    var shiftName by remember { mutableStateOf(existing?.shiftName ?: shifts.first()) }
    var salaryText by remember { mutableStateOf((existing?.monthlySalary ?: 25000.0).toInt().toString()) }
    var pf by remember { mutableStateOf(existing?.pfApplicable ?: true) }
    var esi by remember { mutableStateOf(existing?.esiApplicable ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Onboard & Invite Staff Member" else "Edit Employee & Salary") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") })
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Google Email *") }, enabled = existing == null)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") })
                OutlinedTextField(value = dept, onValueChange = { dept = it }, label = { Text("Department") })
                OutlinedTextField(value = designation, onValueChange = { designation = it }, label = { Text("Designation") })
                OutlinedTextField(
                    value = salaryText,
                    onValueChange = { salaryText = it },
                    label = { Text("Monthly Gross Salary (INR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Text("Role", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(UserRole.EMPLOYEE, UserRole.SUPERVISOR, UserRole.HR).forEach { r ->
                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.name) })
                    }
                }
                Text("Assigned Branch", style = MaterialTheme.typography.labelLarge)
                branches.forEach { b ->
                    FilterChip(selected = selectedBranch.id == b.id, onClick = { selectedBranch = b }, label = { Text(b.name) })
                }
                Text("Assigned Shift", style = MaterialTheme.typography.labelLarge)
                shifts.forEach { s ->
                    FilterChip(selected = shiftName == s, onClick = { shiftName = s }, label = { Text(s) })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = pf, onCheckedChange = { pf = it })
                    Text("PF Deduction (12%)")
                    Spacer(Modifier.width(8.dp))
                    Checkbox(checked = esi, onCheckedChange = { esi = it })
                    Text("ESI (0.75%)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name, email, phone, dept, team, designation, role,
                        selectedBranch, shiftName, salaryText.toDoubleOrNull() ?: 25000.0, pf, esi,
                    )
                },
                enabled = name.trim().length >= 2 && email.contains("@"),
            ) { Text("Save & Issue Invite") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun HrTicketReplyDialog(
    ticket: SupportTicket,
    onDismiss: () -> Unit,
    onSubmit: (status: String, reply: String) -> Unit,
) {
    var status by remember { mutableStateOf("RESOLVED") }
    var reply by remember { mutableStateOf(ticket.adminReply ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reply to Support Ticket") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(ticket.subject, style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("IN_PROGRESS", "RESOLVED").forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                    }
                }
                OutlinedTextField(
                    value = reply,
                    onValueChange = { reply = it },
                    label = { Text("Reply / Resolution Note *") },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(status, reply) },
                enabled = reply.trim().length >= 3,
            ) { Text("Send Update") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
