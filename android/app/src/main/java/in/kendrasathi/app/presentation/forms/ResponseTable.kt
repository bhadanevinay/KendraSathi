package `in`.kendrasathi.app.presentation.forms

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.gson.JsonElement
import `in`.kendrasathi.app.core.designsystem.*
import `in`.kendrasathi.app.domain.model.Assignment
import `in`.kendrasathi.app.domain.model.Form
import `in`.kendrasathi.app.domain.model.Question
import `in`.kendrasathi.app.domain.model.QuestionType
import `in`.kendrasathi.app.domain.model.Submission
import java.text.Collator
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ResponseRow(
    val schoolId: String,
    val schoolName: String,
    val udiseCode: String,
    val submitted: Boolean,
    val submittedByName: String,
    val submittedByRole: String,
    val submittedAt: String,
    val answers: List<String>
)

data class ResponseSheet(
    val title: String,
    val subtitle: String,
    val headers: List<String>,
    val columnWidthsDp: List<Int>,
    val submittedRows: List<ResponseRow>,
    val pendingTitle: String,
    val pendingRows: List<ResponseRow>,
    val isEnglish: Boolean
)

private val GridBorder = Color(0xFFD6CFC9)
private val HeaderDivider = Color(0xFF4E4A48)
private val PendingBannerText = Color(0xFF9A421D)
private val PendingRowBg = Color(0xFFFFF6EE)
private val IstZone = ZoneId.of("Asia/Kolkata")
private val IstFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH)

fun formatSheetDate(iso: String?): String {
    if (iso.isNullOrBlank()) return "—"
    return runCatching { IstFormatter.format(Instant.parse(iso).atZone(IstZone)) }
        .getOrElse { iso.take(16).replace('T', ' ') }
}

fun formatSheetRole(role: String?, en: Boolean): String = when (role) {
    "TEACHER" -> if (en) "Teacher" else "शिक्षक"
    "PRINCIPAL" -> if (en) "Principal" else "मुख्याध्यापक"
    "CLUSTER_HEAD" -> if (en) "Cluster Head" else "केंद्रप्रमुख"
    else -> "—"
}

fun formatSheetAnswer(q: Question, raw: JsonElement?, en: Boolean): String {
    if (raw == null || raw.isJsonNull) return "—"
    if (q.type == QuestionType.BOOLEAN && raw.isJsonPrimitive && raw.asJsonPrimitive.isBoolean) {
        return if (raw.asBoolean) (if (en) "Yes" else "होय") else (if (en) "No" else "नाही")
    }
    if (raw.isJsonArray) {
        val items = raw.asJsonArray.mapNotNull { el ->
            if (!el.isJsonPrimitive) null else el.asString.let { id -> q.options.find { it.id == id }?.label ?: id }
        }
        return if (items.isEmpty()) "—" else items.joinToString("; ")
    }
    if (!raw.isJsonPrimitive) return "—"
    val p = raw.asJsonPrimitive
    if (p.isNumber) {
        val d = p.asDouble
        return if (d % 1.0 == 0.0 && d >= Long.MIN_VALUE && d <= Long.MAX_VALUE) d.toLong().toString() else p.asString
    }
    val text = p.asString
    if (text.isBlank()) return "—"
    return if (q.type == QuestionType.SINGLE_CHOICE || q.type == QuestionType.DROPDOWN) {
        q.options.find { it.id == text }?.label ?: text
    } else text
}

