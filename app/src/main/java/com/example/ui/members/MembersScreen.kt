package com.example.ui.members

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AgendaEvent
import com.example.data.EventScope
import com.example.data.KabupatenBanyumas
import com.example.data.Member
import com.example.data.MemberStatus
import com.example.data.MutationLog
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HimasalCabangFilterRow
import com.example.ui.components.SharedAgendaEventCard
import com.example.ui.components.SharedEventFormDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldShimmer
import com.example.ui.theme.InfoTeal
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.HisbanViewModel
import com.example.ui.viewmodel.sortedDescByTimestamp
import com.example.util.BarcodeUtils
import com.example.util.formatTimestampShort
import com.example.util.todayShortDate

@Composable
fun MembersScreen(
    viewModel: HisbanViewModel,
    myAccount: UserAccount,
    initialKabupatenFilter: String? = null,
    initialTab: Int = 0,
    onJumpToNfcWriter: (String) -> Unit,
    onNavigateAttendanceForEvent: (String) -> Unit
) {
    val membersUi by viewModel.membersState.collectAsStateWithLifecycle()
    val eventsUi by viewModel.eventsState.collectAsStateWithLifecycle()
    val mutationsUi by viewModel.mutationsState.collectAsStateWithLifecycle()

    val members = remember(membersUi) {
        ((membersUi as? UiState.Success)?.data?.items ?: emptyList()).sortedDescByTimestamp { it.updatedAt ?: it.createdAt }
    }
    val himasalEvents = remember(eventsUi) {
        ((eventsUi as? UiState.Success)?.data?.items ?: emptyList())
            .filter { it.scopeEnum == EventScope.HIMASAL }
            .sortedDescByTimestamp { it.createdAt }
    }
    val mutations = remember(mutationsUi) {
        ((mutationsUi as? UiState.Success)?.data?.items ?: emptyList()).sortedDescByTimestamp { it.createdAt }
    }

    var activeTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedKabupaten by remember { mutableStateOf(initialKabupatenFilter) }
    var selectedStatus by remember { mutableStateOf<MemberStatus?>(null) }

    LaunchedEffect(initialKabupatenFilter) {
        selectedKabupaten = initialKabupatenFilter
    }
    LaunchedEffect(initialTab) {
        activeTab = initialTab.coerceIn(0, 2)
    }

    var showFormDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<Member?>(null) }
    var mutatingMember by remember { mutableStateOf<Member?>(null) }
    var cardPreviewMember by remember { mutableStateOf<Member?>(null) }
    var showEventDialog by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<AgendaEvent?>(null) }

    val canManageMembers = myAccount.adminAccess || myAccount.canManageMembers
    val canManageEvents = myAccount.adminAccess || myAccount.canManageEvents

    val filteredMembers = remember(members, searchQuery, selectedKabupaten, selectedStatus) {
        members.filter { m ->
            val matchKab = selectedKabupaten == null || m.kabupaten == selectedKabupaten
            val matchStatus = selectedStatus == null || m.status == selectedStatus!!.name
            val q = searchQuery.trim()
            val matchQ = q.isEmpty() ||
                m.fullName.contains(q, ignoreCase = true) ||
                m.nis.contains(q, ignoreCase = true) ||
                m.asrama.contains(q, ignoreCase = true) ||
                m.kecamatan.contains(q, ignoreCase = true) ||
                m.kabupatenEnum.himasalName.contains(q, ignoreCase = true)
            matchKab && matchStatus && matchQ
        }
    }

    val filteredHimasalEvents = remember(himasalEvents, selectedKabupaten) {
        himasalEvents.filter { ev ->
            selectedKabupaten == null || ev.targetCabang == "SEMUA" || ev.targetCabang == selectedKabupaten
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TabRow(selectedTabIndex = activeTab) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Data Induk (${members.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Filled.Badge, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("himasal_tab_members")
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Agenda Alumni (${himasalEvents.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("himasal_tab_agenda")
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    text = { Text("Mutasi (${mutations.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    icon = { Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("himasal_tab_mutations")
                )
            }

            when (activeTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 4 Cabang HIMASAL Overview Selector
                        item {
                            HimasalBranchesOverview(
                                members = members,
                                selectedKabupaten = selectedKabupaten,
                                onSelectKabupaten = { kab ->
                                    selectedKabupaten = if (selectedKabupaten == kab) null else kab
                                }
                            )
                        }

                        // Ketentuan Tingkatan HIMASAL Legend
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Ketentuan Data Induk HIMASAL: Santri (belum tamat) • Penasihat (sudah tamat, belum muqim) • Alumni (sudah tamat & muqim)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        // Search & Filter Controls
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Cari nama, NIS, cabang HIMASAL, asrama...") },
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("members_search_input")
                                )
                                HimasalCabangFilterRow(
                                    selected = selectedKabupaten,
                                    onSelect = { selectedKabupaten = it }
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = selectedStatus == null,
                                        onClick = { selectedStatus = null },
                                        label = { Text("Semua Status") }
                                    )
                                    MemberStatus.entries.forEach { st ->
                                        FilterChip(
                                            selected = selectedStatus == st,
                                            onClick = { selectedStatus = if (selectedStatus == st) null else st },
                                            label = { Text("${st.label} (${st.shortNote})") }
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredMembers.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.PersonSearch,
                                    title = if (members.isEmpty()) "Data Induk HIMASAL Masih Kosong" else "Data Tidak Ditemukan",
                                    subtitle = if (members.isEmpty()) {
                                        "Tambahkan data Santri (belum tamat), Penasihat (tamat, belum muqim), atau Alumni (tamat & muqim) untuk 4 Cabang HIMASAL."
                                    } else {
                                        "Ubah kata kunci pencarian atau pilih cabang HIMASAL / status lainnya."
                                    }
                                )
                            }
                        } else {
                            items(filteredMembers, key = { it.id }) { member ->
                                MemberCard(
                                    member = member,
                                    canManage = canManageMembers,
                                    onShowCard = { cardPreviewMember = member },
                                    onMutate = { mutatingMember = member },
                                    onEdit = {
                                        editingMember = member
                                        showFormDialog = true
                                    },
                                    onDelete = { viewModel.deleteMember(member.id) }
                                )
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "Agenda Khusus Alumni (HIMASAL)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "Seluruh agenda yang bersifat alumni (HIMASAL Banyumas, Banjarnegara, Purbalingga, Cilacap) dikelola di sini. Agenda untuk semua santri otomatis masuk ke menu HISBAN.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }

                        item {
                            HimasalCabangFilterRow(
                                selected = selectedKabupaten,
                                onSelect = { selectedKabupaten = it }
                            )
                        }

                        if (filteredHimasalEvents.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.CalendarMonth,
                                    title = "Belum Ada Agenda Alumni HIMASAL",
                                    subtitle = "Tekan tombol + untuk menambahkan agenda silaturahmi, haul, atau musyawarah alumni HIMASAL Banyumas, Banjarnegara, Purbalingga, atau Cilacap."
                                )
                            }
                        } else {
                            items(filteredHimasalEvents, key = { "himasal_evt_${it.id}" }) { event ->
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
                    }
                }

                2 -> {
                    if (mutations.isEmpty()) {
                        Box(modifier = Modifier.padding(16.dp)) {
                            EmptyStateCard(
                                icon = Icons.AutoMirrored.Filled.CompareArrows,
                                title = "Belum Ada Riwayat Mutasi",
                                subtitle = "Catat perpindahan status Santri (belum tamat) → Penasihat (tamat, belum muqim) → Alumni (tamat & muqim)."
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(mutations, key = { it.id }) { mut ->
                                MutationLogCard(mut)
                            }
                        }
                    }
                }
            }
        }

        if (activeTab == 0 && canManageMembers) {
            FloatingActionButton(
                onClick = {
                    editingMember = null
                    showFormDialog = true
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
                    .testTag("add_member_fab"),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah Anggota HIMASAL")
            }
        } else if (activeTab == 1 && canManageEvents) {
            FloatingActionButton(
                onClick = {
                    editingEvent = null
                    showEventDialog = true
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
                    .testTag("add_himasal_event_fab"),
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah Agenda Alumni HIMASAL")
            }
        }
    }

    if (showFormDialog) {
        MemberFormDialog(
            initial = editingMember,
            defaultKabupaten = selectedKabupaten,
            onDismiss = { showFormDialog = false },
            onSave = { member, isEdit ->
                viewModel.saveMember(member, isEdit) { showFormDialog = false }
            }
        )
    }

    if (showEventDialog) {
        SharedEventFormDialog(
            initial = editingEvent,
            defaultScope = EventScope.HIMASAL,
            defaultCabang = selectedKabupaten ?: "SEMUA",
            onDismiss = { showEventDialog = false },
            onSave = { evt, isEdit ->
                viewModel.saveEvent(evt, isEdit) { showEventDialog = false }
            }
        )
    }

    mutatingMember?.let { target ->
        MutateMemberDialog(
            member = target,
            onDismiss = { mutatingMember = null },
            onConfirm = { toStatus, newJabatan, reason, date ->
                viewModel.mutateMember(target, toStatus, newJabatan, reason, date) {
                    mutatingMember = null
                }
            }
        )
    }

    cardPreviewMember?.let { target ->
        DigitalMemberCardDialog(
            member = target,
            onDismiss = { cardPreviewMember = null },
            onWriteNfc = {
                cardPreviewMember = null
                onJumpToNfcWriter(target.id)
            }
        )
    }
}

@Composable
private fun HimasalBranchesOverview(
    members: List<Member>,
    selectedKabupaten: String?,
    onSelectKabupaten: (String) -> Unit
) {
    val branches = KabupatenBanyumas.entries
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "4 Cabang Data Induk HIMASAL",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        branches.chunked(2).forEachIndexed { rowIdx, pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEachIndexed { colIdx, kab ->
                    val branchNumber = rowIdx * 2 + colIdx + 1
                    val branchMembers = members.filter { it.kabupaten == kab.label }
                    val santriCount = branchMembers.count {
                        it.status == MemberStatus.SANTRI.name || it.status == MemberStatus.PENGURUS.name
                    }
                    val penasehatCount = branchMembers.count { it.status == MemberStatus.PENASEHAT.name }
                    val alumniCount = branchMembers.count { it.status == MemberStatus.ALUMNI.name }
                    val isSelected = selectedKabupaten == kab.label

                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectKabupaten(kab.label) }
                            .testTag("himasal_branch_card_${kab.code.lowercase()}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerLowest
                        ),
                        border = BorderStroke(
                            width = if (isSelected) 1.6.dp else 1.dp,
                            color = if (isSelected) EmeraldPrimary else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$branchNumber. ${kab.himasalName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${branchMembers.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = EmeraldPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Santri: $santriCount • Penasihat: $penasehatCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Alumni (Muqim): $alumniCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberCard(
    member: Member,
    canManage: Boolean,
    onShowCard: () -> Unit,
    onMutate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColor = when (member.statusEnum) {
        MemberStatus.SANTRI -> EmeraldPrimary
        MemberStatus.PENGURUS -> InfoTeal
        MemberStatus.PENASEHAT -> MaterialTheme.colorScheme.secondary
        MemberStatus.ALUMNI -> MaterialTheme.colorScheme.tertiary
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        modifier = Modifier.size(44.dp),
                        shape = CircleShape,
                        color = statusColor.copy(alpha = 0.14f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = member.fullName.take(2).uppercase(),
                                style = MaterialTheme.typography.titleSmall,
                                color = statusColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(member.fullName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "NIS: ${member.nis} • ${member.kabupatenEnum.himasalName}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    StatusPill(member.statusEnum.label, statusColor.copy(alpha = 0.14f), statusColor)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = member.statusEnum.shortNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            val detailLine = buildString {
                if (member.asrama.isNotBlank()) append("Asrama ${member.asrama}")
                if (member.kamar.isNotBlank()) append(" (${member.kamar})")
                if (member.kecamatan.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(member.kecamatan)
                }
                if (member.jabatan.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(member.jabatan)
                }
            }
            if (detailLine.isNotBlank()) {
                Text(detailLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        text = if (member.nfcUid.isNotBlank()) "NFC Aktif" else "NFC Belum",
                        containerColor = if (member.nfcUid.isNotBlank()) SuccessGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (member.nfcUid.isNotBlank()) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Angk. ${member.tahunMasuk}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onShowCard, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.QrCode2, contentDescription = "Kartu QR & Barcode", tint = MaterialTheme.colorScheme.primary)
                    }
                    if (canManage) {
                        IconButton(onClick = onMutate, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = "Mutasi Status", tint = MaterialTheme.colorScheme.secondary)
                        }
                        IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit Anggota")
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Filled.Delete, contentDescription = "Hapus Anggota", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MutationLogCard(log: MutationLog) {
    val fromEnum = MemberStatus.fromRaw(log.fromStatus)
    val toEnum = MemberStatus.fromRaw(log.toStatus)
    val himasalLabel = KabupatenBanyumas.fromLabel(log.kabupaten).himasalName

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(log.memberName, style = MaterialTheme.typography.titleMedium)
                StatusPill(himasalLabel, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(
                    "${fromEnum.label} (${fromEnum.shortNote})",
                    MaterialTheme.colorScheme.surfaceContainerHigh,
                    MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
                StatusPill(
                    "${toEnum.label} (${toEnum.shortNote})",
                    MaterialTheme.colorScheme.secondaryContainer,
                    MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(log.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Efektif: ${log.effectiveDate} • Oleh ${log.createdByName} (${formatTimestampShort(log.createdAt)})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MemberFormDialog(
    initial: Member?,
    defaultKabupaten: String?,
    onDismiss: () -> Unit,
    onSave: (Member, Boolean) -> Unit
) {
    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var nis by remember { mutableStateOf(initial?.nis ?: "HSB-${(1000..9999).random()}") }
    var status by remember { mutableStateOf(initial?.statusEnum ?: MemberStatus.SANTRI) }
    var kabupaten by remember {
        mutableStateOf(
            initial?.kabupatenEnum
                ?: defaultKabupaten?.let { KabupatenBanyumas.fromLabel(it) }
                ?: KabupatenBanyumas.BANYUMAS
        )
    }
    var kecamatan by remember { mutableStateOf(initial?.kecamatan ?: "") }
    var asrama by remember { mutableStateOf(initial?.asrama ?: "Komplek Induk") }
    var kamar by remember { mutableStateOf(initial?.kamar ?: "") }
    var tahunMasuk by remember { mutableStateOf((initial?.tahunMasuk ?: 2024L).toString()) }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var jabatan by remember { mutableStateOf(initial?.jabatan ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Tambah Data Induk HIMASAL" else "Edit Data Induk HIMASAL") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Nama Lengkap") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nis,
                        onValueChange = { nis = it },
                        label = { Text("NIS / No. Induk") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = tahunMasuk,
                        onValueChange = { tahunMasuk = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Thn Masuk") },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }

                Text("Cabang Data Induk HIMASAL", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KabupatenBanyumas.entries.forEachIndexed { idx, kab ->
                        FilterChip(
                            selected = kabupaten == kab,
                            onClick = { kabupaten = kab },
                            label = { Text("${idx + 1}. ${kab.himasalName}", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Text("Status Keanggotaan (${status.shortNote})", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MemberStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text("${st.label} (${st.shortNote})", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = kecamatan,
                    onValueChange = { kecamatan = it },
                    label = { Text("Kecamatan / Desa Asal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = asrama,
                        onValueChange = { asrama = it },
                        label = { Text("Asrama / Unit") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = kamar,
                        onValueChange = { kamar = it },
                        label = { Text("Kamar") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("No. HP / Wali") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = jabatan,
                    onValueChange = { jabatan = it },
                    label = { Text("Jabatan / Keterangan Muqim") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val member = (initial ?: Member()).copy(
                        nis = nis,
                        fullName = fullName,
                        status = status.name,
                        kabupaten = kabupaten.label,
                        kecamatan = kecamatan,
                        asrama = asrama,
                        kamar = kamar,
                        tahunMasuk = tahunMasuk.toLongOrNull() ?: 2024L,
                        phone = phone,
                        jabatan = jabatan,
                        notes = notes
                    )
                    onSave(member, initial != null)
                }
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun MutateMemberDialog(
    member: Member,
    onDismiss: () -> Unit,
    onConfirm: (MemberStatus, String, String, String) -> Unit
) {
    val options = MemberStatus.entries.filter { it != member.statusEnum }
    var targetStatus by remember {
        mutableStateOf(
            when (member.statusEnum) {
                MemberStatus.SANTRI -> MemberStatus.PENASEHAT
                MemberStatus.PENGURUS -> MemberStatus.PENASEHAT
                MemberStatus.PENASEHAT -> MemberStatus.ALUMNI
                MemberStatus.ALUMNI -> MemberStatus.PENASEHAT
            }
        )
    }
    var newJabatan by remember {
        mutableStateOf(
            when (targetStatus) {
                MemberStatus.ALUMNI -> "Muqim • ${member.kabupatenEnum.himasalName}"
                MemberStatus.PENASEHAT -> "Penasihat • ${member.kabupatenEnum.himasalName}"
                else -> member.jabatan
            }
        )
    }
    var reason by remember { mutableStateOf("") }
    var effectiveDate by remember { mutableStateOf(todayShortDate()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mutasi Status HIMASAL") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${member.fullName} • ${member.kabupatenEnum.himasalName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Status Saat Ini: ${member.statusEnum.label} (${member.statusEnum.shortNote})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("Mutasi Ke Status Baru:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    options.forEach { st ->
                        FilterChip(
                            selected = targetStatus == st,
                            onClick = {
                                targetStatus = st
                                newJabatan = when (st) {
                                    MemberStatus.ALUMNI -> "Muqim • ${member.kabupatenEnum.himasalName}"
                                    MemberStatus.PENASEHAT -> "Penasihat • ${member.kabupatenEnum.himasalName}"
                                    else -> member.jabatan
                                }
                            },
                            label = { Text("${st.label} (${st.shortNote})", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = newJabatan,
                    onValueChange = { newJabatan = it },
                    label = { Text("Jabatan / Keterangan Baru") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = effectiveDate,
                    onValueChange = { effectiveDate = it },
                    label = { Text("Tanggal Efektif Mutasi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Alasan / Dasar Mutasi") },
                    placeholder = { Text("Misal: Tamat Madrasah Hidayatul Mubtadi-ien / Boyong Muqim") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(targetStatus, newJabatan, reason, effectiveDate) }) {
                Text("Proses Mutasi")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun DigitalMemberCardDialog(
    member: Member,
    onDismiss: () -> Unit,
    onWriteNfc: () -> Unit
) {
    val qrPayload = remember(member) { member.barcodeCode.ifBlank { member.nis } }
    val qrBitmap = remember(qrPayload) { BarcodeUtils.generateQrBitmap(qrPayload, 420) }
    val barcodeBitmap = remember(qrPayload) { BarcodeUtils.generateCode128Bitmap(qrPayload, 640, 140) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kartu Digital HIMASAL / HISBAN") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = EmeraldPrimary,
                    border = BorderStroke(1.5.dp, GoldShimmer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${member.kabupatenEnum.himasalName.uppercase()} • PP. LIRBOYO",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldShimmer
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = member.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = "${member.statusEnum.label} (${member.statusEnum.shortNote}) • NIS ${member.nis}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCDEEE0)
                        )
                        Spacer(Modifier.height(12.dp))
                        if (qrBitmap != null) {
                            Surface(shape = RoundedCornerShape(12.dp), color = Color.White) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "QR Code ${member.fullName}",
                                    modifier = Modifier
                                        .size(164.dp)
                                        .padding(8.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        if (barcodeBitmap != null) {
                            Surface(shape = RoundedCornerShape(8.dp), color = Color.White) {
                                Image(
                                    bitmap = barcodeBitmap.asImageBitmap(),
                                    contentDescription = "Barcode ${member.fullName}",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = qrPayload,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (member.nfcUid.isNotBlank()) "Chip NFC Tertaut: ${member.nfcUid}" else "Chip NFC belum diisi",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMonoFamily
                )
            }
        },
        confirmButton = {
            Button(onClick = onWriteNfc) {
                Icon(Icons.Filled.Nfc, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Isi Chip NFC")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
