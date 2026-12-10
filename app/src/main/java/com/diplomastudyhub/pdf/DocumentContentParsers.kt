package com.diplomastudyhub.pdf

import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile

// ==================== WORD (.docx) MODELS ====================

data class WordTextRun(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
)

sealed interface WordBlock {
    data class Paragraph(
        val runs: List<WordTextRun>,
        val headingLevel: Int = 0, // 0 = normal, 1..6 = Heading1..Heading6
        val isBullet: Boolean = false,
    ) : WordBlock {
        val plainText: String get() = runs.joinToString("") { it.text }
    }

    data class Table(
        val rows: List<List<String>>,
    ) : WordBlock

    data class EmbeddedImage(
        val name: String,
        val bytes: ByteArray,
    ) : WordBlock
}

data class ParsedWordDocument(
    val blocks: List<WordBlock>,
    val wordCount: Int,
)

// ==================== POWERPOINT (.pptx) MODELS ====================

data class SlideBullet(
    val text: String,
    val level: Int = 0,
    val isTitle: Boolean = false,
)

data class ParsedSlide(
    val slideNumber: Int,
    val title: String,
    val bullets: List<SlideBullet>,
    val tables: List<List<List<String>>>,
    val images: List<ByteArray>,
    val speakerNotes: String,
)

data class ParsedPresentation(
    val slides: List<ParsedSlide>,
)

// ==================== JUPYTER NOTEBOOK (.ipynb) MODELS ====================

sealed interface NotebookOutput {
    data class Text(
        val content: String,
        val isStderr: Boolean = false,
    ) : NotebookOutput

    data class ErrorTrace(
        val ename: String,
        val evalue: String,
        val traceback: String,
    ) : NotebookOutput

    data class ImageBase64(
        val mimeType: String,
        val base64Data: String,
    ) : NotebookOutput
}

sealed interface NotebookCell {
    val index: Int

    data class Markdown(
        override val index: Int,
        val source: String,
    ) : NotebookCell

    data class Code(
        override val index: Int,
        val executionCount: Int?,
        val source: String,
        val outputs: List<NotebookOutput>,
    ) : NotebookCell
}

data class ParsedNotebook(
    val language: String,
    val kernelName: String,
    val cells: List<NotebookCell>,
)

// ==================== PARSERS ====================

object DocumentContentParsers {

    private val ANSI_ESCAPE_REGEX = Regex("\u001B\\[[0-9;]*[A-Za-z]")
    private const val MAX_IMAGE_BYTES = 4 * 1024 * 1024 // 4 MB cap per embedded image

