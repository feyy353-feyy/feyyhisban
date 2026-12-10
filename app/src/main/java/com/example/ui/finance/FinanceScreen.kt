package com.example.ui.finance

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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BillCategory
import com.example.data.BillStatus
import com.example.data.FinanceBill
import com.example.data.FinanceTransaction
import com.example.data.KabupatenBanyumas
import com.example.data.Member
import com.example.data.MemberStatus
import com.example.data.PaymentMethod
import com.example.data.SyncMetadata
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KabupatenFilterRow
import com.example.ui.components.StatusPill
import com.example.ui.components.SyncStatusPill
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.HisbanViewModel
import com.example.ui.viewmodel.sortedDescByTimestamp
import com.example.util.formatRupiah
import com.example.util.formatTimestampShort
import com.example.util.todayShortDate

@Composable
fun FinanceScreen(
    viewModel: HisbanViewModel,
    myAccount: UserAccount,
    isOnline: Boolean,
    sync: SyncMetadata
) {
    val membersUi by viewModel.membersState.collectAsStateWithLifecycle()
    val billsUi by viewModel.billsState.collectAsStateWithLifecycle()
    val txUi by viewModel.transactionsState.collectAsStateWithLifecycle()

    val members = remember(membersUi) {
        ((membersUi as? UiState.Success)?.data?.items ?: emptyList()).sortedBy { it.fullName }
    }
    val bills = remember(billsUi) {
        ((billsUi as? UiState.Success)?.data?.items ?: emptyList()).sortedDescByTimestamp { it.updatedAt ?: it.createdAt }
    }
    val transactions = remember(txUi) {
        ((txUi as? UiState.Success)?.data?.items ?: emptyList()).sortedDescByTimestamp { it.createdAt }
    }

    var activeTab by remember { mutableIntStateOf(0) }
    var billFilterStatus by remember { mutableStateOf<BillStatus?>(null) }
    var selectedKabupaten by remember { mutableStateOf<String?>(null) }

    var showCreateBillDialog by remember { mutableStateOf(false) }
    var showBulkBillDialog by remember { mutableStateOf(false) }
    var showCreateTxDialog by remember { mutableStateOf(false) }
    var confirmingSettleBill by remember { mutableStateOf<FinanceBill?>(null) }

    val canManage = myAccount.adminAccess || myAccount.canManageFinance

    val totalMasuk = transactions.filter { it.type == TransactionType.PEMASUKAN.name }.sumOf { it.amount }
    val totalKeluar = transactions.filter { it.type == TransactionType.PENGELUARAN.name }.sumOf { it.amount }
    val saldoKas = totalMasuk - totalKeluar
    val paidCount = bills.count { it.settled }
    val totalBills = bills.size.coerceAtLeast(1)
    val lunasRatio = paidCount.toFloat() / totalBills.toFloat()

    val filteredBills = remember(bills, billFilterStatus, selectedKabupaten) {
        bills.filter { b ->
            val matchStatus = billFilterStatus == null || b.status == billFilterStatus!!.name
            val matchKab = selectedKabupaten == null || b.kabupaten == selectedKabupaten
            matchStatus && matchKab
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Real-time Financial Report Summary Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = EmeraldPrimary)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Laporan Keuangan Real-time",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFCDEEE0)
                        )
                        SyncStatusPill(isOnline = isOnline, sync = sync)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = formatRupiah(saldoKas),
                        style = MaterialTheme.typography.headlineLarge,
                        fontFamily = JetBrainsMonoFamily,
                        color = Color.White
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.12f)
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.ArrowDownward, contentDescription = null, tint = Color(0xFF8CF0BD), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Column {
                                    Text("Pemasukan", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCDEEE0))
                                    Text(formatRupiah(totalMasuk), style = MaterialTheme.typography.labelLarge, color = Color.White, fontFamily = JetBrainsMonoFamily)
                                }
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.12f)
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.ArrowUpward, contentDescription = null, tint = Color(0xFFFFB4A6), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Column {
                                    Text("Pengeluaran", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCDEEE0))
                                    Text(formatRupiah(totalKeluar), style = MaterialTheme.typography.labelLarge, color = Color.White, fontFamily = JetBrainsMonoFamily)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Pelunasan Tanggungan", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCDEEE0))
                        Text("$paidCount / ${bills.size} Lunas", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { if (bills.isEmpty()) 0f else lunasRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = Color(0xFFD4AF37),
                        trackColor = Color.White.copy(alpha = 0.2f)
                    )
                }
            }

            TabRow(selectedTabIndex = activeTab) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Tanggungan (${bills.size})") },
                    icon = { Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Buku Kas (${transactions.size})") },
                    icon = { Icon(Icons.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            if (activeTab == 0) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = billFilterStatus == null,
                                onClick = { billFilterStatus = null },
                                label = { Text("Semua") }
                            )
                            FilterChip(
                                selected = billFilterStatus == BillStatus.BELUM_LUNAS,
                                onClick = { billFilterStatus = BillStatus.BELUM_LUNAS },
                                label = { Text("Belum Lunas") }
                            )
                            FilterChip(
                                selected = billFilterStatus == BillStatus.LUNAS,
                                onClick = { billFilterStatus = BillStatus.LUNAS },
                                label = { Text("Lunas") }
                            )
                        }
                        if (canManage) {
                            OutlinedButton(
                                onClick = { showBulkBillDialog = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Filled.GroupAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Massal", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    KabupatenFilterRow(selected = selectedKabupaten, onSelect = { selectedKabupaten = it })
                }

                if (filteredBills.isEmpty()) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Filled.Payments,
                            title = "Belum Ada Data Tanggungan",
                            subtitle = "Buat tagihan syahriyah, pulang bersama, atau kegiatan. Bayar tunai offline langsung tercatat LUNAS dan otomatis rekap saat online."
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredBills, key = { it.id }) { bill ->
                            BillCard(
                                bill = bill,
                                canManage = canManage,
                                isAdmin = myAccount.adminAccess,
                                onPayOffline = { confirmingSettleBill = bill },
                                onDelete = { viewModel.deleteBill(bill.id) }
                            )
                        }
                    }
                }
            } else {
                if (transactions.isEmpty()) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Filled.AccountBalanceWallet,
                            title = "Buku Kas Masih Kosong",
                            subtitle = "Catat pemasukan atau pengeluaran organisasi, atau lunasi tanggungan santri untuk otomatis masuk buku kas."
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(transactions, key = { it.id }) { tx ->
                            TransactionCard(
                                tx = tx,
                                canDelete = canManage,
                                onDelete = { viewModel.deleteTransaction(tx.id) }
                            )
                        }
                    }
                }
            }
        }

        if (canManage) {
            FloatingActionButton(
                onClick = {
                    if (activeTab == 0) showCreateBillDialog = true else showCreateTxDialog = true
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
                    .testTag("finance_add_fab"),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Filled.Add, contentDescription = if (activeTab == 0) "Tambah Tagihan" else "Tambah Transaksi Kas")
            }
        }
    }

    confirmingSettleBill?.let { bill ->
        SettleOfflineDialog(
            bill = bill,
            isOnline = isOnline,
            onDismiss = { confirmingSettleBill = null },
            onConfirm = { method ->
                viewModel.settleBillOffline(bill, method)
                confirmingSettleBill = null
            }
        )
    }

    if (showCreateBillDialog) {
        CreateBillDialog(
            members = members,
            onDismiss = { showCreateBillDialog = false },
            onSave = { member, title, cat, amount, due ->
                viewModel.createBill(member, title, cat, amount, due) { showCreateBillDialog = false }
            }
        )
    }

    if (showBulkBillDialog) {
        CreateBulkBillDialog(
            members = members,
            onDismiss = { showBulkBillDialog = false },
            onSave = { list, title, cat, amount, due ->
                viewModel.createBulkBills(list, title, cat, amount, due) { showBulkBillDialog = false }
            }
        )
    }

    if (showCreateTxDialog) {
        CreateTransactionDialog(
            onDismiss = { showCreateTxDialog = false },
            onSave = { type, title, cat, amount, method, kab, notes ->
                viewModel.saveTransaction(type, title, cat, amount, method, kab, notes) { showCreateTxDialog = false }
            }
        )
    }
}

