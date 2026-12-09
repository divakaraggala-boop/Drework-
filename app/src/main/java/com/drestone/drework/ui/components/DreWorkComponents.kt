package com.drestone.drework.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drestone.drework.data.SupportTicket
import com.drestone.drework.ui.theme.DreAmberBg
import com.drestone.drework.ui.theme.DreBlueTint
import com.drestone.drework.ui.theme.DreCardBorder
import com.drestone.drework.ui.theme.DreCyan
import com.drestone.drework.ui.theme.DreElectricBlue
import com.drestone.drework.ui.theme.DreEmerald
import com.drestone.drework.ui.theme.DreEmeraldBg
import com.drestone.drework.ui.theme.DreNavy
import com.drestone.drework.ui.theme.DreNavySurface
import com.drestone.drework.ui.theme.DreRose
import com.drestone.drework.ui.theme.DreRoseBg
import com.drestone.drework.ui.theme.DreTextMuted
import com.drestone.drework.ui.theme.DreWhite
import com.drestone.drework.util.AppLanguage
import com.drestone.drework.util.GeofenceUtils
import com.drestone.drework.util.LanguagePhase

@Composable
fun DreWorkCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, DreCardBorder, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun DreWorkHeroBanner(
    title: String,
    subtitle: String,
    badge: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(DreNavy, DreNavySurface, DreElectricBlue.copy(alpha = 0.92f))
                )
            )
            .padding(18.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
                color = DreCyan.copy(alpha = 0.16f),
                shape = RoundedCornerShape(50),
            ) {
                Text(
                    text = badge,
                    color = DreCyan,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                color = DreWhite,
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = DreWhite.copy(alpha = 0.78f),
                style = MaterialTheme.typography.bodyMedium,
            )
            content()
        }
    }
}

@Composable
fun KpiTile(
    label: String,
    value: String,
    accent: Color = DreElectricBlue,
    icon: ImageVector = Icons.Default.CheckCircle,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.border(1.dp, DreCardBorder, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DreWhite),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = DreTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun StatusPill(status: String) {
    val (bg, fg) = when {
        status.contains("PRESENT", true) ||
            status.contains("APPROVED", true) ||
            status.contains("ACTIVE", true) ||
            status.contains("ACCEPTED", true) ||
            status.contains("PAID", true) ||
            status.contains("LOCKED", true) ||
            status.contains("RESOLVED", true) -> DreEmeraldBg to Color(0xFF065F46)

        status.contains("PENDING", true) ||
            status.contains("IN_PROGRESS", true) ||
            status.contains("LATE", true) ||
            status.contains("TRIAL", true) ||
            status.contains("VERIFIED", true) ||
            status.contains("OVERTIME", true) -> DreAmberBg to Color(0xFF92400E)

        status.contains("REJECTED", true) ||
            status.contains("REVOKED", true) ||
            status.contains("FAILED", true) ||
            status.contains("SUSPENDED", true) ||
            status.contains("ABSENT", true) ||
            status.contains("CRITICAL", true) ||
            status.contains("ERROR", true) ||
            status.contains("MISSING", true) ||
            status.contains("OPEN", true) -> DreRoseBg to Color(0xFF991B1B)

        else -> DreBlueTint to DreElectricBlue
    }
    Surface(color = bg, shape = RoundedCornerShape(50)) {
        Text(
            text = status.replace("_", " "),
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun SectionHeading(title: String, trailing: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        if (!trailing.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelMedium,
                color = DreElectricBlue,
            )
        }
    }
}

@Composable
fun EmptyPlaceholderCard(title: String, body: String) {
    DreWorkCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(DreBlueTint),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = DreElectricBlue,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(2.dp))
                Text(body, style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
            }
        }
    }
}

@Composable
fun SelfieThumbImage(
    base64: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(base64) { GeofenceUtils.decodeBase64Bitmap(base64) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, DreCardBorder, RoundedCornerShape(10.dp)),
        )
    } else {
        Box(
            modifier = modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(DreBlueTint),
            contentAlignment = Alignment.Center,
        ) {
            Text("CAM", style = MaterialTheme.typography.labelMedium, color = DreElectricBlue)
        }
    }
}

