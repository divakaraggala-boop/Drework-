package com.drestone.drework.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.drestone.drework.data.Branch
import com.drestone.drework.ui.theme.DreAmber
import com.drestone.drework.ui.theme.DreEmerald
import com.drestone.drework.ui.theme.DreEmeraldBg
import com.drestone.drework.ui.theme.DreNavy
import com.drestone.drework.ui.theme.DreRose
import com.drestone.drework.ui.theme.DreRoseBg
import com.drestone.drework.ui.theme.DreTextMuted
import com.drestone.drework.ui.theme.DreWhite
import com.drestone.drework.util.GeofenceUtils
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.io.File

private sealed interface GeofenceCheckState {
    data object CheckingPermissions : GeofenceCheckState
    data object FetchingGps : GeofenceCheckState
    data class InsideReadyForSelfie(
        val lat: Double,
        val lng: Double,
        val accuracy: Double,
        val distanceMeters: Double,
    ) : GeofenceCheckState

    data class Blocked(
        val title: String,
        val reason: String,
        val failureContext: String,
    ) : GeofenceCheckState
}

@Composable
fun LiveAttendanceDialog(
    isCheckOut: Boolean,
    branch: Branch,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onCapturedAndVerified: (
        lat: Double,
        lng: Double,
        accuracyMeters: Double,
        mockDetected: Boolean,
        selfieThumbBase64: String,
    ) -> Unit,
    onSubmitCorrectionFallback: (reason: String, failureContext: String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var checkState by remember { mutableStateOf<GeofenceCheckState>(GeofenceCheckState.CheckingPermissions) }
    var correctionReason by remember { mutableStateOf("") }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var capturingPhoto by remember { mutableStateOf(false) }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    @SuppressLint("MissingPermission")
    fun verifyGps() {
        checkState = GeofenceCheckState.FetchingGps
        val fused = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
            .addOnSuccessListener { loc: Location? ->
                if (loc == null) {
                    checkState = GeofenceCheckState.Blocked(
                        title = "GPS Signal Unavailable",
                        reason = "Unable to verify your live GPS coordinates. Attendance cannot be recorded silently.",
                        failureContext = "GPS null during ${if (isCheckOut) "Check-Out" else "Check-In"} at ${branch.name}",
                    )
                    return@addOnSuccessListener
                }
                if (GeofenceUtils.isMockLocation(loc)) {
                    checkState = GeofenceCheckState.Blocked(
                        title = "Mock GPS Detected",
                        reason = "Suspicious location spoofing detected on this device. Attendance is blocked and flagged.",
                        failureContext = "Mock GPS blocked at ${branch.name}",
                    )
                    return@addOnSuccessListener
                }
                val distance = GeofenceUtils.haversineMeters(loc.latitude, loc.longitude, branch.latitude, branch.longitude)
                if (branch.strictGeofence && distance > branch.geofenceRadiusMeters) {
                    checkState = GeofenceCheckState.Blocked(
                        title = "Outside Office Geofence",
                        reason = "You are ${distance.toInt()}m away from ${branch.name}. Approved radius is ${branch.geofenceRadiusMeters}m.",
                        failureContext = "Outside geofence (${distance.toInt()}m > ${branch.geofenceRadiusMeters}m) at ${branch.name}",
                    )
                } else {
                    checkState = GeofenceCheckState.InsideReadyForSelfie(
                        lat = loc.latitude,
                        lng = loc.longitude,
                        accuracy = loc.accuracy.toDouble(),
                        distanceMeters = distance,
                    )
                }
            }
            .addOnFailureListener { err ->
                checkState = GeofenceCheckState.Blocked(
                    title = "GPS Verification Failed",
                    reason = err.localizedMessage ?: "Location services timed out.",
                    failureContext = "GPS error: ${err.localizedMessage ?: "timeout"}",
                )
            }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val locOk = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val camOk = results[Manifest.permission.CAMERA] == true
        when {
            !locOk -> checkState = GeofenceCheckState.Blocked(
                title = "Location Permission Required",
                reason = "Strict GPS verification requires location permission. Grant permission or submit a correction request.",
                failureContext = "Location permission denied",
            )
            !camOk -> checkState = GeofenceCheckState.Blocked(
                title = "Live Camera Required",
                reason = "Gallery uploads are disabled. Live camera selfie is mandatory for attendance.",
                failureContext = "Camera permission denied",
            )
            else -> verifyGps()
        }
    }

    LaunchedEffect(Unit) {
        val hasLoc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (hasLoc && hasCam) {
            verifyGps()
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.CAMERA,
                )
            )
        }
    }

    Dialog(
        onDismissRequest = { if (!isSubmitting && !capturingPhoto) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = DreWhite,
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = if (isCheckOut) "Strict GPS Check-Out" else "Strict GPS Check-In",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            text = "${branch.name} • Max ${branch.geofenceRadiusMeters}m",
                            style = MaterialTheme.typography.bodyMedium,
                            color = DreTextMuted,
                        )
                    }
                    IconButton(onClick = onDismiss, enabled = !isSubmitting) {
                        Icon(Icons.Default.Close, contentDescription = "Close Attendance Dialog")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                when (val s = checkState) {
                    GeofenceCheckState.CheckingPermissions,
                    GeofenceCheckState.FetchingGps -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator()
                                Spacer(modifier = Modifier.height(12.dp))
                                Icon(Icons.Default.GpsFixed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Verifying office GPS geofence & device integrity...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = DreTextMuted,
                                )
                            }
                        }
                    }

                    is GeofenceCheckState.InsideReadyForSelfie -> {
                        Surface(color = DreEmeraldBg, shape = RoundedCornerShape(12.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = DreEmerald)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Inside ${branch.name} geofence (${s.distanceMeters.toInt()}m / ${branch.geofenceRadiusMeters}m)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = DreNavy,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(280.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(DreNavy),
                        ) {
                            val previewView = remember { PreviewView(context) }
                            DisposableEffect(lifecycleOwner) {
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                                val executor = ContextCompat.getMainExecutor(context)
                                cameraProviderFuture.addListener({
                                    try {
                                        val provider = cameraProviderFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.setSurfaceProvider(previewView.surfaceProvider)
                                        }
                                        provider.unbindAll()
                                        provider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_FRONT_CAMERA,
                                            preview,
                                            imageCapture,
                                        )
                                    } catch (e: Exception) {
                                        cameraError = "Live camera unavailable: ${e.localizedMessage}"
                                    }
                                }, executor)
                                onDispose {
                                    try {
                                        cameraProviderFuture.get().unbindAll()
                                    } catch (_: Exception) {
                                    }
                                }
                            }
                            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                        }

                        if (!cameraError.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(cameraError!!, color = DreRose, style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Gallery uploads disabled. Capture a fresh live selfie to complete attendance.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = DreTextMuted,
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = {
                                capturingPhoto = true
                                val dir = File(context.cacheDir, "selfies").apply { mkdirs() }
                                val outFile = File(dir, "selfie_${System.currentTimeMillis()}.jpg")
                                val opts = ImageCapture.OutputFileOptions.Builder(outFile).build()
                                imageCapture.takePicture(
                                    opts,
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageSavedCallback {
                                        override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                            val b64 = GeofenceUtils.encodeSelfieThumbnail(outFile, true)
                                            outFile.delete()
                                            capturingPhoto = false
                                            if (b64.isBlank()) {
                                                cameraError = "Failed to process captured selfie."
                                            } else {
                                                onCapturedAndVerified(s.lat, s.lng, s.accuracy, false, b64)
                                            }
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            capturingPhoto = false
                                            cameraError = "Camera capture failed: ${exception.message}"
                                        }
                                    },
                                )
                            },
                            enabled = !isSubmitting && !capturingPhoto,
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("capture_selfie_submit"),
                        ) {
                            if (capturingPhoto || isSubmitting) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = DreWhite)
                            } else {
                                Icon(Icons.Default.CameraAlt, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isCheckOut) "Capture Selfie & Check Out" else "Capture Selfie & Check In")
                            }
                        }

                        if (!cameraError.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    onSubmitCorrectionFallback(
                                        "Camera capture failed while inside geofence (${s.distanceMeters.toInt()}m).",
                                        cameraError ?: "Camera hardware failure",
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().testTag("camera_fallback_correction_btn"),
                            ) {
                                Text("Route to Attendance Correction Request")
                            }
                        }
                    }

                    is GeofenceCheckState.Blocked -> {
                        Surface(color = DreRoseBg, shape = RoundedCornerShape(14.dp)) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = DreRose)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(s.title, style = MaterialTheme.typography.titleMedium, color = DreRose)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(s.reason, style = MaterialTheme.typography.bodyMedium, color = DreNavy)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { verifyGps() },
                            modifier = Modifier.fillMaxWidth().testTag("retry_gps_button"),
                        ) {
                            Text("Retry GPS Verification")
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "On a field assignment or experiencing GPS drift? Submit an audited Attendance Correction Request:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = DreTextMuted,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = correctionReason,
                            onValueChange = { correctionReason = it },
                            label = { Text("Reason for HR / Supervisor Review") },
                            modifier = Modifier.fillMaxWidth().testTag("blocked_correction_reason"),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                onSubmitCorrectionFallback(
                                    correctionReason.ifBlank { "Unable to verify geofence at site (${s.title})." },
                                    s.failureContext,
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DreAmber),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_blocked_correction"),
                        ) {
                            Text("Submit Correction Request", color = DreNavy)
                        }
                    }
                }
            }
        }
    }
}
