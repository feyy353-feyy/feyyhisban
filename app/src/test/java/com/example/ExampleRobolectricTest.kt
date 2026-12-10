package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.EventScope
import com.example.data.KabupatenBanyumas
import com.example.data.MemberStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Hisban Lirboyo", appName)
  }

  @Test
  fun `himasal branches and agenda scopes are configured`() {
    assertEquals(4, KabupatenBanyumas.entries.size)
    assertEquals("HIMASAL Banyumas", KabupatenBanyumas.BANYUMAS.himasalName)
    assertEquals("HIMASAL Banjarnegara", KabupatenBanyumas.BANJARNEGARA.himasalName)
    assertEquals("HIMASAL Purbalingga", KabupatenBanyumas.PURBALINGGA.himasalName)
    assertEquals("HIMASAL Cilacap", KabupatenBanyumas.CILACAP.himasalName)
    assertEquals("Belum tamat", MemberStatus.SANTRI.shortNote)
    assertEquals("Sudah tamat, belum muqim", MemberStatus.PENASEHAT.shortNote)
    assertEquals("Sudah tamat & muqim", MemberStatus.ALUMNI.shortNote)
    assertEquals(EventScope.HISBAN, EventScope.fromRaw("HISBAN"))
    assertEquals(EventScope.HIMASAL, EventScope.fromRaw("HIMASAL"))
  }
}