@Composable
fun LanguageSelectorChip(
    currentLanguage: AppLanguage,
    onClick: () -> Unit,
    darkSurface: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        color = if (darkSurface) DreWhite.copy(alpha = 0.14f) else DreBlueTint,
        shape = RoundedCornerShape(50),
        modifier = modifier.minimumInteractiveComponentSize(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Language,
                contentDescription = "Select Language",
                tint = if (darkSurface) DreCyan else DreElectricBlue,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "${currentLanguage.nativeName} (${currentLanguage.code.uppercase()})",
                style = MaterialTheme.typography.labelMedium,
                color = if (darkSurface) DreWhite else DreElectricBlue,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun LanguagePickerDialog(
    selectedLanguage: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    onDismiss: () -> Unit,
) {
    val phase1 = remember { AppLanguage.entries.filter { it.phase == LanguagePhase.INDIAN } }
    val phase2 = remember { AppLanguage.entries.filter { it.phase == LanguagePhase.INTERNATIONAL } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Language & Region (13 Languages)", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = LanguagePhase.INDIAN.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = DreElectricBlue,
                )
                phase1.forEach { lang ->
                    LanguageOptionRow(lang = lang, selected = lang == selectedLanguage, onClick = {
                        onSelect(lang)
                        onDismiss()
                    })
                }
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = DreCardBorder)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = LanguagePhase.INTERNATIONAL.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = DreElectricBlue,
                )
                phase2.forEach { lang ->
                    LanguageOptionRow(lang = lang, selected = lang == selectedLanguage, onClick = {
                        onSelect(lang)
                        onDismiss()
                    })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun LanguageOptionRow(
    lang: AppLanguage,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = if (selected) DreBlueTint else Color.Transparent,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .testTag("lang_option_${lang.code}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${lang.nativeName} – ${lang.englishName}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) DreElectricBlue else MaterialTheme.colorScheme.onSurface,
                )
                if (lang.isRtl) {
                    Text(
                        text = "Right-to-Left (RTL) layout supported",
                        style = MaterialTheme.typography.labelSmall,
                        color = DreTextMuted,
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = DreElectricBlue,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun SupportTicketCard(
    ticket: SupportTicket,
    modifier: Modifier = Modifier,
) {
    DreWorkCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(ticket.subject, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${ticket.category} • ${ticket.employeeName} (${ticket.companyName})",
                    style = MaterialTheme.typography.labelMedium,
                    color = DreTextMuted,
                )
            }
            StatusPill(ticket.status)
        }
        Spacer(Modifier.height(6.dp))
        Text(ticket.description, style = MaterialTheme.typography.bodyMedium, color = DreTextMuted)
        if (!ticket.adminReply.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Surface(
                color = DreEmeraldBg,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Support Reply: ${ticket.adminReply}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF065F46),
                    modifier = Modifier.padding(10.dp),
                )
            }
        }
    }
}

@Composable
fun PlayDataSafetyDialog(
    onDismiss: () -> Unit,
    onRequestDeletion: (() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Default.Shield, contentDescription = null, tint = DreElectricBlue)
        },
        title = {
            Text("DreWork Privacy & Data Safety")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "DreWork by DreStone AI Labs respects employee and enterprise privacy in compliance with Google Play policies:",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "• Foreground Location Only: GPS coordinates are checked exclusively when you tap Check In or Check Out. Zero background tracking.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DreTextMuted,
                )
                Text(
                    "• Live Camera Verification: Check-in/out selfies are captured only with explicit camera action to prevent proxy attendance.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DreTextMuted,
                )
                Text(
                    "• Zero Third-Party Ad Tracking: Data is isolated per tenant in encrypted Google Cloud Firestore & Firebase App Check.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DreTextMuted,
                )
                Text(
                    "• Account & Data Deletion: Staff or Company Owners may request complete account & record removal at any time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DreTextMuted,
                )
            }
        },
        confirmButton = {
            if (onRequestDeletion != null) {
                Button(
                    onClick = onRequestDeletion,
                    colors = ButtonDefaults.buttonColors(containerColor = DreRose),
                ) {
                    Text("Request Account Deletion")
                }
            } else {
                Button(onClick = onDismiss) { Text("Got It") }
            }
        },
        dismissButton = {
            if (onRequestDeletion != null) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
    )
}
