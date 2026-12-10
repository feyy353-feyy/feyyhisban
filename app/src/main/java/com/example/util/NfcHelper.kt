package com.example.util

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import java.nio.charset.StandardCharsets

data class NfcReadResult(
    val uidHex: String,
    val payloadText: String?
)

object NfcHelper {

    fun formatTagUid(tag: Tag): String =
        tag.id?.joinToString(":") { byte -> "%02X".format(byte) } ?: ""

    fun buildHisbanNdefPayload(nis: String, memberId: String, fullName: String): String =
        "HISBAN|$nis|$memberId|${fullName.take(40)}"

    fun parseMemberIdentifierFromPayload(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("HISBAN|")) {
            trimmed.split("|").getOrNull(1)?.trim() ?: trimmed
        } else {
            trimmed
        }
    }

    fun readTag(tag: Tag): NfcReadResult {
        val uid = formatTagUid(tag)
        var text: String? = null
        try {
            val ndef = Ndef.get(tag)
            if (ndef != null) {
                ndef.connect()
                val msg = ndef.ndefMessage ?: ndef.cachedNdefMessage
                text = extractTextFromMessage(msg)
                ndef.close()
            }
        } catch (_: Exception) {
            // Fall back to UID-only identification
        }
        return NfcReadResult(uidHex = uid, payloadText = text)
    }

    fun writeMemberToTag(tag: Tag, payloadText: String): Result<String> {
        val uid = formatTagUid(tag)
        return try {
            val record = NdefRecord.createMime(
                "application/vnd.hisban.member",
                payloadText.toByteArray(StandardCharsets.UTF_8)
            )
            val textRecord = NdefRecord.createTextRecord("id", payloadText)
            val message = NdefMessage(arrayOf(textRecord, record))

            val ndef = Ndef.get(tag)
            if (ndef != null) {
                ndef.connect()
                if (!ndef.isWritable) {
                    ndef.close()
                    return Result.failure(IllegalStateException("Chip NFC bersifat hanya-baca (terkunci)."))
                }
                if (ndef.maxSize < message.toByteArray().size) {
                    ndef.close()
                    return Result.failure(IllegalStateException("Kapasitas chip NFC terlalu kecil."))
                }
                ndef.writeNdefMessage(message)
                ndef.close()
                Result.success(uid)
            } else {
                val formatable = NdefFormatable.get(tag)
                    ?: return Result.failure(IllegalStateException("Chip NFC tidak mendukung format NDEF."))
                formatable.connect()
                formatable.format(message)
                formatable.close()
                Result.success(uid)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractTextFromMessage(message: NdefMessage?): String? {
        val records = message?.records ?: return null
        for (record in records) {
            val payload = record.payload ?: continue
            if (record.tnf == NdefRecord.TNF_WELL_KNOWN && record.type.contentEquals(NdefRecord.RTD_TEXT)) {
                if (payload.isEmpty()) continue
                val status = payload[0].toInt()
                val langLen = status and 0x3F
                if (payload.size > 1 + langLen) {
                    val encoding = if ((status and 0x80) == 0) StandardCharsets.UTF_8 else StandardCharsets.UTF_16
                    return String(payload, 1 + langLen, payload.size - 1 - langLen, encoding)
                }
            } else if (record.tnf == NdefRecord.TNF_MIME_MEDIA) {
                return String(payload, StandardCharsets.UTF_8)
            }
        }
        return null
    }
}
