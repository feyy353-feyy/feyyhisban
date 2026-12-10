package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class CollectionSnapshot<T>(
    val items: List<T>,
    val sync: SyncMetadata
)

class HisbanRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        createConfiguredFirestore(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        fun createConfiguredFirestore(databaseId: String): FirebaseFirestore {
            val instance = FirebaseFirestore.getInstance(databaseId)
            try {
                val settings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(
                        PersistentCacheSettings.newBuilder()
                            .setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                            .build()
                    )
                    .build()
                instance.firestoreSettings = settings
            } catch (_: IllegalStateException) {
                // Already initialized with settings during this process lifetime
            }
            return instance
        }
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    private inline fun <reified T : Any> observeCollection(
        collectionName: String,
        crossinline mapItem: (DocumentSnapshot) -> T? = {
            it.toObject(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
    ): Flow<CollectionSnapshot<T>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection(collectionName)
                .snapshots()
                .map { snapshot ->
                    val list = snapshot.documents.mapNotNull { doc -> mapItem(doc) }
                    CollectionSnapshot(
                        items = list,
                        sync = SyncMetadata(
                            hasPendingWrites = snapshot.metadata.hasPendingWrites(),
                            fromCache = snapshot.metadata.isFromCache
                        )
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, collectionName)
                    }
                    throw error
                }
        )
    }

    // --- USER ACCOUNT & ADMIN ACCESS CONTROL ---

    suspend fun ensureCurrentUserProfile(
        uid: String,
        email: String,
        displayName: String
    ): Result<UserAccount> {
        val docPath = "user_accounts/$uid"
        return try {
            val current = requireUserId()
            check(current == uid) { "Sesi pengguna berubah." }
            val ref = db.collection("user_accounts").document(uid)
            val snap = ref.get().await()
            if (snap.exists()) {
                val account = snap.toObject(
                    UserAccount::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserAccount(uid = uid, email = email, displayName = displayName)
                return Result.success(account)
            }

            val isBootstrap = email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)
            val safeName = displayName.trim().ifBlank { email.substringBefore("@") }.take(100)
            val safeEmail = email.trim().ifBlank { "$uid@hisban.local" }.take(150)

            val payload = mapOf(
                "uid" to uid,
                "email" to safeEmail,
                "displayName" to safeName,
                "role" to if (isBootstrap) UserRole.ADMIN.name else UserRole.PENDING.name,
                "active" to true,
                "canManageMembers" to isBootstrap,
                "canManageFinance" to isBootstrap,
                "canManageLetters" to isBootstrap,
                "canManageAttendance" to isBootstrap,
                "canManageEvents" to isBootstrap,
                "wilayahTugas" to "Semua Wilayah",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isBootstrap) {
                val batch = db.batch()
                batch.set(ref, payload)
                batch.set(
                    db.collection("admins").document(uid),
                    mapOf(
                        "email" to safeEmail,
                        "grantedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            } else {
                ref.set(payload).await()
            }

            Result.success(
                UserAccount(
                    id = uid,
                    uid = uid,
                    email = safeEmail,
                    displayName = safeName,
                    role = if (isBootstrap) UserRole.ADMIN.name else UserRole.PENDING.name,
                    active = true,
                    canManageMembers = isBootstrap,
                    canManageFinance = isBootstrap,
                    canManageLetters = isBootstrap,
                    canManageAttendance = isBootstrap,
                    canManageEvents = isBootstrap,
                    wilayahTugas = "Semua Wilayah"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeMyAccount(uid: String): Flow<UserAccount?> = flow {
        val current = requireUserId()
        check(current == uid) { "Sesi pengguna tidak cocok." }
        val path = "user_accounts/$uid"
        emitAll(
            db.collection("user_accounts").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllUserAccounts(): Flow<CollectionSnapshot<UserAccount>> =
        observeCollection("user_accounts")

    suspend fun updateUserAccess(
        targetAccount: UserAccount,
        newRole: UserRole,
        active: Boolean,
        canManageMembers: Boolean,
        canManageFinance: Boolean,
        canManageLetters: Boolean,
        canManageAttendance: Boolean,
        canManageEvents: Boolean,
        wilayahTugas: String
    ): Result<Unit> {
        val targetUid = targetAccount.uid.ifBlank { targetAccount.id }
        val docPath = "user_accounts/$targetUid"
        return try {
            val adminUid = requireUserId()
            require(targetUid.isNotBlank()) { "UID pengguna tidak valid." }
            val isTargetAdmin = newRole == UserRole.ADMIN && active
            val batch = db.batch()
            val userRef = db.collection("user_accounts").document(targetUid)
            batch.update(
                userRef,
                mapOf(
                    "role" to newRole.name,
                    "active" to active,
                    "canManageMembers" to (isTargetAdmin || canManageMembers),
                    "canManageFinance" to (isTargetAdmin || canManageFinance),
                    "canManageLetters" to (isTargetAdmin || canManageLetters),
                    "canManageAttendance" to (isTargetAdmin || canManageAttendance),
                    "canManageEvents" to (isTargetAdmin || canManageEvents),
                    "wilayahTugas" to wilayahTugas.trim().take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val adminRef = db.collection("admins").document(targetUid)
            if (isTargetAdmin) {
                batch.set(
                    adminRef,
                    mapOf(
                        "email" to targetAccount.email,
                        "grantedBy" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            } else if (!targetAccount.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)) {
                batch.delete(adminRef)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- DATA INDUK MEMBERS & MUTASI ---

    fun observeMembers(): Flow<CollectionSnapshot<Member>> = observeCollection("members")
    fun observeMutations(): Flow<CollectionSnapshot<MutationLog>> = observeCollection("mutations")

    suspend fun saveMember(member: Member, isEdit: Boolean): Result<String> {
        val docPath = if (isEdit && member.id.isNotBlank()) "members/${member.id}" else "members"
        return try {
            val uid = requireUserId()
            val fullName = member.fullName.trim().take(120)
            val nis = member.nis.trim().take(40)
            require(fullName.length >= 2) { "Nama lengkap minimal 2 karakter." }
            require(nis.isNotEmpty()) { "NIS / Nomor Induk wajib diisi." }
            val kab = KabupatenBanyumas.fromLabel(member.kabupaten).label
            val status = MemberStatus.fromRaw(member.status).name
            val tahun = member.tahunMasuk.coerceIn(1950L, 2100L)
            val barcode = member.barcodeCode.trim().ifBlank { "HISBAN-${KabupatenBanyumas.fromLabel(kab).code}-$nis" }.take(64)

            if (isEdit && member.id.isNotBlank()) {
                val ref = db.collection("members").document(member.id)
                ref.update(
                    mapOf(
                        "nis" to nis,
                        "fullName" to fullName,
                        "status" to status,
                        "kabupaten" to kab,
                        "kecamatan" to member.kecamatan.trim().take(80),
                        "asrama" to member.asrama.trim().take(80),
                        "kamar" to member.kamar.trim().take(40),
                        "tahunMasuk" to tahun,
                        "phone" to member.phone.trim().take(30),
                        "barcodeCode" to barcode,
                        "nfcUid" to member.nfcUid.trim().take(64),
                        "jabatan" to member.jabatan.trim().take(80),
                        "notes" to member.notes.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(member.id)
            } else {
                val ref = db.collection("members").document()
                ref.set(
                    mapOf(
                        "nis" to nis,
                        "fullName" to fullName,
                        "status" to status,
                        "kabupaten" to kab,
                        "kecamatan" to member.kecamatan.trim().take(80),
                        "asrama" to member.asrama.trim().take(80),
                        "kamar" to member.kamar.trim().take(40),
                        "tahunMasuk" to tahun,
                        "phone" to member.phone.trim().take(30),
                        "barcodeCode" to barcode,
                        "nfcUid" to member.nfcUid.trim().take(64),
                        "jabatan" to member.jabatan.trim().take(80),
                        "notes" to member.notes.trim().take(300),
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(ref.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMember(memberId: String): Result<Unit> {
        val docPath = "members/$memberId"
        return try {
            requireUserId()
            require(memberId.isNotBlank()) { "ID anggota tidak valid." }
            db.collection("members").document(memberId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun bindMemberTag(
        memberId: String,
        nfcUid: String? = null,
        barcodeCode: String? = null
    ): Result<Unit> {
        val docPath = "members/$memberId"
        return try {
            requireUserId()
            require(memberId.isNotBlank()) { "ID anggota tidak valid." }
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (nfcUid != null) updates["nfcUid"] = nfcUid.trim().take(64)
            if (barcodeCode != null && barcodeCode.isNotBlank()) {
                updates["barcodeCode"] = barcodeCode.trim().take(64)
            }
            db.collection("members").document(memberId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun mutateMemberStatus(
        member: Member,
        toStatus: MemberStatus,
        newJabatan: String,
        reason: String,
        effectiveDate: String,
        operatorName: String
    ): Result<Unit> {
        val docPath = "members/${member.id}"
        return try {
            val uid = requireUserId()
            require(member.id.isNotBlank()) { "ID anggota tidak valid." }
            require(member.status != toStatus.name) { "Status tujuan harus berbeda dari status saat ini." }
            val safeReason = reason.trim().ifBlank { "Mutasi status keanggotaan" }.take(300)
            val safeDate = effectiveDate.trim().ifBlank { "2026-12-09" }.take(30)
            val batch = db.batch()
            val memberRef = db.collection("members").document(member.id)
            batch.update(
                memberRef,
                mapOf(
                    "status" to toStatus.name,
                    "jabatan" to newJabatan.trim().take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val mutRef = db.collection("mutations").document()
            batch.set(
                mutRef,
                mapOf(
                    "memberId" to member.id,
                    "memberName" to member.fullName.take(120),
                    "kabupaten" to KabupatenBanyumas.fromLabel(member.kabupaten).label,
                    "fromStatus" to member.status,
                    "toStatus" to toStatus.name,
                    "reason" to safeReason,
                    "effectiveDate" to safeDate,
                    "createdBy" to uid,
                    "createdByName" to operatorName.trim().ifBlank { "Admin HISBAN" }.take(100),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- AGENDA KEGIATAN & NOTIFIKASI PENTING ---

    fun observeEvents(): Flow<CollectionSnapshot<AgendaEvent>> = observeCollection("events")
    fun observeAnnouncements(): Flow<CollectionSnapshot<Announcement>> = observeCollection("announcements")

    suspend fun saveEvent(event: AgendaEvent, isEdit: Boolean): Result<String> {
        val docPath = if (isEdit && event.id.isNotBlank()) "events/${event.id}" else "events"
        return try {
            val uid = requireUserId()
            val title = event.title.trim().take(140)
            val location = event.location.trim().take(120)
            require(title.length >= 2) { "Judul kegiatan minimal 2 karakter." }
            require(location.isNotEmpty()) { "Lokasi kegiatan wajib diisi." }
            val dateText = event.dateText.trim().ifBlank { "09 Des 2026" }.take(40)
            val timeText = event.timeText.trim().ifBlank { "20:00 WIB" }.take(30)
            val scope = EventScope.fromRaw(event.scope).name
            val targetCabang = if (event.targetCabang == "SEMUA" || event.targetCabang.isBlank()) {
                "SEMUA"
            } else {
                KabupatenBanyumas.fromLabel(event.targetCabang).label
            }

            if (isEdit && event.id.isNotBlank()) {
                db.collection("events").document(event.id).update(
                    mapOf(
                        "title" to title,
                        "description" to event.description.trim().take(500),
                        "category" to EventCategory.fromRaw(event.category).name,
                        "scope" to scope,
                        "targetCabang" to targetCabang,
                        "location" to location,
                        "dateText" to dateText,
                        "timeText" to timeText,
                        "status" to EventStatus.fromRaw(event.status).name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(event.id)
            } else {
                val ref = db.collection("events").document()
                ref.set(
                    mapOf(
                        "title" to title,
                        "description" to event.description.trim().take(500),
                        "category" to EventCategory.fromRaw(event.category).name,
                        "scope" to scope,
                        "targetCabang" to targetCabang,
                        "location" to location,
                        "dateText" to dateText,
                        "timeText" to timeText,
                        "status" to EventStatus.fromRaw(event.status).name,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(ref.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteEvent(eventId: String): Result<Unit> {
        val docPath = "events/$eventId"
        return try {
            requireUserId()
            require(eventId.isNotBlank())
            db.collection("events").document(eventId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createAnnouncement(
        title: String,
        message: String,
        priority: AnnouncementPriority,
        targetKabupaten: String,
        authorName: String
    ): Result<String> {
        val docPath = "announcements"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().take(140)
            val safeMsg = message.trim().take(1000)
            require(safeTitle.length >= 2) { "Judul notifikasi minimal 2 karakter." }
            require(safeMsg.length >= 2) { "Isi pesan minimal 2 karakter." }
            val validTarget = if (targetKabupaten == "SEMUA") "SEMUA" else KabupatenBanyumas.fromLabel(targetKabupaten).label
            val ref = db.collection("announcements").document()
            ref.set(
                mapOf(
                    "title" to safeTitle,
                    "message" to safeMsg,
                    "priority" to priority.name,
                    "targetKabupaten" to validTarget,
                    "createdBy" to uid,
                    "createdByName" to authorName.trim().ifBlank { "Pengurus HISBAN" }.take(100),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        val docPath = "announcements/$announcementId"
        return try {
            requireUserId()
            db.collection("announcements").document(announcementId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- ABSENSI NFC & BARCODE ---

    fun observeAttendance(): Flow<CollectionSnapshot<AttendanceRecord>> = observeCollection("attendance")

    suspend fun recordAttendance(
        event: AgendaEvent,
        member: Member,
        method: AttendanceMethod,
        status: AttendanceStatus = AttendanceStatus.HADIR
    ): Result<String> {
        val docId = "${event.id}_${member.id}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val docPath = "attendance/$docId"
        return try {
            val uid = requireUserId()
            require(event.id.isNotBlank() && member.id.isNotBlank()) { "Kegiatan dan santri wajib dipilih." }
            val ref = db.collection("attendance").document(docId)
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "status" to status.name,
                        "method" to method.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "eventId" to event.id,
                        "eventTitle" to event.title.take(140),
                        "memberId" to member.id,
                        "memberName" to member.fullName.take(120),
                        "memberNis" to member.nis.take(40),
                        "kabupaten" to KabupatenBanyumas.fromLabel(member.kabupaten).label,
                        "method" to method.name,
                        "status" to status.name,
                        "scannedBy" to uid,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAttendance(attendanceId: String): Result<Unit> {
        val docPath = "attendance/$attendanceId"
        return try {
            requireUserId()
            db.collection("attendance").document(attendanceId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- KEUANGAN MODERN & PEMBAYARAN OFFLINE -> OTOMATIS LUNAS ---

    fun observeBills(): Flow<CollectionSnapshot<FinanceBill>> = observeCollection("finance_bills")
    fun observeTransactions(): Flow<CollectionSnapshot<FinanceTransaction>> = observeCollection("finance_transactions")

    suspend fun createBill(
        member: Member,
        title: String,
        category: BillCategory,
        amount: Long,
        dueDate: String
    ): Result<String> {
        val docPath = "finance_bills"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().take(120)
            require(safeTitle.length >= 2) { "Nama tagihan minimal 2 karakter." }
            require(amount in 100L..100_000_000L) { "Nominal minimal Rp 100." }
            val safeDue = dueDate.trim().ifBlank { "31 Des 2026" }.take(30)
            val ref = db.collection("finance_bills").document()
            ref.set(
                mapOf(
                    "memberId" to member.id,
                    "memberName" to member.fullName.take(120),
                    "memberNis" to member.nis.take(40),
                    "kabupaten" to KabupatenBanyumas.fromLabel(member.kabupaten).label,
                    "title" to safeTitle,
                    "category" to category.name,
                    "amount" to amount,
                    "dueDate" to safeDue,
                    "status" to BillStatus.BELUM_LUNAS.name,
                    "paidMethod" to "",
                    "receiptNo" to "",
                    "paidByName" to "",
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createBulkBills(
        members: List<Member>,
        title: String,
        category: BillCategory,
        amount: Long,
        dueDate: String
    ): Result<Int> {
        val docPath = "finance_bills"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().take(120)
            require(members.isNotEmpty()) { "Tidak ada anggota yang dipilih." }
            require(safeTitle.length >= 2) { "Nama tagihan minimal 2 karakter." }
            require(amount in 100L..100_000_000L) { "Nominal minimal Rp 100." }
            val safeDue = dueDate.trim().ifBlank { "31 Des 2026" }.take(30)

            var count = 0
            members.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { member ->
                    val ref = db.collection("finance_bills").document()
                    batch.set(
                        ref,
                        mapOf(
                            "memberId" to member.id,
                            "memberName" to member.fullName.take(120),
                            "memberNis" to member.nis.take(40),
                            "kabupaten" to KabupatenBanyumas.fromLabel(member.kabupaten).label,
                            "title" to safeTitle,
                            "category" to category.name,
                            "amount" to amount,
                            "dueDate" to safeDue,
                            "status" to BillStatus.BELUM_LUNAS.name,
                            "paidMethod" to "",
                            "receiptNo" to "",
                            "paidByName" to "",
                            "createdBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    count++
                }
                batch.commit().await()
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Bayar Offline -> Otomatis Tertulis LUNAS + Auto Rekap Buku Kas Real-time!
     * Uses WriteBatch which commits immediately to local persistent cache even offline
     * and automatically syncs to Firestore when online.
     */
    suspend fun settleBillOffline(
        bill: FinanceBill,
        paymentMethod: PaymentMethod,
        operatorName: String
    ): Result<String> {
        val docPath = "finance_bills/${bill.id}"
        return try {
            val uid = requireUserId()
            require(bill.id.isNotBlank()) { "ID tagihan tidak valid." }
            require(!bill.settled) { "Tagihan ini sudah tertulis lunas." }
            val receiptNo = "KW-${System.currentTimeMillis().toString().takeLast(7)}"
            val safeOperator = operatorName.trim().ifBlank { "Bendahara HISBAN" }.take(100)

            val batch = db.batch()
            val billRef = db.collection("finance_bills").document(bill.id)
            batch.update(
                billRef,
                mapOf(
                    "status" to BillStatus.LUNAS.name,
                    "paidMethod" to paymentMethod.name,
                    "receiptNo" to receiptNo,
                    "paidByName" to safeOperator,
                    "paidAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val txRef = db.collection("finance_transactions").document()
            batch.set(
                txRef,
                mapOf(
                    "type" to TransactionType.PEMASUKAN.name,
                    "title" to "Pelunasan: ${bill.title} (${bill.memberName})".take(140),
                    "category" to BillCategory.fromRaw(bill.category).label.take(60),
                    "amount" to bill.amount,
                    "paymentMethod" to paymentMethod.name,
                    "referenceBillId" to bill.id,
                    "memberName" to bill.memberName.take(120),
                    "kabupaten" to bill.kabupaten.take(40),
                    "notes" to "Kwitansi $receiptNo • Pembayaran ${paymentMethod.label}".take(300),
                    "createdBy" to uid,
                    "createdByName" to safeOperator,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(receiptNo)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBill(billId: String): Result<Unit> {
        val docPath = "finance_bills/$billId"
        return try {
            requireUserId()
            db.collection("finance_bills").document(billId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveTransaction(
        type: TransactionType,
        title: String,
        category: String,
        amount: Long,
        paymentMethod: PaymentMethod,
        kabupaten: String,
        notes: String,
        operatorName: String
    ): Result<String> {
        val docPath = "finance_transactions"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().take(140)
            val safeCat = category.trim().ifBlank { "Kas Umum" }.take(60)
            require(safeTitle.length >= 2) { "Keterangan transaksi minimal 2 karakter." }
            require(amount in 100L..1_000_000_000L) { "Nominal transaksi minimal Rp 100." }
            val ref = db.collection("finance_transactions").document()
            ref.set(
                mapOf(
                    "type" to type.name,
                    "title" to safeTitle,
                    "category" to safeCat,
                    "amount" to amount,
                    "paymentMethod" to paymentMethod.name,
                    "referenceBillId" to "",
                    "memberName" to "",
                    "kabupaten" to kabupaten.trim().take(40),
                    "notes" to notes.trim().take(300),
                    "createdBy" to uid,
                    "createdByName" to operatorName.trim().ifBlank { "Bendahara HISBAN" }.take(100),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(txId: String): Result<Unit> {
        val docPath = "finance_transactions/$txId"
        return try {
            requireUserId()
            db.collection("finance_transactions").document(txId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- SURAT MENYURAT (TEMPLATE KOP/STEMPEL + ARSIP KODE A/B/C + 2 TTD) ---

    fun observeLetterTemplates(): Flow<CollectionSnapshot<LetterTemplate>> =
        observeCollection("letter_templates")

    fun observeLetters(): Flow<CollectionSnapshot<LetterArchive>> =
        observeCollection("letters")

    suspend fun saveLetterTemplate(template: LetterTemplate, isEdit: Boolean): Result<String> {
        val docPath = if (isEdit && template.id.isNotBlank()) "letter_templates/${template.id}" else "letter_templates"
        return try {
            val uid = requireUserId()
            val safeName = template.name.trim().take(100)
            val safeOrgTitle = template.orgTitle.trim().take(140)
            require(safeName.length >= 2) { "Nama template minimal 2 karakter." }
            require(safeOrgTitle.length >= 2) { "Judul kop surat minimal 2 karakter." }
            require(template.kopImageBase64.length <= 220_000) { "Ukuran gambar Kop terlalu besar." }
            require(template.stempelImageBase64.length <= 160_000) { "Ukuran gambar Stempel terlalu besar." }

            val fields = mapOf(
                "name" to safeName,
                "orgTitle" to safeOrgTitle,
                "orgSubtitle" to template.orgSubtitle.trim().take(160),
                "orgAddress" to template.orgAddress.trim().take(200),
                "kopImageBase64" to template.kopImageBase64,
                "stempelImageBase64" to template.stempelImageBase64,
                "defaultSigner1Role" to template.defaultSigner1Role.trim().ifBlank { "Ketua Umum HISBAN" }.take(80),
                "defaultSigner1Name" to template.defaultSigner1Name.trim().ifBlank { "Ketua Umum" }.take(100),
                "defaultSigner2Role" to template.defaultSigner2Role.trim().ifBlank { "Sekretaris Umum" }.take(80),
                "defaultSigner2Name" to template.defaultSigner2Name.trim().ifBlank { "Sekretaris Umum" }.take(100),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isEdit && template.id.isNotBlank()) {
                db.collection("letter_templates").document(template.id).update(fields).await()
                Result.success(template.id)
            } else {
                val ref = db.collection("letter_templates").document()
                ref.set(
                    fields + mapOf(
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(ref.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLetterTemplate(templateId: String): Result<Unit> {
        val docPath = "letter_templates/$templateId"
        return try {
            requireUserId()
            db.collection("letter_templates").document(templateId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveLetter(letter: LetterArchive, isEdit: Boolean): Result<String> {
        val docPath = if (isEdit && letter.id.isNotBlank()) "letters/${letter.id}" else "letters"
        return try {
            val uid = requireUserId()
            val code = LetterCode.fromRaw(letter.letterCode).code
            val seq = letter.sequenceNumber.coerceIn(1L, 99999L)
            val safeNumber = letter.letterNumber.trim().take(80)
            val safeSubject = letter.subject.trim().take(160)
            val safeRecipient = letter.recipient.trim().take(140)
            val safeBody = letter.body.trim().take(6000)
            require(safeNumber.length >= 4) { "Nomor surat tidak valid." }
            require(safeSubject.length >= 2) { "Perihal surat minimal 2 karakter." }
            require(safeRecipient.length >= 2) { "Tujuan surat minimal 2 karakter." }
            require(safeBody.length >= 5) { "Isi surat minimal 5 karakter." }

            val fields = mapOf(
                "letterCode" to code,
                "sequenceNumber" to seq,
                "letterNumber" to safeNumber,
                "subject" to safeSubject,
                "recipient" to safeRecipient,
                "attachment" to letter.attachment.trim().take(80),
                "body" to safeBody,
                "dateText" to letter.dateText.trim().ifBlank { "Lirboyo, 09 Desember 2026" }.take(40),
                "templateId" to letter.templateId.trim().take(128),
                "signer1Name" to letter.signer1Name.trim().ifBlank { "Ketua Umum" }.take(100),
                "signer1Role" to letter.signer1Role.trim().ifBlank { "Ketua Umum HISBAN" }.take(80),
                "signer1Signature" to letter.signer1Signature.take(40000),
                "signer2Name" to letter.signer2Name.trim().ifBlank { "Sekretaris Umum" }.take(100),
                "signer2Role" to letter.signer2Role.trim().ifBlank { "Sekretaris Umum" }.take(80),
                "signer2Signature" to letter.signer2Signature.take(40000),
                "useStamp" to letter.useStamp,
                "status" to LetterStatus.fromRaw(letter.status).name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isEdit && letter.id.isNotBlank()) {
                db.collection("letters").document(letter.id).update(fields).await()
                Result.success(letter.id)
            } else {
                val ref = db.collection("letters").document()
                ref.set(
                    fields + mapOf(
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(ref.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isEdit) OperationType.UPDATE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLetter(letterId: String): Result<Unit> {
        val docPath = "letters/$letterId"
        return try {
            requireUserId()
            db.collection("letters").document(letterId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
