package com.example.ui.attendance

import android.Manifest
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import android.nfc.Tag
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AgendaEvent
import com.example.data.AttendanceMethod
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.Member
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.InfoTeal
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.HisbanViewModel
import com.example.ui.viewmodel.sortedDescByTimestamp
import com.example.util.BarcodeUtils
import com.example.util.NfcHelper
import com.example.util.ZxingBarcodeAnalyzer
import com.example.util.formatTimestampShort
import kotlinx.coroutines.flow.SharedFlow
import java.util.concurrent.Executors

@Composable
fun AttendanceScreen(
    viewModel: HisbanViewModel,
    myAccount: UserAccount,
    nfcTagFlow: SharedFlow<Tag>,
    initialEventId: String? = null,
    initialNfcWriterMemberId: String? = null
) {
    val context = LocalContext.current
    val eventsUi by viewModel.eventsState.collectAsStateWithLifecycle()
    val membersUi by viewModel.membersState.collectAsStateWithLifecycle()
    val attendanceUi by viewModel.attendanceState.collectAsStateWithLifecycle()

    val events = remember(eventsUi) {
        ((eventsUi as? UiState.Success)?.data?.items ?: emptyList()).sortedDescByTimestamp { it.createdAt }
    }
    val members = remember(membersUi) {
        ((membersUi as? UiState.Success)?.data?.items ?: emptyList()).sortedBy { it.fullName }
    }
    val attendanceRecords = remember(attendanceUi) {
        ((attendanceUi as? UiState.Success)?.data?.items ?: emptyList()).sortedDescByTimestamp { it.updatedAt ?: it.createdAt }
    }

    var activeTab by remember { mutableIntStateOf(if (initialNfcWriterMemberId != null) 1 else 0) }
    var selectedEventId by remember { mutableStateOf(initialEventId) }
    var selectedWriterMemberId by remember { mutableStateOf(initialNfcWriterMemberId) }
    var nfcWriteArmed by remember { mutableStateOf(false) }
    var lastScanBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialEventId) {
        if (initialEventId != null) {
            selectedEventId = initialEventId
            activeTab = 0
        }
    }
    LaunchedEffect(initialNfcWriterMemberId) {
        if (initialNfcWriterMemberId != null) {
            selectedWriterMemberId = initialNfcWriterMemberId
            activeTab = 1
        }
    }

    val activeEvent = remember(events, selectedEventId) {
        events.firstOrNull { it.id == selectedEventId } ?: events.firstOrNull()
    }
    val writerMember = remember(members, selectedWriterMemberId) {
        members.firstOrNull { it.id == selectedWriterMemberId } ?: members.firstOrNull()
    }

    val canManage = myAccount.adminAccess || myAccount.canManageAttendance
    val nfcAdapter = remember(context) { NfcAdapter.getDefaultAdapter(context) }

    // Collect real hardware NFC tags from MainActivity foreground dispatch
    LaunchedEffect(nfcTagFlow, activeTab, activeEvent, writerMember, nfcWriteArmed, members, canManage) {
        nfcTagFlow.collect { tag ->
            if (!canManage) {
                viewModel.emitMessage("Akun Anda tidak memiliki izin kelola absensi/NFC.")
                return@collect
            }
            if (activeTab == 1 && nfcWriteArmed && writerMember != null) {
                val payload = NfcHelper.buildHisbanNdefPayload(writerMember.nis, writerMember.id, writerMember.fullName)
                val writeResult = NfcHelper.writeMemberToTag(tag, payload)
                writeResult.onSuccess { uid ->
                    nfcWriteArmed = false
                    lastScanBanner = "Chip NFC berhasil diisi untuk ${writerMember.fullName} (UID: $uid)"
                    viewModel.bindMemberTag(writerMember.id, nfcUid = uid, label = writerMember.fullName)
                }.onFailure { err ->
                    lastScanBanner = "Gagal menulis chip NFC: ${err.localizedMessage}"
                    viewModel.emitMessage(err.localizedMessage ?: "Gagal menulis chip NFC.")
                }
            } else if (activeTab == 0) {
                val read = NfcHelper.readTag(tag)
                val parsedId = read.payloadText?.let { NfcHelper.parseMemberIdentifierFromPayload(it) }
                val matched = members.firstOrNull { m ->
                    (read.uidHex.isNotBlank() && m.nfcUid.equals(read.uidHex, ignoreCase = true)) ||
                        (!parsedId.isNullOrBlank() && (m.nis.equals(parsedId, ignoreCase = true) || m.barcodeCode.equals(parsedId, ignoreCase = true)))
                }
                if (activeEvent == null) {
                    lastScanBanner = "Buat atau pilih Agenda Kegiatan terlebih dahulu."
                } else if (matched != null) {
                    lastScanBanner = "NFC Terbaca: ${matched.fullName} (${matched.kabupaten}) — HADIR"
                    viewModel.recordAttendance(activeEvent, matched, AttendanceMethod.NFC, AttendanceStatus.HADIR)
                } else {
                    lastScanBanner = "Chip NFC (${read.uidHex}) belum terdaftar. Isi chip di tab Pengisi NFC."
                    viewModel.emitMessage("Chip NFC belum tertaut ke santri manapun.")
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = activeTab) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0; nfcWriteArmed = false },
                text = { Text("Scan Absensi") },
                icon = { Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                text = { Text("Isi Chip NFC") },
                icon = { Icon(Icons.Filled.Nfc, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = activeTab == 2,
                onClick = { activeTab = 2; nfcWriteArmed = false },
                text = { Text("Barcode") },
                icon = { Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }

        when (activeTab) {
            0 -> ScanAttendanceTab(
                events = events,
                activeEvent = activeEvent,
                onSelectEvent = { selectedEventId = it.id },
                members = members,
                records = attendanceRecords.filter { activeEvent == null || it.eventId == activeEvent.id },
                canManage = canManage,
                nfcAvailable = nfcAdapter != null,
                nfcEnabled = nfcAdapter?.isEnabled == true,
                lastScanBanner = lastScanBanner,
                onScannedCode = { code ->
                    if (!canManage) {
                        viewModel.emitMessage("Tidak memiliki izin absensi.")
                        return@ScanAttendanceTab
                    }
                    val cleaned = NfcHelper.parseMemberIdentifierFromPayload(code)
                    val matched = members.firstOrNull { m ->
                        m.barcodeCode.equals(cleaned, ignoreCase = true) ||
                            m.nis.equals(cleaned, ignoreCase = true) ||
                            m.id == cleaned
                    }
                    if (activeEvent == null) {
                        lastScanBanner = "Pilih Agenda Kegiatan terlebih dahulu."
                    } else if (matched != null) {
                        lastScanBanner = "Barcode Terbaca: ${matched.fullName} (${matched.kabupaten}) — HADIR"
                        viewModel.recordAttendance(activeEvent, matched, AttendanceMethod.BARCODE, AttendanceStatus.HADIR)
                    } else {
                        lastScanBanner = "Kode '$cleaned' tidak ditemukan di Data Induk."
                    }
                },
                onManualCheckIn = { member, status ->
                    if (activeEvent != null && canManage) {
                        lastScanBanner = "Manual: ${member.fullName} — ${status.label}"
                        viewModel.recordAttendance(activeEvent, member, AttendanceMethod.MANUAL, status)
                    }
                },
                onDeleteRecord = { viewModel.deleteAttendance(it) }
            )

            1 -> NfcChipWriterTab(
                members = members,
                selectedMember = writerMember,
                onSelectMember = { selectedWriterMemberId = it.id },
                nfcAvailable = nfcAdapter != null,
                nfcEnabled = nfcAdapter?.isEnabled == true,
                writeArmed = nfcWriteArmed,
                onToggleArm = { nfcWriteArmed = it },
                canManage = canManage,
                lastBanner = lastScanBanner
            )

            2 -> BarcodeGeneratorTab(
                members = members,
                canManage = canManage,
                onSaveBarcode = { member, newCode ->
                    viewModel.bindMemberTag(member.id, barcodeCode = newCode, label = member.fullName)
                }
            )
        }
    }
}

@Composable
private fun ScanAttendanceTab(
    events: List<AgendaEvent>,
    activeEvent: AgendaEvent?,
    onSelectEvent: (AgendaEvent) -> Unit,
    members: List<Member>,
    records: List<AttendanceRecord>,
    canManage: Boolean,
    nfcAvailable: Boolean,
    nfcEnabled: Boolean,
    lastScanBanner: String?,
    onScannedCode: (String) -> Unit,
    onManualCheckIn: (Member, AttendanceStatus) -> Unit,
    onDeleteRecord: (String) -> Unit
) {
    val context = LocalContext.current
    var cameraActive by remember { mutableStateOf(false) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var quickSearch by remember { mutableStateOf("") }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) cameraActive = true
    }

    val quickMatches = remember(members, quickSearch) {
        val q = quickSearch.trim()
        if (q.length < 2) emptyList()
        else members.filter {
            it.fullName.contains(q, ignoreCase = true) ||
                it.nis.contains(q, ignoreCase = true) ||
                it.barcodeCode.contains(q, ignoreCase = true)
        }.take(5)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Event Selector
        item {
            Text("Pilih Agenda Kegiatan Aktif:", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            if (events.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Filled.QrCodeScanner,
                    title = "Belum Ada Agenda Kegiatan",
                    subtitle = "Buat agenda kegiatan di tab Beranda terlebih dahulu untuk mulai merekam absensi."
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    events.forEach { ev ->
                        val scopeTag = if (ev.scopeEnum == com.example.data.EventScope.HIMASAL) {
                            if (ev.targetCabang != "SEMUA" && ev.targetCabang.isNotBlank()) "HIMASAL ${ev.targetCabang}" else "HIMASAL"
                        } else {
                            "HISBAN"
                        }
                        FilterChip(
                            selected = activeEvent?.id == ev.id,
                            onClick = { onSelectEvent(ev) },
                            label = { Text("[$scopeTag] ${ev.title} (${ev.dateText})") }
                        )
                    }
                }
            }
        }

        // Hardware NFC & Camera Barcode Scanner Panel
        if (activeEvent != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Nfc,
                                    contentDescription = null,
                                    tint = if (nfcEnabled) SuccessGreen else WarningAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = when {
                                            !nfcAvailable -> "NFC Tidak Tersedia di Perangkat Ini"
                                            nfcEnabled -> "Sensor NFC Siap — Tempelkan Kartu Santri"
                                            else -> "NFC Nonaktif — Aktifkan di Pengaturan"
                                        },
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Scan otomatis tersimpan meski offline",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (!lastScanBanner.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(lastScanBanner, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        if (cameraActive && hasCameraPermission) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            ) {
                                CameraBarcodePreview(
                                    onBarcodeDetected = { code ->
                                        onScannedCode(code)
                                    }
                                )
                                IconButton(
                                    onClick = { cameraActive = false },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Tutup Kamera", tint = Color.White)
                                }
                            }
                        } else if (canManage) {
                            Button(
                                onClick = {
                                    if (hasCameraPermission) cameraActive = true
                                    else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("open_barcode_scanner_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Buka Kamera Scan Barcode / QR")
                            }
                        }

                        // Quick Manual Check-In
                        if (canManage) {
                            OutlinedTextField(
                                value = quickSearch,
                                onValueChange = { quickSearch = it },
                                label = { Text("Absen Cepat via NIS / Nama / Kode Barcode") },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            quickMatches.forEach { member ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(member.fullName, style = MaterialTheme.typography.titleSmall)
                                            Text("${member.nis} • ${member.kabupaten}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Button(
                                                onClick = {
                                                    onManualCheckIn(member, AttendanceStatus.HADIR)
                                                    quickSearch = ""
                                                },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                            ) { Text("Hadir") }
                                            OutlinedButton(
                                                onClick = {
                                                    onManualCheckIn(member, AttendanceStatus.IZIN)
                                                    quickSearch = ""
                                                },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                            ) { Text("Izin") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Attendance Roster
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Rekap Kehadiran (${records.size})", style = MaterialTheme.typography.titleMedium)
                    StatusPill(
                        "${records.count { it.status == AttendanceStatus.HADIR.name }} Hadir",
                        SuccessGreen.copy(alpha = 0.14f),
                        SuccessGreen
                    )
                }
            }

            if (records.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Nfc,
                        title = "Belum Ada Kehadiran Tercatat",
                        subtitle = "Tempelkan kartu NFC, pindai Barcode/QR, atau cari nama santri untuk mencatat kehadiran."
                    )
                }
            } else {
                items(records, key = { it.id }) { rec ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.memberName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${rec.memberNis} • ${rec.kabupaten} • ${formatTimestampShort(rec.updatedAt ?: rec.createdAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(
                                    AttendanceMethod.fromRaw(rec.method).label,
                                    InfoTeal.copy(alpha = 0.14f),
                                    InfoTeal
                                )
                                StatusPill(
                                    AttendanceStatus.fromRaw(rec.status).label,
                                    SuccessGreen.copy(alpha = 0.14f),
                                    SuccessGreen
                                )
                                if (canManage) {
                                    IconButton(onClick = { onDeleteRecord(rec.id) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Hapus Absensi", modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraBarcodePreview(
    onBarcodeDetected: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose { executor.shutdown() }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val analyzer = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { analysis ->
                            analysis.setAnalyzer(executor, ZxingBarcodeAnalyzer { code ->
                                ContextCompat.getMainExecutor(ctx).execute {
                                    onBarcodeDetected(code)
                                }
                            })
                        }
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analyzer
                    )
                } catch (_: Exception) {
                    // Camera unavailable on device
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )
}

@Composable
private fun NfcChipWriterTab(
    members: List<Member>,
    selectedMember: Member?,
    onSelectMember: (Member) -> Unit,
    nfcAvailable: Boolean,
    nfcEnabled: Boolean,
    writeArmed: Boolean,
    onToggleArm: (Boolean) -> Unit,
    canManage: Boolean,
    lastBanner: String?
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(members, search) {
        val q = search.trim()
        if (q.isEmpty()) members
        else members.filter { it.fullName.contains(q, ignoreCase = true) || it.nis.contains(q, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (writeArmed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest
                ),
                border = BorderStroke(
                    width = if (writeArmed) 2.dp else 1.dp,
                    color = if (writeArmed) EmeraldPrimary else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Nfc, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Pengisi Chip NFC Kartu Santri", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = when {
                                    !nfcAvailable -> "Perangkat ini tidak memiliki modul NFC."
                                    !nfcEnabled -> "Aktifkan NFC pada pengaturan perangkat."
                                    writeArmed -> "SIAP MENULIS — Tempelkan kartu NFC ke belakang HP sekarang!"
                                    else -> "Pilih anggota lalu tekan Aktifkan Penulisan Chip."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (selectedMember != null) {
                        val payload = NfcHelper.buildHisbanNdefPayload(selectedMember.nis, selectedMember.id, selectedMember.fullName)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Target: ${selectedMember.fullName} (${selectedMember.kabupaten})", style = MaterialTheme.typography.titleSmall)
                                Text("NIS: ${selectedMember.nis}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "Payload NDEF: $payload",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily
                                )
                                Text(
                                    text = "UID Saat Ini: ${selectedMember.nfcUid.ifBlank { "Belum tertaut" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = if (selectedMember.nfcUid.isNotBlank()) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (canManage) {
                            Button(
                                onClick = { onToggleArm(!writeArmed) },
                                enabled = nfcAvailable && nfcEnabled,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("arm_nfc_write_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.Nfc, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (writeArmed) "Batalkan Mode Tulis NFC" else "Aktifkan Mode Tulis Chip NFC")
                            }
                        }
                    }

                    if (!lastBanner.isNullOrBlank()) {
                        Text(lastBanner, style = MaterialTheme.typography.bodySmall, color = EmeraldPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Pilih anggota untuk diisi chip NFC...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        items(filtered, key = { it.id }) { m ->
            val selected = selectedMember?.id == m.id
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectMember(m) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surfaceContainerLowest
                ),
                border = BorderStroke(1.dp, if (selected) EmeraldPrimary else MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(m.fullName, style = MaterialTheme.typography.titleSmall)
                        Text("${m.nis} • ${m.kabupaten}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(
                        text = if (m.nfcUid.isNotBlank()) "UID: ${m.nfcUid.takeLast(8)}" else "Belum Diisi",
                        containerColor = if (m.nfcUid.isNotBlank()) SuccessGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (m.nfcUid.isNotBlank()) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun BarcodeGeneratorTab(
    members: List<Member>,
    canManage: Boolean,
    onSaveBarcode: (Member, String) -> Unit
) {
    var selectedId by remember { mutableStateOf(members.firstOrNull()?.id) }
    val selected = remember(members, selectedId) {
        members.firstOrNull { it.id == selectedId } ?: members.firstOrNull()
    }
    var customCode by remember(selected?.id) {
        mutableStateOf(selected?.barcodeCode?.ifBlank { selected.nis } ?: "")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (selected == null) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.QrCode2,
                    title = "Data Anggota Kosong",
                    subtitle = "Tambahkan anggota di menu Data Induk untuk membuat QR Code & Barcode."
                )
            }
        } else {
            item {
                val qrBmp = remember(customCode) { BarcodeUtils.generateQrBitmap(customCode, 420) }
                val barBmp = remember(customCode) { BarcodeUtils.generateCode128Bitmap(customCode, 700, 150) }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(selected.fullName, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${selected.statusEnum.label} • ${selected.kabupaten}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (qrBmp != null) {
                            Surface(shape = RoundedCornerShape(14.dp), color = Color.White, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                Image(
                                    bitmap = qrBmp.asImageBitmap(),
                                    contentDescription = "QR Code",
                                    modifier = Modifier
                                        .size(180.dp)
                                        .padding(10.dp)
                                )
                            }
                        }
                        if (barBmp != null) {
                            Surface(shape = RoundedCornerShape(10.dp), color = Color.White, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                Image(
                                    bitmap = barBmp.asImageBitmap(),
                                    contentDescription = "Barcode Code 128",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp)
                                        .padding(8.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = customCode,
                            onValueChange = { customCode = it },
                            label = { Text("Kode Barcode / QR Anggota") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (canManage) {
                            Button(
                                onClick = { onSaveBarcode(selected, customCode) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Simpan Kode Barcode ke Database")
                            }
                        }
                    }
                }
            }

            item { Text("Pilih Anggota:", style = MaterialTheme.typography.titleSmall) }
            items(members, key = { "bc_${it.id}" }) { m ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedId = m.id },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected.id == m.id) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.surfaceContainerLowest
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(m.fullName, style = MaterialTheme.typography.titleSmall)
                            Text(m.barcodeCode.ifBlank { m.nis }, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily)
                        }
                        StatusPill(m.kabupaten, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
