package ao.gfree.criancasaude

import ao.gfree.criancasaude.app.buildNotifications
import ao.gfree.criancasaude.core.DateUtils
import ao.gfree.criancasaude.core.cleanPhone
import ao.gfree.criancasaude.core.formatDecimal
import ao.gfree.criancasaude.core.isValidId
import ao.gfree.criancasaude.core.newId
import ao.gfree.criancasaude.core.urlEncode
import ao.gfree.criancasaude.data.pdf.PdfReportGenerator
import ao.gfree.criancasaude.data.remote.AuthService
import ao.gfree.criancasaude.data.remote.CloudApi
import ao.gfree.criancasaude.domain.*
import ao.gfree.criancasaude.security.*
import ao.gfree.criancasaude.ui.assistant.AssistantViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Cifra de teste reversível (não segura) para testar a lógica sem Keystore/Keychain. */
private class FakeCrypto : CryptoBox {
  override fun seal(plain: ByteArray) = byteArrayOf(1) + plain.map { (it.toInt() xor 0x5A).toByte() }
  override fun open(sealed: ByteArray): ByteArray {
    require(sealed.firstOrNull() == 1.toByte())
    return sealed.drop(1).map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
  }
}

private class MemoryStore : KeyValueStore {
  val map = mutableMapOf<String, String>()
  override fun getString(key: String) = map[key]
  override fun putString(key: String, value: String?) { if (value == null) map.remove(key) else map[key] = value }
  override fun clear() = map.clear()
}

class SecurityTests {
  private fun pinManager(clock: () -> Long = { 1_000_000L }) =
    PinManager(SecureSettings(MemoryStore(), FakeCrypto()), clock = clock, iterations = 50)

  @Test fun noDefaultPinAndWeakPinsRejected() {
    val pm = pinManager()
    assertFalse(pm.isPinSet())
    assertTrue(pm.setPin("123456").isFailure)
    assertTrue(pm.setPin("111111").isFailure)
    assertTrue(pm.setPin("12").isFailure)
    assertTrue(pm.setPin("482915").isSuccess)
    assertTrue(pm.isPinSet())
  }

  @Test fun verifyAndProgressiveLockout() {
    var now = 1_000_000L
    val pm = pinManager { now }
    pm.setPin("482915")
    assertIs<PinCheck.Ok>(pm.verify("482915"))
    repeat(PinManager.ATTEMPTS_BEFORE_LOCKOUT - 1) { assertIs<PinCheck.Wrong>(pm.verify("000001")) }
    val locked = pm.verify("000001")
    assertIs<PinCheck.LockedOut>(locked)
    // Mesmo o PIN certo é recusado durante o bloqueio.
    assertIs<PinCheck.LockedOut>(pm.verify("482915"))
    now += 31_000
    assertIs<PinCheck.Ok>(pm.verify("482915"))
  }

  @Test fun pinStoredOnlyAsSaltedHash() {
    val store = MemoryStore()
    val pm = PinManager(SecureSettings(store, FakeCrypto()), iterations = 50)
    pm.setPin("482915")
    val all = store.map.values.joinToString()
    assertFalse(all.contains("482915"))
  }

  @Test fun appLockAutoLocksAfterBackground() {
    var now = 0L
    val settings = SecureSettings(MemoryStore(), FakeCrypto())
    val lock = AppLockController(PinManager(settings, clock = { now }, iterations = 50), settings, clock = { now })
    assertTrue(lock.needsPinSetup())
    assertTrue(lock.completePinSetup("482915").isSuccess)
    assertFalse(lock.locked.value)
    lock.autoLockAfterMs = 60_000
    lock.onAppBackgrounded(); now += 10_000; lock.onAppForegrounded()
    assertFalse(lock.locked.value)
    lock.onAppBackgrounded(); now += 61_000; lock.onAppForegrounded()
    assertTrue(lock.locked.value)
  }

  @Test fun secureSettingsDoNotStorePlaintext() {
    val store = MemoryStore()
    val s = SecureSettings(store, FakeCrypto())
    s.put("k", "alergia à penicilina")
    assertEquals("alergia à penicilina", s.get("k"))
    assertFalse(store.map.values.any { it.contains("penicilina") })
  }

  @Test fun base64RoundTrip() {
    for (n in 0..40) {
      val bytes = ByteArray(n) { (it * 37 + 11).toByte() }
      assertTrue(Base64Url.decode(Base64Url.encode(bytes)).contentEquals(bytes))
    }
  }

  @Test fun pbkdf2KnownVector() {
    // RFC 7914 §11 (PBKDF2-HMAC-SHA256, P="passwd", S="salt", c=1, dkLen=64) — primeiros 32 bytes.
    val dk = Pbkdf2.deriveSha256("passwd".encodeToByteArray(), "salt".encodeToByteArray(), 1, 64)
    assertEquals("55ac046e56e3089fec1691c22544b605f94185216dde0465e68b9d57c20dacbc", dk.copyOf(32).toHex())
  }

  @Test fun passwordPolicy() {
    assertNotNull(AuthService.validatePassword("abc123"))
    assertNotNull(AuthService.validatePassword("abcdefghijk"))
    assertNull(AuthService.validatePassword("abcdefgh12"))
  }
}

