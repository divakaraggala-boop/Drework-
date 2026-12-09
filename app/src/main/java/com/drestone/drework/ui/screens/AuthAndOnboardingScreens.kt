package com.drestone.drework.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import com.drestone.drework.R
import com.drestone.drework.auth.GoogleSignInButton
import com.drestone.drework.auth.attemptAutoSignIn
import com.drestone.drework.data.EmployeeInvite
import com.drestone.drework.ui.components.DreWorkCard
import com.drestone.drework.ui.components.LanguagePickerDialog
import com.drestone.drework.ui.components.LanguageSelectorChip
import com.drestone.drework.ui.components.PlayDataSafetyDialog
import com.drestone.drework.ui.components.StatusPill
import com.drestone.drework.ui.theme.DreBlueTint
import com.drestone.drework.ui.theme.DreCyan
import com.drestone.drework.ui.theme.DreElectricBlue
import com.drestone.drework.ui.theme.DreEmerald
import com.drestone.drework.ui.theme.DreEmeraldBg
import com.drestone.drework.ui.theme.DreNavy
import com.drestone.drework.ui.theme.DreNavySurface
import com.drestone.drework.ui.theme.DreTextMuted
import com.drestone.drework.ui.theme.DreWhite
import com.drestone.drework.util.AppLanguage
import com.drestone.drework.util.LocalAppLanguage
import com.drestone.drework.util.LocalDreStrings
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DreWorkAuthScreen(
    onAuthSuccess: () -> Unit,
    onChangeLanguage: (AppLanguage) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val strings = LocalDreStrings.current
    val currentLanguage = LocalAppLanguage.current
    var authError by remember { mutableStateOf<String?>(null) }
    var showLanguagePicker by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    if (showLanguagePicker) {
        LanguagePickerDialog(
            selectedLanguage = currentLanguage,
            onSelect = onChangeLanguage,
            onDismiss = { showLanguagePicker = false },
        )
    }
    if (showPrivacyDialog) {
        PlayDataSafetyDialog(onDismiss = { showPrivacyDialog = false })
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DreNavy, DreNavySurface, Color(0xFF0A1E46))
                )
            )
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                LanguageSelectorChip(
                    currentLanguage = currentLanguage,
                    onClick = { showLanguagePicker = true },
                    darkSurface = true,
                    modifier = Modifier.testTag("auth_language_chip"),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Image(
                painter = painterResource(id = R.drawable.drework_dw_icon),
                contentDescription = "DreWork Logo",
                modifier = Modifier
                    .size(86.dp)
                    .clip(RoundedCornerShape(22.dp)),
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "DreWork",
                style = MaterialTheme.typography.displaySmall,
                color = DreWhite,
            )
            Text(
                text = strings.tagline,
                style = MaterialTheme.typography.titleMedium,
                color = DreCyan,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "by DreStone AI Labs",
                style = MaterialTheme.typography.labelMedium,
                color = DreWhite.copy(alpha = 0.65f),
            )
            Spacer(modifier = Modifier.height(22.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FeatureChip(Icons.Default.LocationOn, "Strict GPS Geofence")
                FeatureChip(Icons.Default.CameraAlt, "Live Camera Selfie")
                FeatureChip(Icons.Default.Payments, "Automated Payroll")
                FeatureChip(Icons.Default.Security, "Multi-Tenant RBAC")
            }

            Spacer(modifier = Modifier.height(26.dp))

            DreWorkCard {
                Text(
                    text = strings.enterpriseSignIn,
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.signInDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = DreTextMuted,
                )
                Spacer(modifier = Modifier.height(18.dp))
                GoogleSignInButton(
                    onAuthSuccess = {
                        authError = null
                        onAuthSuccess()
                    },
                    onAuthError = { err -> authError = err },
                )
                if (!authError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = authError!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = { showPrivacyDialog = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally).testTag("auth_privacy_link"),
                ) {
                    Text("Privacy Policy & Play Data Safety Disclosure", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun FeatureChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Surface(
        color = DreWhite.copy(alpha = 0.1f),
        shape = RoundedCornerShape(50),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = DreCyan, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = DreWhite)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CompanyOnboardingScreen(
    userEmail: String,
    isBusy: Boolean,
    bannerMessage: String?,
    pendingPersonalInvites: List<EmployeeInvite>,
    isSuperAdmin: Boolean,
    onOpenSuperAdminConsole: () -> Unit,
    onChangeLanguage: (AppLanguage) -> Unit,
    onClaimPersonalInvite: (EmployeeInvite) -> Unit,
    onRegisterCompany: (
        companyName: String,
        businessType: String,
        address: String,
        companyEmail: String,
        phone: String,
        gstin: String,
        countryCode: String,
        currencyCode: String,
        branchName: String,
        lat: Double,
        lng: Double,
        radiusMeters: Long,
        workHours: Double,
        divisor: Long,
        otMult: Double,
        ownerSalary: Double,
    ) -> Unit,
    onJoinCompany: (inviteCode: String) -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalDreStrings.current
    val currentLanguage = LocalAppLanguage.current
    var showLanguagePicker by remember { mutableStateOf(false) }
    var tabIndex by remember { mutableIntStateOf(0) }

    var companyName by remember { mutableStateOf("") }
    val businessTypes = listOf(
        "Manufacturing & Factory",
        "Warehouse & Logistics",
        "Construction",
        "Fabrication",
        "Retail",
        "Office / IT",
    )
    var businessType by remember { mutableStateOf(businessTypes.first()) }
    var typeExpanded by remember { mutableStateOf(false) }
    var address by remember { mutableStateOf("") }
    var companyEmail by remember { mutableStateOf(userEmail) }
    var phone by remember { mutableStateOf("") }
    var gstin by remember { mutableStateOf("") }
    val countryCurrencies = listOf("IN" to "INR", "US" to "USD", "AE" to "AED", "EU" to "EUR")
    var countryCode by remember { mutableStateOf("IN") }
    var currencyCode by remember { mutableStateOf("INR") }
    var branchName by remember { mutableStateOf("Head Office") }
    var latText by remember { mutableStateOf("12.9716") }
    var lngText by remember { mutableStateOf("77.5946") }
    var radiusMeters by remember { mutableLongStateOf(100L) }
    var customRadiusText by remember { mutableStateOf("") }
    var workHoursText by remember { mutableStateOf("8.5") }
    var payrollDivisor by remember { mutableLongStateOf(26L) }
    var otMultiplierText by remember { mutableStateOf("1.5") }
    var ownerSalaryText by remember { mutableStateOf("75000") }

    var inviteCode by remember { mutableStateOf("") }
    var gpsStatus by remember { mutableStateOf<String?>(null) }

    if (showLanguagePicker) {
        LanguagePickerDialog(
            selectedLanguage = currentLanguage,
            onSelect = onChangeLanguage,
            onDismiss = { showLanguagePicker = false },
        )
    }

    @SuppressLint("MissingPermission")
    fun fetchCurrentGps() {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        gpsStatus = "Fetching current GPS coordinates..."
        fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    latText = String.format(java.util.Locale.US, "%.6f", loc.latitude)
                    lngText = String.format(java.util.Locale.US, "%.6f", loc.longitude)
                    gpsStatus = "GPS captured (±${loc.accuracy.toInt()}m accuracy)"
                } else {
                    gpsStatus = "GPS unavailable on device. Enter office coordinates manually."
                }
            }
            .addOnFailureListener {
                gpsStatus = "Location error: ${it.localizedMessage}"
            }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) fetchCurrentGps()
        else gpsStatus = "Location permission denied. Enter coordinates manually."
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.widthIn(max = 600.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.welcomeTitle, style = MaterialTheme.typography.headlineMedium)
                    Text("Signed in as $userEmail", style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LanguageSelectorChip(
                        currentLanguage = currentLanguage,
                        onClick = { showLanguagePicker = true },
                        modifier = Modifier.testTag("onboarding_language_chip"),
                    )
                    Spacer(Modifier.width(4.dp))
                    TextButton(onClick = onSignOut, modifier = Modifier.testTag("onboarding_signout_button")) {
                        Text(strings.signOut)
                    }
                }
            }

            if (isSuperAdmin) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenSuperAdminConsole,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("onboarding_superadmin_btn"),
                ) {
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open DreStone Super Admin Console")
                }
            }

            if (!bannerMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(color = DreBlueTint, shape = RoundedCornerShape(12.dp)) {
                    Text(
                        text = bannerMessage,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = DreElectricBlue,
                    )
                }
            }

            if (pendingPersonalInvites.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                pendingPersonalInvites.forEach { inv ->
                    DreWorkCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.MarkEmailRead, contentDescription = null, tint = DreEmerald)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("Pending Invite: ${inv.companyName}", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Role: ${inv.role} • Branch: ${inv.branchName} • Token: ${inv.inviteToken}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = DreTextMuted,
                                    )
                                }
                            }
                            StatusPill("INVITED")
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { onClaimPersonalInvite(inv) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = DreEmerald),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("claim_invite_${inv.inviteToken}"),
                        ) {
                            Text("Accept & Join ${inv.companyName}")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            TabRow(selectedTabIndex = tabIndex) {
                Tab(
                    selected = tabIndex == 0,
                    onClick = { tabIndex = 0 },
                    text = { Text(strings.registerCompanyTab) },
                    modifier = Modifier.testTag("tab_register_company"),
                )
                Tab(
                    selected = tabIndex == 1,
                    onClick = { tabIndex = 1 },
                    text = { Text(strings.joinInviteTab) },
                    modifier = Modifier.testTag("tab_join_company"),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))

            if (tabIndex == 0) {
                DreWorkCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Business, contentDescription = null, tint = DreElectricBlue)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Company & Geofence Setup", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Starts with 14-Day Business Trial (Up to 250 staff)",
                                style = MaterialTheme.typography.labelMedium,
                                color = DreEmerald,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = companyName,
                        onValueChange = { companyName = it },
                        label = { Text("Company Name *") },
                        modifier = Modifier.fillMaxWidth().testTag("company_name_input"),
                        singleLine = true,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    ExposedDropdownMenuBox(
                        expanded = typeExpanded,
                        onExpandedChange = { typeExpanded = it },
                    ) {
                        OutlinedTextField(
                            value = businessType,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Business Type") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(),
                        )
                        ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                            businessTypes.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item) },
                                    onClick = {
                                        businessType = item
                                        typeExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Registered Office Address") },
                        modifier = Modifier.fillMaxWidth().testTag("company_address_input"),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = companyEmail,
                            onValueChange = { companyEmail = it },
                            label = { Text("Company Email") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Phone") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = gstin,
                        onValueChange = { gstin = it.uppercase() },
                        label = { Text("GSTIN / Tax Registration (Optional)") },
                        placeholder = { Text("29ABCDE1234F1Z5") },
                        modifier = Modifier.fillMaxWidth().testTag("company_gstin_input"),
                        singleLine = true,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Country & Payroll Currency", style = MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        countryCurrencies.forEach { (cc, cur) ->
                            FilterChip(
                                selected = countryCode == cc,
                                onClick = {
                                    countryCode = cc
                                    currencyCode = cur
                                },
                                label = { Text("$cc / $cur") },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Primary Branch & GPS Geofence", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = branchName,
                        onValueChange = { branchName = it },
                        label = { Text("Branch Name *") },
                        modifier = Modifier.fillMaxWidth().testTag("branch_name_input"),
                        singleLine = true,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = latText,
                            onValueChange = { latText = it },
                            label = { Text("Latitude") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                        OutlinedTextField(
                            value = lngText,
                            onValueChange = { lngText = it },
                            label = { Text("Longitude") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                                fetchCurrentGps()
                            } else {
                                permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("use_current_gps_button"),
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Capture Current Office GPS")
                    }
                    if (!gpsStatus.isNullOrBlank()) {
                        Text(gpsStatus!!, style = MaterialTheme.typography.bodyMedium, color = DreElectricBlue)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Attendance Radius (Metres)", style = MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(50L, 100L, 200L).forEach { r ->
                            FilterChip(
                                selected = radiusMeters == r && customRadiusText.isBlank(),
                                onClick = {
                                    radiusMeters = r
                                    customRadiusText = ""
                                },
                                label = { Text("${r}m") },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customRadiusText,
                        onValueChange = { customRadiusText = it },
                        label = { Text("Or Custom Radius (50 - 5000m)") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Payroll & Attendance Policies", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = payrollDivisor == 26L,
                            onClick = { payrollDivisor = 26L },
                            label = { Text("26-Day Divisor") },
                        )
                        FilterChip(
                            selected = payrollDivisor == 30L,
                            onClick = { payrollDivisor = 30L },
                            label = { Text("30-Day Divisor") },
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = workHoursText,
                            onValueChange = { workHoursText = it },
                            label = { Text("Work Hrs/Day") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                        OutlinedTextField(
                            value = otMultiplierText,
                            onValueChange = { otMultiplierText = it },
                            label = { Text("OT Multiplier") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = ownerSalaryText,
                        onValueChange = { ownerSalaryText = it },
                        label = { Text("Your Monthly CTC / Salary ($currencyCode)") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            val finalRadius = customRadiusText.toLongOrNull()?.coerceIn(50L, 5000L) ?: radiusMeters
                            onRegisterCompany(
                                companyName.ifBlank { "My Company" },
                                businessType,
                                address.ifBlank { "India" },
                                companyEmail.ifBlank { userEmail },
                                phone,
                                gstin,
                                countryCode,
                                currencyCode,
                                branchName.ifBlank { "Head Office" },
                                latText.toDoubleOrNull() ?: 12.9716,
                                lngText.toDoubleOrNull() ?: 77.5946,
                                finalRadius,
                                workHoursText.toDoubleOrNull() ?: 8.5,
                                payrollDivisor,
                                otMultiplierText.toDoubleOrNull() ?: 1.5,
                                ownerSalaryText.toDoubleOrNull() ?: 75000.0,
                            )
                        },
                        enabled = !isBusy && companyName.trim().length >= 2,
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("register_company_submit"),
                    ) {
                        if (isBusy) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = DreWhite)
                        else Text("Register Company & Start 14-Day Trial")
                    }
                }
            } else {
                DreWorkCard {
                    Text("Join Existing Company", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Enter your personal Invite Token (e.g. INV-84A2F1) or Company Invite Code (e.g. DRW-4821) shared by HR/Owner.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DreTextMuted,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = inviteCode,
                        onValueChange = { inviteCode = it.uppercase() },
                        label = { Text("Invite Token or Company Code") },
                        placeholder = { Text("INV-XXXXXX or DRW-XXXX") },
                        modifier = Modifier.fillMaxWidth().testTag("invite_code_input"),
                        singleLine = true,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { onJoinCompany(inviteCode) },
                        enabled = !isBusy && inviteCode.trim().length >= 4,
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("join_company_submit"),
                    ) {
                        if (isBusy) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = DreWhite)
                        else Text("Join Company Workspace")
                    }
                }
            }
        }
    }
}
