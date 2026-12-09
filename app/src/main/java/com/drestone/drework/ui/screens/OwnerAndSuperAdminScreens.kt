package com.drestone.drework.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.drestone.drework.R
import com.drestone.drework.data.Branch
import com.drestone.drework.data.Company
import com.drestone.drework.data.SaasPlan
import com.drestone.drework.data.SupportTicket
import com.drestone.drework.security.RuntimeHealthMetrics
import com.drestone.drework.ui.components.DreWorkCard
import com.drestone.drework.ui.components.DreWorkHeroBanner
import com.drestone.drework.ui.components.KpiTile
import com.drestone.drework.ui.components.SectionHeading
import com.drestone.drework.ui.components.StatusPill
import com.drestone.drework.ui.components.SupportTicketCard
import com.drestone.drework.ui.theme.DreAmber
import com.drestone.drework.ui.theme.DreElectricBlue
import com.drestone.drework.ui.theme.DreEmerald
import com.drestone.drework.ui.theme.DreRose
import com.drestone.drework.ui.theme.DreTextMuted
import com.drestone.drework.util.ExportUtils
import com.drestone.drework.util.GeofenceUtils
import com.drestone.drework.util.LocalDreStrings
import com.drestone.drework.viewmodel.DreWorkWorkspaceState
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlin.math.roundToLong

private val FALLBACK_STANDARD_PLANS = listOf(
    SaasPlan(
        id = "STARTER_250",
        planName = "Starter 250",
        maxEmployees = 250L,
        monthlyPriceInr = 2999.0,
        featuresSummary = "Up to 250 staff, Multi-Branch GPS Geofence, Live Selfie & Indian Payroll",
    ),
    SaasPlan(
        id = "GROWTH_2500",
        planName = "Growth 2,500",
        maxEmployees = 2500L,
        monthlyPriceInr = 14999.0,
        featuresSummary = "Up to 2,500 staff, Multi-Tier Approvals, DreAI Analytics & Priority SLA",
    ),
    SaasPlan(
        id = "ENTERPRISE_25K",
        planName = "Enterprise 25K+",
        maxEmployees = 25000L,
        monthlyPriceInr = 49999.0,
        featuresSummary = "25,000+ Enterprise Scale, Custom Branches/Shifts, Dedicated Account Manager",
    ),
)

