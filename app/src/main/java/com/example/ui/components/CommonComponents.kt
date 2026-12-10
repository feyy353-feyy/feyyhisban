package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.AgendaEvent
import com.example.data.EventCategory
import com.example.data.EventScope
import com.example.data.EventStatus
import com.example.data.KabupatenBanyumas
import com.example.data.SyncMetadata
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.InfoTeal
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.util.SignatureUtils
import com.example.util.todayShortDate

@Composable
fun SyncStatusPill(
    isOnline: Boolean,
    sync: SyncMetadata,
    modifier: Modifier = Modifier
) {
    val (bg, fg, icon, text) = when {
        !isOnline -> Quad(
            WarningAmber.copy(alpha = 0.16f),
            WarningAmber,
            Icons.Filled.CloudOff,
            if (sync.hasPendingWrites) "Offline • Antrean Rekap Otomatis" else "Mode Offline Aktif"
        )
        sync.hasPendingWrites -> Quad(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.Filled.CloudUpload,
            "Menyinkronkan Rekap..."
        )
        else -> Quad(
            SuccessGreen.copy(alpha = 0.15f),
            SuccessGreen,
            Icons.Filled.CloudDone,
            "Online • Real-time"
        )
    }

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = bg
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(text = text, style = MaterialTheme.typography.labelMedium, color = fg)
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun KabupatenFilterRow(
    selected: String?,
    onSelect: (String?) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text("Semua Wilayah") }
        )
        KabupatenBanyumas.entries.forEach { kab ->
            FilterChip(
                selected = selected == kab.label,
                onClick = { onSelect(if (selected == kab.label) null else kab.label) },
                label = { Text(kab.label) }
            )
        }
    }
}

@Composable
fun HimasalCabangFilterRow(
    selected: String?,
    onSelect: (String?) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text("Semua Cabang") },
            modifier = Modifier.testTag("himasal_filter_all")
        )
        KabupatenBanyumas.entries.forEachIndexed { index, kab ->
            FilterChip(
                selected = selected == kab.label,
                onClick = { onSelect(if (selected == kab.label) null else kab.label) },
                label = { Text("${index + 1}. ${kab.himasalName}") },
                modifier = Modifier.testTag("himasal_filter_${kab.code.lowercase()}")
            )
        }
    }
}

