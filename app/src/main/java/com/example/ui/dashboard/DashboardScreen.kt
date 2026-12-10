package com.example.ui.dashboard

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AgendaEvent
import com.example.data.Announcement
import com.example.data.AnnouncementPriority
import com.example.data.EventScope
import com.example.data.KabupatenBanyumas
import com.example.data.MemberStatus
import com.example.data.SyncMetadata
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SharedAgendaEventCard
import com.example.ui.components.SharedEventFormDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.SyncStatusPill
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldShimmer
import com.example.ui.theme.InfoTeal
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.HisbanViewModel
import com.example.ui.viewmodel.sortedDescByTimestamp
import com.example.util.NotificationHelper
import com.example.util.formatRupiah
import com.example.util.formatTimestampShort

@Composable
fun DashboardScreen(
    viewModel: HisbanViewModel,
    myAccount: UserAccount,
    isOnline: Boolean,
    sync: SyncMetadata,
    onNavigateMembersByKabupaten: (String?) -> Unit,
    onNavigateHimasalAgenda: () -> Unit,
    onNavigateAttendanceForEvent: (String) -> Unit,
    onNavigateFinance: () -> Unit,
    onOpenAdminPanel: () -> Unit
) {
    val context = LocalContext.current
    val membersUi by viewModel.membersState.collectAsStateWithLifecycle()
    val eventsUi by viewModel.eventsState.collectAsStateWithLifecycle()
    val announcementsUi by viewModel.announcementsState.collectAsStateWithLifecycle()
    val billsUi by viewModel.billsState.collectAsStateWithLifecycle()
    val txUi by viewModel.transactionsState.collectAsStateWithLifecycle()

    val members = (membersUi as? UiState.Success)?.data?.items ?: emptyList()
    val allEvents = remember(eventsUi) {
        ((eventsUi as? UiState.Success)?.data?.items ?: emptyList()).sortedDescByTimestamp { it.createdAt }
    }
    val hisbanEvents = remember(allEvents) {
        allEvents.filter { it.scopeEnum == EventScope.HISBAN }
    }
    val himasalEventCount = remember(allEvents) {
        allEvents.count { it.scopeEnum == EventScope.HIMASAL }
    }
    val announcements = remember(announcementsUi) {
        ((announcementsUi as? UiState.Success)?.data?.items ?: emptyList()).sortedDescByTimestamp { it.createdAt }
    }
    val bills = (billsUi as? UiState.Success)?.data?.items ?: emptyList()
    val transactions = (txUi as? UiState.Success)?.data?.items ?: emptyList()

    val totalSantri = members.count { it.status == MemberStatus.SANTRI.name }
    val totalPengurus = members.count { it.status == MemberStatus.PENGURUS.name }
    val totalPenasehat = members.count { it.status == MemberStatus.PENASEHAT.name }
    val totalAlumni = members.count { it.status == MemberStatus.ALUMNI.name }

    val totalMasuk = transactions.filter { it.type == TransactionType.PEMASUKAN.name }.sumOf { it.amount }
    val totalKeluar = transactions.filter { it.type == TransactionType.PENGELUARAN.name }.sumOf { it.amount }
    val saldoKas = totalMasuk - totalKeluar
    val unpaidBills = bills.count { !it.settled }
    val paidBills = bills.count { it.settled }

    var showEventDialog by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<AgendaEvent?>(null) }
    var showAnnouncementDialog by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.emitMessage("Notifikasi perangkat aktif.")
    }

    val canManageEvents = myAccount.adminAccess || myAccount.canManageEvents

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Editorial Hero Header Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hisban_banner_1796820823234),
                        contentDescription = "Banner HISBAN Lirboyo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xE6052D1E),
                                        Color(0xB8094A32),
                                        Color(0x55094A32)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SyncStatusPill(isOnline = isOnline, sync = sync)
                            if (myAccount.adminAccess) {
                                Surface(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { onOpenAdminPanel() }
                                        .testTag("dashboard_admin_button"),
                                    color = GoldShimmer.copy(alpha = 0.25f),
                                    border = BorderStroke(1.dp, GoldShimmer)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.AdminPanelSettings,
                                            contentDescription = "Kelola Akses Admin",
                                            tint = Color(0xFFFFF3CC),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "Kelola Akses",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(0xFFFFF3CC)
                                        )
                                    }
                                }
                            }
                        }

                        Column {
                            Text(
                                text = "Assalamu'alaikum, ${myAccount.displayName.substringBefore(" ")}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color(0xFFFDF8EB)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "HISBAN Lirboyo • ${myAccount.roleEnum.label} (${myAccount.wilayahTugas})",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCDEEE0)
                            )
                        }
                    }
                }
            }
        }

        // Monitoring 4 Pilar Anggota HIMASAL / HISBAN
        item {
            SectionHeader(
                title = "Monitoring Data Induk HIMASAL",
                subtitle = "Total ${members.size} anggota di 4 Cabang HIMASAL",
                actionLabel = "Buka HIMASAL",
                onAction = { onNavigateMembersByKabupaten(null) }
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MonitoringStatTile(
                    icon = Icons.Filled.School,
                    label = MemberStatus.SANTRI.label,
                    subtitle = MemberStatus.SANTRI.shortNote,
                    count = totalSantri,
                    accent = EmeraldPrimary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateMembersByKabupaten(null) }
                )
                MonitoringStatTile(
                    icon = Icons.Filled.SupervisorAccount,
                    label = MemberStatus.PENASEHAT.label,
                    subtitle = MemberStatus.PENASEHAT.shortNote,
                    count = totalPenasehat,
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateMembersByKabupaten(null) }
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MonitoringStatTile(
                    icon = Icons.Filled.WorkspacePremium,
                    label = MemberStatus.ALUMNI.label,
                    subtitle = MemberStatus.ALUMNI.shortNote,
                    count = totalAlumni,
                    accent = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateMembersByKabupaten(null) }
                )
                MonitoringStatTile(
                    icon = Icons.Filled.Groups,
                    label = MemberStatus.PENGURUS.label,
                    subtitle = MemberStatus.PENGURUS.shortNote,
                    count = totalPengurus,
                    accent = InfoTeal,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateMembersByKabupaten(null) }
                )
            }
        }

        // 4 Cabang Data Induk HIMASAL Breakdown
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "4 Cabang Data Induk HIMASAL",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    val maxCount = KabupatenBanyumas.entries
                        .maxOfOrNull { k -> members.count { it.kabupaten == k.label } }
                        ?.coerceAtLeast(1) ?: 1

                    KabupatenBanyumas.entries.forEachIndexed { index, kab ->
                        val branchMembers = members.filter { it.kabupaten == kab.label }
                        val count = branchMembers.size
                        val santriCnt = branchMembers.count {
                            it.status == MemberStatus.SANTRI.name || it.status == MemberStatus.PENGURUS.name
                        }
                        val penasehatCnt = branchMembers.count { it.status == MemberStatus.PENASEHAT.name }
                        val alumniCnt = branchMembers.count { it.status == MemberStatus.ALUMNI.name }
                        val progress = count.toFloat() / maxCount.toFloat()

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onNavigateMembersByKabupaten(kab.label) }
                                .padding(vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${index + 1}. ${kab.himasalName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "$count jiwa",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "Santri: $santriCnt • Penasihat: $penasehatCnt • Alumni: $alumniCnt",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(5.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        }
                    }
                }
            }
        }

        // Ringkasan Keuangan Real-Time
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateFinance() }
                    .testTag("dashboard_finance_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.AccountBalanceWallet,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Kas HISBAN Real-time", style = MaterialTheme.typography.titleMedium)
                        }
                        StatusPill(
                            text = "$paidBills Lunas / $unpaidBills Tanggungan",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = formatRupiah(saldoKas),
                        style = MaterialTheme.typography.headlineLarge,
                        fontFamily = JetBrainsMonoFamily,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Masuk: ${formatRupiah(totalMasuk)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SuccessGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Keluar: ${formatRupiah(totalKeluar)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = DangerRed,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Notifikasi Penting
        item {
            SectionHeader(
                title = "Notifikasi Penting",
                subtitle = "Pengumuman resmi & peringatan organisasi",
                actionLabel = if (canManageEvents) "+ Siarkan" else null,
                onAction = if (canManageEvents) {
                    {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        showAnnouncementDialog = true
                    }
                } else null
            )
        }

        if (announcements.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Campaign,
                    title = "Belum Ada Notifikasi Penting",
                    subtitle = "Siarkan informasi penting untuk seluruh santri, pengurus, penasihat, dan alumni Banyumas."
                )
            }
        } else {
            items(announcements.take(4), key = { "ann_${it.id}" }) { ann ->
                AnnouncementCard(
                    announcement = ann,
                    canDelete = canManageEvents,
                    onDelete = { viewModel.deleteAnnouncement(ann.id) }
                )
            }
        }

        // Agenda Kegiatan HISBAN (Khusus Semua Santri)
        item {
            SectionHeader(
                title = "Agenda HISBAN (Semua Santri)",
                subtitle = "Agenda untuk semua santri • agenda alumni masuk ke menu HIMASAL",
                actionLabel = if (canManageEvents) "+ Agenda" else null,
                onAction = if (canManageEvents) {
                    {
                        editingEvent = null
                        showEventDialog = true
                    }
                } else null
            )
        }

        // Shortcut Banner to Agenda Alumni in HIMASAL menu
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onNavigateHimasalAgenda() }
                    .testTag("dashboard_himasal_agenda_link"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Agenda Khusus Alumni ($himasalEventCount)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = "Lihat & kelola agenda alumni di menu HIMASAL",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Buka Agenda Alumni HIMASAL",
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (hisbanEvents.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.CalendarMonth,
                    title = "Belum Ada Agenda Santri HISBAN",
                    subtitle = "Tambahkan agenda musyawarah, pengajian, ro'an, atau pulang bersama untuk semua santri Banyumas."
                )
            }
        } else {
            items(hisbanEvents, key = { "evt_${it.id}" }) { event ->
                SharedAgendaEventCard(
                    event = event,
                    canManage = canManageEvents,
                    onOpenAttendance = { onNavigateAttendanceForEvent(event.id) },
                    onEdit = {
                        editingEvent = event
                        showEventDialog = true
                    },
                    onDelete = { viewModel.deleteEvent(event.id) }
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showEventDialog) {
        SharedEventFormDialog(
            initial = editingEvent,
            defaultScope = EventScope.HISBAN,
            onDismiss = { showEventDialog = false },
            onSave = { evt, isEdit ->
                viewModel.saveEvent(evt, isEdit) { showEventDialog = false }
            }
        )
    }

    if (showAnnouncementDialog) {
        AnnouncementDialog(
            onDismiss = { showAnnouncementDialog = false },
            onSend = { title, msg, priority, target ->
                viewModel.createAnnouncement(title, msg, priority, target) { t, m ->
                    NotificationHelper.showImportantNotice(context, "HISBAN: $t", m)
                    showAnnouncementDialog = false
                }
            }
        )
    }
}

@Composable
private fun MonitoringStatTile(
    icon: ImageVector,
    label: String,
    subtitle: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(42.dp),
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.14f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AnnouncementCard(
    announcement: Announcement,
    canDelete: Boolean,
    onDelete: () -> Unit
) {
    val priority = AnnouncementPriority.fromRaw(announcement.priority)
    val badgeColor = when (priority) {
        AnnouncementPriority.PENTING -> DangerRed
        AnnouncementPriority.KEUANGAN -> WarningAmber
        AnnouncementPriority.INFO -> InfoTeal
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = badgeColor, modifier = Modifier.size(16.dp))
                    StatusPill(priority.label, badgeColor.copy(alpha = 0.14f), badgeColor)
                    StatusPill(
                        announcement.targetKabupaten,
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (canDelete) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Delete, contentDescription = "Hapus Notifikasi", modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(announcement.title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(2.dp))
            Text(
                announcement.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Oleh ${announcement.createdByName} • ${formatTimestampShort(announcement.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AnnouncementDialog(
    onDismiss: () -> Unit,
    onSend: (String, String, AnnouncementPriority, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf(AnnouncementPriority.PENTING) }
    var target by remember { mutableStateOf("SEMUA") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Siarkan Notifikasi Penting") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Pengumuman") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Isi Pesan Penting") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Prioritas", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AnnouncementPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) }
                        )
                    }
                }
                Text("Target Cabang HIMASAL", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("SEMUA", "Banyumas", "Banjarnegara").forEach { w ->
                        FilterChip(
                            selected = target == w,
                            onClick = { target = w },
                            label = { Text(w, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Purbalingga", "Cilacap").forEach { w ->
                        FilterChip(
                            selected = target == w,
                            onClick = { target = w },
                            label = { Text(w, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSend(title, message, priority, target) }) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Siarkan")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