class DomainTests {
  @Test fun idsAreValid() {
    val id = newId()
    assertTrue(isValidId(id))
    assertNotEquals(id, newId())
    assertFalse(isValidId("../etc"))
  }

  @Test fun formatting() {
    assertEquals("12.5", formatDecimal(12.46, 1))
    assertEquals("-0.3", formatDecimal(-0.25, 1))
    assertEquals("3", formatDecimal(2.6, 0))
    assertEquals("+244923000111", cleanPhone("+244 923 000 111"))
    assertEquals("Ol%C3%A1%20m%C3%A3e", urlEncode("Olá mãe"))
  }

  @Test fun dates() {
    assertTrue(DateUtils.isIsoDate("2025-02-28"))
    assertFalse(DateUtils.isIsoDate("2025-02-30"))
    assertFalse(DateUtils.isIsoDate("28/02/2025"))
    assertEquals("2025-07-15", DateUtils.plusMonths("2025-01-15", 6))
    val birth = DateUtils.minusDays(DateUtils.today(), 400).toString()
    assertTrue(DateUtils.ageInMonths(birth) in 12..13)
    assertEquals(0, DateUtils.ageInMonths(DateUtils.todayIso()))
  }

  @Test fun pavScheduleGeneratedFromBirthDate() {
    val schedule = ReferenceData.pavScheduleFor("c1", "2020-01-10")
    assertEquals(ReferenceData.PAV_SCHEDULE.size, schedule.size)
    assertEquals(schedule.size, schedule.map { it.id }.toSet().size)
    assertTrue(schedule.all { it.id.length <= 128 && isValidId(it.id) })
    // Nascimento antigo: todas as doses previstas já passaram → em atraso até serem registadas.
    assertTrue(schedule.all { it.status == "OVERDUE" })
    val future = ReferenceData.pavScheduleFor("c2", DateUtils.todayIso())
    assertTrue(future.any { it.status == "UPCOMING" })
  }

  @Test fun noFictionalChildrenInReferenceData() {
    assertTrue(ReferenceData.milestonesFor("x").none { it.achieved })
  }

  @Test fun assistantContextIsPseudonymized() {
    val child = Child(id = "c1", fullName = "Kafuxi Paulo", birthDate = "2024-07-15", gender = "M",
      emergencyContactPhone = "+244923456789", healthCenter = "Centro de Saúde do Rangel", allergies = "penicilina")
    val ctx = AssistantContextBuilder.build(child, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
    assertFalse(ctx.contains("Kafuxi"))
    assertFalse(ctx.contains("2024-07-15"))
    assertFalse(ctx.contains("923456789"))
    assertFalse(ctx.contains("Rangel"))
    assertTrue(ctx.contains("penicilina"))
    assertEquals("Como está a criança? a criança dorme bem?", AssistantViewModel.pseudonymize("Como está Kafuxi Paulo? kafuxi dorme bem?", listOf("Kafuxi Paulo")))
  }

  @Test fun shareTokenFormatting() {
    val raw = "ABCD0123EFGH4567JKMN89PQ"
    val shown = CloudApi.formatToken(raw)
    assertEquals("CS-ABCD-0123-EFGH-4567-JKMN-89PQ", shown)
    assertEquals("CS$raw", CloudApi.normalizeToken(shown))
  }

  @Test fun notificationsRespectConsent() {
    val overdue = VaccineRecord(id = "v1", childId = "c1", vaccineName = "BCG", status = "OVERDUE")
    assertEquals(1, buildNotifications(listOf(overdue), emptyList(), 0, alertsEnabled = true, signedIn = true).size)
    assertEquals(0, buildNotifications(listOf(overdue), emptyList(), 0, alertsEnabled = false, signedIn = true).size)
  }

  @Test fun pdfReportIsValidAndHasNoOfficialLetterhead() {
    val child = Child(id = "c1", fullName = "João Ação", birthDate = "2024-01-01", gender = "M")
    val vaccines = ReferenceData.pavScheduleFor("c1", "2024-01-01")
    val bytes = PdfReportGenerator.build(child, vaccines, emptyList(), emptyList())
    val text = bytes.decodeToString(0, minOf(bytes.size, 20))
    assertTrue(text.startsWith("%PDF-1.4"))
    val body = bytes.map { (it.toInt() and 0xFF).toChar() }.joinToString("")
    assertTrue(body.contains("%%EOF"))
    assertFalse(body.contains("MINIST"))
  }
}

class AuthTests {
  @Test fun phoneNormalization() {
    assertEquals("+244923456789", AuthService.normalizePhone("923 456 789"))
    assertEquals("+244923456789", AuthService.normalizePhone("+244 923-456-789"))
    assertEquals("+351912345678", AuthService.normalizePhone("00351 912 345 678"))
    assertNull(AuthService.normalizePhone("123"))
    assertNull(AuthService.normalizePhone("+0123456789"))
  }

  @Test fun verifiedProvidersCanSync() {
    val base = ao.gfree.criancasaude.data.remote.AppUser("u", null, "+244923456789", null, false, listOf("phone"), UserRole.PARENT)
    assertTrue(base.canSync)
    assertEquals("+244923456789", base.label)
    assertFalse(base.copy(providers = listOf("password")).canSync)
    assertTrue(base.copy(providers = listOf("microsoft.com")).canSync)
  }
}
