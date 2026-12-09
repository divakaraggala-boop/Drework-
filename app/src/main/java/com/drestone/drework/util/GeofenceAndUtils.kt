package com.drestone.drework.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.location.Location
import android.os.Build
import android.util.Base64
import androidx.core.content.FileProvider
import com.drestone.drework.data.AttendanceRecord
import com.drestone.drework.data.Company
import com.drestone.drework.data.Payslip
import com.drestone.drework.data.PlatformLedgerEntry
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object GeofenceUtils {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_METERS * c
    }

    fun isMockLocation(location: Location): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            location.isMock
        } else {
            @Suppress("DEPRECATION")
            location.isFromMockProvider
        }
    }

    fun formatCurrencyInr(amount: Double): String {
        val formatter = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
        formatter.maximumFractionDigits = 0
        return formatter.format(amount)
    }

    fun todayDateIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun currentMonthKey(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun currentMonthLabel(): String = SimpleDateFormat("MMMM yyyy", Locale.US).format(Date())

    fun nowTimeIso(): String = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

    fun encodeSelfieThumbnail(file: File, isFrontCamera: Boolean = true): String {
        val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return ""
        val maxDim = 240f
        val scale = minOf(maxDim / raw.width, maxDim / raw.height, 1f)
        val matrix = Matrix().apply {
            postScale(if (isFrontCamera) -scale else scale, scale)
        }
        val scaled = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 65, out)
        if (scaled != raw) scaled.recycle()
        raw.recycle()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    fun decodeBase64Bitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}

