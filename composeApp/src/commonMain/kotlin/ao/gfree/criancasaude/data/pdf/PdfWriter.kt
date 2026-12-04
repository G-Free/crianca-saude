package ao.gfree.criancasaude.data.pdf

/**
 * Gerador de PDF mínimo em Kotlin puro (igual em Android e iOS): texto Helvetica com acentuação
 * portuguesa (WinAnsiEncoding), retângulos e linhas. Suficiente para relatórios tabulares.
 */
class PdfWriter(val pageWidth: Float = 595f, val pageHeight: Float = 842f) {
  data class Rgb(val r: Int, val g: Int, val b: Int) {
    internal fun op(stroke: Boolean): String =
      "${f(r / 255f)} ${f(g / 255f)} ${f(b / 255f)} ${if (stroke) "RG" else "rg"}"
  }

  private val pages = mutableListOf<StringBuilder>()
  private val current: StringBuilder get() = pages.last()

  init { newPage() }

  val pageCount: Int get() = pages.size

  fun newPage() { pages += StringBuilder() }

  /** Coordenadas com origem no canto superior esquerdo (como no Canvas Android). */
  fun rect(x: Float, y: Float, w: Float, h: Float, fill: Rgb) {
    current.append("${fill.op(false)}\n${f(x)} ${f(pageHeight - y - h)} ${f(w)} ${f(h)} re f\n")
  }

  fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Rgb, width: Float = 0.5f) {
    current.append("${color.op(true)}\n${f(width)} w\n${f(x1)} ${f(pageHeight - y1)} m ${f(x2)} ${f(pageHeight - y2)} l S\n")
  }

  /** [y] é a linha de base do texto. */
  fun text(x: Float, y: Float, value: String, size: Float = 9f, bold: Boolean = false, color: Rgb = BLACK) {
    val font = if (bold) "/F2" else "/F1"
    current.append("BT\n${color.op(false)}\n$font ${f(size)} Tf\n${f(x)} ${f(pageHeight - y)} Td\n(")
    current.append(escape(value))
    current.append(") Tj\nET\n")
  }

  /** Largura aproximada do texto (métricas médias de Helvetica). */
  fun textWidth(value: String, size: Float, bold: Boolean = false): Float {
    var units = 0f
    for (c in value) {
      units += when {
        c == ' ' -> 278f
        c in "il.,:;'|!" -> 250f
        c in "fjtrI" -> 320f
        c in "mwMW" -> 850f
        c.isUpperCase() -> 680f
        c.isDigit() -> 556f
        else -> 530f
      }
    }
    return units / 1000f * size * (if (bold) 1.06f else 1f)
  }

  /** Corta o texto para caber em [maxWidth], acrescentando reticências. */
  fun fit(value: String, size: Float, maxWidth: Float, bold: Boolean = false): String {
    if (textWidth(value, size, bold) <= maxWidth) return value
    var s = value
    while (s.isNotEmpty() && textWidth("$s…", size, bold) > maxWidth) s = s.dropLast(1)
    return "$s…"
  }

  /** Divide o texto em linhas que cabem em [maxWidth]. */
  fun wrap(value: String, size: Float, maxWidth: Float, bold: Boolean = false): List<String> {
    val lines = mutableListOf<String>()
    var line = ""
    for (word in value.split(' ')) {
      val candidate = if (line.isEmpty()) word else "$line $word"
      if (textWidth(candidate, size, bold) <= maxWidth) line = candidate
      else {
        if (line.isNotEmpty()) lines += line
        line = if (textWidth(word, size, bold) > maxWidth) fit(word, size, maxWidth, bold) else word
      }
    }
    if (line.isNotEmpty()) lines += line
    return lines
  }

  fun build(): ByteArray {
    val objects = mutableListOf<ByteArray>()
    // 1: catálogo, 2: páginas, 3: fonte normal, 4: fonte negrito, depois pares (página, conteúdo)
    val pageObjIds = pages.indices.map { 5 + it * 2 }
    objects += "<< /Type /Catalog /Pages 2 0 R >>".latin1()
    objects += "<< /Type /Pages /Kids [${pageObjIds.joinToString(" ") { "$it 0 R" }}] /Count ${pages.size} >>".latin1()
    objects += "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>".latin1()
    objects += "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>".latin1()
    pages.forEachIndexed { i, content ->
      val contentId = pageObjIds[i] + 1
      objects += ("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${f(pageWidth)} ${f(pageHeight)}] " +
        "/Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents $contentId 0 R >>").latin1()
      val stream = toWinAnsi(content.toString())
      objects += "<< /Length ${stream.size} >>\nstream\n".latin1() + stream + "\nendstream".latin1()
    }
    val out = ByteBuilder()
    out.append("%PDF-1.4\n%âãÏÓ\n".latin1())
    val offsets = IntArray(objects.size)
    objects.forEachIndexed { i, body ->
      offsets[i] = out.size
      out.append("${i + 1} 0 obj\n".latin1())
      out.append(body)
      out.append("\nendobj\n".latin1())
    }
    val xref = out.size
    out.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n".latin1())
    offsets.forEach { out.append("${it.toString().padStart(10, '0')} 00000 n \n".latin1()) }
    out.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n".latin1())
    return out.toByteArray()
  }

  private class ByteBuilder {
    private var buf = ByteArray(8192)
    var size = 0; private set
    fun append(b: ByteArray) {
      if (size + b.size > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, size + b.size))
      b.copyInto(buf, size); size += b.size
    }
    fun toByteArray() = buf.copyOf(size)
  }

  companion object {
    val BLACK = Rgb(15, 23, 42)
    val WHITE = Rgb(255, 255, 255)

    private fun f(v: Float): String {
      val r = kotlin.math.round(v * 100) / 100
      val s = r.toString()
      return if (s.endsWith(".0")) s.dropLast(2) else s
    }

    private fun String.latin1(): ByteArray = ByteArray(length) { this[it].code.coerceAtMost(255).toByte() }

    private fun escape(s: String): String = buildString {
      for (c in s) when (c) {
        '(', ')', '\\' -> { append('\\'); append(c) }
        '\n', '\r' -> append(' ')
        else -> append(c)
      }
    }

    /** Conversão para WinAnsi (CP1252): cobre o português; caracteres fora do conjunto viram '?'. */
    internal fun toWinAnsi(s: String): ByteArray {
      val special = mapOf(
        '€' to 0x80, '‚' to 0x82, '„' to 0x84, '…' to 0x85, '•' to 0x95, '–' to 0x96, '—' to 0x97,
        '‘' to 0x91, '’' to 0x92, '“' to 0x93, '”' to 0x94, '™' to 0x99, '≥' to '>'.code, '≤' to '<'.code,
      )
      val out = ByteArray(s.length)
      s.forEachIndexed { i, c ->
        val code = special[c] ?: if (c.code in 0x20..0xFF || c == '\n') c.code else '?'.code
        out[i] = code.toByte()
      }
      return out
    }
  }
}