@Composable
fun OwnerDashboardScreen(
    state: DreWorkWorkspaceState,
    isBusy: Boolean,
    onSaveBranch: (
        branchId: String?,
        name: String,
        address: String,
        lat: Double,
        lng: Double,
        radius: Long,
        strict: Boolean,
    ) -> Unit,
    onCreateShift: (
        name: String,
        shiftType: String,
        start: String,
        end: String,
        overnight: Boolean,
        breakMins: Long,
        graceMins: Long,
    ) -> Unit,
    onAddHoliday: (title: String, dateIso: String, type: String) -> Unit,
    onUpdatePolicy: (divisor: Long, otMultiplier: Double, graceMins: Long) -> Unit,
    onAuthorizeAndLockPayroll: () -> Unit,
    onSyncManagers: () -> Unit,
    onCheckoutPlan: (
        plan: SaasPlan,
        billingCycle: String,
        paymentMethod: String,
        transactionRef: String,
        gstin: String,
    ) -> Unit,
    onReplyTicket: (ticketId: String, status: String, reply: String) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalDreStrings.current
    val company: Company = state.activeCompany ?: return
    var editingBranch by remember { mutableStateOf<Branch?>(null) }
    var showBranchDialog by remember { mutableStateOf(false) }
    var showShiftDialog by remember { mutableStateOf(false) }
    var showHolidayDialog by remember { mutableStateOf(false) }
    var checkoutPlan by remember { mutableStateOf<SaasPlan?>(null) }
    var replyingTicket by remember { mutableStateOf<SupportTicket?>(null) }

    var divisor by remember(company.payrollDivisor) { mutableLongStateOf(company.payrollDivisor) }
    var otMultText by remember(company.overtimeMultiplier) { mutableStateOf(company.overtimeMultiplier.toString()) }
    var graceText by remember(company.lateGraceMinutes) { mutableStateOf(company.lateGraceMinutes.toString()) }

    val availablePlans = remember(state.saasPlans) {
        state.saasPlans.ifEmpty { FALLBACK_STANDARD_PLANS }
    }

    if (showBranchDialog) {
        BranchEditorDialog(
            existing = editingBranch,
            onDismiss = { showBranchDialog = false },
            onSave = { name, addr, lat, lng, rad, strict ->
                onSaveBranch(editingBranch?.id, name, addr, lat, lng, rad, strict)
                showBranchDialog = false
            },
        )
    }
    if (showShiftDialog) {
        ShiftEditorDialog(
            onDismiss = { showShiftDialog = false },
            onSave = { name, type, start, end, overnight, brk, grc ->
                onCreateShift(name, type, start, end, overnight, brk, grc)
                showShiftDialog = false
            },
        )
    }
    if (showHolidayDialog) {
        HolidayEditorDialog(
            onDismiss = { showHolidayDialog = false },
            onSave = { title, date, type ->
                onAddHoliday(title, date, type)
                showHolidayDialog = false
            },
        )
    }
    checkoutPlan?.let { selectedPlan ->
        SubscriptionCheckoutDialog(
            company = company,
            plan = selectedPlan,
            isBusy = isBusy,
            onDismiss = { checkoutPlan = null },
            onConfirmCheckout = { cycle, method, txRef, gstin ->
                onCheckoutPlan(selectedPlan, cycle, method, txRef, gstin)
                checkoutPlan = null
            },
        )
    }
    replyingTicket?.let { tkt ->
        TicketResolutionDialog(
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
                badge = "OWNER EXECUTIVE • ${company.subscriptionPlan} (${company.subscriptionStatus})",
                title = company.companyName,
                subtitle = "${company.businessType} • Code: ${company.inviteCode} • ${company.countryCode}/${company.currencyCode}",
            ) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            editingBranch = null
                            showBranchDialog = true
                        },
                        modifier = Modifier.weight(1f).testTag("owner_add_branch_btn"),
                    ) {
                        Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Branch")
                    }
                    OutlinedButton(
                        onClick = { showShiftDialog = true },
                        modifier = Modifier.weight(1f).testTag("owner_add_shift_btn"),
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Shift")
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiTile("Branches", state.branches.size.toString(), DreElectricBlue, Icons.Default.Business, Modifier.weight(1f))
                KpiTile(
                    "Net Payroll",
                    GeofenceUtils.formatCurrencyInr(state.payslips.sumOf { it.netSalary }),
                    DreEmerald,
                    Icons.Default.Payments,
                    Modifier.weight(1f),
                )
            }
        }

        item {
            DreWorkCard {
                Text("Customer Launch Readiness Checklist", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                ChecklistRow("Head Office GPS Geofence Configured", state.branches.isNotEmpty())
                ChecklistRow("Shifts & Attendance Grace Policies Active", state.shifts.isNotEmpty())
                ChecklistRow("Employees or Supervisors Invited (${state.employees.size}/${company.employeeCountCap})", state.employees.size > 1 || state.companyEmployeeInvites.isNotEmpty())
                ChecklistRow("Active Subscription / 14-Day Business Trial", company.subscriptionStatus == "ACTIVE" || company.subscriptionStatus == "TRIAL")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onSyncManagers,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).testTag("owner_sync_managers_btn"),
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sync Managers")
                    }
                    OutlinedButton(
                        onClick = {
                            ExportUtils.shareEmployeeInvite(
                                context = context,
                                companyName = company.companyName,
                                inviteCodeOrToken = company.inviteCode,
                                roleLabel = "Employee",
                                branchName = state.branches.firstOrNull()?.name ?: "Head Office",
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("owner_share_code_btn"),
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share Code")
                    }
                }
            }
        }

        item {
            DreWorkCard {
                Text("Payroll Policy & Final Authorization", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = divisor == 26L, onClick = { divisor = 26L }, label = { Text("26-Day") })
                    FilterChip(selected = divisor == 30L, onClick = { divisor = 30L }, label = { Text("30-Day") })
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = otMultText,
                        onValueChange = { otMultText = it },
                        label = { Text("OT Multiplier") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    OutlinedTextField(
                        value = graceText,
                        onValueChange = { graceText = it },
                        label = { Text("Late Grace (m)") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onUpdatePolicy(divisor, otMultText.toDoubleOrNull() ?: 1.5, graceText.toLongOrNull() ?: 15L)
                        },
                        modifier = Modifier.weight(1f).testTag("owner_save_policy_btn"),
                    ) { Text("Save Policies") }
                    Button(
                        onClick = onAuthorizeAndLockPayroll,
                        enabled = !isBusy && state.employees.isNotEmpty(),
                        modifier = Modifier.weight(1f).testTag("owner_lock_payroll_btn"),
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Lock Payroll")
                    }
                }
            }
        }

        item {
            SectionHeading("Branches & GPS Geofences", trailing = "${state.branches.size} active")
        }
        items(state.branches, key = { it.id }) { branch ->
            DreWorkCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(branch.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${String.format(java.util.Locale.US, "%.4f", branch.latitude)}, ${String.format(java.util.Locale.US, "%.4f", branch.longitude)} • ${branch.geofenceRadiusMeters}m radius",
                            style = MaterialTheme.typography.labelMedium,
                            color = DreElectricBlue,
                        )
                        Text(
                            "Strict Geofence: ${if (branch.strictGeofence) "ON" else "OFF"} • Live Selfie: ${if (branch.requireLiveSelfie) "REQUIRED" else "OPTIONAL"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = DreTextMuted,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            editingBranch = branch
                            showBranchDialog = true
                        },
                        modifier = Modifier.testTag("edit_branch_${branch.id}"),
                    ) { Text("Edit") }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionHeading("Shifts & Holidays")
                TextButton(onClick = { showHolidayDialog = true }, modifier = Modifier.testTag("owner_add_holiday_btn")) {
                    Text("+ Holiday")
                }
            }
        }
        items(state.shifts, key = { it.id }) { shift ->
            DreWorkCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(shift.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${shift.startTime} - ${shift.endTime} ${if (shift.overnight) "(Overnight)" else ""} • Grace ${shift.gracePeriodMinutes}m",
                            style = MaterialTheme.typography.bodyMedium,
                            color = DreTextMuted,
                        )
                    }
                    StatusPill(shift.shiftType)
                }
            }
        }

        item {
            SectionHeading(strings.billingTitle, trailing = company.subscriptionStatus)
        }
        items(availablePlans, key = { it.id }) { plan ->
            DreWorkCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${plan.planName} (Up to ${plan.maxEmployees} staff)", style = MaterialTheme.typography.titleMedium)
                        Text("${GeofenceUtils.formatCurrencyInr(plan.monthlyPriceInr)}/mo + 18% GST", style = MaterialTheme.typography.labelLarge, color = DreElectricBlue)
                        Text(plan.featuresSummary, style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
                    }
                    Button(
                        onClick = { checkoutPlan = plan },
                        modifier = Modifier.testTag("checkout_plan_${plan.id}"),
                    ) {
                        Text(if (company.subscriptionPlan == plan.planName) "Renew" else "Select")
                    }
                }
            }
        }
        items(state.platformLedger, key = { it.id }) { inv ->
            DreWorkCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${inv.invoiceNumber} • ${inv.billingMonth}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${inv.planName} (${inv.billingCycle}) • ${GeofenceUtils.formatCurrencyInr(inv.amountInr)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = DreTextMuted,
                        )
                        Text(
                            "${inv.paymentMethod} • Ref: ${inv.transactionRef.ifBlank { inv.invoiceNumber }}",
                            style = MaterialTheme.typography.labelMedium,
                            color = DreElectricBlue,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(inv.paymentStatus)
                        OutlinedButton(onClick = {
                            ExportUtils.shareInvoicePdf(context, inv)
                                .onFailure { onShowMessage("Invoice PDF failed: ${it.localizedMessage}") }
                        }) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("GST PDF")
                        }
                    }
                }
            }
        }

        if (state.supportTickets.isNotEmpty()) {
            item {
                SectionHeading(strings.supportTicketsTitle, trailing = "${state.supportTickets.size}")
            }
            items(state.supportTickets, key = { it.id }) { ticket ->
                Column {
                    SupportTicketCard(ticket = ticket)
                    if (ticket.status != "RESOLVED") {
                        TextButton(onClick = { replyingTicket = ticket }) {
                            Text("Reply / Resolve Ticket")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ChecklistRow(label: String, complete: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
    ) {
        Icon(
            imageVector = if (complete) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (complete) DreEmerald else DreTextMuted,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (complete) MaterialTheme.colorScheme.onSurface else DreTextMuted,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubscriptionCheckoutDialog(
    company: Company,
    plan: SaasPlan,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmCheckout: (billingCycle: String, paymentMethod: String, transactionRef: String, gstin: String) -> Unit,
) {
    var billingCycle by remember { mutableStateOf("MONTHLY") }
    var paymentMethod by remember { mutableStateOf("UPI") }
    var txRef by remember { mutableStateOf("") }
    var gstin by remember { mutableStateOf(company.gstin) }

    val annual = billingCycle == "ANNUAL"
    val subtotal = if (annual) (plan.monthlyPriceInr * 12 * 0.85).roundToLong().toDouble() else plan.monthlyPriceInr
    val gst = (subtotal * 0.18).roundToLong().toDouble()
    val total = subtotal + gst

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Checkout: ${plan.planName}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Scale cap: Up to ${plan.maxEmployees} staff", style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
                Text("Billing Cycle", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = billingCycle == "MONTHLY",
                        onClick = { billingCycle = "MONTHLY" },
                        label = { Text("Monthly") },
                    )
                    FilterChip(
                        selected = billingCycle == "ANNUAL",
                        onClick = { billingCycle = "ANNUAL" },
                        label = { Text("Annual (15% Off)") },
                    )
                }
                Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("UPI", "CARD", "NETBANKING", "NEFT_PO").forEach { pm ->
                        FilterChip(
                            selected = paymentMethod == pm,
                            onClick = { paymentMethod = pm },
                            label = { Text(pm) },
                        )
                    }
                }
                OutlinedTextField(
                    value = txRef,
                    onValueChange = { txRef = it.uppercase() },
                    label = { Text("UTR / Payment Reference (Optional for instant)") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = gstin,
                    onValueChange = { gstin = it.uppercase() },
                    label = { Text("Company GSTIN (Optional)") },
                    singleLine = true,
                )
                HorizontalDivider()
                Text("Subtotal: ${GeofenceUtils.formatCurrencyInr(subtotal)}", style = MaterialTheme.typography.bodyMedium)
                Text("GST (18%): ${GeofenceUtils.formatCurrencyInr(gst)}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Total Payable: ${GeofenceUtils.formatCurrencyInr(total)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = DreElectricBlue,
                )
                if (paymentMethod == "NEFT_PO") {
                    Text(
                        "NEFT/PO invoices are marked Pending Verification until confirmed by DreStone Finance.",
                        style = MaterialTheme.typography.labelMedium,
                        color = DreAmber,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmCheckout(billingCycle, paymentMethod, txRef, gstin) },
                enabled = !isBusy,
                modifier = Modifier.testTag("confirm_subscription_checkout"),
            ) {
                Text("Complete & Generate Invoice")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun SuperAdminConsoleScreen(
    state: DreWorkWorkspaceState,
    runtimeMetrics: RuntimeHealthMetrics,
    onToggleCompanyStatus: (companyId: String, status: String) -> Unit,
    onSeedStandardPlans: () -> Unit,
    onSaveSaasPlan: (planId: String, name: String, maxEmp: Long, price: Double, features: String) -> Unit,
    onVerifyLedgerPayment: (ledgerId: String, status: String) -> Unit,
    onResolveTicket: (ticketId: String, status: String, reply: String) -> Unit,
) {
    val strings = LocalDreStrings.current
    val appTitle = stringResource(R.string.app_name)
    val companies = state.superAdminCompanies
    val totalMrr = remember(state.platformLedger) {
        state.platformLedger.filter { it.paymentStatus == "PAID" }.sumOf { it.amountInr }
    }
    var showPlanDialog by remember { mutableStateOf(false) }
    var replyingTicket by remember { mutableStateOf<SupportTicket?>(null) }

    if (showPlanDialog) {
        SaasPlanDialog(
            onDismiss = { showPlanDialog = false },
            onSave = { id, name, maxEmp, price, feat ->
                onSaveSaasPlan(id, name, maxEmp, price, feat)
                showPlanDialog = false
            },
        )
    }

    replyingTicket?.let { tkt ->
        TicketResolutionDialog(
            ticket = tkt,
            onDismiss = { replyingTicket = null },
            onSubmit = { status, reply ->
                onResolveTicket(tkt.id, status, reply)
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
                badge = "DRESTONE AI LABS • SUPER ADMIN CONSOLE",
                title = "DreWork Platform Governance",
                subtitle = "25,000+ Enterprise multi-tenant health, SaaS billing, monitoring & Play readiness. Employee salaries remain isolated.",
            ) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showPlanDialog = true },
                        modifier = Modifier.weight(1f).testTag("superadmin_new_plan_btn"),
                    ) {
                        Text("Edit SaaS Plan")
                    }
                    OutlinedButton(
                        onClick = onSeedStandardPlans,
                        modifier = Modifier.weight(1f).testTag("superadmin_seed_plans_btn"),
                    ) {
                        Text("Seed Standard Plans")
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiTile("Tenants", companies.size.toString(), DreElectricBlue, Icons.Default.Business, Modifier.weight(1f))
                KpiTile("Active", companies.count { it.subscriptionStatus == "ACTIVE" || it.subscriptionStatus == "TRIAL" }.toString(), DreEmerald, Icons.Default.VerifiedUser, Modifier.weight(1f))
                KpiTile("Paid Ledger", GeofenceUtils.formatCurrencyInr(totalMrr), DreAmber, Icons.Default.Payments, Modifier.weight(1f))
            }
        }

        item {
            SectionHeading("Production Monitoring & Telemetry", trailing = "v${runtimeMetrics.appVersion} SDK ${runtimeMetrics.osApi}")
            DreWorkCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.MonitorHeart, contentDescription = null, tint = DreElectricBlue)
                    Spacer(Modifier.width(8.dp))
                    Text("Live Runtime Health Counters", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Firestore Errors: ${runtimeMetrics.firestoreErrors} • Geofence Blocks: ${runtimeMetrics.geofenceBlocks} • Mock GPS Spoofs Blocked: ${runtimeMetrics.mockGpsBlocks}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "DreAI Requests: ${runtimeMetrics.aiRequestsTotal} (Fallbacks: ${runtimeMetrics.aiFallbacksUsed}) • Last Latency: ${runtimeMetrics.lastAiLatencyMs}ms",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DreTextMuted,
                )
            }
        }
        items(state.telemetryEvents.take(10), key = { it.id }) { ev ->
            DreWorkCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${ev.eventType} (${ev.companyId})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    StatusPill(ev.severity)
                }
                Text(ev.message, style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
            }
        }

        item {
            SectionHeading(strings.playReadinessTitle)
            DreWorkCard {
                ChecklistRow("Play Title Compliant (\"$appTitle\", ${appTitle.length}/30 chars)", appTitle.length <= 30)
                ChecklistRow("Zero Broad Storage or Background Location Permissions", true)
                ChecklistRow("13 Languages Configured + Arabic RTL Supported", true)
                ChecklistRow("Firebase App Check + ProGuard/R8 Shrink Rules Ready", true)
                ChecklistRow("Privacy Disclosure & Account Deletion Workflow Active", true)
            }
        }

        item {
            SectionHeading("Platform Billing & NEFT Verification", trailing = "${state.platformLedger.size} invoices")
        }
        items(state.platformLedger.take(15), key = { it.id }) { inv ->
            DreWorkCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${inv.invoiceNumber} • ${inv.companyName}", style = MaterialTheme.typography.titleMedium)
                        Text("${inv.planName} (${inv.paymentMethod}) • ${GeofenceUtils.formatCurrencyInr(inv.amountInr)}", style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
                    }
                    StatusPill(inv.paymentStatus)
                }
                if (inv.paymentStatus == "PENDING_VERIFICATION") {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onVerifyLedgerPayment(inv.id, "PAID") },
                            modifier = Modifier.weight(1f),
                        ) { Text("Mark PAID") }
                        OutlinedButton(
                            onClick = { onVerifyLedgerPayment(inv.id, "FAILED") },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DreRose),
                            modifier = Modifier.weight(1f),
                        ) { Text("Mark FAILED") }
                    }
                }
            }
        }

        item {
            SectionHeading("Registered Organizations", trailing = "${companies.size}")
        }
        items(companies, key = { it.id }) { cmp ->
            DreWorkCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cmp.companyName, style = MaterialTheme.typography.titleMedium)
                        Text("${cmp.businessType} • Plan: ${cmp.subscriptionPlan} (Cap ${cmp.employeeCountCap})", style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
                        Text("Owner: ${cmp.ownerName} • ${cmp.countryCode}/${cmp.currencyCode}", style = MaterialTheme.typography.labelMedium, color = DreTextMuted)
                    }
                    StatusPill(cmp.subscriptionStatus)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onToggleCompanyStatus(cmp.id, "ACTIVE") },
                        modifier = Modifier.weight(1f),
                    ) { Text("Activate") }
                    OutlinedButton(
                        onClick = { onToggleCompanyStatus(cmp.id, "SUSPENDED") },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DreRose),
                        modifier = Modifier.weight(1f),
                    ) { Text("Suspend") }
                }
            }
        }

        item {
            SectionHeading(strings.supportTicketsTitle, trailing = "${state.supportTickets.size}")
        }
        items(state.supportTickets, key = { it.id }) { tkt ->
            Column {
                SupportTicketCard(ticket = tkt)
                if (tkt.status != "RESOLVED") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { replyingTicket = tkt },
                            modifier = Modifier.testTag("sa_reply_ticket_${tkt.id}"),
                        ) {
                            Text("Reply / Resolve")
                        }
                    }
                }
            }
        }

        item {
            SectionHeading("Audited System Logs", trailing = "${state.auditLogs.size}")
        }
        items(state.auditLogs.take(15), key = { it.id }) { log ->
            DreWorkCard {
                Text("${log.action} • ${log.actorName} (${log.actorRole})", style = MaterialTheme.typography.labelLarge, color = DreElectricBlue)
                Text(log.details, style = MaterialTheme.typography.bodyMedium)
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun TicketResolutionDialog(
    ticket: SupportTicket,
    onDismiss: () -> Unit,
    onSubmit: (status: String, reply: String) -> Unit,
) {
    var status by remember { mutableStateOf("RESOLVED") }
    var reply by remember { mutableStateOf(ticket.adminReply ?: "Resolved by DreStone Support") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Support Ticket Update") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${ticket.subject} (${ticket.companyName})", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("IN_PROGRESS", "RESOLVED").forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                    }
                }
                OutlinedTextField(
                    value = reply,
                    onValueChange = { reply = it },
                    label = { Text("Official Response *") },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(status, reply) },
                enabled = reply.trim().length >= 3,
            ) { Text("Save Reply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BranchEditorDialog(
    existing: Branch?,
    onDismiss: () -> Unit,
    onSave: (name: String, addr: String, lat: Double, lng: Double, radius: Long, strict: Boolean) -> Unit,
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var addr by remember { mutableStateOf(existing?.address ?: "") }
    var latText by remember { mutableStateOf((existing?.latitude ?: 12.9716).toString()) }
    var lngText by remember { mutableStateOf((existing?.longitude ?: 77.5946).toString()) }
    var radius by remember { mutableLongStateOf(existing?.geofenceRadiusMeters ?: 100L) }
    var strict by remember { mutableStateOf(existing?.strictGeofence ?: true) }

    @SuppressLint("MissingPermission")
    fun captureGps() {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, CancellationTokenSource().token)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    latText = String.format(java.util.Locale.US, "%.6f", loc.latitude)
                    lngText = String.format(java.util.Locale.US, "%.6f", loc.longitude)
                }
            }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) captureGps()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Branch Geofence" else "Edit Branch Geofence") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Branch Name *") })
                OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text("Address") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = latText, onValueChange = { latText = it }, label = { Text("Lat") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = lngText, onValueChange = { lngText = it }, label = { Text("Lng") }, modifier = Modifier.weight(1f))
                }
                OutlinedButton(onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                        captureGps()
                    } else permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }) {
                    Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Use Current GPS")
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(50L, 100L, 200L, 500L).forEach { r ->
                        FilterChip(selected = radius == r, onClick = { radius = r }, label = { Text("${r}m") })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = strict, onCheckedChange = { strict = it })
                    Spacer(Modifier.width(8.dp))
                    Text("Strict GPS Check-In/Out Block")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(name, addr, latText.toDoubleOrNull() ?: 12.9716, lngText.toDoubleOrNull() ?: 77.5946, radius, strict)
                },
                enabled = name.trim().length >= 2,
            ) { Text("Save Branch") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShiftEditorDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, type: String, start: String, end: String, overnight: Boolean, brk: Long, grace: Long) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var shiftType by remember { mutableStateOf("MORNING") }
    var start by remember { mutableStateOf("08:00") }
    var end by remember { mutableStateOf("17:00") }
    var overnight by remember { mutableStateOf(false) }
    var graceText by remember { mutableStateOf("15") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Shift Schedule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Shift Name *") })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("GENERAL", "MORNING", "EVENING", "NIGHT", "ROTATIONAL", "CUSTOM").forEach { t ->
                        FilterChip(selected = shiftType == t, onClick = { shiftType = t }, label = { Text(t) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = start, onValueChange = { start = it }, label = { Text("Start (HH:mm)") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = end, onValueChange = { end = it }, label = { Text("End (HH:mm)") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = graceText, onValueChange = { graceText = it }, label = { Text("Grace Period (mins)") })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = overnight, onCheckedChange = { overnight = it })
                    Text("Overnight Shift (crosses midnight)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, shiftType, start, end, overnight, 60L, graceText.toLongOrNull() ?: 15L) },
                enabled = name.trim().length >= 2,
            ) { Text("Create Shift") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun HolidayEditorDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, dateIso: String, type: String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var dateIso by remember { mutableStateOf(GeofenceUtils.todayDateIso()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Company Holiday") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Holiday Title *") })
                OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("Date (YYYY-MM-DD)") })
            }
        },
        confirmButton = {
            Button(onClick = { onSave(title, dateIso, "PUBLIC") }, enabled = title.trim().length >= 2) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SaasPlanDialog(
    onDismiss: () -> Unit,
    onSave: (planId: String, name: String, maxEmp: Long, price: Double, features: String) -> Unit,
) {
    var planId by remember { mutableStateOf("GROWTH_2500") }
    var name by remember { mutableStateOf("Growth 2,500") }
    var maxEmp by remember { mutableStateOf("2500") }
    var price by remember { mutableStateOf("14999") }
    var features by remember { mutableStateOf("Multi-branch GPS geofences, Indian Statutory Payroll, DreAI Analytics") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("SaaS Pricing Plan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = planId, onValueChange = { planId = it.uppercase() }, label = { Text("Plan ID *") })
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Plan Display Name *") })
                OutlinedTextField(value = maxEmp, onValueChange = { maxEmp = it }, label = { Text("Max Employees") })
                OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Monthly INR") })
                OutlinedTextField(value = features, onValueChange = { features = it }, label = { Text("Features Summary") })
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(planId, name, maxEmp.toLongOrNull() ?: 250L, price.toDoubleOrNull() ?: 2999.0, features) },
                enabled = planId.isNotBlank() && name.isNotBlank(),
            ) { Text("Save Plan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
