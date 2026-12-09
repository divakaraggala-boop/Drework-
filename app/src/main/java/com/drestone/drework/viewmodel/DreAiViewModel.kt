package com.drestone.drework.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drestone.drework.data.AttendanceRecord
import com.drestone.drework.data.Company
import com.drestone.drework.data.EmployeeRecord
import com.drestone.drework.data.Payslip
import com.drestone.drework.data.UserRole
import com.drestone.drework.data.WorkRequest
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val AI_TAG = "DreAiViewModel"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface DreAiUiState {
    data object Idle : DreAiUiState
    data object Loading : DreAiUiState
    data class Streaming(val text: String) : DreAiUiState
    data class Success(val text: String) : DreAiUiState
    data class Error(val message: String) : DreAiUiState
}

data class DreAiChatTurn(
    val isUser: Boolean,
    val text: String,
)

class DreAiViewModel : ViewModel() {

    private val systemPrompt = content {
        text(
            """
            You are DreAI, the workforce analytics assistant for DreWork by DreStone AI Labs.
            GOVERNANCE RULES (STRICT):
            1. You are strictly read-only. You MUST NEVER claim to approve leave/comp-off/overtime/corrections or modify attendance or payroll salaries. If asked to approve or edit records, instruct the authorized Supervisor, HR, or Owner to perform the action in the Approvals or Payroll panel.
            2. Answer strictly using the live scoped JSON/summary context provided with the user's question. Do not invent employees, branches, or salary figures.
            3. Respect role scope: only discuss metrics visible to the user's active role.
            4. Be concise, practical, and executive-ready with INR (₹) formatting for payroll figures.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val _uiState = MutableStateFlow<DreAiUiState>(DreAiUiState.Idle)
    val uiState: StateFlow<DreAiUiState> = _uiState.asStateFlow()

    private val _history = MutableStateFlow<List<DreAiChatTurn>>(emptyList())
    val history: StateFlow<List<DreAiChatTurn>> = _history.asStateFlow()

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(AI_TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun askDreAi(
        question: String,
        activeRole: UserRole,
        company: Company?,
        employees: List<EmployeeRecord>,
        attendance: List<AttendanceRecord>,
        requests: List<WorkRequest>,
        payslips: List<Payslip>,
    ) {
        val trimmed = question.trim()
        if (trimmed.isBlank()) return

        val contextSummary = buildScopedContext(
            activeRole = activeRole,
            company = company,
            employees = employees,
            attendance = attendance,
            requests = requests,
            payslips = payslips,
        )
        val fullPrompt = "$contextSummary\n\nUser Question: $trimmed"

        _history.value = _history.value + DreAiChatTurn(isUser = true, text = trimmed)

        viewModelScope.launch {
            _uiState.value = DreAiUiState.Loading
            val startMs = System.currentTimeMillis()
            var fallbackUsed = false
            try {
                val fullText = runWithFallback { model ->
                    if (model == fallbackModel) fallbackUsed = true
                    val buffer = StringBuilder()
                    model.generateContentStream(fullPrompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            _uiState.value = DreAiUiState.Streaming(buffer.toString())
                        }
                    }
                    buffer.toString()
                }
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                com.drestone.drework.security.ProductionMonitor.recordAiCall(
                    companyId = company?.id ?: "PLATFORM",
                    latencyMs = elapsed,
                    usedFallback = fallbackUsed,
                    succeeded = fullText.isNotBlank(),
                )
                if (fullText.isNotBlank()) {
                    _history.value = _history.value + DreAiChatTurn(isUser = false, text = fullText)
                    _uiState.value = DreAiUiState.Success(fullText)
                } else {
                    _uiState.value = DreAiUiState.Error("DreAI returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                com.drestone.drework.security.ProductionMonitor.recordAiCall(
                    companyId = company?.id ?: "PLATFORM",
                    latencyMs = elapsed,
                    usedFallback = fallbackUsed,
                    succeeded = false,
                )
                Log.e(AI_TAG, "DreAI timed out after fallback", e)
                _uiState.value = DreAiUiState.Error("DreAI timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                com.drestone.drework.security.ProductionMonitor.recordAiCall(
                    companyId = company?.id ?: "PLATFORM",
                    latencyMs = elapsed,
                    usedFallback = fallbackUsed,
                    succeeded = false,
                )
                Log.e(AI_TAG, "DreAI generation failed", e)
                _uiState.value = DreAiUiState.Error(e.localizedMessage ?: "DreAI request failed.")
            }
        }
    }

    private fun buildScopedContext(
        activeRole: UserRole,
        company: Company?,
        employees: List<EmployeeRecord>,
        attendance: List<AttendanceRecord>,
        requests: List<WorkRequest>,
        payslips: List<Payslip>,
    ): String {
        val totalGross = payslips.sumOf { it.grossSalary }
        val totalNet = payslips.sumOf { it.netSalary }
        val otMinutes = attendance.sumOf { it.overtimeMinutes }
        val lateCount = attendance.count { it.status == "LATE" }
        val missingOut = attendance.count { it.checkOutIso.isNullOrBlank() }
        val pendingReqs = requests.count { it.status.startsWith("PENDING") }

        val attendanceSample = attendance.take(15).joinToString("; ") {
            "${it.dateIso} ${it.employeeName}: ${it.status}, dist=${it.checkInDistanceMeters.toInt()}m, worked=${it.workedMinutes}m, ot=${it.overtimeMinutes}m"
        }
        val payslipSample = payslips.take(10).joinToString("; ") {
            "${it.monthLabel} ${it.employeeName}: gross=₹${it.grossSalary.toInt()}, net=₹${it.netSalary.toInt()}, status=${it.payrollStatus}"
        }

        return """
            LIVE SCOPED WORKFORCE CONTEXT:
            Role: ${activeRole.name}
            Company: ${company?.companyName ?: "Unassigned"} (${company?.businessType ?: "-"}), Divisor=${company?.payrollDivisor ?: 26}d, OT_Multiplier=${company?.overtimeMultiplier ?: 1.5}x
            Employees Visible: ${employees.size}
            Attendance Records Visible: ${attendance.size} (Late=$lateCount, MissingCheckOut=$missingOut, TotalOTMinutes=$otMinutes)
            Pending Requests: $pendingReqs
            Payslips Visible: ${payslips.size} (TotalGross=₹${totalGross.toInt()}, TotalNet=₹${totalNet.toInt()})
            Recent Attendance: $attendanceSample
            Recent Payslips: $payslipSample
        """.trimIndent()
    }
}