@Composable
fun SharedAgendaEventCard(
    event: AgendaEvent,
    canManage: Boolean,
    onOpenAttendance: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val category = EventCategory.fromRaw(event.category)
    val status = EventStatus.fromRaw(event.status)
    val scope = event.scopeEnum
    val statusColor = when (status) {
        EventStatus.BERLANGSUNG -> SuccessGreen
        EventStatus.TERJADWAL -> InfoTeal
        EventStatus.SELESAI -> MaterialTheme.colorScheme.outline
    }
    val scopeBg = if (scope == EventScope.HIMASAL) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val scopeFg = if (scope == EventScope.HIMASAL) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    val cabangLabel = if (event.targetCabang == "SEMUA" || event.targetCabang.isBlank()) {
        "Semua Cabang"
    } else {
        KabupatenBanyumas.fromLabel(event.targetCabang).himasalName
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = canManage) { onEdit() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(
                        text = if (scope == EventScope.HIMASAL) "HIMASAL • Alumni" else "HISBAN • Semua Santri",
                        containerColor = scopeBg,
                        contentColor = scopeFg
                    )
                    if (scope == EventScope.HIMASAL) {
                        StatusPill(
                            text = cabangLabel,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(category.label, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    StatusPill(status.label, statusColor.copy(alpha = 0.14f), statusColor)
                }
                if (canManage) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Delete, contentDescription = "Hapus Agenda", modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(event.title, style = MaterialTheme.typography.titleMedium)
            if (event.description.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(event.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${event.dateText} • ${event.timeText}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = event.location,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onOpenAttendance,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("event_attendance_button_${event.id}")
                ) {
                    Icon(Icons.Filled.Nfc, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Absensi", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun SharedEventFormDialog(
    initial: AgendaEvent?,
    defaultScope: EventScope,
    defaultCabang: String = "SEMUA",
    onDismiss: () -> Unit,
    onSave: (AgendaEvent, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var scope by remember { mutableStateOf(initial?.scopeEnum ?: defaultScope) }
    var targetCabang by remember { mutableStateOf(initial?.targetCabang?.ifBlank { "SEMUA" } ?: defaultCabang) }
    var location by remember {
        mutableStateOf(
            initial?.location ?: if (defaultScope == EventScope.HIMASAL) "Sekretariat HIMASAL Banyumas" else "Aula Muktamar PP. Lirboyo"
        )
    }
    var dateText by remember { mutableStateOf(initial?.dateText ?: todayShortDate()) }
    var timeText by remember { mutableStateOf(initial?.timeText ?: "20:00 WIB") }
    var category by remember { mutableStateOf(EventCategory.fromRaw(initial?.category ?: EventCategory.MUSYAWARAH.name)) }
    var status by remember { mutableStateOf(EventStatus.fromRaw(initial?.status ?: EventStatus.TERJADWAL.name)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) {
                    if (scope == EventScope.HIMASAL) "Tambah Agenda Alumni (HIMASAL)" else "Tambah Agenda Santri (HISBAN)"
                } else {
                    "Edit Agenda Kegiatan"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Sifat & Penempatan Menu Agenda", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EventScope.entries.forEach { sc ->
                        FilterChip(
                            selected = scope == sc,
                            onClick = { scope = sc },
                            label = { Text(sc.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("event_scope_${sc.name.lowercase()}")
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (scope == EventScope.HIMASAL) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = scope.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (scope == EventScope.HIMASAL) MaterialTheme.colorScheme.onTertiaryContainer
                        else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                if (scope == EventScope.HIMASAL) {
                    Text("Cabang HIMASAL Penyelenggara", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = targetCabang == "SEMUA",
                            onClick = { targetCabang = "SEMUA" },
                            label = { Text("Semua Cabang", style = MaterialTheme.typography.labelSmall) }
                        )
                        KabupatenBanyumas.entries.forEach { kab ->
                            FilterChip(
                                selected = targetCabang == kab.label,
                                onClick = { targetCabang = kab.label },
                                label = { Text(kab.himasalName, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Kegiatan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Lokasi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("Tanggal") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = timeText,
                        onValueChange = { timeText = it },
                        label = { Text("Waktu") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Keterangan") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Kategori", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EventCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text("Status", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EventStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initial ?: AgendaEvent()).copy(
                            title = title,
                            description = description,
                            scope = scope.name,
                            targetCabang = if (scope == EventScope.HIMASAL) targetCabang else "SEMUA",
                            location = location,
                            dateText = dateText,
                            timeText = timeText,
                            category = category.name,
                            status = status.name
                        ),
                        initial != null
                    )
                },
                modifier = Modifier.testTag("save_event_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Interactive in-app signature capture pad for dual signatures (TTD 1 & TTD 2).
 */
@Composable
fun SignaturePadBox(
    label: String,
    initialEncoded: String,
    onSignatureChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strokes = remember(initialEncoded) {
        mutableStateListOf<List<Pair<Float, Float>>>().apply {
            addAll(SignatureUtils.decodeStrokes(initialEncoded))
        }
    }
    var activeStroke by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Draw,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelLarge)
            }
            TextButton(
                onClick = {
                    strokes.clear()
                    activeStroke = emptyList()
                    onSignatureChanged("")
                }
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Hapus TTD", style = MaterialTheme.typography.labelMedium)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(128.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White)
                .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                .onSizeChanged { canvasSize = it }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val nx = (offset.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val ny = (offset.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            activeStroke = listOf(nx to ny)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val nx = (change.position.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val ny = (change.position.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            activeStroke = activeStroke + (nx to ny)
                        },
                        onDragEnd = {
                            if (activeStroke.size >= 2) {
                                strokes.add(activeStroke)
                                onSignatureChanged(SignatureUtils.encodeStrokes(strokes.toList()))
                            }
                            activeStroke = emptyList()
                        }
                    )
                }
        ) {
            if (strokes.isEmpty() && activeStroke.isEmpty()) {
                Text(
                    text = "Goreskan tanda tangan di sini",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val allStrokes = strokes.toList() + if (activeStroke.size >= 2) listOf(activeStroke) else emptyList()
                allStrokes.forEach { pts ->
                    if (pts.size >= 2) {
                        val path = Path()
                        path.moveTo(pts[0].first * size.width, pts[0].second * size.height)
                        for (i in 1 until pts.size) {
                            path.lineTo(pts[i].first * size.width, pts[i].second * size.height)
                        }
                        drawPath(
                            path = path,
                            color = Color(0xFF0A2540),
                            style = Stroke(
                                width = 2.6.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SignaturePreviewCanvas(
    encodedSignature: String,
    modifier: Modifier = Modifier
) {
    val strokes = remember(encodedSignature) { SignatureUtils.decodeStrokes(encodedSignature) }
    Canvas(modifier = modifier) {
        strokes.forEach { pts ->
            if (pts.size >= 2) {
                val path = Path()
                path.moveTo(pts[0].first * size.width, pts[0].second * size.height)
                for (i in 1 until pts.size) {
                    path.lineTo(pts[i].first * size.width, pts[i].second * size.height)
                }
                drawPath(
                    path = path,
                    color = Color(0xFF0A2540),
                    style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

@Composable
fun DefaultHisbanStampCanvas(modifier: Modifier = Modifier.size(64.dp)) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f - 2.dp.toPx()
            drawCircle(
                color = EmeraldPrimary.copy(alpha = 0.65f),
                radius = r,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = EmeraldPrimary.copy(alpha = 0.45f),
                radius = r * 0.82f,
                style = Stroke(width = 1.dp.toPx())
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "HISBAN",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = EmeraldPrimary.copy(alpha = 0.78f)
            )
            Text(
                text = "LIRBOYO",
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldPrimary.copy(alpha = 0.78f)
            )
        }
    }
}
