package com.example.ui.letters

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LetterArchive
import com.example.data.LetterCode
import com.example.data.LetterStatus
import com.example.data.LetterTemplate
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.ui.components.DefaultHisbanStampCanvas
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SignaturePadBox
import com.example.ui.components.SignaturePreviewCanvas
import com.example.ui.components.StatusPill
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.InfoTeal
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.viewmodel.HisbanViewModel
import com.example.ui.viewmodel.sortedDescByTimestamp
import com.example.util.LetterPdfPrinter
import com.example.util.SignatureUtils
import com.example.util.buildSystematicLetterNumber
import com.example.util.todayIndoDate

@Composable
fun LettersScreen(
    viewModel: HisbanViewModel,
    myAccount: UserAccount
) {
    val context = LocalContext.current
    val lettersUi by viewModel.lettersState.collectAsStateWithLifecycle()
    val templatesUi by viewModel.letterTemplatesState.collectAsStateWithLifecycle()

    val letters = remember(lettersUi) {
        ((lettersUi as? UiState.Success)?.data?.items ?: emptyList()).sortedDescByTimestamp { it.updatedAt ?: it.createdAt }
    }
    val templates = remember(templatesUi) {
        ((templatesUi as? UiState.Success)?.data?.items ?: emptyList()).sortedDescByTimestamp { it.updatedAt ?: it.createdAt }
    }

    var activeTab by remember { mutableIntStateOf(0) }
    var filterCode by remember { mutableStateOf<LetterCode?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    var showLetterComposer by remember { mutableStateOf(false) }
    var editingLetter by remember { mutableStateOf<LetterArchive?>(null) }
    var previewingLetter by remember { mutableStateOf<LetterArchive?>(null) }

    var showTemplateDialog by remember { mutableStateOf(false) }
    var editingTemplate by remember { mutableStateOf<LetterTemplate?>(null) }

    val canManage = myAccount.adminAccess || myAccount.canManageLetters

    val filteredLetters = remember(letters, filterCode, searchQuery) {
        letters.filter { l ->
            val matchCode = filterCode == null || l.letterCode == filterCode!!.code
            val q = searchQuery.trim()
            val matchQ = q.isEmpty() ||
                l.letterNumber.contains(q, ignoreCase = true) ||
                l.subject.contains(q, ignoreCase = true) ||
                l.recipient.contains(q, ignoreCase = true)
            matchCode && matchQ
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TabRow(selectedTabIndex = activeTab) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Arsip Surat (${letters.size})") },
                    icon = { Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Kop & Stempel (${templates.size})") },
                    icon = { Icon(Icons.Filled.Style, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            if (activeTab == 0) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari nomor surat, perihal, tujuan...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = filterCode == null,
                            onClick = { filterCode = null },
                            label = { Text("Semua Kode") }
                        )
                        LetterCode.entries.forEach { code ->
                            FilterChip(
                                selected = filterCode == code,
                                onClick = { filterCode = if (filterCode == code) null else code },
                                label = { Text("Kode ${code.code}") }
                            )
                        }
                    }
                }

                if (filteredLetters.isEmpty()) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Filled.Description,
                            title = "Arsip Surat Masih Kosong",
                            subtitle = "Buat surat resmi berkode A / B / C lengkap dengan template Kop Surat, Stempel, dan 2 Tanda Tangan langsung di aplikasi."
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredLetters, key = { it.id }) { letter ->
                            LetterArchiveCard(
                                letter = letter,
                                canManage = canManage,
                                onPreview = { previewingLetter = letter },
                                onPrint = {
                                    val tmpl = templates.firstOrNull { it.id == letter.templateId } ?: templates.firstOrNull()
                                    LetterPdfPrinter.printLetter(context, letter, tmpl)
                                },
                                onEdit = {
                                    editingLetter = letter
                                    showLetterComposer = true
                                },
                                onDelete = { viewModel.deleteLetter(letter.id) }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (templates.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.Style,
                                title = "Belum Ada Template Unggahan",
                                subtitle = "Unggah gambar Kop Surat dan Stempel resmi HISBAN Lirboyo dari galeri agar setiap surat otomatis sesuai format organisasi."
                            )
                        }
                    } else {
                        items(templates, key = { it.id }) { tmpl ->
                            LetterTemplateCard(
                                template = tmpl,
                                canManage = canManage,
                                onEdit = {
                                    editingTemplate = tmpl
                                    showTemplateDialog = true
                                },
                                onDelete = { viewModel.deleteLetterTemplate(tmpl.id) }
                            )
                        }
                    }
                }
            }
        }

        if (canManage) {
            FloatingActionButton(
                onClick = {
                    if (activeTab == 0) {
                        editingLetter = null
                        showLetterComposer = true
                    } else {
                        editingTemplate = null
                        showTemplateDialog = true
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
                    .testTag("letters_add_fab"),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Filled.Add, contentDescription = if (activeTab == 0) "Buat Surat Baru" else "Tambah Template Kop")
            }
        }
    }

    if (showLetterComposer) {
        LetterComposerDialog(
            initial = editingLetter,
            templates = templates,
            nextSequenceProvider = { viewModel.nextLetterSequence(it) },
            onDismiss = { showLetterComposer = false },
            onSave = { letter, isEdit ->
                viewModel.saveLetter(letter, isEdit) { showLetterComposer = false }
            }
        )
    }

    if (showTemplateDialog) {
        LetterTemplateDialog(
            initial = editingTemplate,
            onDismiss = { showTemplateDialog = false },
            onSave = { tmpl, isEdit ->
                viewModel.saveLetterTemplate(tmpl, isEdit) { showTemplateDialog = false }
            }
        )
    }

    previewingLetter?.let { letter ->
        val tmpl = templates.firstOrNull { it.id == letter.templateId } ?: templates.firstOrNull()
        LetterPreviewDialog(
            letter = letter,
            template = tmpl,
            onDismiss = { previewingLetter = null },
            onPrint = { LetterPdfPrinter.printLetter(context, letter, tmpl) }
        )
    }
}

