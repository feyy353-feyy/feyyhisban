package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BOOTSTRAP_ADMIN_EMAIL
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.data.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.InfoTeal
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.HisbanViewModel
import com.example.ui.viewmodel.sortedDescByTimestamp

@Composable
fun AdminAccessScreen(
    viewModel: HisbanViewModel,
    myAccount: UserAccount,
    onSignOut: () -> Unit
) {
    val accountsUi by viewModel.allUserAccountsState.collectAsStateWithLifecycle()
    val accounts = remember(accountsUi) {
        ((accountsUi as? UiState.Success)?.data?.items ?: emptyList()).sortedDescByTimestamp { it.updatedAt ?: it.createdAt }
    }
    var editingUser by remember { mutableStateOf<UserAccount?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Current User Profile Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier.size(52.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(myAccount.displayName, style = MaterialTheme.typography.titleLarge)
                            Text(myAccount.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(myAccount.roleEnum.label, EmeraldPrimary.copy(alpha = 0.14f), EmeraldPrimary)
                                StatusPill(myAccount.wilayahTugas, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(12.dp))

                    Text("Hak Akses Modul Anda:", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    PermissionBadgeRow(myAccount)

                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                        border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.5f))
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Keluar dari Akun Google")
                    }
                }
            }
        }

        if (myAccount.adminAccess) {
            item {
                SectionHeader(
                    title = "Kelola Akses User (${accounts.size})",
                    subtitle = "Atur peran, status aktif, wilayah tugas, dan izin modul seluruh pengguna secara menyeluruh"
                )
            }

            if (accounts.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.ManageAccounts,
                        title = "Belum Ada Pengguna Lain",
                        subtitle = "Setiap pengurus atau anggota yang login akan muncul di sini untuk Anda setujui dan atur hak aksesnya."
                    )
                }
            } else {
                items(accounts, key = { it.uid.ifBlank { it.id } }) { acc ->
                    UserAccessCard(
                        account = acc,
                        onManage = { editingUser = acc }
                    )
                }
            }
        } else {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Security,
                    title = "Akses Panel Admin Terbatas",
                    subtitle = "Hanya Super Admin HISBAN Lirboyo yang dapat mengatur peran dan hak akses pengguna lain."
                )
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    editingUser?.let { target ->
        EditUserAccessDialog(
            account = target,
            onDismiss = { editingUser = null },
            onSave = { role, active, m, f, l, a, e, wilayah ->
                viewModel.updateUserAccess(
                    target = target,
                    newRole = role,
                    active = active,
                    canManageMembers = m,
                    canManageFinance = f,
                    canManageLetters = l,
                    canManageAttendance = a,
                    canManageEvents = e,
                    wilayahTugas = wilayah
                ) { editingUser = null }
            }
        )
    }
}

@Composable
private fun UserAccessCard(
    account: UserAccount,
    onManage: () -> Unit
) {
    val roleColor = when (account.roleEnum) {
        UserRole.ADMIN -> EmeraldPrimary
        UserRole.BENDAHARA -> WarningAmber
        UserRole.SEKRETARIS -> InfoTeal
        UserRole.PENGURUS -> MaterialTheme.colorScheme.secondary
        UserRole.VIEWER -> MaterialTheme.colorScheme.outline
        UserRole.PENDING -> DangerRed
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, if (account.roleEnum == UserRole.PENDING) DangerRed.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(account.displayName, style = MaterialTheme.typography.titleMedium)
                    Text(account.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(account.roleEnum.label, roleColor.copy(alpha = 0.14f), roleColor)
                    if (!account.active) {
                        StatusPill("Nonaktif", DangerRed.copy(alpha = 0.14f), DangerRed)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            PermissionBadgeRow(account)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Wilayah: ${account.wilayahTugas}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onManage,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Atur Akses")
                }
            }
        }
    }
}

