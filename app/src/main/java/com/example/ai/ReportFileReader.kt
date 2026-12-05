package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.util.Locale
import java.util.zip.Inflater
import java.util.zip.ZipInputStream
import kotlin.math.max

object ReportFileReader {
    const val MAX_FILE_BYTES: Long = 15L * 1024L * 1024L
    private const val MAX_EXTRACTED_TEXT_CHARS = 90_000
    private const val MAX_IMAGE_BYTES = 3_500_000

    private val textExtensions = setOf(
        "txt", "csv", "tsv", "json", "xml", "html", "htm", "md", "markdown",
        "log", "yaml", "yml", "ini", "conf", "sql", "rtf", "eml", "vcf"
    )

    private val geminiInlineMimePrefixes = listOf("image/", "audio/", "video/")
    private val geminiInlineExactMimes = setOf(
        "application/pdf",
        "text/plain",
        "text/csv",
        "text/html",
        "text/markdown",
        "application/json",
        "application/xml"
    )

    fun readFromUri(context: Context, uri: Uri): Result<AttachedReportFile> {
        return runCatching {
            val resolver = context.contentResolver
            var displayName = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null } ?: "تقرير_مرفق"
            var reportedSize = -1L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        val candidate = cursor.getString(nameIdx)
                        if (!candidate.isNullOrBlank()) displayName = candidate
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        reportedSize = cursor.getLong(sizeIdx)
                    }
                }
            }

            if (reportedSize > MAX_FILE_BYTES) {
                throw IllegalArgumentException("حجم الملف (${reportedSize / (1024 * 1024)} م.ب) يتجاوز الحد الأقصى المسموح 15 م.ب.")
            }

            val rawMime = resolver.getType(uri)
            val resolvedMime = resolveMimeType(displayName, rawMime)

            val bytes = resolver.openInputStream(uri)?.use { stream ->
                readBoundedBytes(stream, MAX_FILE_BYTES)
            } ?: throw IllegalStateException("تعذر فتح الملف المحدد للقراءة.")

            if (bytes.isEmpty()) {
                throw IllegalStateException("الملف المختار فارغ ولا يحتوي على بيانات.")
            }

            buildFromBytes(
                uriString = uri.toString(),
                displayName = displayName,
                mimeType = resolvedMime,
                bytes = bytes
            )
        }
    }

    fun fromPlainText(label: String, text: String): AttachedReportFile {
        val cleanText = text.trim().take(MAX_EXTRACTED_TEXT_CHARS)
        val rawBytes = cleanText.toByteArray(Charsets.UTF_8)
        return AttachedReportFile(
            uriString = "text://${System.currentTimeMillis()}",
            displayName = label.ifBlank { "نص_مسحوب.txt" },
            mimeType = "text/plain",
            sizeBytes = rawBytes.size.toLong(),
            extractedText = cleanText,
            inlineBytes = null,
            inlineMimeType = null
        )
    }

    internal fun buildFromBytes(
        uriString: String,
        displayName: String,
        mimeType: String,
        bytes: ByteArray
    ): AttachedReportFile {
        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val sizeBytes = bytes.size.toLong()

        // 1. Office OpenXML spreadsheets / documents (.xlsx, .docx, .ods, .odt)
        if (ext in setOf("xlsx", "docx", "ods", "odt")) {
            val extracted = extractOfficeText(ext, bytes)
            if (!extracted.isNullOrBlank()) {
                return AttachedReportFile(
                    uriString = uriString,
                    displayName = displayName,
                    mimeType = mimeType,
                    sizeBytes = sizeBytes,
                    extractedText = extracted.take(MAX_EXTRACTED_TEXT_CHARS),
                    readNote = "تم استخراج بيانات وجداول المستند محلياً تمهيداً للتحليل."
                )
            }
        }

        // 2. Plain text, CSV, TSV, JSON, XML, HTML, logs
        if (mimeType.startsWith("text/") || ext in textExtensions ||
            mimeType in setOf("application/json", "application/xml", "application/csv", "text/csv")
        ) {
            val decoded = decodeTextWithArabicFallback(bytes)
            return AttachedReportFile(
                uriString = uriString,
                displayName = displayName,
                mimeType = mimeType,
                sizeBytes = sizeBytes,
                extractedText = decoded.take(MAX_EXTRACTED_TEXT_CHARS)
            )
        }

        // 3. Images -> compress cleanly if > 3.5MB so Gemini multimodal payload stays crisp & fast
        if (mimeType.startsWith("image/")) {
            val (imgBytes, outMime) = downscaleImageIfNeeded(bytes, mimeType)
            return AttachedReportFile(
                uriString = uriString,
                displayName = displayName,
                mimeType = mimeType,
                sizeBytes = sizeBytes,
                inlineBytes = imgBytes,
                inlineMimeType = outMime
            )
        }

        // 4. PDF, Audio, Video -> native Gemini multimodal inlineData (+ local PDF text extraction when available)
        if (mimeType == "application/pdf" || ext == "pdf" ||
            geminiInlineMimePrefixes.any { mimeType.startsWith(it) } ||
            mimeType in geminiInlineExactMimes
        ) {
            val finalMime = if (ext == "pdf") "application/pdf" else mimeType
            val pdfExtracted = if (finalMime == "application/pdf") {
                extractPdfReadableText(bytes).takeIf { it.isNotBlank() }?.take(MAX_EXTRACTED_TEXT_CHARS)
            } else null
            return AttachedReportFile(
                uriString = uriString,
                displayName = displayName,
                mimeType = finalMime,
                sizeBytes = sizeBytes,
                extractedText = pdfExtracted,
                inlineBytes = bytes,
                inlineMimeType = finalMime,
                readNote = if (pdfExtracted != null) "تم استخلاص النصوص المقروءة من ملف PDF محلياً." else null
            )
        }

        // 5. Legacy / arbitrary unknown binary formats (.doc, .xls, .bin, etc.):
        // Extract any readable UTF-8 / Arabic Windows-1256 text strings AND provide bounded inlineBytes if small
        val fallbackStrings = extractReadableStringsFromBinary(bytes)
        return AttachedReportFile(
            uriString = uriString,
            displayName = displayName,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            extractedText = fallbackStrings.takeIf { it.isNotBlank() }?.take(MAX_EXTRACTED_TEXT_CHARS),
            inlineBytes = if (fallbackStrings.isBlank() && bytes.size <= 4_000_000) bytes else null,
            inlineMimeType = if (fallbackStrings.isBlank() && bytes.size <= 4_000_000) "application/octet-stream" else null,
            readNote = if (fallbackStrings.isNotBlank()) {
                "تم استخلاص النصوص المقروءة من الملف ($ext) للتحليل."
            } else {
                "ملف بصيغة ($displayName) جاهز للفحص."
            }
        )
    }

    internal fun decodeTextWithArabicFallback(bytes: ByteArray): String {
        val hasUtf8Bom = bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        val utf8Text = String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
        if (hasUtf8Bom) return utf8Text

        val replacementCount = utf8Text.count { it == '\uFFFD' }
        if (replacementCount == 0) return utf8Text

        return runCatching {
            val win1256 = String(bytes, Charset.forName("windows-1256"))
            val winReplacements = win1256.count { it == '\uFFFD' }
            if (winReplacements < replacementCount) win1256 else utf8Text
        }.getOrDefault(utf8Text)
    }

    private fun extractOfficeText(ext: String, bytes: ByteArray): String? {
        return runCatching {
            when (ext) {
                "docx" -> extractDocxText(bytes)
                "xlsx" -> extractXlsxText(bytes)
                "odt", "ods" -> extractOpenDocumentXmlText(bytes)
                else -> null
            }
        }.getOrNull()
    }

    private fun extractDocxText(bytes: ByteArray): String {
        val sb = StringBuilder()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml" || entry.name.startsWith("word/header") || entry.name.startsWith("word/footer")) {
                    val xml = zis.readBytes()
                    sb.appendLine(parseXmlParagraphText(xml, paragraphTags = setOf("p", "tr"), textTags = setOf("t")))
                }
                entry = zis.nextEntry
            }
        }
        return sb.toString().trim()
    }

    private fun extractOpenDocumentXmlText(bytes: ByteArray): String {
        val sb = StringBuilder()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "content.xml") {
                    val xml = zis.readBytes()
                    sb.appendLine(parseXmlParagraphText(xml, paragraphTags = setOf("p", "table-row"), textTags = setOf("p", "span", "t")))
                }
                entry = zis.nextEntry
            }
        }
        return sb.toString().trim()
    }

    private fun extractXlsxText(bytes: ByteArray): String {
        val sharedStrings = mutableListOf<String>()
        val sheets = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                when {
                    entry.name == "xl/sharedStrings.xml" -> {
                        sharedStrings.addAll(parseSharedStrings(zis.readBytes()))
                    }
                    entry.name.startsWith("xl/worksheets/sheet") && entry.name.endsWith(".xml") -> {
                        sheets[entry.name] = zis.readBytes()
                    }
                }
                entry = zis.nextEntry
            }
        }
        if (sheets.isEmpty()) return ""
        val sb = StringBuilder()
        sheets.entries.sortedBy { it.key }.forEach { (sheetName, sheetBytes) ->
            sb.appendLine("=== $sheetName ===")
            sb.appendLine(parseWorksheetXml(sheetBytes, sharedStrings))
        }
        return sb.toString().trim()
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var insideSi = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name.substringAfterLast(':')
                    if (name == "si") {
                        insideSi = true
                        current.clear()
                    }
                }
                XmlPullParser.TEXT -> {
                    if (insideSi) current.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> {
                    val name = parser.name.substringAfterLast(':')
                    if (name == "si") {
                        insideSi = false
                        result.add(current.toString())
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseWorksheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): String {
        val sb = StringBuilder()
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        val rowValues = mutableListOf<String>()
        var cellType = ""
        var currentTag = ""
        val cellText = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name.substringAfterLast(':')
                    if (currentTag == "row") {
                        rowValues.clear()
                    } else if (currentTag == "c") {
                        cellType = parser.getAttributeValue(null, "t").orEmpty()
                        cellText.clear()
                    } else if (currentTag == "v" || currentTag == "t") {
                        cellText.clear()
                    }
                }
                XmlPullParser.TEXT -> {
                    if (currentTag == "v" || currentTag == "t") {
                        cellText.append(parser.text.orEmpty())
                    }
                }
                XmlPullParser.END_TAG -> {
                    val endTag = parser.name.substringAfterLast(':')
                    if (endTag == "c") {
                        val raw = cellText.toString().trim()
                        val resolved = if (cellType == "s") {
                            raw.toIntOrNull()?.let { idx -> sharedStrings.getOrNull(idx) } ?: raw
                        } else {
                            raw
                        }
                        if (resolved.isNotBlank()) rowValues.add(resolved)
                    } else if (endTag == "row" && rowValues.isNotEmpty()) {
                        sb.appendLine(rowValues.joinToString(" | "))
                    }
                    currentTag = ""
                }
            }
            event = parser.next()
        }
        return sb.toString()
    }

    private fun parseXmlParagraphText(
        xmlBytes: ByteArray,
        paragraphTags: Set<String>,
        textTags: Set<String>
    ): String {
        val sb = StringBuilder()
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        val line = StringBuilder()
        var currentTag = ""
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name.substringAfterLast(':')
                }
                XmlPullParser.TEXT -> {
                    if (currentTag in textTags) {
                        line.append(parser.text.orEmpty())
                    }
                }
                XmlPullParser.END_TAG -> {
                    val endTag = parser.name.substringAfterLast(':')
                    if (endTag in paragraphTags) {
                        val trimmed = line.toString().trim()
                        if (trimmed.isNotBlank()) sb.appendLine(trimmed)
                        line.clear()
                    }
                    currentTag = ""
                }
            }
            event = parser.next()
        }
        return sb.toString()
    }

    private fun downscaleImageIfNeeded(bytes: ByteArray, mimeType: String): Pair<ByteArray, String> {
        if (bytes.size <= MAX_IMAGE_BYTES) return bytes to mimeType
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            val maxDim = max(opts.outWidth, opts.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > 2048) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                ?: return@runCatching bytes to mimeType
            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, baos)
            bmp.recycle()
            baos.toByteArray() to "image/jpeg"
        }.getOrElse { bytes to mimeType }
    }

    internal fun extractPdfReadableText(bytes: ByteArray): String {
        val rawLatin = String(bytes, Charsets.ISO_8859_1)
        val out = StringBuilder()

        fun collectPdfOperatorsText(content: String) {
            // Literal strings inside parentheses: (text) Tj or [(a) -10 (b)] TJ
            val literalRegex = Regex("""\(([^()\\]*(?:\\.[^()\\]*)*)\)""")
            val sbLine = StringBuilder()
            for (m in literalRegex.findAll(content)) {
                val raw = m.groupValues[1]
                    .replace("\\n", "\n")
                    .replace("\\r", " ")
                    .replace("\\t", " ")
                    .replace("\\(", "(")
                    .replace("\\)", ")")
                    .replace("\\\\", "\\")
                val readable = decodePdfLiteralText(raw).trim()
                if (readable.any { it.isLetterOrDigit() }) {
                    if (sbLine.isNotEmpty()) sbLine.append(' ')
                    sbLine.append(readable)
                }
            }
            if (sbLine.isNotBlank()) {
                out.appendLine(sbLine.toString().trim())
            }
            // UTF-16BE hex strings: <FEFF...>
            val hexRegex = Regex("""<FEFF([0-9A-Fa-f\s]+)>""")
            for (m in hexRegex.findAll(content)) {
                val hex = m.groupValues[1].replace(Regex("""\s+"""), "")
                if (hex.length >= 4 && hex.length % 4 == 0) {
                    val textBytes = ByteArray(hex.length / 2) { i ->
                        hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
                    }
                    val decoded = String(textBytes, Charsets.UTF_16BE).trim()
                    if (decoded.any { it.isLetterOrDigit() }) {
                        out.appendLine(decoded)
                    }
                }
            }
        }

        // Parse stream ... endstream blocks
        var searchIdx = 0
        while (true) {
            val streamStart = rawLatin.indexOf("stream", searchIdx)
            if (streamStart < 0) break
            var dataStart = streamStart + 6
            if (dataStart < rawLatin.length && rawLatin[dataStart] == '\r') dataStart++
            if (dataStart < rawLatin.length && rawLatin[dataStart] == '\n') dataStart++
            val streamEnd = rawLatin.indexOf("endstream", dataStart)
            if (streamEnd <= dataStart) break

            val headerWindow = rawLatin.substring((streamStart - 160).coerceAtLeast(0), streamStart)
            val streamBytes = bytes.copyOfRange(dataStart, streamEnd)
            val textChunk = if (headerWindow.contains("FlateDecode", ignoreCase = true)) {
                inflateBytesSafely(streamBytes)?.let { String(it, Charsets.ISO_8859_1) } ?: ""
            } else {
                rawLatin.substring(dataStart, streamEnd)
            }
            if (textChunk.contains("Tj", ignoreCase = false) ||
                textChunk.contains("TJ", ignoreCase = false) ||
                textChunk.contains("BT")
            ) {
                collectPdfOperatorsText(textChunk)
            }
            searchIdx = streamEnd + 9
        }

        // Also check direct UTF-8 Arabic lines if PDF wasn't compressed in streams
        if (out.isBlank()) {
            val utf8Lines = String(bytes, Charsets.UTF_8)
                .lines()
                .map { it.trim() }
                .filter { line ->
                    line.length >= 4 &&
                        !line.startsWith("%PDF") &&
                        !line.startsWith("xref") &&
                        !line.contains(" obj") &&
                        line.any { ch -> ch in '\u0600'..'\u06FF' }
                }
            utf8Lines.forEach { out.appendLine(it) }
        }

        return out.toString().trim()
    }

    private fun decodePdfLiteralText(raw: String): String {
        val bytes = raw.toByteArray(Charsets.ISO_8859_1)
        return if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        } else {
            decodeTextWithArabicFallback(bytes)
        }
    }

    private fun inflateBytesSafely(compressed: ByteArray): ByteArray? {
        return runCatching {
            val inflater = Inflater()
            try {
                inflater.setInput(compressed)
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var guard = 0
                while (!inflater.finished() && guard < 2000) {
                    val count = inflater.inflate(buf)
                    if (count == 0) {
                        if (inflater.needsInput()) break
                        guard++
                        continue
                    }
                    out.write(buf, 0, count)
                    guard++
                }
                out.toByteArray()
            } finally {
                inflater.end()
            }
        }.getOrNull()
    }

    private fun extractReadableStringsFromBinary(bytes: ByteArray): String {
        val decoded = decodeTextWithArabicFallback(bytes)
        val filtered = StringBuilder()
        var currentRun = StringBuilder()
        for (ch in decoded) {
            val isPrintable = ch == '\n' || ch == '\r' || ch == '\t' ||
                ch in ' '..'~' || ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F'
            if (isPrintable) {
                currentRun.append(ch)
            } else {
                if (currentRun.length >= 6) {
                    filtered.appendLine(currentRun.toString().trim())
                }
                currentRun = StringBuilder()
            }
        }
        if (currentRun.length >= 6) {
            filtered.appendLine(currentRun.toString().trim())
        }
        return filtered.toString().trim()
    }

    private fun readBoundedBytes(stream: InputStream, maxBytes: Long): ByteArray {
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val n = stream.read(buf)
            if (n <= 0) break
            total += n
            if (total > maxBytes) {
                throw IllegalArgumentException("حجم الملف يتجاوز الحد الأقصى المسموح (15 م.ب).")
            }
            baos.write(buf, 0, n)
        }
        return baos.toByteArray()
    }

    internal fun resolveMimeType(displayName: String, contentResolverType: String?): String {
        val cleaned = contentResolverType?.trim()?.lowercase(Locale.ROOT)
        if (!cleaned.isNullOrBlank() && cleaned != "application/octet-stream") {
            return cleaned
        }
        return when (displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
            "pdf" -> "application/pdf"
            "txt", "log", "md" -> "text/plain"
            "csv", "tsv" -> "text/csv"
            "json" -> "application/json"
            "xml" -> "application/xml"
            "html", "htm" -> "text/html"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "heic" -> "image/heic"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "m4a" -> "audio/mp4"
            "mp4" -> "video/mp4"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            else -> cleaned ?: "application/octet-stream"
        }
    }
}