object ExportUtils {
    fun sharePayslipPdf(context: Context, company: Company?, payslip: Payslip): Result<Unit> {
        return try {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val pdfFile = File(dir, "DreWork_Payslip_${payslip.employeeCode}_${payslip.monthKey}.pdf")
            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = document.startPage(pageInfo)
            val canvas: Canvas = page.canvas

            val headerPaint = Paint().apply {
                color = Color.parseColor("#071124")
                style = Paint.Style.FILL
            }
            canvas.drawRect(0f, 0f, 595f, 110f, headerPaint)

            val whiteTitle = Paint().apply {
                color = Color.WHITE
                textSize = 22f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val cyanSub = Paint().apply {
                color = Color.parseColor("#00D2FF")
                textSize = 12f
                isAntiAlias = true
            }
            val labelPaint = Paint().apply {
                color = Color.parseColor("#64748B")
                textSize = 11f
                isAntiAlias = true
            }
            val valuePaint = Paint().apply {
                color = Color.parseColor("#0B1528")
                textSize = 12f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#E2E8F0")
                strokeWidth = 1f
            }

            canvas.drawText(company?.companyName?.ifBlank { "DreWork Enterprise" } ?: "DreWork Enterprise", 36f, 44f, whiteTitle)
            canvas.drawText("MONTHLY PAYSLIP • ${payslip.monthLabel.uppercase()} • Powered by DreWork (DreStone AI Labs)", 36f, 68f, cyanSub)
            canvas.drawText("Status: ${payslip.payrollStatus}", 36f, 88f, cyanSub)

            var y = 148f
            canvas.drawText("Employee Name", 36f, y, labelPaint)
            canvas.drawText(payslip.employeeName, 170f, y, valuePaint)
            canvas.drawText("Employee ID", 340f, y, labelPaint)
            canvas.drawText(payslip.employeeCode, 430f, y, valuePaint)
            y += 22f
            canvas.drawText("Department", 36f, y, labelPaint)
            canvas.drawText(payslip.department.ifBlank { "Operations" }, 170f, y, valuePaint)
            canvas.drawText("Payable Days", 340f, y, labelPaint)
            canvas.drawText("${payslip.payableDays} days", 430f, y, valuePaint)
            y += 22f
            canvas.drawText("Present / Paid Leave", 36f, y, labelPaint)
            canvas.drawText("${payslip.presentDays} / ${payslip.paidLeaveDays} days", 170f, y, valuePaint)
            canvas.drawText("Overtime Hours", 340f, y, labelPaint)
            canvas.drawText("${payslip.overtimeHours} hrs", 430f, y, valuePaint)

            y += 20f
            canvas.drawLine(36f, y, 559f, y, linePaint)
            y += 28f

            canvas.drawText("EARNINGS", 36f, y, valuePaint)
            canvas.drawText("DEDUCTIONS", 320f, y, valuePaint)
            y += 24f

            val earnings = listOf(
                "Basic Salary" to payslip.basicSalary,
                "HRA" to payslip.hraAmount,
                "Allowances" to payslip.allowancesAmount,
                "Overtime Pay" to payslip.overtimePay,
                "Incentive / Bonus" to payslip.incentiveBonus,
            )
            val deductions = listOf(
                "PF Contribution" to payslip.pfDeduction,
                "ESI" to payslip.esiDeduction,
                "Professional Tax" to payslip.professionalTax,
                "TDS" to payslip.tdsDeduction,
                "Advances & Penalties" to (payslip.advanceDeduction + payslip.latePenaltyDeduction),
            )

            for (i in earnings.indices) {
                canvas.drawText(earnings[i].first, 36f, y, labelPaint)
                canvas.drawText(GeofenceUtils.formatCurrencyInr(earnings[i].second), 210f, y, valuePaint)
                canvas.drawText(deductions[i].first, 320f, y, labelPaint)
                canvas.drawText(GeofenceUtils.formatCurrencyInr(deductions[i].second), 485f, y, valuePaint)
                y += 22f
            }

            y += 12f
            canvas.drawLine(36f, y, 559f, y, linePaint)
            y += 28f
            canvas.drawText("Gross Earnings: ${GeofenceUtils.formatCurrencyInr(payslip.grossSalary)}", 36f, y, valuePaint)
            val netPaint = Paint().apply {
                color = Color.parseColor("#1D6BFF")
                textSize = 18f
                isFakeBoldText = true
                isAntiAlias = true
            }
            canvas.drawText("NET PAY: ${GeofenceUtils.formatCurrencyInr(payslip.netSalary)}", 320f, y, netPaint)

            document.finishPage(page)
            FileOutputStream(pdfFile).use { document.writeTo(it) }
            document.close()

            shareFile(context, pdfFile, "application/pdf", "Share Payslip PDF")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareInvoicePdf(context: Context, entry: PlatformLedgerEntry): Result<Unit> {
        return try {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val pdfFile = File(dir, "DreWork_Invoice_${entry.invoiceNumber}.pdf")
            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            val headerPaint = Paint().apply { color = Color.parseColor("#071124") }
            canvas.drawRect(0f, 0f, 595f, 110f, headerPaint)
            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 22f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val subPaint = Paint().apply {
                color = Color.parseColor("#00D2FF")
                textSize = 12f
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#0B1528")
                textSize = 14f
                isAntiAlias = true
            }
            canvas.drawText("DreStone AI Labs • DreWork SaaS Invoice", 36f, 48f, titlePaint)
            canvas.drawText("Invoice #${entry.invoiceNumber} • ${entry.billingMonth}", 36f, 76f, subPaint)

            canvas.drawText("Billed To: ${entry.companyName}", 36f, 160f, bodyPaint)
            if (entry.gstin.isNotBlank()) {
                canvas.drawText("Customer GSTIN: ${entry.gstin}", 36f, 186f, bodyPaint)
            }
            canvas.drawText("Subscription Plan: ${entry.planName} (${entry.billingCycle})", 36f, 214f, bodyPaint)
            if (entry.subtotalInr > 0) {
                canvas.drawText("Subtotal: ${GeofenceUtils.formatCurrencyInr(entry.subtotalInr)}", 36f, 242f, bodyPaint)
                canvas.drawText("GST (18%): ${GeofenceUtils.formatCurrencyInr(entry.gstAmountInr)}", 36f, 270f, bodyPaint)
            }
            canvas.drawText("Total Amount: ${GeofenceUtils.formatCurrencyInr(entry.amountInr)}", 36f, 300f, bodyPaint)
            canvas.drawText("Payment Method: ${entry.paymentMethod} • Ref: ${entry.transactionRef.ifBlank { entry.invoiceNumber }}", 36f, 330f, bodyPaint)
            canvas.drawText("Payment Status: ${entry.paymentStatus}", 36f, 360f, bodyPaint)

            document.finishPage(page)
            FileOutputStream(pdfFile).use { document.writeTo(it) }
            document.close()
            shareFile(context, pdfFile, "application/pdf", "Share Subscription Invoice PDF")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareEmployeeInvite(
        context: Context,
        companyName: String,
        inviteCodeOrToken: String,
        roleLabel: String,
        branchName: String,
        invitedEmail: String? = null,
    ) {
        val text = buildString {
            appendLine("You're invited to join $companyName on DreWork (by DreStone AI Labs).")
            appendLine("Role: $roleLabel • Branch: $branchName")
            if (!invitedEmail.isNullOrBlank()) {
                appendLine("Sign in with Google email: $invitedEmail")
            }
            appendLine("Invite Code / Token: $inviteCodeOrToken")
            append("Open DreWork -> Sign in with Google -> Enter code $inviteCodeOrToken to activate your workspace.")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "DreWork Invitation - $companyName")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(intent, "Share Employee Invitation").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun exportAttendanceCsv(context: Context, companyName: String, records: List<AttendanceRecord>): Result<Unit> {
        return try {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val csvFile = File(dir, "DreWork_Attendance_${GeofenceUtils.todayDateIso()}.csv")
            val sb = StringBuilder()
            sb.appendLine("Company,Date,EmployeeCode,EmployeeName,Branch,Shift,Status,CheckIn,CheckOut,DistanceMeters,WorkedMinutes,OvertimeMinutes,Verified")
            records.forEach { r ->
                val safeName = r.employeeName.replace(",", " ")
                val safeBranch = r.branchName.replace(",", " ")
                sb.appendLine("${companyName.replace(",", " ")},${r.dateIso},${r.employeeCode},$safeName,$safeBranch,${r.shiftName},${r.status},${r.checkInIso},${r.checkOutIso ?: ""},${r.checkInDistanceMeters.toInt()},${r.workedMinutes},${r.overtimeMinutes},${r.verifiedBySupervisor}")
            }
            csvFile.writeText(sb.toString())
            shareFile(context, csvFile, "text/csv", "Export Attendance Report CSV")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
