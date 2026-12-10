package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val BOOTSTRAP_ADMIN_EMAIL = "feyy353@gmail.com"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class KabupatenBanyumas(val label: String, val code: String, val himasalName: String) {
    BANYUMAS("Banyumas", "BMS", "HIMASAL Banyumas"),
    BANJARNEGARA("Banjarnegara", "BNA", "HIMASAL Banjarnegara"),
    PURBALINGGA("Purbalingga", "PBG", "HIMASAL Purbalingga"),
    CILACAP("Cilacap", "CLP", "HIMASAL Cilacap");

    companion object {
        fun fromLabel(raw: String): KabupatenBanyumas =
            entries.firstOrNull {
                it.label.equals(raw, ignoreCase = true) ||
                    it.name.equals(raw, ignoreCase = true) ||
                    it.himasalName.equals(raw, ignoreCase = true)
            } ?: BANYUMAS
    }
}

enum class MemberStatus(val label: String, val shortNote: String) {
    SANTRI("Santri", "Belum tamat"),
    PENASEHAT("Penasihat", "Sudah tamat, belum muqim"),
    ALUMNI("Alumni", "Sudah tamat & muqim"),
    PENGURUS("Pengurus HISBAN", "Santri pengurus aktif");

    companion object {
        fun fromRaw(raw: String): MemberStatus =
            entries.firstOrNull { it.name == raw } ?: SANTRI
    }
}

enum class UserRole(val label: String) {
    ADMIN("Super Admin"),
    PENGURUS("Pengurus"),
    BENDAHARA("Bendahara"),
    SEKRETARIS("Sekretaris"),
    VIEWER("Pemantau"),
    PENDING("Menunggu Akses");