fun buildResponseSheet(
    form: Form,
    assignments: List<Assignment>,
    submissions: Map<String, Submission>,
    language: String
): ResponseSheet {
    val en = language == "en"
    val collator = Collator.getInstance(if (en) Locale.ENGLISH else Locale("mr", "IN")).apply { strength = Collator.PRIMARY }
    val combined = LinkedHashMap<String, Assignment>(assignments.size + submissions.size)
    assignments.forEach { combined[it.schoolId] = it }
    submissions.values.forEach { sub ->
        if (!combined.containsKey(sub.schoolId)) {
            combined[sub.schoolId] = Assignment(
                schoolId = sub.schoolId,
                schoolNameSnapshot = sub.schoolId,
                status = "SUBMITTED",
                submittedByName = sub.submittedByName,
                submittedByRole = sub.submittedByRole,
                submittedAt = sub.submittedAt,
                answers = sub.answers
            )
        }
    }
    val sorted = combined.values.sortedWith { a, b ->
        val c1 = collator.compare(a.schoolNameSnapshot.trim(), b.schoolNameSnapshot.trim())
        if (c1 != 0) c1 else a.udiseCodeSnapshot.compareTo(b.udiseCodeSnapshot).let { c2 ->
            if (c2 != 0) c2 else a.schoolId.compareTo(b.schoolId)
        }
    }

    val submitted = mutableListOf<ResponseRow>()
    val pending = mutableListOf<ResponseRow>()
    for (entry in sorted) {
        val sub = submissions[entry.schoolId]
        val isSubmitted = entry.status == "SUBMITTED" || sub != null
        if (isSubmitted) {
            val ansMap = sub?.answers ?: entry.answers ?: emptyMap()
            val byName = sub?.submittedByName?.takeIf { it.isNotBlank() } ?: entry.submittedByName.orEmpty().ifBlank { "—" }
            val byRole = sub?.submittedByRole?.takeIf { it.isNotBlank() } ?: entry.submittedByRole
            val at = sub?.submittedAt?.takeIf { it.isNotBlank() } ?: entry.submittedAt
            submitted += ResponseRow(
                schoolId = entry.schoolId,
                schoolName = entry.schoolNameSnapshot,
                udiseCode = entry.udiseCodeSnapshot.ifBlank { "—" },
                submitted = true,
                submittedByName = byName,
                submittedByRole = formatSheetRole(byRole, en),
                submittedAt = formatSheetDate(at),
                answers = form.questions.map { q -> formatSheetAnswer(q, ansMap[q.questionId], en) }
            )
        } else {
            pending += ResponseRow(
                schoolId = entry.schoolId,
                schoolName = entry.schoolNameSnapshot,
                udiseCode = entry.udiseCodeSnapshot.ifBlank { "—" },
                submitted = false,
                submittedByName = "—",
                submittedByRole = "—",
                submittedAt = "—",
                answers = form.questions.map { "—" }
            )
        }
    }

    val headers = listOf(
        if (en) "#" else "अ.क्र.",
        if (en) "School" else "शाळा",
        "UDISE+",
        if (en) "Status" else "स्थिती",
        if (en) "Submitted By" else "सादर करणारे",
        if (en) "Role" else "पद",
        if (en) "Date" else "दिनांक"
    ) + form.questions.mapIndexed { idx, q -> "${idx + 1}. ${q.title}" }
    val widths = listOf(46, 180, 122, 92, 136, 108, 138) + form.questions.map { q ->
        when (q.type) {
            QuestionType.NUMBER, QuestionType.BOOLEAN, QuestionType.DATE, QuestionType.TIME -> 112
            QuestionType.LONG_TEXT -> 200
            else -> 150
        }
    }
    val total = submitted.size + pending.size
    val subtitle = if (en) {
        "Submitted: ${submitted.size} / $total  •  Pending: ${pending.size}"
    } else {
        "प्राप्त प्रतिसाद: ${submitted.size} / $total  •  प्रलंबित शाळा: ${pending.size}"
    }
    val pendingTitle = when {
        pending.isNotEmpty() -> if (en) "Pending Schools (${pending.size})" else "प्रलंबित शाळा (${pending.size})"
        en -> "Pending Schools (0) — All schools submitted"
        else -> "प्रलंबित शाळा (0) — सर्व शाळांनी माहिती सादर केली आहे"
    }
    return ResponseSheet(form.title, subtitle, headers, widths, submitted, pendingTitle, pending, en)
}

