package com.diplomastudyhub

import com.diplomastudyhub.pdf.DocumentContentParsers
import com.diplomastudyhub.pdf.NotebookCell
import com.diplomastudyhub.pdf.NotebookOutput
import com.diplomastudyhub.pdf.WordBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DocumentParsersRobolectricTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createZipFile(name: String, entries: Map<String, String>): File {
        val file = tempFolder.newFile(name)
        ZipOutputStream(FileOutputStream(file)).use { zos ->
            entries.forEach { (path, content) ->
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return file
    }

    @Test
    fun parseDocxFileExtractsHeadingsFormattedRunsBulletsAndTables() {
        val documentXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p>
                  <w:pPr><w:pStyle w:val="Heading1"/></w:pPr>
                  <w:r><w:t>Unit 1: Operating Systems</w:t></w:r>
                </w:p>
                <w:p>
                  <w:pPr><w:numPr/></w:pPr>
                  <w:r><w:rPr><w:b/></w:rPr><w:t>Process Scheduling</w:t></w:r>
                  <w:r><w:t> manages CPU time.</w:t></w:r>
                </w:p>
                <w:tbl>
                  <w:tr>
                    <w:tc><w:p><w:r><w:t>Algorithm</w:t></w:r></w:p></w:tc>
                    <w:tc><w:p><w:r><w:t>Type</w:t></w:r></w:p></w:tc>
                  </w:tr>
                  <w:tr>
                    <w:tc><w:p><w:r><w:t>Round Robin</w:t></w:r></w:p></w:tc>
                    <w:tc><w:p><w:r><w:t>Preemptive</w:t></w:r></w:p></w:tc>
                  </w:tr>
                </w:tbl>
              </w:body>
            </w:document>
        """.trimIndent()

        val docxFile = createZipFile("os_notes.docx", mapOf("word/document.xml" to documentXml))
        val parsed = DocumentContentParsers.parseDocxFile(docxFile)

        assertEquals(3, parsed.blocks.size)
        val heading = parsed.blocks[0] as WordBlock.Paragraph
        assertEquals(1, heading.headingLevel)
        assertEquals("Unit 1: Operating Systems", heading.plainText)

        val bullet = parsed.blocks[1] as WordBlock.Paragraph
        assertTrue(bullet.isBullet)
        assertTrue(bullet.runs.first().bold)
        assertEquals("Process Scheduling manages CPU time.", bullet.plainText)

        val table = parsed.blocks[2] as WordBlock.Table
        assertEquals(2, table.rows.size)
        assertEquals(listOf("Round Robin", "Preemptive"), table.rows[1])
        assertTrue(parsed.wordCount >= 12)
    }

    @Test
    fun parsePptxFileExtractsOrderedSlidesBulletsAndSpeakerNotes() {
        val presentationXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <p:presentation xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                            xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <p:sldIdLst>
                <p:sldId id="256" r:id="rId1"/>
                <p:sldId id="257" r:id="rId2"/>
              </p:sldIdLst>
            </p:presentation>
        """.trimIndent()
        val presRels = """
            <?xml version="1.0" encoding="UTF-8"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Target="slides/slide1.xml"/>
              <Relationship Id="rId2" Target="slides/slide2.xml"/>
            </Relationships>
        """.trimIndent()
        val slide1Xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                   xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
              <p:cSld><p:spTree>
                <p:sp>
                  <p:nvSpPr><p:nvPr><p:ph type="title"/></p:nvPr></p:nvSpPr>
                  <p:txBody><a:p><a:r><a:t>DBMS Normalization</a:t></a:r></a:p></p:txBody>
                </p:sp>
                <p:sp>
                  <p:txBody>
                    <a:p><a:pPr lvl="0"/><a:r><a:t>1NF removes repeating groups</a:t></a:r></a:p>
                    <a:p><a:pPr lvl="1"/><a:r><a:t>Atomic column values</a:t></a:r></a:p>
                  </p:txBody>
                </p:sp>
              </p:spTree></p:cSld>
            </p:sld>
        """.trimIndent()
        val slide1Rels = """
            <?xml version="1.0" encoding="UTF-8"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rIdNotes" Target="../notesSlides/notesSlide1.xml"/>
            </Relationships>
        """.trimIndent()
        val notes1Xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <p:notes xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                     xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
              <a:p><a:r><a:t>Explain 1NF with a student table example.</a:t></a:r></a:p>
            </p:notes>
        """.trimIndent()
        val slide2Xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
                   xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
              <p:cSld><p:spTree>
                <p:sp>
                  <p:nvSpPr><p:nvPr><p:ph type="title"/></p:nvPr></p:nvSpPr>
                  <p:txBody><a:p><a:r><a:t>Summary</a:t></a:r></a:p></p:txBody>
                </p:sp>
              </p:spTree></p:cSld>
            </p:sld>
        """.trimIndent()

        val pptxFile = createZipFile(
            "dbms_deck.pptx",
            mapOf(
                "ppt/presentation.xml" to presentationXml,
                "ppt/_rels/presentation.xml.rels" to presRels,
                "ppt/slides/slide1.xml" to slide1Xml,
                "ppt/slides/_rels/slide1.xml.rels" to slide1Rels,
                "ppt/notesSlides/notesSlide1.xml" to notes1Xml,
                "ppt/slides/slide2.xml" to slide2Xml,
            ),
        )

        val parsed = DocumentContentParsers.parsePptxFile(pptxFile)
        assertEquals(2, parsed.slides.size)
        assertEquals("DBMS Normalization", parsed.slides[0].title)
        assertEquals(2, parsed.slides[0].bullets.size)
        assertEquals(1, parsed.slides[0].bullets[1].level)
        assertEquals("Explain 1NF with a student table example.", parsed.slides[0].speakerNotes)
        assertEquals("Summary", parsed.slides[1].title)
    }

    @Test
    fun parseNotebookFileExtractsMarkdownCodeAndOutputs() {
        val ipynbJson = """
            {
              "nbformat": 4,
              "nbformat_minor": 5,
              "metadata": {
                "kernelspec": {"display_name": "Python 3", "language": "python"}
              },
              "cells": [
                {
                  "cell_type": "markdown",
                  "source": ["# Lab 2: Sorting\n", "QuickSort demo"]
                },
                {
                  "cell_type": "code",
                  "execution_count": 1,
                  "source": ["print(sorted([3, 1, 2]))"],
                  "outputs": [
                    {"output_type": "stream", "name": "stdout", "text": ["[1, 2, 3]\n"]}
                  ]
                }
              ]
            }
        """.trimIndent()

        val nbFile = tempFolder.newFile("sorting_lab.ipynb").apply { writeText(ipynbJson) }
        val parsed = DocumentContentParsers.parseNotebookFile(nbFile)

        assertEquals("python", parsed.language)
        assertEquals("Python 3", parsed.kernelName)
        assertEquals(2, parsed.cells.size)

        val mdCell = parsed.cells[0] as NotebookCell.Markdown
        assertTrue(mdCell.source.contains("Lab 2: Sorting"))

        val codeCell = parsed.cells[1] as NotebookCell.Code
        assertEquals(1, codeCell.executionCount)
        assertEquals(1, codeCell.outputs.size)
        val streamOut = codeCell.outputs[0] as NotebookOutput.Text
        assertEquals("[1, 2, 3]", streamOut.content)
    }
}