@Composable
private fun BillCard(
    bill: FinanceBill,
    canManage: Boolean,
    isAdmin: Boolean,
    onPayOffline: () -> Unit,
    onDelete: () -> Unit
) {
    val isPaid = bill.settled
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(
            1.dp,
            if (isPaid) SuccessGreen.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(bill.memberName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${bill.memberNis} • ${bill.kabupaten}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    text = if (isPaid) "LUNAS" else "BELUM LUNAS",
                    containerColor = if (isPaid) SuccessGreen.copy(alpha = 0.16f) else WarningAmber.copy(alpha = 0.16f),
                    contentColor = if (isPaid) SuccessGreen else WarningAmber
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(bill.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${BillCategory.fromRaw(bill.category).label} • Jatuh tempo: ${bill.dueDate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = formatRupiah(bill.amount),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(10.dp))

            if (isPaid) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SuccessGreen.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Kwitansi ${bill.receiptNo} • ${PaymentMethod.fromRaw(bill.paidMethod).label} oleh ${bill.paidByName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SuccessGreen
                            )
                        }
                        if (isAdmin) {
                            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Filled.Delete, contentDescription = "Hapus Tagihan", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            } else if (canManage) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Delete, contentDescription = "Hapus Tagihan", tint = DangerRed, modifier = Modifier.size(18.dp))
                    }
                    Button(
                        onClick = onPayOffline,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                        modifier = Modifier.testTag("pay_offline_button_${bill.id}")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Bayar Offline → Lunas")
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionCard(
    tx: FinanceTransaction,
    canDelete: Boolean,
    onDelete: () -> Unit
) {
    val isIncome = tx.type == TransactionType.PEMASUKAN.name
    val tint = if (isIncome) SuccessGreen else DangerRed

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(tx.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    "${tx.category} • ${PaymentMethod.fromRaw(tx.paymentMethod).label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (tx.notes.isNotBlank()) {
                    Text(tx.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "${tx.createdByName} • ${formatTimestampShort(tx.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = (if (isIncome) "+" else "-") + formatRupiah(tx.amount),
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = tint
                )
                if (canDelete) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Filled.Delete, contentDescription = "Hapus Transaksi", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SettleOfflineDialog(
    bill: FinanceBill,
    isOnline: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (PaymentMethod) -> Unit
) {
    var method by remember { mutableStateOf(PaymentMethod.OFFLINE_TUNAI) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Konfirmasi Pelunasan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pemilik Tanggungan: ${bill.memberName}", fontWeight = FontWeight.Bold)
                Text("Tagihan: ${bill.title}")
                Text("Nominal: ${formatRupiah(bill.amount)}", fontFamily = JetBrainsMonoFamily, color = EmeraldPrimary)
                Text(
                    text = if (isOnline) {
                        "Status tanggungan langsung berubah menjadi LUNAS dan masuk laporan kas real-time."
                    } else {
                        "Mode Offline aktif: Status langsung tertulis LUNAS di perangkat dan otomatis terekap ke database pusat saat online."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(PaymentMethod.OFFLINE_TUNAI, PaymentMethod.TRANSFER).forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(method) },
                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
            ) {
                Text("Tandai LUNAS")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun CreateBillDialog(
    members: List<Member>,
    onDismiss: () -> Unit,
    onSave: (Member, String, BillCategory, Long, String) -> Unit
) {
    var selectedMember by remember { mutableStateOf(members.firstOrNull()) }
    var title by remember { mutableStateOf("Syahriyah HISBAN Desember 2026") }
    var amountText by remember { mutableStateOf("25000") }
    var dueDate by remember { mutableStateOf(todayShortDate()) }
    var category by remember { mutableStateOf(BillCategory.SYAHRIYAH) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat Tanggungan Santri") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (members.isEmpty()) {
                    Text("Belum ada data anggota di Data Induk.")
                } else {
                    Text("Pilih Pemilik Tanggungan:", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        members.take(25).forEach { m ->
                            FilterChip(
                                selected = selectedMember?.id == m.id,
                                onClick = { selectedMember = m },
                                label = { Text(m.fullName) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Nama Tagihan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Nominal (Rp)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dueDate,
                        onValueChange = { dueDate = it },
                        label = { Text("Jatuh Tempo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BillCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedMember != null,
                onClick = {
                    selectedMember?.let { m ->
                        onSave(m, title, category, amountText.toLongOrNull() ?: 0L, dueDate)
                    }
                }
            ) { Text("Terbitkan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun CreateBulkBillDialog(
    members: List<Member>,
    onDismiss: () -> Unit,
    onSave: (List<Member>, String, BillCategory, Long, String) -> Unit
) {
    var targetStatus by remember { mutableStateOf<MemberStatus?>(MemberStatus.SANTRI) }
    var targetKab by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("Iuran Pulang Bersama Karesidenan Banyumas") }
    var amountText by remember { mutableStateOf("150000") }
    var dueDate by remember { mutableStateOf(todayShortDate()) }
    var category by remember { mutableStateOf(BillCategory.PULANG_BERSAMA) }

    val targets = remember(members, targetStatus, targetKab) {
        members.filter { m ->
            (targetStatus == null || m.status == targetStatus!!.name) &&
                (targetKab == null || m.kabupaten == targetKab)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Terbitkan Tagihan Massal") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Target Status:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(selected = targetStatus == null, onClick = { targetStatus = null }, label = { Text("Semua") })
                    MemberStatus.entries.forEach { st ->
                        FilterChip(
                            selected = targetStatus == st,
                            onClick = { targetStatus = st },
                            label = { Text(st.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text("Target Wilayah:", style = MaterialTheme.typography.labelMedium)
                KabupatenFilterRow(selected = targetKab, onSelect = { targetKab = it })

                Text("Jumlah Penerima: ${targets.size} anggota", style = MaterialTheme.typography.labelLarge, color = EmeraldPrimary)

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Iuran Massal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nominal per Anggota (Rp)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("Batas Pembayaran") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = targets.isNotEmpty(),
                onClick = { onSave(targets, title, category, amountText.toLongOrNull() ?: 0L, dueDate) }
            ) { Text("Terbitkan (${targets.size})") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun CreateTransactionDialog(
    onDismiss: () -> Unit,
    onSave: (TransactionType, String, String, Long, PaymentMethod, String, String) -> Unit
) {
    var type by remember { mutableStateOf(TransactionType.PEMASUKAN) }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Kas Umum") }
    var amountText by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(PaymentMethod.OFFLINE_TUNAI) }
    var kabupaten by remember { mutableStateOf("Semua Wilayah") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Transaksi Buku Kas") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TransactionType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Uraian Transaksi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori (Donasi, Konsumsi, dll)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nominal (Rp)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentMethod.entries.forEach { pm ->
                        FilterChip(
                            selected = method == pm,
                            onClick = { method = pm },
                            label = { Text(pm.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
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
                    onSave(type, title, category, amountText.toLongOrNull() ?: 0L, method, kabupaten, notes)
                }
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
