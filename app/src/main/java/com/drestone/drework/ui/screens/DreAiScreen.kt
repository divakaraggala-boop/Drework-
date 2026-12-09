package com.drestone.drework.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drestone.drework.data.UserRole
import com.drestone.drework.ui.components.DreWorkHeroBanner
import com.drestone.drework.ui.theme.DreBlueTint
import com.drestone.drework.ui.theme.DreCyan
import com.drestone.drework.ui.theme.DreElectricBlue
import com.drestone.drework.ui.theme.DreNavy
import com.drestone.drework.ui.theme.DreRose
import com.drestone.drework.ui.theme.DreRoseBg
import com.drestone.drework.ui.theme.DreTextMuted
import com.drestone.drework.ui.theme.DreWhite
import com.drestone.drework.viewmodel.DreAiUiState
import com.drestone.drework.viewmodel.DreAiViewModel
import com.drestone.drework.viewmodel.DreWorkWorkspaceState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DreAiScreen(
    aiViewModel: DreAiViewModel,
    workspaceState: DreWorkWorkspaceState,
    activeRole: UserRole,
) {
    val uiState by aiViewModel.uiState.collectAsStateWithLifecycle()
    val history by aiViewModel.history.collectAsStateWithLifecycle()
    var prompt by remember { mutableStateOf("") }

    val quickPrompts = listOf(
        "Summarize attendance & late arrivals",
        "Analyze overtime & payroll expense",
        "Flag missing check-outs & GPS risks",
        "Draft monthly HR summary report",
    )

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                DreWorkHeroBanner(
                    badge = "DREAI • FIREBASE AI LOGIC (READ-ONLY)",
                    title = "Workforce Intelligence",
                    subtitle = "Scoped to ${workspaceState.activeCompany?.companyName ?: "your workspace"} (${activeRole.label}). AI cannot approve requests or alter payroll.",
                ) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = DreCyan, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Zero-trust governance active",
                            style = MaterialTheme.typography.labelMedium,
                            color = DreCyan,
                        )
                    }
                }
            }

            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    quickPrompts.forEach { qp ->
                        AssistChip(
                            onClick = {
                                aiViewModel.askDreAi(
                                    question = qp,
                                    activeRole = activeRole,
                                    company = workspaceState.activeCompany,
                                    employees = workspaceState.employees,
                                    attendance = workspaceState.attendance,
                                    requests = workspaceState.requests,
                                    payslips = workspaceState.payslips,
                                )
                            },
                            label = { Text(qp) },
                            leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        )
                    }
                }
            }

            items(history) { turn ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (turn.isUser) Arrangement.End else Arrangement.Start,
                ) {
                    Surface(
                        color = if (turn.isUser) DreElectricBlue else DreWhite,
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(0.9f),
                    ) {
                        Text(
                            text = turn.text,
                            color = if (turn.isUser) DreWhite else DreNavy,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

            when (val s = uiState) {
                DreAiUiState.Loading -> item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("DreAI is analyzing live workforce metrics...", style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
                    }
                }
                is DreAiUiState.Streaming -> item {
                    Surface(color = DreBlueTint, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(0.92f)) {
                        Text(s.text, style = MaterialTheme.typography.bodyLarge, color = DreNavy, modifier = Modifier.padding(14.dp))
                    }
                }
                is DreAiUiState.Error -> item {
                    Surface(color = DreRoseBg, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(s.message, color = DreRose, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                    }
                }
                else -> {}
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                placeholder = { Text("Ask DreAI about attendance, OT, or payroll...") },
                modifier = Modifier.weight(1f).testTag("dreai_prompt_input"),
                singleLine = true,
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(DreElectricBlue),
                contentAlignment = Alignment.Center,
            ) {
                IconButton(
                    onClick = {
                        val q = prompt
                        prompt = ""
                        aiViewModel.askDreAi(
                            question = q,
                            activeRole = activeRole,
                            company = workspaceState.activeCompany,
                            employees = workspaceState.employees,
                            attendance = workspaceState.attendance,
                            requests = workspaceState.requests,
                            payslips = workspaceState.payslips,
                        )
                    },
                    enabled = prompt.isNotBlank() && uiState !is DreAiUiState.Loading,
                    modifier = Modifier.testTag("dreai_send_button"),
                ) {
                    Icon(Icons.Default.Send, contentDescription = "Send to DreAI", tint = DreWhite)
                }
            }
        }
    }
}
