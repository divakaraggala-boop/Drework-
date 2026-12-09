package com.drestone.drework.security

import android.os.Build
import android.util.Log
import com.drestone.drework.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

data class RuntimeHealthMetrics(
    val firestoreErrors: Int = 0,
    val geofenceBlocks: Int = 0,
    val mockGpsBlocks: Int = 0,
    val aiRequestsTotal: Int = 0,
    val aiFallbacksUsed: Int = 0,
    val lastAiLatencyMs: Long = 0L,
    val appVersion: String = BuildConfig.VERSION_NAME,
    val osApi: Int = Build.VERSION.SDK_INT,
)

object ProductionMonitor {
    private const val TAG = "DreWorkMonitor"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val firestoreErrorCount = AtomicInteger(0)
    private val geofenceBlockCount = AtomicInteger(0)
    private val mockGpsBlockCount = AtomicInteger(0)
    private val aiTotalCount = AtomicInteger(0)
    private val aiFallbackCount = AtomicInteger(0)

    private val _metrics = MutableStateFlow(RuntimeHealthMetrics())
    val metrics: StateFlow<RuntimeHealthMetrics> = _metrics.asStateFlow()

    @Volatile
    private var firestoreRef: FirebaseFirestore? = null

    fun attachFirestore(db: FirebaseFirestore) {
        firestoreRef = db
    }

    fun recordFirestoreError(companyId: String = "PLATFORM", message: String) {
        val count = firestoreErrorCount.incrementAndGet()
        publishState(lastLatency = _metrics.value.lastAiLatencyMs)
        Log.e(TAG, "Firestore error #$count: $message")
        persistEvent(companyId, "FIRESTORE_ERROR", "ERROR", message, 0L)
    }

    fun recordGeofenceBlock(companyId: String, distanceMeters: Double, maxRadiusMeters: Long) {
        geofenceBlockCount.incrementAndGet()
        publishState(lastLatency = _metrics.value.lastAiLatencyMs)
        persistEvent(
            companyId = companyId,
            eventType = "GEOFENCE_BLOCK",
            severity = "WARN",
            message = "Check-in/out blocked outside geofence (${distanceMeters.toInt()}m > ${maxRadiusMeters}m)",
            latencyMs = 0L,
        )
    }

    fun recordMockGpsAttempt(companyId: String) {
        mockGpsBlockCount.incrementAndGet()
        publishState(lastLatency = _metrics.value.lastAiLatencyMs)
        persistEvent(
            companyId = companyId,
            eventType = "MOCK_GPS_DETECTED",
            severity = "CRITICAL",
            message = "Blocked spoofed/mock GPS provider attempt during attendance verification.",
            latencyMs = 0L,
        )
    }

    fun recordAiCall(companyId: String = "PLATFORM", latencyMs: Long, usedFallback: Boolean, succeeded: Boolean) {
        aiTotalCount.incrementAndGet()
        if (usedFallback) aiFallbackCount.incrementAndGet()
        publishState(lastLatency = latencyMs)
        persistEvent(
            companyId = companyId.ifBlank { "PLATFORM" },
            eventType = if (usedFallback) "AI_FALLBACK" else "AI_LATENCY",
            severity = if (succeeded) "INFO" else "ERROR",
            message = "DreAI stream ${if (succeeded) "succeeded" else "failed"} in ${latencyMs}ms (fallback=$usedFallback)",
            latencyMs = latencyMs,
        )
    }

    fun recordOperationalEvent(companyId: String, eventType: String, message: String) {
        persistEvent(companyId.ifBlank { "PLATFORM" }, eventType, "INFO", message, 0L)
    }

    private fun publishState(lastLatency: Long) {
        _metrics.value = RuntimeHealthMetrics(
            firestoreErrors = firestoreErrorCount.get(),
            geofenceBlocks = geofenceBlockCount.get(),
            mockGpsBlocks = mockGpsBlockCount.get(),
            aiRequestsTotal = aiTotalCount.get(),
            aiFallbacksUsed = aiFallbackCount.get(),
            lastAiLatencyMs = lastLatency,
            appVersion = BuildConfig.VERSION_NAME,
            osApi = Build.VERSION.SDK_INT,
        )
    }

    private fun persistEvent(
        companyId: String,
        eventType: String,
        severity: String,
        message: String,
        latencyMs: Long,
    ) {
        val db = firestoreRef ?: return
        val uid = Firebase.auth.currentUser?.uid ?: return
        scope.launch {
            try {
                val id = "tel_${UUID.randomUUID().toString().take(8)}"
                db.collection("telemetry_events").document(id).set(
                    mapOf(
                        "companyId" to companyId.ifBlank { "PLATFORM" }.take(120),
                        "actorUid" to uid,
                        "eventType" to eventType.take(64),
                        "severity" to severity,
                        "message" to message.take(400),
                        "latencyMs" to latencyMs.coerceAtLeast(0L),
                        "appVersion" to BuildConfig.VERSION_NAME.take(32),
                        "osApi" to Build.VERSION.SDK_INT,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } catch (e: Exception) {
                Log.w(TAG, "Telemetry write skipped: ${e.localizedMessage}")
            }
        }
    }
}
