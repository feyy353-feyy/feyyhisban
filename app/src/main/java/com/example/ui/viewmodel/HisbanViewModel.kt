package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AgendaEvent
import com.example.data.Announcement
import com.example.data.AnnouncementPriority
import com.example.data.AttendanceMethod
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.BillCategory
import com.example.data.CollectionSnapshot
import com.example.data.FinanceBill
import com.example.data.FinanceTransaction
import com.example.data.HisbanRepository
import com.example.data.LetterArchive
import com.example.data.LetterCode
import com.example.data.LetterTemplate
import com.example.data.Member
import com.example.data.MemberStatus
import com.example.data.MutationLog
import com.example.data.PaymentMethod
import com.example.data.SyncMetadata
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.data.UserRole
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class HisbanViewModel(
    private val repository: HisbanRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserName: String
) : ViewModel() {

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private val _isProfileReady = MutableStateFlow(false)
    val isProfileReady: StateFlow<Boolean> = _isProfileReady.asStateFlow()

    private val _profileError = MutableStateFlow<String?>(null)
    val profileError: StateFlow<String?> = _profileError.asStateFlow()

    init {
        viewModelScope.launch {
            val result = repository.ensureCurrentUserProfile(
                uid = currentUserId,
                email = currentUserEmail,
                displayName = currentUserName
            )
            result.onSuccess {
                _isProfileReady.value = true
                _profileError.value = null
            }.onFailure { err ->
                _isProfileReady.value = true
                _profileError.value = err.localizedMessage ?: "Gagal memuat profil akun."
            }
        }
    }

    val myAccount: StateFlow<UiState<UserAccount?>> = _isProfileReady
        .flatMapLatest { ready ->
            if (!ready) flowOf(UiState.Loading)
            else repository.observeMyAccount(currentUserId)
                .map<UserAccount?, UiState<UserAccount?>> { UiState.Success(it) }
                .catch { error -> handleStreamError("myAccount", error) { emit(it) } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val isApprovedStaff: Flow<Boolean> = myAccount.map { state ->
        (state as? UiState.Success)?.data?.approvedStaff == true
    }

    private val isAdminFlow: Flow<Boolean> = myAccount.map { state ->
        (state as? UiState.Success)?.data?.adminAccess == true
    }

    private fun <T> observeApprovedCollection(
        tag: String,
        upstream: () -> Flow<CollectionSnapshot<T>>
    ): StateFlow<UiState<CollectionSnapshot<T>>> = isApprovedStaff
        .flatMapLatest { approved ->
            if (!approved) {
                flowOf(UiState.Success(CollectionSnapshot(emptyList(), SyncMetadata())))
            } else {
                upstream()
                    .map<CollectionSnapshot<T>, UiState<CollectionSnapshot<T>>> { UiState.Success(it) }
                    .catch { error -> handleStreamError(tag, error) { emit(it) } }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val membersState: StateFlow<UiState<CollectionSnapshot<Member>>> =
        observeApprovedCollection("members") { repository.observeMembers() }

    val mutationsState: StateFlow<UiState<CollectionSnapshot<MutationLog>>> =
        observeApprovedCollection("mutations") { repository.observeMutations() }

    val eventsState: StateFlow<UiState<CollectionSnapshot<AgendaEvent>>> =
        observeApprovedCollection("events") { repository.observeEvents() }

    val attendanceState: StateFlow<UiState<CollectionSnapshot<AttendanceRecord>>> =
        observeApprovedCollection("attendance") { repository.observeAttendance() }

    val billsState: StateFlow<UiState<CollectionSnapshot<FinanceBill>>> =
        observeApprovedCollection("bills") { repository.observeBills() }

    val transactionsState: StateFlow<UiState<CollectionSnapshot<FinanceTransaction>>> =
        observeApprovedCollection("transactions") { repository.observeTransactions() }

    val letterTemplatesState: StateFlow<UiState<CollectionSnapshot<LetterTemplate>>> =
        observeApprovedCollection("letterTemplates") { repository.observeLetterTemplates() }

    val lettersState: StateFlow<UiState<CollectionSnapshot<LetterArchive>>> =
        observeApprovedCollection("letters") { repository.observeLetters() }

    val announcementsState: StateFlow<UiState<CollectionSnapshot<Announcement>>> =
        observeApprovedCollection("announcements") { repository.observeAnnouncements() }

    val allUserAccountsState: StateFlow<UiState<CollectionSnapshot<UserAccount>>> = isAdminFlow
        .flatMapLatest { admin ->
            if (!admin) {
                flowOf(UiState.Success(CollectionSnapshot(emptyList(), SyncMetadata())))
            } else {
                repository.observeAllUserAccounts()
                    .map<CollectionSnapshot<UserAccount>, UiState<CollectionSnapshot<UserAccount>>> { UiState.Success(it) }
                    .catch { error -> handleStreamError("user_accounts", error) { emit(it) } }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val globalSyncStatus: StateFlow<SyncMetadata> = combine(
        membersState,
        attendanceState,
        billsState,
        transactionsState,
        lettersState
    ) { m, a, b, t, l ->
        val list = listOf(m, a, b, t, l).mapNotNull { (it as? UiState.Success)?.data?.sync }
        SyncMetadata(
            hasPendingWrites = list.any { it.hasPendingWrites },
            fromCache = list.isNotEmpty() && list.all { it.fromCache }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SyncMetadata())

    private suspend fun <T> handleStreamError(
        tag: String,
        error: Throwable,
        emitError: suspend (UiState<T>) -> Unit
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w("HisbanVM", "Error observing $tag", rootError)
        emitError(UiState.Error(rootError.localizedMessage ?: "Gagal memuat data $tag"))
    }

    private fun operatorDisplayName(): String {
        val acc = (myAccount.value as? UiState.Success)?.data
        return acc?.displayName?.ifBlank { currentUserName } ?: currentUserName.ifBlank { "Pengurus HISBAN" }
    }

    fun emitMessage(msg: String) {
        _toastMessages.tryEmit(msg)
    }

    // --- MEMBER & MUTASI ACTIONS ---

    fun saveMember(member: Member, isEdit: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveMember(member, isEdit)
                .onSuccess {
                    emitMessage(if (isEdit) "Data anggota diperbarui." else "Anggota baru ditambahkan.")
                    onDone()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Gagal menyimpan data anggota.") }
        }
    }

    fun deleteMember(memberId: String) {
        viewModelScope.launch {
            repository.deleteMember(memberId)
                .onSuccess { emitMessage("Data anggota dihapus.") }
                .onFailure { emitMessage(it.localizedMessage ?: "Gagal menghapus anggota.") }
        }
    }

    fun mutateMember(
        member: Member,
        toStatus: MemberStatus,
        newJabatan: String,
        reason: String,
        effectiveDate: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.mutateMemberStatus(
                member = member,
                toStatus = toStatus,
                newJabatan = newJabatan,
                reason = reason,
                effectiveDate = effectiveDate,
                operatorName = operatorDisplayName()
            ).onSuccess {
                emitMessage("${member.fullName} berhasil dimutasi ke ${toStatus.label}.")
                onDone()
            }.onFailure {
                emitMessage(it.localizedMessage ?: "Gagal memproses mutasi.")
            }
        }
    }

    fun bindMemberTag(memberId: String, nfcUid: String? = null, barcodeCode: String? = null, label: String = "") {
        viewModelScope.launch {
            repository.bindMemberTag(memberId, nfcUid, barcodeCode)
                .onSuccess {
                    emitMessage(
                        if (nfcUid != null) "Chip NFC ($nfcUid) tertaut ke $label."
                        else "Kode Barcode berhasil diperbarui."
                    )
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Gagal menautkan tag.") }
        }
    }

    // --- AGENDA & NOTIFIKASI ACTIONS ---

    fun saveEvent(event: AgendaEvent, isEdit: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveEvent(event, isEdit)
                .onSuccess {
                    emitMessage(if (isEdit) "Agenda diperbarui." else "Agenda kegiatan dibuat.")
                    onDone()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Gagal menyimpan agenda.") }
        }
    }

    fun deleteEvent(eventId: String) {
        viewModelScope.launch {
            repository.deleteEvent(eventId)
                .onSuccess { emitMessage("Agenda dihapus.") }
                .onFailure { emitMessage(it.localizedMessage ?: "Gagal menghapus agenda.") }
        }
    }

    fun createAnnouncement(
        title: String,
        message: String,
        priority: AnnouncementPriority,
        targetKabupaten: String,
        onSuccessDispatchLocal: (String, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            repository.createAnnouncement(
                title = title,
                message = message,
                priority = priority,
                targetKabupaten = targetKabupaten,
                authorName = operatorDisplayName()
            ).onSuccess {
                emitMessage("Notifikasi penting disiarkan.")
                onSuccessDispatchLocal(title, message)
            }.onFailure {
                emitMessage(it.localizedMessage ?: "Gagal menyiarkan notifikasi.")
            }
        }
    }

    fun deleteAnnouncement(id: String) {
        viewModelScope.launch {
            repository.deleteAnnouncement(id)
                .onSuccess { emitMessage("Notifikasi dihapus.") }
                .onFailure { emitMessage(it.localizedMessage ?: "Gagal menghapus notifikasi.") }
        }
    }

    // --- ABSENSI ACTIONS ---

    fun recordAttendance(
        event: AgendaEvent,
        member: Member,
        method: AttendanceMethod,
        status: AttendanceStatus = AttendanceStatus.HADIR
    ) {
        viewModelScope.launch {
            repository.recordAttendance(event, member, method, status)
                .onSuccess {
                    emitMessage("Absensi ${member.fullName} (${method.label}) tercatat: ${status.label}.")
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Gagal mencatat absensi.") }
        }
    }

    fun deleteAttendance(attendanceId: String) {
        viewModelScope.launch {
            repository.deleteAttendance(attendanceId)
                .onSuccess { emitMessage("Catatan absensi dihapus.") }
                .onFailure { emitMessage(it.localizedMessage ?: "Gagal menghapus absensi.") }
        }
    }

    // --- KEUANGAN ACTIONS ---

    fun createBill(
        member: Member,
        title: String,
        category: BillCategory,
        amount: Long,
        dueDate: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.createBill(member, title, category, amount, dueDate)
                .onSuccess {
                    emitMessage("Tanggungan untuk ${member.fullName} dibuat.")
                    onDone()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Gagal membuat tagihan.") }
        }
    }

    fun createBulkBills(
        members: List<Member>,
        title: String,
        category: BillCategory,
        amount: Long,
        dueDate: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.createBulkBills(members, title, category, amount, dueDate)
                .onSuccess { count ->
                    emitMessage("$count tanggungan massal berhasil diterbitkan.")
                    onDone()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Gagal menerbitkan tagihan massal.") }
        }
    }

    fun settleBillOffline(bill: FinanceBill, paymentMethod: PaymentMethod = PaymentMethod.OFFLINE_TUNAI) {
        viewModelScope.launch {
            repository.settleBillOffline(bill, paymentMethod, operatorDisplayName())
                .onSuccess { receipt ->
                    emitMessage("LUNAS! ${bill.memberName} tercatat lunas ($receipt) & masuk laporan kas.")
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Gagal memproses pelunasan.") }
        }
    }

    fun deleteBill(billId: String) {
        viewModelScope.launch {
            repository.deleteBill(billId)
                .onSuccess { emitMessage("Tagihan dihapus.") }
                .onFailure { emitMessage(it.localizedMessage ?: "Gagal menghapus tagihan.") }
        }
    }

    fun saveTransaction(
        type: TransactionType,
        title: String,
        category: String,
        amount: Long,
        paymentMethod: PaymentMethod,
        kabupaten: String,
        notes: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveTransaction(
                type = type,
                title = title,
                category = category,
                amount = amount,
                paymentMethod = paymentMethod,
                kabupaten = kabupaten,
                notes = notes,
                operatorName = operatorDisplayName()
            ).onSuccess {
                emitMessage("${type.label} tercatat di buku kas real-time.")
                onDone()
            }.onFailure { emitMessage(it.localizedMessage ?: "Gagal mencatat transaksi.") }
        }
    }

    fun deleteTransaction(txId: String) {
        viewModelScope.launch {
            repository.deleteTransaction(txId)
                .onSuccess { emitMessage("Transaksi kas dihapus.") }
                .onFailure { emitMessage(it.localizedMessage ?: "Gagal menghapus transaksi.") }
        }
    }

    // --- SURAT MENYURAT ACTIONS ---

    fun nextLetterSequence(code: LetterCode): Long {
        val letters = (lettersState.value as? UiState.Success)?.data?.items ?: emptyList()
        val maxSeq = letters.filter { it.letterCode == code.code }.maxOfOrNull { it.sequenceNumber } ?: 0L
        return maxSeq + 1L
    }

    fun saveLetterTemplate(template: LetterTemplate, isEdit: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveLetterTemplate(template, isEdit)
                .onSuccess {
                    emitMessage("Template kop & stempel tersimpan.")
                    onDone()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Gagal menyimpan template surat.") }
        }
    }

    fun deleteLetterTemplate(id: String) {
        viewModelScope.launch {
            repository.deleteLetterTemplate(id)
                .onSuccess { emitMessage("Template surat dihapus.") }
                .onFailure { emitMessage(it.localizedMessage ?: "Gagal menghapus template.") }
        }
    }

    fun saveLetter(letter: LetterArchive, isEdit: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveLetter(letter, isEdit)
                .onSuccess {
                    emitMessage(if (isEdit) "Arsip surat diperbarui." else "Surat ${letter.letterNumber} diarsipkan.")
                    onDone()
                }
                .onFailure { emitMessage(it.localizedMessage ?: "Gagal menyimpan surat.") }
        }
    }

    fun deleteLetter(letterId: String) {
        viewModelScope.launch {
            repository.deleteLetter(letterId)
                .onSuccess { emitMessage("Arsip surat dihapus.") }
                .onFailure { emitMessage(it.localizedMessage ?: "Gagal menghapus surat.") }
        }
    }

    // --- ADMIN ACCESS CONTROL ACTIONS ---

    fun updateUserAccess(
        target: UserAccount,
        newRole: UserRole,
        active: Boolean,
        canManageMembers: Boolean,
        canManageFinance: Boolean,
        canManageLetters: Boolean,
        canManageAttendance: Boolean,
        canManageEvents: Boolean,
        wilayahTugas: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateUserAccess(
                targetAccount = target,
                newRole = newRole,
                active = active,
                canManageMembers = canManageMembers,
                canManageFinance = canManageFinance,
                canManageLetters = canManageLetters,
                canManageAttendance = canManageAttendance,
                canManageEvents = canManageEvents,
                wilayahTugas = wilayahTugas
            ).onSuccess {
                emitMessage("Hak akses ${target.displayName} diperbarui ke ${newRole.label}.")
                onDone()
            }.onFailure {
                emitMessage(it.localizedMessage ?: "Gagal memperbarui hak akses user.")
            }
        }
    }
}

fun <T> List<T>.sortedDescByTimestamp(selector: (T) -> Timestamp?): List<T> =
    sortedByDescending { selector(it) ?: Timestamp(0, 0) }