    companion object {
        fun fromRaw(raw: String): UserRole =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class EventCategory(val label: String) {
    MUSYAWARAH("Musyawarah"),
    PENGAJIAN("Pengajian / Istighotsah"),
    ROAN("Ro'an Akbar"),
    PULANG_BERSAMA("Pulang Bersama"),
    RAPAT("Rapat Pengurus"),
    LAINNYA("Lainnya");

    companion object {
        fun fromRaw(raw: String): EventCategory =
            entries.firstOrNull { it.name == raw } ?: LAINNYA
    }
}

enum class EventScope(val label: String, val description: String) {
    HISBAN("HISBAN (Semua Santri)", "Agenda untuk seluruh santri • tampil di menu HISBAN"),
    HIMASAL("HIMASAL (Alumni)", "Agenda khusus alumni • tampil di menu HIMASAL");

    companion object {
        fun fromRaw(raw: String): EventScope =
            entries.firstOrNull { it.name == raw } ?: HISBAN
    }
}

enum class EventStatus(val label: String) {
    TERJADWAL("Terjadwal"),
    BERLANGSUNG("Berlangsung"),
    SELESAI("Selesai");

    companion object {
        fun fromRaw(raw: String): EventStatus =
            entries.firstOrNull { it.name == raw } ?: TERJADWAL
    }
}

enum class AttendanceMethod(val label: String) {
    NFC("Chip NFC"),
    BARCODE("Scan Barcode/QR"),
    MANUAL("Input Manual");

    companion object {
        fun fromRaw(raw: String): AttendanceMethod =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

enum class AttendanceStatus(val label: String) {
    HADIR("Hadir"),
    IZIN("Izin"),
    SAKIT("Sakit"),
    ALFA("Alfa");

    companion object {
        fun fromRaw(raw: String): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: HADIR
    }
}

enum class BillCategory(val label: String) {
    SYAHRIYAH("Syahriyah HISBAN"),
    PULANG_BERSAMA("Iuran Pulang Bersama"),
    KEGIATAN("Iuran Kegiatan"),
    SERAGAM("Seragam / Atribut"),
    LAINNYA("Lainnya");

    companion object {
        fun fromRaw(raw: String): BillCategory =
            entries.firstOrNull { it.name == raw } ?: SYAHRIYAH
    }
}

enum class BillStatus(val label: String) {
    BELUM_LUNAS("Belum Lunas"),
    LUNAS("Lunas");

    companion object {
        fun fromRaw(raw: String): BillStatus =
            entries.firstOrNull { it.name == raw } ?: BELUM_LUNAS
    }
}

enum class TransactionType(val label: String) {
    PEMASUKAN("Pemasukan"),
    PENGELUARAN("Pengeluaran");

    companion object {
        fun fromRaw(raw: String): TransactionType =
            entries.firstOrNull { it.name == raw } ?: PEMASUKAN
    }
}

enum class PaymentMethod(val label: String) {
    OFFLINE_TUNAI("Tunai Offline"),
    TRANSFER("Transfer Bank/QRIS"),
    KAS("Kas Internal");

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: OFFLINE_TUNAI
    }
}

enum class LetterCode(val code: String, val label: String, val description: String) {
    A("A", "Kode A — Internal", "Surat internal pengurus, rapat, tugas"),
    B("B", "Kode B — Eksternal", "Surat permohonan, undangan wali/alumni"),
    C("C", "Kode C — Keputusan / Keterangan", "SK pengurus, surat keterangan santri, rekomendasi");

    companion object {
        fun fromRaw(raw: String): LetterCode =
            entries.firstOrNull { it.code == raw || it.name == raw } ?: A
    }
}

enum class LetterStatus(val label: String) {
    DRAFT("Draf"),
    TERBIT("Terbit"),
    ARSIP("Arsip");

    companion object {
        fun fromRaw(raw: String): LetterStatus =
            entries.firstOrNull { it.name == raw } ?: TERBIT
    }
}

enum class AnnouncementPriority(val label: String) {
    PENTING("Penting"),
    INFO("Informasi"),
    KEUANGAN("Keuangan");

    companion object {
        fun fromRaw(raw: String): AnnouncementPriority =
            entries.firstOrNull { it.name == raw } ?: INFO
    }
}

data class SyncMetadata(
    val hasPendingWrites: Boolean = false,
    val fromCache: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = UserRole.PENDING.name,
    val active: Boolean = true,
    val canManageMembers: Boolean = false,
    val canManageFinance: Boolean = false,
    val canManageLetters: Boolean = false,
    val canManageAttendance: Boolean = false,
    val canManageEvents: Boolean = false,
    val wilayahTugas: String = "Semua Wilayah",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val roleEnum: UserRole get() = UserRole.fromRaw(role)
    val adminAccess: Boolean get() = active && roleEnum == UserRole.ADMIN
    val approvedStaff: Boolean get() = active && roleEnum != UserRole.PENDING
}

@Keep
@IgnoreExtraProperties
data class Member(
    @DocumentId val id: String = "",
    val nis: String = "",
    val fullName: String = "",
    val status: String = MemberStatus.SANTRI.name,
    val kabupaten: String = KabupatenBanyumas.BANYUMAS.label,
    val kecamatan: String = "",
    val asrama: String = "",
    val kamar: String = "",
    val tahunMasuk: Long = 2024L,
    val phone: String = "",
    val barcodeCode: String = "",
    val nfcUid: String = "",
    val jabatan: String = "",
    val notes: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: MemberStatus get() = MemberStatus.fromRaw(status)
    val kabupatenEnum: KabupatenBanyumas get() = KabupatenBanyumas.fromLabel(kabupaten)
}

@Keep
@IgnoreExtraProperties
data class MutationLog(
    @DocumentId val id: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val kabupaten: String = KabupatenBanyumas.BANYUMAS.label,
    val fromStatus: String = MemberStatus.SANTRI.name,
    val toStatus: String = MemberStatus.PENGURUS.name,
    val reason: String = "",
    val effectiveDate: String = "",
    val createdBy: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AgendaEvent(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = EventCategory.MUSYAWARAH.name,
    val scope: String = EventScope.HISBAN.name,
    val targetCabang: String = "SEMUA",
    val location: String = "",
    val dateText: String = "",
    val timeText: String = "",
    val status: String = EventStatus.TERJADWAL.name,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val scopeEnum: EventScope get() = EventScope.fromRaw(scope)
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val eventId: String = "",
    val eventTitle: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val memberNis: String = "",
    val kabupaten: String = KabupatenBanyumas.BANYUMAS.label,
    val method: String = AttendanceMethod.BARCODE.name,
    val status: String = AttendanceStatus.HADIR.name,
    val scannedBy: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FinanceBill(
    @DocumentId val id: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val memberNis: String = "",
    val kabupaten: String = KabupatenBanyumas.BANYUMAS.label,
    val title: String = "",
    val category: String = BillCategory.SYAHRIYAH.name,
    val amount: Long = 0L,
    val dueDate: String = "",
    val status: String = BillStatus.BELUM_LUNAS.name,
    val paidMethod: String = "",
    val receiptNo: String = "",
    val paidByName: String = "",
    @ServerTimestamp val paidAt: Timestamp? = null,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val settled: Boolean get() = status == BillStatus.LUNAS.name
}

@Keep
@IgnoreExtraProperties
data class FinanceTransaction(
    @DocumentId val id: String = "",
    val type: String = TransactionType.PEMASUKAN.name,
    val title: String = "",
    val category: String = "",
    val amount: Long = 0L,
    val paymentMethod: String = PaymentMethod.OFFLINE_TUNAI.name,
    val referenceBillId: String = "",
    val memberName: String = "",
    val kabupaten: String = "",
    val notes: String = "",
    val createdBy: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LetterTemplate(
    @DocumentId val id: String = "",
    val name: String = "",
    val orgTitle: String = "HIMPUNAN SANTRI BANYUMAS (HISBAN)",
    val orgSubtitle: String = "PONDOK PESANTREN LIRBOYO KOTA KEDIRI",
    val orgAddress: String = "Sekretariat: Komplek PP. Lirboyo, Mojoroto, Kota Kediri, Jawa Timur",
    val kopImageBase64: String = "",
    val stempelImageBase64: String = "",
    val defaultSigner1Role: String = "Ketua Umum HISBAN",
    val defaultSigner1Name: String = "Ahmad Fauzan",
    val defaultSigner2Role: String = "Sekretaris Umum",
    val defaultSigner2Name: String = "Muhammad Luthfi",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LetterArchive(
    @DocumentId val id: String = "",
    val letterCode: String = LetterCode.A.code,
    val sequenceNumber: Long = 1L,
    val letterNumber: String = "",
    val subject: String = "",
    val recipient: String = "",
    val attachment: String = "-",
    val body: String = "",
    val dateText: String = "",
    val templateId: String = "",
    val signer1Name: String = "",
    val signer1Role: String = "",
    val signer1Signature: String = "",
    val signer2Name: String = "",
    val signer2Role: String = "",
    val signer2Signature: String = "",
    val useStamp: Boolean = true,
    val status: String = LetterStatus.TERBIT.name,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val priority: String = AnnouncementPriority.PENTING.name,
    val targetKabupaten: String = "SEMUA",
    val createdBy: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
