package com.altomedia.pointask

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminReportsScreen(bundle: AdminBundle, period: Int, onPeriod: (Int) -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf("") }
    var customStart by remember { mutableStateOf("") }
    var customEnd by remember { mutableStateOf("") }
    var showAllTop by remember { mutableStateOf(false) }
    val users = bundle.users
    val now = System.currentTimeMillis()
    val startMs = if (period == 0) parseReportDate(customStart) ?: (now - 14 * 86_400_000L) else now - period * 86_400_000L
    val endMs = if (period == 0) (parseReportDate(customEnd) ?: now).coerceAtLeast(startMs) else now
    val dayCount = (((endMs - startMs) / 86_400_000L).toInt() + 1).coerceIn(1, 365)
    val newUsers = users.count { it.createdAt in startMs..endMs }
    val top = users.sortedByDescending { it.points }.take(if (showAllTop) 50 else 10)
    val dates = (0 until dayCount).map { offset -> Rewards.wibDate(startMs + offset * 86_400_000L) }
    val growth = dates.map { (bundle.dailyUsers[it] ?: 0L).toFloat() }
    val activity = dates.map { (bundle.dailyTransactions[it] ?: 0L).toFloat() }
    val taskValues = dates.map { (bundle.dailyTasks[it] ?: 0L).toFloat() }
    val bonusValues = dates.map { (bundle.dailyBonus[it] ?: 0L).toFloat() }
    val distribution = listOf(
        "Check-in" to users.sumOf { it.checkins },
        "Task" to users.sumOf { it.tasksDone },
        "Referral" to bundle.referrals.count { it.status == "success" }.toLong(),
        "Penukaran" to bundle.totals.redeemed,
    )

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        contentPadding = PaddingValues(vertical = 9.dp),
    ) {
        item { AdminSectionTitle("Laporan & Analitik", "Statistik aktual dari database PoinTask") }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(7, 30, 90).forEach { p -> AdminChip("$p Hari", period == p) { onPeriod(p) } }
                AdminChip("Custom", period == 0) { onPeriod(0) }
            }
        }
        if (period == 0) item {
            AdminGlassCard {
                Text("Rentang tanggal (yyyy-MM-dd)", color = Color.White, fontSize = 9.sp)
                AdminField("Mulai", customStart, { customStart = it })
                AdminField("Selesai", customEnd, { customEnd = it })
            }
        }
        item {
            AdminStatGrid(
                listOf(
                    Triple("Total Pengguna", users.size.toString(), AdminBlue),
                    Triple("Total Task", bundle.tasks.size.toString(), AdminPurple),
                    Triple("Poin Beredar", Rewards.formatPoints(users.sumOf { it.points }), AdminGold),
                    Triple("Total Bonus", Rewards.formatPoints(bundle.totals.bonus), AdminCyan),
                    Triple("Poin Diperoleh", Rewards.formatPoints(bundle.totals.earned), AdminGreen),
                    Triple("Poin Ditukar", Rewards.formatPoints(bundle.totals.redeemed), AdminRed),
                    Triple("Total Transaksi", bundle.totals.transactions.toString(), AdminPurple),
                    Triple("Pengguna Baru", newUsers.toString(), AdminGreen),
                ),
            )
        }
        item {
            AdminGlassCard {
                Text("Grafik Pertumbuhan Pengguna", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                AdminLineChart(growth, dates.map { it.takeLast(5) })
            }
        }
        item {
            AdminGlassCard {
                Text("Grafik Penyelesaian Task", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                AdminBarChart(taskValues, dates.map { it.takeLast(5) }, AdminGreen)
                Spacer(Modifier.height(4.dp))
                Text("Grafik Aktivitas Transaksi", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                AdminBarChart(activity, dates.map { it.takeLast(5) }, AdminPurple)
            }
        }
        item {
            AdminGlassCard {
                Text("Grafik Bonus Pengguna", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                AdminBarChart(bonusValues, dates.map { it.takeLast(5) }, AdminGold)
            }
        }
        item {
            AdminGlassCard {
                Text("Distribusi Poin", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                AdminBarChart(distribution.map { it.second.toFloat() }, distribution.map { it.first }, AdminGold)
            }
        }
        item {
            AdminGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Top Pengguna", Modifier.weight(1f), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    AdminChip(if (showAllTop) "Ringkas" else "Lihat Semua", false) { showAllTop = !showAllTop }
                }
                top.forEachIndexed { index, user ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("#${index + 1}", color = AdminGold, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(24.dp))
                        AdminAvatar(user, 26)
                        Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                            Text(user.name, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(user.uid, color = Color.White.copy(alpha = .45f), fontSize = 7.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(Rewards.formatPoints(user.points), color = AdminCyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            AdminGlassCard {
                Text("Riwayat Terbaru", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                val recent = (bundle.transactions.map { "Transaksi ${it.userName}" to "${Rewards.formatPoints(it.points)} poin · ${it.type} · ${adminDate(it.at)}" } +
                    bundle.logs.map { it.action to "${it.detail} · ${adminDate(it.at)}" } +
                    bundle.redemptions.map { "Penukaran ${it.name}" to "${Rewards.formatPoints(it.points)} poin · ${it.status}" } +
                    bundle.referrals.map { "Referral ${it.inviteeName}" to "via ${it.ownerName} · ${it.status}" })
                    .take(12)
                if (recent.isEmpty()) Text("Belum ada riwayat.", color = Color.White.copy(alpha = .55f), fontSize = 9.sp)
                recent.forEach { (title, detail) ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(title, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        Text(detail, color = Color.White.copy(alpha = .55f), fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        item {
            AdminGlassCard {
                Text("Ekspor Laporan", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    AdminChip("CSV", false) { exportCsv(context, bundle, "csv"); message = "Laporan CSV dibagikan." }
                    AdminChip("Excel", false) { exportCsv(context, bundle, "xls"); message = "Laporan Excel dibagikan." }
                    AdminChip("PDF", false) { exportPdf(context, bundle); message = "Laporan PDF dibagikan." }
                }
                if (message.isNotBlank()) Text(message, color = AdminGreen, fontSize = 9.sp)
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

private fun parseReportDate(value: String): Long? = runCatching {
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(value)?.time
}.getOrNull()

private fun reportRows(bundle: AdminBundle): List<List<String>> {
    val rows = mutableListOf(listOf("Tipe", "Nama", "ID", "Poin", "Status"))
    bundle.users.forEach { rows += listOf("Pengguna", it.name, it.uid, it.points.toString(), it.status) }
    bundle.tasks.forEach { rows += listOf("Task", it.title, it.id, it.points.toString(), if (it.active) "aktif" else "nonaktif") }
    bundle.redemptions.forEach { rows += listOf("Penukaran", it.name, it.uid, it.points.toString(), it.status) }
    bundle.referrals.forEach { rows += listOf("Referral", it.inviteeName, it.inviteeUid, it.bonus.toString(), it.status) }
    return rows
}

private fun exportCsv(context: Context, bundle: AdminBundle, extension: String) {
    val content = reportRows(bundle).joinToString("\n") { row -> row.joinToString(";") { it.replace(";", ",") } }
    val file = File(context.cacheDir, "laporan-pointask-${System.currentTimeMillis()}.$extension")
    runCatching {
        file.writeText(content)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = if (extension == "csv") "text/csv" else "application/vnd.ms-excel"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan laporan"))
    }
}

private fun exportPdf(context: Context, bundle: AdminBundle) {
    runCatching {
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val canvas = page.canvas
        val paint = Paint().apply { textSize = 12f; color = android.graphics.Color.BLACK }
        var y = 36f
        canvas.drawText("Laporan PoinTask · ${SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")).format(Date())}", 28f, y, paint.apply { textSize = 16f; isFakeBoldText = true })
        y += 26f
        paint.textSize = 10f
        reportRows(bundle).take(55).forEach { row ->
            canvas.drawText(row.joinToString("  |  ").take(110), 28f, y, paint)
            y += 13f
        }
        document.finishPage(page)
        val file = File(context.cacheDir, "laporan-pointask-${System.currentTimeMillis()}.pdf")
        file.outputStream().use { document.writeTo(it) }
        document.close()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan laporan PDF"))
    }
}
