package com.drestone.drework.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.drestone.drework.data.AttendanceRecord
import com.drestone.drework.data.Company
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
import com.drestone.drework.ui.theme.DreAmber
import com.drestone.drework.ui.theme.DreElectricBlue
import com.drestone.drework.ui.theme.DreEmerald
import com.drestone.drework.ui.theme.DreRose
import com.drestone.drework.ui.theme.DreTextMuted
import com.drestone.drework.util.GeofenceUtils
import com.drestone.drework.viewmodel.DreWorkWorkspaceState

@Composable
fun SupervisorDashboardScreen(
    state: DreWorkWorkspaceState,
    onReviewRequest: (WorkRequest, Boolean, String) -> Unit,
    onVerifyAttendance: (AttendanceRecord) -> Unit,
    onPostAnnouncement: (branchId: String, title: String, message: String) -> Unit,
) {
    val company: Company = state.activeCompany ?: return
    val userRole = UserRole.fromRaw(state.currentEmployee?.role ?: state.account?.role)
    val myBranchId = state.currentEmployee?.branchId ?: ""
    val myBranchName = state.currentEmployee?.branchName ?: "All Branches"
    val todayIso = remember { GeofenceUtils.todayDateIso() }

    // Supervisors see strictly their assigned branch; HR/Owner can oversee all branches
    val scopedEmployees = remember(state.employees, userRole, myBranchId) {
        if (userRole == UserRole.SUPERVISOR && myBranchId.isNotBlank()) {
            state.employees.filter { it.branchId == myBranchId }
        } else state.employees
    }
    val scopedAttendance = remember(state.attendance, userRole, myBranchId) {
        if (userRole == UserRole.SUPERVISOR && myBranchId.isNotBlank()) {
            state.attendance.filter { it.branchId == myBranchId }
        } else state.attendance
    }
    val scopedRequests = remember(state.requests, userRole, myBranchId) {
        val pending = state.requests.filter { it.status == WorkRequestStatus.PENDING_SUPERVISOR.name }
        if (userRole == UserRole.SUPERVISOR && myBranchId.isNotBlank()) {
            pending.filter { it.branchId == myBranchId }
        } else pending
    }

    val todayLogs = remember(scopedAttendance, todayIso) {
        scopedAttendance.filter { it.dateIso == todayIso }
    }
    val missingCheckouts = remember(scopedAttendance, todayIso) {
        scopedAttendance.filter { it.checkOutIso.isNullOrBlank() && it.dateIso != todayIso }
    }
    var showAnnouncementDialog by remember { mutableStateOf(false) }

    if (showAnnouncementDialog) {
        AnnouncementPostDialog(
            onDismiss = { showAnnouncementDialog = false },
            onPost = { title, body ->
                onPostAnnouncement(myBranchId.ifBlank { "ALL" }, title, body)
                showAnnouncementDialog = false
            },
        )
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        item {
            DreWorkHeroBanner(
                badge = "SUPERVISOR CONSOLE • $myBranchName",
                title = "Branch Operations",
                subtitle = "${company.companyName} • Live geofence verification & Tier-1 approvals",
            ) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showAnnouncementDialog = true },
                    modifier = Modifier.testTag("supervisor_announcement_button"),
                ) {
                    Icon(Icons.Default.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text("Post Branch Announcement", color = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiTile("Branch Roster", scopedEmployees.size.toString(), DreElectricBlue, Icons.Default.People, Modifier.weight(1f))
                KpiTile("Checked In Today", todayLogs.size.toString(), DreEmerald, Icons.Default.CheckCircle, Modifier.weight(1f))
                KpiTile("Missing Out", missingCheckouts.size.toString(), DreRose, Icons.Default.Warning, Modifier.weight(1f))
            }
        }

        item {
            SectionHeading("Tier-1 Approval Queue", trailing = "${scopedRequests.size} pending")
        }
        if (scopedRequests.isEmpty()) {
            item {
                EmptyPlaceholderCard(
                    title = "Approval Queue Clear",
                    body = "No pending leave, comp-off, overtime, or attendance correction requests in your branch.",
                )
            }
        } else {
            items(scopedRequests, key = { it.id }) { req ->
                DreWorkCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${req.employeeName} (${req.employeeCode})", style = MaterialTheme.typography.titleMedium)
                        StatusPill(req.requestType)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Date: ${req.targetDateIso} • ${req.branchName}", style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
                    Spacer(Modifier.height(4.dp))
                    Text(req.reason, style = MaterialTheme.typography.bodyMedium)
                    if (!req.failureContext.isNullOrBlank()) {
                        Text("GPS/Device Context: ${req.failureContext}", style = MaterialTheme.typography.labelMedium, color = DreAmber)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onReviewRequest(req, true, "Verified by Supervisor") },
                            modifier = Modifier.weight(1f).testTag("sup_approve_${req.id}"),
                        ) {
                            Text("Forward to HR")
                        }
                        OutlinedButton(
                            onClick = { onReviewRequest(req, false, "Declined by Supervisor") },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DreRose),
                            modifier = Modifier.weight(1f).testTag("sup_reject_${req.id}"),
                        ) {
                            Text("Reject")
                        }
                    }
                }
            }
        }

        item {
            SectionHeading("Live Selfie & GPS Verification", trailing = "${scopedAttendance.size} logs")
        }
        if (scopedAttendance.isEmpty()) {
            item {
                EmptyPlaceholderCard("No Attendance Logs", "Team check-ins with live selfies and GPS distances will appear here.")
            }
        } else {
            items(scopedAttendance.take(20), key = { it.id }) { rec ->
                DreWorkCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SelfieThumbImage(rec.checkInSelfieThumb, "Selfie of ${rec.employeeName}")
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(rec.employeeName, style = MaterialTheme.typography.titleMedium)
                                StatusPill(rec.status)
                            }
                            Text(
                                "${rec.dateIso} • In ${rec.checkInIso} • ${rec.checkInDistanceMeters.toInt()}m GPS",
                                style = MaterialTheme.typography.bodyMedium,
                                color = DreTextMuted,
                            )
                            Text(rec.auditTrail, style = MaterialTheme.typography.labelMedium, color = DreTextMuted)
                        }
                    }
                    if (!rec.verifiedBySupervisor) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { onVerifyAttendance(rec) },
                            modifier = Modifier.fillMaxWidth().testTag("verify_selfie_${rec.id}"),
                        ) {
                            Text("Verify Live Selfie & GPS")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun AnnouncementPostDialog(
    onDismiss: () -> Unit,
    onPost: (title: String, message: String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Branch Announcement") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title *") })
                OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("Message *") })
            }
        },
        confirmButton = {
            Button(
                onClick = { onPost(title, message) },
                enabled = title.trim().length >= 2 && message.trim().length >= 2,
            ) { Text("Publish") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