@Composable
fun ResponseExcelTable(
    sheet: ResponseSheet,
    search: String,
    tab: Int,
    onOpenSchool: (String) -> Unit
) {
    val q = search.trim()
    val filteredSub = remember(sheet.submittedRows, q) {
        if (q.isEmpty()) sheet.submittedRows else sheet.submittedRows.filter {
            it.schoolName.contains(q, true) || it.udiseCode.contains(q, true) || it.submittedByName.contains(q, true)
        }
    }
    val filteredPend = remember(sheet.pendingRows, q) {
        if (q.isEmpty()) sheet.pendingRows else sheet.pendingRows.filter {
            it.schoolName.contains(q, true) || it.udiseCode.contains(q, true)
        }
    }
    val totalWidth = remember(sheet.columnWidthsDp) { sheet.columnWidthsDp.sum().dp }

    Surface(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, GridBorder), color = Color.White) {
        Column(Modifier.horizontalScroll(rememberScrollState()).width(totalWidth)) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(Charcoal)) {
                sheet.headers.forEachIndexed { idx, title ->
                    ExcelCell(title, sheet.columnWidthsDp[idx].dp, Color.White, HeaderDivider, bold = true, showDivider = idx < sheet.headers.lastIndex)
                }
            }
            if (tab == 0 || tab == 1) {
                if (filteredSub.isEmpty() && tab == 1) {
                    EmptyTableNote(if (sheet.isEnglish) "No submitted schools match." else "कोणतीही सादर केलेली शाळा आढळली नाही.")
                } else {
                    filteredSub.forEachIndexed { idx, row ->
                        val bg = if (idx % 2 == 0) Color.White else Cream
                        ExcelDataRow(idx + 1, row, sheet.columnWidthsDp, bg, sheet.isEnglish) { onOpenSchool(row.schoolId) }
                    }
                }
            }
            if (tab == 0 || tab == 2) {
                Box(Modifier.fillMaxWidth().background(Peach).padding(horizontal = 12.dp, vertical = 9.dp)) {
                    Text(sheet.pendingTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PendingBannerText)
                }
                HorizontalDivider(color = GridBorder)
                if (filteredPend.isEmpty() && q.isNotEmpty()) {
                    EmptyTableNote(if (sheet.isEnglish) "No matching pending schools." else "जुळणारी प्रलंबित शाळा नाही.")
                } else {
                    filteredPend.forEachIndexed { idx, row ->
                        ExcelDataRow(idx + 1, row, sheet.columnWidthsDp, PendingRowBg, sheet.isEnglish, onClick = null)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyTableNote(message: String) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp)) {
        Text(message, style = MaterialTheme.typography.bodySmall, color = Muted)
    }
    HorizontalDivider(color = GridBorder)
}

@Composable
private fun ExcelDataRow(
    serial: Int,
    row: ResponseRow,
    widths: List<Int>,
    bg: Color,
    en: Boolean,
    onClick: (() -> Unit)?
) {
    val statusText = if (row.submitted) (if (en) "Submitted" else "सादर") else (if (en) "Pending" else "प्रलंबित")
    val cells = listOf(serial.toString(), row.schoolName, row.udiseCode, statusText, row.submittedByName, row.submittedByRole, row.submittedAt) + row.answers
    val mod = Modifier.fillMaxWidth().height(IntrinsicSize.Min).background(bg).let {
        if (onClick != null) it.clickable(onClick = onClick) else it
    }
    Row(mod) {
        cells.forEachIndexed { idx, text ->
            val color = when {
                idx == 3 && row.submitted -> Success
                idx == 3 -> Orange
                idx == 1 -> Charcoal
                else -> Color(0xFF3F3B39)
            }
            ExcelCell(text, widths[idx].dp, color, GridBorder, bold = idx == 1 || idx == 3, showDivider = idx < cells.lastIndex)
        }
    }
    HorizontalDivider(color = GridBorder)
}

@Composable
private fun ExcelCell(
    text: String,
    width: Dp,
    color: Color,
    dividerColor: Color,
    bold: Boolean,
    showDivider: Boolean
) {
    Row(Modifier.width(width).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 8.dp)) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
                color = color,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showDivider) VerticalDivider(Modifier.fillMaxHeight(), thickness = 1.dp, color = dividerColor)
    }
}