@Composable
private fun LetterArchiveCard(
    letter: LetterArchive,
    canManage: Boolean,
    onPreview: () -> Unit,
    onPrint: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val codeColor = when (letter.letterCode) {
        "A" -> EmeraldPrimary
        "B" -> InfoTeal
        else -> MaterialTheme.colorScheme.secondary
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill("Kode ${letter.letterCode}", codeColor.copy(alpha = 0.14f), codeColor)
                    StatusPill(
                        LetterStatus.fromRaw(letter.status).label,
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(letter.dateText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = letter.letterNumber,
                style = MaterialTheme.typography.labelLarge,
                fontFamily = JetBrainsMonoFamily,
                color = MaterialTheme.colorScheme.primary
            )
            Text(letter.subject, style = MaterialTheme.typography.titleMedium)
            Text("Kepada: ${letter.recipient}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val ttdCount = listOf(letter.signer1Signature, letter.signer2Signature).count { it.isNotBlank() }
                Text(
                    text = "$ttdCount/2 TTD Digital • ${if (letter.useStamp) "Berstempel" else "Tanpa Stempel"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row {
                    IconButton(onClick = onPreview, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Filled.Visibility, contentDescription = "Pratinjau Surat", tint = EmeraldPrimary)
                    }
                    IconButton(onClick = onPrint, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Filled.Print, contentDescription = "Cetak / PDF", tint = InfoTeal)
                    }
                    if (canManage) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit Surat")
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Filled.Delete, contentDescription = "Hapus Surat", tint = DangerRed)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LetterTemplateCard(
    template: LetterTemplate,
    canManage: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val kopBmp = remember(template.kopImageBase64) { SignatureUtils.decodeBase64Bitmap(template.kopImageBase64) }
    val stampBmp = remember(template.stempelImageBase64) { SignatureUtils.decodeBase64Bitmap(template.stempelImageBase64) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(template.name, style = MaterialTheme.typography.titleMedium)
                    Text(template.orgTitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (canManage) {
                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit Template")
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Filled.Delete, contentDescription = "Hapus Template", tint = DangerRed)
                        }
                    }
                }
            }
            if (kopBmp != null) {
                Image(
                    bitmap = kopBmp.asImageBitmap(),
                    contentDescription = "Kop Surat",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .background(Color.White, RoundedCornerShape(8.dp))
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (stampBmp != null) {
                    Image(
                        bitmap = stampBmp.asImageBitmap(),
                        contentDescription = "Stempel",
                        modifier = Modifier.size(48.dp)
                    )
                } else {
                    DefaultHisbanStampCanvas(modifier = Modifier.size(48.dp))
                }
                Column {
                    Text("TTD 1: ${template.defaultSigner1Role} (${template.defaultSigner1Name})", style = MaterialTheme.typography.bodySmall)
                    Text("TTD 2: ${template.defaultSigner2Role} (${template.defaultSigner2Name})", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun LetterComposerDialog(
    initial: LetterArchive?,
    templates: List<LetterTemplate>,
    nextSequenceProvider: (LetterCode) -> Long,
    onDismiss: () -> Unit,
    onSave: (LetterArchive, Boolean) -> Unit
) {
    val defaultTemplate = templates.firstOrNull()
    var letterCode by remember { mutableStateOf(LetterCode.fromRaw(initial?.letterCode ?: "A")) }
    var sequence by remember {
        mutableStateOf(initial?.sequenceNumber ?: nextSequenceProvider(letterCode))
    }
    var letterNumber by remember {
        mutableStateOf(initial?.letterNumber?.ifBlank { buildSystematicLetterNumber(letterCode, sequence) }
            ?: buildSystematicLetterNumber(letterCode, sequence))
    }
    var selectedTemplateId by remember { mutableStateOf(initial?.templateId ?: defaultTemplate?.id ?: "") }
    var subject by remember { mutableStateOf(initial?.subject ?: "") }
    var recipient by remember { mutableStateOf(initial?.recipient ?: "") }
    var attachment by remember { mutableStateOf(initial?.attachment ?: "-") }
    var dateText by remember { mutableStateOf(initial?.dateText ?: "Lirboyo, ${todayIndoDate()}") }
    var body by remember {
        mutableStateOf(
            initial?.body ?: "Dengan hormat,\nSehubungan dengan agenda kegiatan Himpunan Santri Banyumas (HISBAN) Pondok Pesantren Lirboyo, kami mengharap kehadiran Bapak/Ibu/Saudara pada acara tersebut.\n\nDemikian surat ini kami sampaikan. Atas perhatian dan kehadirannya kami ucapkan terima kasih.\nWassalamu'alaikum Warahmatullahi Wabarakatuh."
        )
    }

    val activeTemplate = templates.firstOrNull { it.id == selectedTemplateId } ?: defaultTemplate

    var signer1Role by remember { mutableStateOf(initial?.signer1Role?.ifBlank { activeTemplate?.defaultSigner1Role } ?: "Ketua Umum HISBAN") }
    var signer1Name by remember { mutableStateOf(initial?.signer1Name?.ifBlank { activeTemplate?.defaultSigner1Name } ?: "Ahmad Fauzan") }
    var signer1Sig by remember { mutableStateOf(initial?.signer1Signature ?: "") }

    var signer2Role by remember { mutableStateOf(initial?.signer2Role?.ifBlank { activeTemplate?.defaultSigner2Role } ?: "Sekretaris Umum") }
    var signer2Name by remember { mutableStateOf(initial?.signer2Name?.ifBlank { activeTemplate?.defaultSigner2Name } ?: "Muhammad Luthfi") }
    var signer2Sig by remember { mutableStateOf(initial?.signer2Signature ?: "") }

    var useStamp by remember { mutableStateOf(initial?.useStamp ?: true) }
    var status by remember { mutableStateOf(LetterStatus.fromRaw(initial?.status ?: LetterStatus.TERBIT.name)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Buat Surat Resmi (2 TTD)" else "Edit Arsip Surat") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Kode Surat (A / B / C):", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LetterCode.entries.forEach { code ->
                        FilterChip(
                            selected = letterCode == code,
                            onClick = {
                                letterCode = code
                                if (initial == null) {
                                    val nextSeq = nextSequenceProvider(code)
                                    sequence = nextSeq
                                    letterNumber = buildSystematicLetterNumber(code, nextSeq)
                                }
                            },
                            label = { Text("Kode ${code.code}") }
                        )
                    }
                }
                Text(letterCode.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                if (templates.isNotEmpty()) {
                    Text("Template Kop & Stempel:", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        templates.forEach { t ->
                            FilterChip(
                                selected = selectedTemplateId == t.id,
                                onClick = {
                                    selectedTemplateId = t.id
                                    signer1Role = t.defaultSigner1Role
                                    signer1Name = t.defaultSigner1Name
                                    signer2Role = t.defaultSigner2Role
                                    signer2Name = t.defaultSigner2Name
                                },
                                label = { Text(t.name) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = letterNumber,
                    onValueChange = { letterNumber = it },
                    label = { Text("Nomor Surat Otomatis") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Perihal") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = recipient,
                    onValueChange = { recipient = it },
                    label = { Text("Kepada Yth.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = attachment,
                        onValueChange = { attachment = it },
                        label = { Text("Lampiran") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = { Text("Tempat & Tanggal") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                }
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Isi Surat") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()
                Text("Penandatangan 1 (TTD Langsung)", style = MaterialTheme.typography.titleSmall, color = EmeraldPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = signer1Role,
                        onValueChange = { signer1Role = it },
                        label = { Text("Jabatan 1") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = signer1Name,
                        onValueChange = { signer1Name = it },
                        label = { Text("Nama 1") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                SignaturePadBox(
                    label = "TTD 1 ($signer1Role)",
                    initialEncoded = signer1Sig,
                    onSignatureChanged = { signer1Sig = it }
                )

                HorizontalDivider()
                Text("Penandatangan 2 (TTD Langsung)", style = MaterialTheme.typography.titleSmall, color = EmeraldPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = signer2Role,
                        onValueChange = { signer2Role = it },
                        label = { Text("Jabatan 2") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = signer2Name,
                        onValueChange = { signer2Name = it },
                        label = { Text("Nama 2") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                SignaturePadBox(
                    label = "TTD 2 ($signer2Role)",
                    initialEncoded = signer2Sig,
                    onSignatureChanged = { signer2Sig = it }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Bubuhkan Stempel Organisasi", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = useStamp, onCheckedChange = { useStamp = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val letter = (initial ?: LetterArchive()).copy(
                        letterCode = letterCode.code,
                        sequenceNumber = sequence,
                        letterNumber = letterNumber,
                        subject = subject,
                        recipient = recipient,
                        attachment = attachment,
                        body = body,
                        dateText = dateText,
                        templateId = selectedTemplateId,
                        signer1Name = signer1Name,
                        signer1Role = signer1Role,
                        signer1Signature = signer1Sig,
                        signer2Name = signer2Name,
                        signer2Role = signer2Role,
                        signer2Signature = signer2Sig,
                        useStamp = useStamp,
                        status = status.name
                    )
                    onSave(letter, initial != null)
                }
            ) { Text("Simpan & Arsipkan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun LetterTemplateDialog(
    initial: LetterTemplate?,
    onDismiss: () -> Unit,
    onSave: (LetterTemplate, Boolean) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(initial?.name ?: "Template Resmi HISBAN") }
    var orgTitle by remember { mutableStateOf(initial?.orgTitle ?: "HIMPUNAN SANTRI BANYUMAS (HISBAN)") }
    var orgSubtitle by remember { mutableStateOf(initial?.orgSubtitle ?: "PONDOK PESANTREN LIRBOYO KOTA KEDIRI") }
    var orgAddress by remember { mutableStateOf(initial?.orgAddress ?: "Sekretariat: Komplek PP. Lirboyo, Mojoroto, Kediri") }
    var kopBase64 by remember { mutableStateOf(initial?.kopImageBase64 ?: "") }
    var stampBase64 by remember { mutableStateOf(initial?.stempelImageBase64 ?: "") }
    var s1Role by remember { mutableStateOf(initial?.defaultSigner1Role ?: "Ketua Umum HISBAN") }
    var s1Name by remember { mutableStateOf(initial?.defaultSigner1Name ?: "Ahmad Fauzan") }
    var s2Role by remember { mutableStateOf(initial?.defaultSigner2Role ?: "Sekretaris Umum") }
    var s2Name by remember { mutableStateOf(initial?.defaultSigner2Name ?: "Muhammad Luthfi") }

    // Google Play Policy compliant zero-permission Photo Picker for Kop Surat & Stempel
    val kopPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            SignatureUtils.compressUriToBase64(context, uri, maxDimension = 900, preserveAlphaPng = false)?.let {
                kopBase64 = it
            }
        }
    }
    val stampPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            SignatureUtils.compressUriToBase64(context, uri, maxDimension = 420, preserveAlphaPng = true)?.let {
                stampBase64 = it
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Unggah Template Kop & Stempel" else "Edit Template Surat") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Template") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = orgTitle, onValueChange = { orgTitle = it }, label = { Text("Judul Kop (Fallback)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = orgSubtitle, onValueChange = { orgSubtitle = it }, label = { Text("Subjudul Kop") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = orgAddress, onValueChange = { orgAddress = it }, label = { Text("Alamat Sekretariat") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                OutlinedButton(
                    onClick = { kopPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (kopBase64.isBlank()) "Unggah Gambar Kop Surat" else "Ganti Gambar Kop (Terunggah)")
                }

                OutlinedButton(
                    onClick = { stampPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (stampBase64.isBlank()) "Unggah Gambar Stempel (PNG/JPG)" else "Ganti Gambar Stempel (Terunggah)")
                }

                OutlinedTextField(value = s1Role, onValueChange = { s1Role = it }, label = { Text("Default Jabatan TTD 1") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = s1Name, onValueChange = { s1Name = it }, label = { Text("Default Nama TTD 1") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = s2Role, onValueChange = { s2Role = it }, label = { Text("Default Jabatan TTD 2") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = s2Name, onValueChange = { s2Name = it }, label = { Text("Default Nama TTD 2") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val tmpl = (initial ?: LetterTemplate()).copy(
                        name = name,
                        orgTitle = orgTitle,
                        orgSubtitle = orgSubtitle,
                        orgAddress = orgAddress,
                        kopImageBase64 = kopBase64,
                        stempelImageBase64 = stampBase64,
                        defaultSigner1Role = s1Role,
                        defaultSigner1Name = s1Name,
                        defaultSigner2Role = s2Role,
                        defaultSigner2Name = s2Name
                    )
                    onSave(tmpl, initial != null)
                }
            ) { Text("Simpan Template") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun LetterPreviewDialog(
    letter: LetterArchive,
    template: LetterTemplate?,
    onDismiss: () -> Unit,
    onPrint: () -> Unit
) {
    val kopBmp = remember(template?.kopImageBase64) {
        template?.kopImageBase64?.let { SignatureUtils.decodeBase64Bitmap(it) }
    }
    val stampBmp = remember(template?.stempelImageBase64) {
        template?.stempelImageBase64?.let { SignatureUtils.decodeBase64Bitmap(it) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pratinjau Surat Resmi") },
        text = {
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color.LightGray),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    if (kopBmp != null) {
                        Image(
                            bitmap = kopBmp.asImageBitmap(),
                            contentDescription = "Kop Surat",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                        )
                    } else {
                        Text(
                            text = template?.orgTitle ?: "HIMPUNAN SANTRI BANYUMAS (HISBAN)",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = PlayfairDisplayFamily,
                            color = EmeraldPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = template?.orgSubtitle ?: "PONDOK PESANTREN LIRBOYO KOTA KEDIRI",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Black,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = template?.orgAddress ?: "Sekretariat: Komplek PP. Lirboyo, Kediri",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.DarkGray,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(thickness = 2.dp, color = EmeraldPrimary)
                    Spacer(Modifier.height(10.dp))

                    Text("Nomor: ${letter.letterNumber}", style = MaterialTheme.typography.labelSmall, color = Color.Black, fontWeight = FontWeight.Bold)
                    Text("Lamp : ${letter.attachment}", style = MaterialTheme.typography.labelSmall, color = Color.Black)
                    Text("Hal  : ${letter.subject}", style = MaterialTheme.typography.labelSmall, color = Color.Black, fontWeight = FontWeight.Bold)
                    Text(letter.dateText, style = MaterialTheme.typography.labelSmall, color = Color.DarkGray, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())

                    Spacer(Modifier.height(8.dp))
                    Text("Kepada Yth. ${letter.recipient}", style = MaterialTheme.typography.bodySmall, color = Color.Black, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(letter.body, style = MaterialTheme.typography.bodySmall, color = Color.Black)
                    Spacer(Modifier.height(16.dp))

                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                Text(letter.signer1Role, style = MaterialTheme.typography.labelSmall, color = Color.Black, textAlign = TextAlign.Center)
                                SignaturePreviewCanvas(
                                    encodedSignature = letter.signer1Signature,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                )
                                Text(letter.signer1Name, style = MaterialTheme.typography.labelSmall, color = Color.Black, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                Text(letter.signer2Role, style = MaterialTheme.typography.labelSmall, color = Color.Black, textAlign = TextAlign.Center)
                                SignaturePreviewCanvas(
                                    encodedSignature = letter.signer2Signature,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                )
                                Text(letter.signer2Name, style = MaterialTheme.typography.labelSmall, color = Color.Black, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            }
                        }

                        if (letter.useStamp) {
                            Box(modifier = Modifier.align(Alignment.Center)) {
                                if (stampBmp != null) {
                                    Image(
                                        bitmap = stampBmp.asImageBitmap(),
                                        contentDescription = "Stempel",
                                        alpha = 0.78f,
                                        modifier = Modifier.size(56.dp)
                                    )
                                } else {
                                    DefaultHisbanStampCanvas(modifier = Modifier.size(56.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onPrint) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Cetak / PDF")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Tutup") } }
    )
}