    private fun newXmlParser(stream: InputStream): XmlPullParser {
        val factory = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
        }
        return factory.newPullParser().apply {
            setInput(stream, "UTF-8")
        }
    }

    private fun localName(tagName: String?): String =
        tagName?.substringAfter(':')?.lowercase().orEmpty()

    private fun parseRelationships(zip: ZipFile, relsEntryPath: String): Map<String, String> {
        val entry = zip.getEntry(relsEntryPath) ?: return emptyMap()
        val result = mutableMapOf<String, String>()
        zip.getInputStream(entry).use { stream ->
            val parser = newXmlParser(stream)
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && localName(parser.name) == "relationship") {
                    val id = parser.getAttributeValue(null, "Id").orEmpty()
                    val target = parser.getAttributeValue(null, "Target").orEmpty()
                    if (id.isNotBlank() && target.isNotBlank()) {
                        result[id] = target
                    }
                }
                event = parser.next()
            }
        }
        return result
    }

    private fun resolveZipRelativePath(baseDir: String, target: String): String {
        val cleanTarget = target.trimStart('/')
        if (cleanTarget.startsWith("word/") || cleanTarget.startsWith("ppt/")) return cleanTarget
        val combined = if (baseDir.isBlank()) cleanTarget else "$baseDir/$cleanTarget"
        val segments = mutableListOf<String>()
        combined.split('/').forEach { part ->
            when (part) {
                "", "." -> Unit
                ".." -> if (segments.isNotEmpty()) segments.removeAt(segments.lastIndex)
                else -> segments.add(part)
            }
        }
        return segments.joinToString("/")
    }

    // ---------- WORD (.docx) ----------

    fun parseDocxFile(file: File): ParsedWordDocument {
        ZipFile(file).use { zip ->
            val docEntry = zip.getEntry("word/document.xml")
                ?: throw IllegalArgumentException("Missing word/document.xml inside Word file.")
            val rels = parseRelationships(zip, "word/_rels/document.xml.rels")
            val blocks = mutableListOf<WordBlock>()

            zip.getInputStream(docEntry).use { stream ->
                val parser = newXmlParser(stream)
                var event = parser.eventType

                var inBody = false
                var inTable = false
                var currentTableRows = mutableListOf<List<String>>()
                var currentRowCells = mutableListOf<String>()
                var currentCellText = StringBuilder()
                var inTableCell = false

                var inParagraph = false
                var currentRuns = mutableListOf<WordTextRun>()
                var currentHeading = 0
                var currentBullet = false

                var inRun = false
                var runBold = false
                var runItalic = false
                var runUnderline = false
                var runText = StringBuilder()

                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_TAG -> {
                            val tag = localName(parser.name)
                            when (tag) {
                                "body" -> inBody = true
                                "tbl" -> if (inBody) {
                                    inTable = true
                                    currentTableRows = mutableListOf()
                                }
                                "tr" -> if (inTable) {
                                    currentRowCells = mutableListOf()
                                }
                                "tc" -> if (inTable) {
                                    inTableCell = true
                                    currentCellText = StringBuilder()
                                }
                                "p" -> if (inBody && !inTable) {
                                    inParagraph = true
                                    currentRuns = mutableListOf()
                                    currentHeading = 0
                                    currentBullet = false
                                }
                                "pstyle" -> if (inParagraph) {
                                    val styleVal = attrIgnoreNs(parser, "val").lowercase()
                                    currentHeading = when {
                                        styleVal == "title" || styleVal.startsWith("heading1") || styleVal == "1" -> 1
                                        styleVal == "subtitle" || styleVal.startsWith("heading2") || styleVal == "2" -> 2
                                        styleVal.startsWith("heading3") || styleVal == "3" -> 3
                                        styleVal.startsWith("heading") -> 4
                                        else -> currentHeading
                                    }
                                    if (styleVal.contains("list")) currentBullet = true
                                }
                                "numpr" -> if (inParagraph) {
                                    currentBullet = true
                                }
                                "r" -> if (inParagraph || inTableCell) {
                                    inRun = true
                                    runBold = false
                                    runItalic = false
                                    runUnderline = false
                                    runText = StringBuilder()
                                }
                                "b" -> if (inRun) {
                                    val v = attrIgnoreNs(parser, "val").lowercase()
                                    runBold = v != "0" && v != "false"
                                }
                                "i" -> if (inRun) {
                                    val v = attrIgnoreNs(parser, "val").lowercase()
                                    runItalic = v != "0" && v != "false"
                                }
                                "u" -> if (inRun) {
                                    val v = attrIgnoreNs(parser, "val").lowercase()
                                    runUnderline = v != "none" && v != "0" && v != "false"
                                }
                                "t" -> if (inRun) {
                                    val text = parser.nextText()
                                    if (inTableCell) {
                                        currentCellText.append(text)
                                    } else {
                                        runText.append(text)
                                    }
                                }
                                "tab" -> if (inRun) {
                                    if (inTableCell) currentCellText.append("  ") else runText.append("    ")
                                }
                                "br" -> if (inRun) {
                                    if (inTableCell) currentCellText.append("\n") else runText.append("\n")
                                }
                                "blip" -> if (inBody && !inTable) {
                                    val embedId = attrIgnoreNs(parser, "embed")
                                    val target = rels[embedId]
                                    if (!target.isNullOrBlank()) {
                                        val mediaPath = resolveZipRelativePath("word", target)
                                        zip.getEntry(mediaPath)?.let { mediaEntry ->
                                            if (mediaEntry.size in 1..MAX_IMAGE_BYTES) {
                                                val bytes = zip.getInputStream(mediaEntry).use { it.readBytes() }
                                                blocks.add(
                                                    WordBlock.EmbeddedImage(
                                                        name = mediaPath.substringAfterLast('/'),
                                                        bytes = bytes,
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        XmlPullParser.END_TAG -> {
                            val tag = localName(parser.name)
                            when (tag) {
                                "r" -> if (inRun) {
                                    val txt = runText.toString()
                                    if (inParagraph && txt.isNotEmpty()) {
                                        currentRuns.add(
                                            WordTextRun(
                                                text = txt,
                                                bold = runBold,
                                                italic = runItalic,
                                                underline = runUnderline,
                                            )
                                        )
                                    }
                                    inRun = false
                                }
                                "p" -> {
                                    if (inTableCell) {
                                        if (currentCellText.isNotEmpty() && !currentCellText.endsWith("\n")) {
                                            currentCellText.append("\n")
                                        }
                                    } else if (inParagraph) {
                                        val merged = currentRuns.joinToString("") { it.text }.trim()
                                        if (merged.isNotEmpty()) {
                                            blocks.add(
                                                WordBlock.Paragraph(
                                                    runs = currentRuns.toList(),
                                                    headingLevel = currentHeading,
                                                    isBullet = currentBullet,
                                                )
                                            )
                                        }
                                        inParagraph = false
                                    }
                                }
                                "tc" -> if (inTableCell) {
                                    currentRowCells.add(currentCellText.toString().trim())
                                    inTableCell = false
                                }
                                "tr" -> if (inTable) {
                                    if (currentRowCells.any { it.isNotBlank() }) {
                                        currentTableRows.add(currentRowCells.toList())
                                    }
                                }
                                "tbl" -> if (inTable) {
                                    if (currentTableRows.isNotEmpty()) {
                                        blocks.add(WordBlock.Table(currentTableRows.toList()))
                                    }
                                    inTable = false
                                }
                                "body" -> inBody = false
                            }
                        }
                    }
                    event = parser.next()
                }
            }

            val wordCount = blocks.sumOf { block ->
                when (block) {
                    is WordBlock.Paragraph -> block.plainText.split(Regex("\\s+")).count { it.isNotBlank() }
                    is WordBlock.Table -> block.rows.flatten().sumOf { cell ->
                        cell.split(Regex("\\s+")).count { it.isNotBlank() }
                    }
                    is WordBlock.EmbeddedImage -> 0
                }
            }
            return ParsedWordDocument(blocks = blocks, wordCount = wordCount)
        }
    }

    // ---------- POWERPOINT (.pptx) ----------

    fun parsePptxFile(file: File): ParsedPresentation {
        ZipFile(file).use { zip ->
            val slidePaths = resolveOrderedSlidePaths(zip)
            if (slidePaths.isEmpty()) {
                throw IllegalArgumentException("No presentation slides found inside PowerPoint file.")
            }

            val slides = slidePaths.mapIndexed { idx, slidePath ->
                val slideEntry = zip.getEntry(slidePath)
                if (slideEntry == null) {
                    ParsedSlide(
                        slideNumber = idx + 1,
                        title = "Slide ${idx + 1}",
                        bullets = emptyList(),
                        tables = emptyList(),
                        images = emptyList(),
                        speakerNotes = "",
                    )
                } else {
                    val slideFileName = slidePath.substringAfterLast('/')
                    val relsPath = "ppt/slides/_rels/$slideFileName.rels"
                    val slideRels = parseRelationships(zip, relsPath)

                    val parsedContent = zip.getInputStream(slideEntry).use { parseSlideXml(it) }
                    val images = mutableListOf<ByteArray>()
                    var notesText = ""

                    slideRels.values.forEach { target ->
                        val resolved = resolveZipRelativePath("ppt/slides", target)
                        when {
                            resolved.startsWith("ppt/media/") -> {
                                val lower = resolved.lowercase()
                                if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp")) {
                                    zip.getEntry(resolved)?.let { imgEntry ->
                                        if (imgEntry.size in 1..MAX_IMAGE_BYTES) {
                                            images.add(zip.getInputStream(imgEntry).use { it.readBytes() })
                                        }
                                    }
                                }
                            }
                            resolved.startsWith("ppt/notesSlides/") && resolved.endsWith(".xml") -> {
                                zip.getEntry(resolved)?.let { noteEntry ->
                                    notesText = zip.getInputStream(noteEntry).use { extractPlainXmlText(it) }
                                }
                            }
                        }
                    }

                    val titleBullet = parsedContent.bullets.firstOrNull { it.isTitle }
                    val resolvedTitle = titleBullet?.text?.ifBlank { null }
                        ?: parsedContent.bullets.firstOrNull()?.text?.take(90)
                        ?: "Slide ${idx + 1}"
                    val bodyBullets = if (titleBullet != null) {
                        parsedContent.bullets.filterNot { it === titleBullet }
                    } else if (parsedContent.bullets.size > 1) {
                        parsedContent.bullets.drop(1)
                    } else {
                        parsedContent.bullets
                    }

                    ParsedSlide(
                        slideNumber = idx + 1,
                        title = resolvedTitle,
                        bullets = bodyBullets,
                        tables = parsedContent.tables,
                        images = images,
                        speakerNotes = notesText.trim(),
                    )
                }
            }
            return ParsedPresentation(slides = slides)
        }
    }

    private fun resolveOrderedSlidePaths(zip: ZipFile): List<String> {
        val presRels = parseRelationships(zip, "ppt/_rels/presentation.xml.rels")
        val presEntry = zip.getEntry("ppt/presentation.xml")
        if (presEntry != null && presRels.isNotEmpty()) {
            val ordered = mutableListOf<String>()
            zip.getInputStream(presEntry).use { stream ->
                val parser = newXmlParser(stream)
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && localName(parser.name) == "sldid") {
                        val rId = attrIgnoreNs(parser, "id")
                        val target = presRels[rId]
                        if (!target.isNullOrBlank()) {
                            ordered.add(resolveZipRelativePath("ppt", target))
                        }
                    }
                    event = parser.next()
                }
            }
            if (ordered.isNotEmpty()) return ordered
        }

        // Numeric fallback: ppt/slides/slide1.xml, slide2.xml, ...
        val slideRegex = Regex("^ppt/slides/slide(\\d+)\\.xml$", RegexOption.IGNORE_CASE)
        return zip.entries().asSequence()
            .map { it.name }
            .mapNotNull { name ->
                val m = slideRegex.matchEntire(name) ?: return@mapNotNull null
                (m.groupValues[1].toIntOrNull() ?: Int.MAX_VALUE) to name
            }
            .sortedBy { it.first }
            .map { it.second }
            .toList()
    }

    private data class SlideXmlContent(
        val bullets: List<SlideBullet>,
        val tables: List<List<List<String>>>,
    )

    private fun parseSlideXml(stream: InputStream): SlideXmlContent {
        val bullets = mutableListOf<SlideBullet>()
        val tables = mutableListOf<List<List<String>>>()
        val parser = newXmlParser(stream)
        var event = parser.eventType

        var inShape = false
        var shapeIsTitle = false
        var inTable = false
        var currentTableRows = mutableListOf<List<String>>()
        var currentRowCells = mutableListOf<String>()
        var inCell = false
        var currentCellText = StringBuilder()

        var inParagraph = false
        var paragraphLevel = 0
        var paragraphText = StringBuilder()

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (localName(parser.name)) {
                        "sp" -> {
                            inShape = true
                            shapeIsTitle = false
                        }
                        "ph" -> if (inShape) {
                            val type = attrIgnoreNs(parser, "type").lowercase()
                            if (type == "title" || type == "ctrtitle" || type == "subtitle") {
                                shapeIsTitle = true
                            }
                        }
                        "tbl" -> {
                            inTable = true
                            currentTableRows = mutableListOf()
                        }
                        "tr" -> if (inTable) {
                            currentRowCells = mutableListOf()
                        }
                        "tc" -> if (inTable) {
                            inCell = true
                            currentCellText = StringBuilder()
                        }
                        "p" -> if (inShape && !inTable) {
                            inParagraph = true
                            paragraphLevel = 0
                            paragraphText = StringBuilder()
                        }
                        "ppr" -> if (inParagraph) {
                            paragraphLevel = attrIgnoreNs(parser, "lvl").toIntOrNull() ?: 0
                        }
                        "t" -> {
                            val txt = parser.nextText()
                            when {
                                inCell -> currentCellText.append(txt)
                                inParagraph -> paragraphText.append(txt)
                            }
                        }
                        "br" -> {
                            when {
                                inCell -> currentCellText.append("\n")
                                inParagraph -> paragraphText.append("\n")
                            }
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    when (localName(parser.name)) {
                        "p" -> {
                            if (inCell && currentCellText.isNotEmpty()) {
                                currentCellText.append("\n")
                            } else if (inParagraph) {
                                val text = paragraphText.toString().trim()
                                if (text.isNotEmpty()) {
                                    bullets.add(
                                        SlideBullet(
                                            text = text,
                                            level = paragraphLevel.coerceIn(0, 4),
                                            isTitle = shapeIsTitle,
                                        )
                                    )
                                }
                                inParagraph = false
                            }
                        }
                        "sp" -> {
                            inShape = false
                            shapeIsTitle = false
                        }
                        "tc" -> if (inCell) {
                            currentRowCells.add(currentCellText.toString().trim())
                            inCell = false
                        }
                        "tr" -> if (inTable) {
                            if (currentRowCells.any { it.isNotBlank() }) {
                                currentTableRows.add(currentRowCells.toList())
                            }
                        }
                        "tbl" -> if (inTable) {
                            if (currentTableRows.isNotEmpty()) {
                                tables.add(currentTableRows.toList())
                            }
                            inTable = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return SlideXmlContent(bullets = bullets, tables = tables)
    }

    private fun extractPlainXmlText(stream: InputStream): String {
        val sb = StringBuilder()
        val parser = newXmlParser(stream)
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && localName(parser.name) == "t") {
                sb.append(parser.nextText())
            } else if (event == XmlPullParser.END_TAG && localName(parser.name) == "p") {
                if (sb.isNotEmpty() && !sb.endsWith("\n")) sb.append("\n")
            }
            event = parser.next()
        }
        return sb.toString().trim()
    }

    // ---------- JUPYTER NOTEBOOK (.ipynb) ----------

    fun parseNotebookFile(file: File): ParsedNotebook {
        val raw = file.readText(Charsets.UTF_8).trimStart('\uFEFF')
        return parseNotebookJson(raw)
    }

    fun parseNotebookJson(rawJson: String): ParsedNotebook {
        val root = JSONObject(rawJson)
        val metadata = root.optJSONObject("metadata")
        val kernelSpec = metadata?.optJSONObject("kernelspec")
        val langInfo = metadata?.optJSONObject("language_info")
        val kernelName = kernelSpec?.optString("display_name", "").orEmpty().ifBlank { "Jupyter Notebook" }
        val language = langInfo?.optString("name", "").orEmpty()
            .ifBlank { kernelSpec?.optString("language", "").orEmpty() }
            .ifBlank { "python" }

        val cellsArray = root.optJSONArray("cells") ?: JSONArray()
        val cells = mutableListOf<NotebookCell>()

        for (i in 0 until cellsArray.length()) {
            val cellObj = cellsArray.optJSONObject(i) ?: continue
            val cellType = cellObj.optString("cell_type", "code").lowercase()
            val source = joinJsonStringOrArray(cellObj.opt("source"))

            when (cellType) {
                "markdown", "raw" -> {
                    cells.add(NotebookCell.Markdown(index = i + 1, source = source.trimEnd()))
                }
                "code" -> {
                    val execCount = if (cellObj.isNull("execution_count")) {
                        null
                    } else {
                        cellObj.optInt("execution_count").takeIf { it >= 0 }
                    }
                    val outputs = parseCellOutputs(cellObj.optJSONArray("outputs"))
                    cells.add(
                        NotebookCell.Code(
                            index = i + 1,
                            executionCount = execCount,
                            source = source.trimEnd(),
                            outputs = outputs,
                        )
                    )
                }
            }
        }
        return ParsedNotebook(language = language, kernelName = kernelName, cells = cells)
    }

    private fun parseCellOutputs(outputsArray: JSONArray?): List<NotebookOutput> {
        if (outputsArray == null) return emptyList()
        val outputs = mutableListOf<NotebookOutput>()
        for (i in 0 until outputsArray.length()) {
            val out = outputsArray.optJSONObject(i) ?: continue
            when (out.optString("output_type", "").lowercase()) {
                "stream" -> {
                    val txt = stripAnsi(joinJsonStringOrArray(out.opt("text")))
                    if (txt.isNotBlank()) {
                        val isStderr = out.optString("name", "").equals("stderr", ignoreCase = true)
                        outputs.add(NotebookOutput.Text(content = txt.trimEnd(), isStderr = isStderr))
                    }
                }
                "execute_result", "display_data" -> {
                    val data = out.optJSONObject("data") ?: continue
                    val png = joinJsonStringOrArray(data.opt("image/png")).replace(Regex("\\s+"), "")
                    val jpeg = joinJsonStringOrArray(data.opt("image/jpeg")).replace(Regex("\\s+"), "")
                    when {
                        png.isNotBlank() -> outputs.add(NotebookOutput.ImageBase64("image/png", png))
                        jpeg.isNotBlank() -> outputs.add(NotebookOutput.ImageBase64("image/jpeg", jpeg))
                    }
                    val plain = stripAnsi(joinJsonStringOrArray(data.opt("text/plain")))
                    if (plain.isNotBlank() && (png.isBlank() && jpeg.isBlank() || !plain.startsWith("<Figure"))) {
                        outputs.add(NotebookOutput.Text(content = plain.trimEnd()))
                    }
                }
                "error" -> {
                    val ename = out.optString("ename", "Error")
                    val evalue = stripAnsi(out.optString("evalue", ""))
                    val trace = stripAnsi(joinJsonStringOrArray(out.opt("traceback"), separator = "\n"))
                    outputs.add(NotebookOutput.ErrorTrace(ename = ename, evalue = evalue, traceback = trace.trimEnd()))
                }
            }
        }
        return outputs
    }

    private fun joinJsonStringOrArray(value: Any?, separator: String = ""): String = when (value) {
        is String -> value
        is JSONArray -> buildString {
            for (i in 0 until value.length()) {
                if (i > 0 && separator.isNotEmpty()) append(separator)
                append(value.optString(i, ""))
            }
        }
        else -> ""
    }

    private fun stripAnsi(raw: String): String = raw.replace(ANSI_ESCAPE_REGEX, "")

    private fun attrIgnoreNs(parser: XmlPullParser, targetLocalName: String): String {
        for (i in 0 until parser.attributeCount) {
            if (localName(parser.getAttributeName(i)) == targetLocalName.lowercase()) {
                return parser.getAttributeValue(i).orEmpty()
            }
        }
        return ""
    }
}