@Composable
private fun PermissionBadgeRow(account: UserAccount) {
    val badges = buildList {
        if (account.adminAccess || account.canManageMembers) add("Data Induk")
        if (account.adminAccess || account.canManageFinance) add("Keuangan")
        if (account.adminAccess || account.canManageLetters) add("Surat")
        if (account.adminAccess || account.canManageAttendance) add("Absensi NFC")
        if (account.adminAccess || account.canManageEvents) add("Agenda")
    }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (badges.isEmpty()) {
            StatusPill("Hanya Baca / Menunggu", MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            badges.forEach { label ->
                StatusPill(label, SuccessGreen.copy(alpha = 0.12f), SuccessGreen)
            }
        }
    }
}

@Composable
private fun EditUserAccessDialog(
    account: UserAccount,
    onDismiss: () -> Unit,
    onSave: (UserRole, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, String) -> Unit
) {
    val isBootstrap = account.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)
    var role by remember { mutableStateOf(account.roleEnum) }
    var active by remember { mutableStateOf(account.active) }
    var canMembers by remember { mutableStateOf(account.canManageMembers) }
    var canFinance by remember { mutableStateOf(account.canManageFinance) }
    var canLetters by remember { mutableStateOf(account.canManageLetters) }
    var canAttendance by remember { mutableStateOf(account.canManageAttendance) }
    var canEvents by remember { mutableStateOf(account.canManageEvents) }
    var wilayah by remember { mutableStateOf(account.wilayahTugas) }

    fun applyRolePreset(selected: UserRole) {
        role = selected
        when (selected) {
            UserRole.ADMIN -> {
                active = true; canMembers = true; canFinance = true; canLetters = true; canAttendance = true; canEvents = true
            }
            UserRole.PENGURUS -> {
                active = true; canMembers = true; canFinance = false; canLetters = true; canAttendance = true; canEvents = true
            }
            UserRole.BENDAHARA -> {
                active = true; canMembers = false; canFinance = true; canLetters = false; canAttendance = false; canEvents = false
            }
            UserRole.SEKRETARIS -> {
                active = true; canMembers = true; canFinance = false; canLetters = true; canAttendance = true; canEvents = true
            }
            UserRole.VIEWER -> {
                active = true; canMembers = false; canFinance = false; canLetters = false; canAttendance = false; canEvents = false
            }
            UserRole.PENDING -> {
                canMembers = false; canFinance = false; canLetters = false; canAttendance = false; canEvents = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Atur Hak Akses Pengguna") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(account.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(account.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Text("Pilih Peran (Preset Otomatis):", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    UserRole.entries.forEach { r ->
                        FilterChip(
                            selected = role == r,
                            enabled = !isBootstrap || r == UserRole.ADMIN,
                            onClick = { applyRolePreset(r) },
                            label = { Text(r.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                OutlinedTextField(
                    value = wilayah,
                    onValueChange = { wilayah = it },
                    label = { Text("Wilayah Tugas (Kabupaten / Semua)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()
                PermissionToggleRow("Akun Aktif", active, enabled = !isBootstrap) { active = it }
                PermissionToggleRow("Kelola Data Induk & Mutasi", canMembers, enabled = role != UserRole.ADMIN) { canMembers = it }
                PermissionToggleRow("Kelola Keuangan & Bayar Offline", canFinance, enabled = role != UserRole.ADMIN) { canFinance = it }
                PermissionToggleRow("Kelola Surat, Kop & Stempel", canLetters, enabled = role != UserRole.ADMIN) { canLetters = it }
                PermissionToggleRow("Kelola Absensi, NFC & Barcode", canAttendance, enabled = role != UserRole.ADMIN) { canAttendance = it }
                PermissionToggleRow("Kelola Agenda & Notifikasi", canEvents, enabled = role != UserRole.ADMIN) { canEvents = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(role, active, canMembers, canFinance, canLetters, canAttendance, canEvents, wilayah)
                }
            ) { Text("Simpan Akses") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun PermissionToggleRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}
