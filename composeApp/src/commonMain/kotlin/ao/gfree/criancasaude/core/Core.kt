package ao.gfree.criancasaude.core

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.time.Clock
import kotlin.uuid.Uuid
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** Identificadores aleatórios (UUID v4) compatíveis com as regras do Firestore. */
fun newId(): String = Uuid.random().toString()

private val ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
fun isValidId(id: String): Boolean = ID_REGEX.matches(id)

fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()

/** Utilitários de datas no formato ISO (AAAA-MM-DD), sem APIs exclusivas de Android. */
object DateUtils {
  private val tz: TimeZone get() = TimeZone.currentSystemDefault()
  private val ISO_DATE = Regex("^\\d{4}-\\d{2}-\\d{2}$")

  fun todayIso(): String = Clock.System.now().toLocalDateTime(tz).date.toString()

  fun nowTime(): String {
    val t = Clock.System.now().toLocalDateTime(tz)
    return "${t.hour.pad2()}:${t.minute.pad2()}"
  }

  fun nowLabel(): String = "${todayIso()} ${nowTime()}"

  fun currentHour(): Int = Clock.System.now().toLocalDateTime(tz).hour

  fun isIsoDate(value: String): Boolean =
    ISO_DATE.matches(value) && runCatching { LocalDate.parse(value) }.isSuccess

  fun parse(value: String): LocalDate? = if (isIsoDate(value)) LocalDate.parse(value) else null

  fun today(): LocalDate = Clock.System.now().toLocalDateTime(tz).date

  /** Idade completa em meses entre a data de nascimento e [at] (por defeito hoje). */
  fun ageInMonths(birthIso: String, at: LocalDate = today()): Int {
    val birth = parse(birthIso) ?: return 0
    var months = (at.year - birth.year) * 12 + (at.month.ordinal - birth.month.ordinal)
    if (at.dayOfMonth < birth.dayOfMonth) months -= 1
    return months.coerceAtLeast(0)
  }

  fun plusMonths(birthIso: String, months: Int): String {
    val birth = parse(birthIso) ?: return ""
    return birth.plus(DatePeriod(months = months)).toString()
  }

  fun minusDays(date: LocalDate, days: Int): LocalDate = date.minus(DatePeriod(days = days))
}

fun Int.pad2(): String = toString().padStart(2, '0')

/** Formata um número com [decimals] casas decimais e ponto decimal (substitui String.format). */
fun formatDecimal(value: Double, decimals: Int = 1): String {
  if (value.isNaN() || value.isInfinite()) return value.toString()
  val factor = 10.0.pow(decimals)
  val rounded = (abs(value) * factor).roundToLong()
  val intPart = rounded / factor.toLong()
  val fracPart = rounded % factor.toLong()
  val sign = if (value < 0 && rounded != 0L) "-" else ""
  return if (decimals == 0) "$sign$intPart" else "$sign$intPart.${fracPart.toString().padStart(decimals, '0')}"
}

/** Codificação de URL (RFC 3986) para links tel:, sms:, mapas e WhatsApp. */
fun urlEncode(value: String): String {
  val sb = StringBuilder()
  for (b in value.encodeToByteArray()) {
    val c = b.toInt() and 0xFF
    val ch = c.toChar()
    if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '-' || ch == '_' || ch == '.' || ch == '~') {
      sb.append(ch)
    } else {
      sb.append('%')
      sb.append("0123456789ABCDEF"[c shr 4])
      sb.append("0123456789ABCDEF"[c and 0x0F])
    }
  }
  return sb.toString()
}

/** Mantém apenas dígitos e o '+' inicial de um número de telefone. */
fun cleanPhone(raw: String): String {
  val trimmed = raw.trim()
  val digits = trimmed.filter { it.isDigit() }
  return if (trimmed.startsWith("+")) "+$digits" else digits
}

/** Data/hora local legível (AAAA-MM-DD HH:mm) a partir de milissegundos. */
fun formatMillis(millis: Long): String {
  if (millis <= 0) return ""
  val ldt = kotlin.time.Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.currentSystemDefault())
  return "${ldt.date} ${ldt.hour.pad2()}:${ldt.minute.pad2()}"
}

fun formatDecimal(value: Float, decimals: Int = 1): String = formatDecimal(value.toDouble(), decimals)
