package com.example

import com.example.data.EventScope
import com.example.data.KabupatenBanyumas
import com.example.data.LetterCode
import com.example.data.MemberStatus
import com.example.util.NfcHelper
import com.example.util.SignatureUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun himasalBranchesAndStatusesAreValid() {
    assertEquals(4, KabupatenBanyumas.entries.size)
    assertEquals("HIMASAL Banyumas", KabupatenBanyumas.BANYUMAS.himasalName)
    assertEquals("HIMASAL Banjarnegara", KabupatenBanyumas.BANJARNEGARA.himasalName)
    assertEquals("HIMASAL Purbalingga", KabupatenBanyumas.PURBALINGGA.himasalName)
    assertEquals("HIMASAL Cilacap", KabupatenBanyumas.CILACAP.himasalName)

    assertEquals("Belum tamat", MemberStatus.SANTRI.shortNote)
    assertEquals("Sudah tamat, belum muqim", MemberStatus.PENASEHAT.shortNote)
    assertEquals("Sudah tamat & muqim", MemberStatus.ALUMNI.shortNote)
  }

  @Test
  fun agendaScopeRoutesHisbanAndHimasalCorrectly() {
    assertEquals(EventScope.HISBAN, EventScope.fromRaw("HISBAN"))
    assertEquals(EventScope.HIMASAL, EventScope.fromRaw("HIMASAL"))
    assertEquals(EventScope.HISBAN, EventScope.fromRaw(""))
  }

  @Test
  fun letterCodesAndNfcPayloadRoundTrip() {
    assertEquals(3, LetterCode.entries.size)
    val payload = NfcHelper.buildHisbanNdefPayload("HSB-2026-001", "mem_1", "Ahmad Zaki")
    assertEquals("HSB-2026-001", NfcHelper.parseMemberIdentifierFromPayload(payload))

    val encoded = SignatureUtils.encodeStrokes(listOf(listOf(0.1f to 0.2f, 0.8f to 0.9f)))
    val decoded = SignatureUtils.decodeStrokes(encoded)
    assertEquals(1, decoded.size)
    assertTrue(decoded[0].size == 2)
  }
}
