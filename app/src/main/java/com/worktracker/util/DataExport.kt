package com.worktracker.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.worktracker.data.DayRecord
import com.worktracker.data.Job
import com.worktracker.data.RecordType
import com.worktracker.domain.SummaryEngine
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Exports all jobs' recorded days as a table, to CSV or a minimal .xlsx (Excel) file.
 * The .xlsx is written by hand (OOXML zipped) so there is no external dependency.
 */
object DataExport {

    private val HEADER = listOf("Job", "Date", "Type", "Expected hours", "Hours", "Break (min)", "Rate", "Day pay", "Note")
    private val NUMERIC = setOf(3, 4, 5, 6, 7) // column indices that hold numbers

    /** header row + one row per record, across all jobs. */
    fun buildRows(jobs: List<Job>, records: List<DayRecord>): List<List<String>> {
        val byId = jobs.associateBy { it.id }
        val body = records.sortedWith(compareBy({ it.jobId }, { it.epochDay })).mapNotNull { r ->
            val job = byId[r.jobId] ?: return@mapNotNull null
            val settings = job.paySettings()
            val expected = job.schedule().expectedFor(Dates.mondayIndex(r.epochDay))
            val rate = SummaryEngine.rateFor(r, settings)
            val dayPay = when (r.recordType) {
                RecordType.WORKED -> r.paidHours * rate
                RecordType.ANNUAL_LEAVE, RecordType.BANK_HOLIDAY, RecordType.INDUCTION -> r.hours * rate
                RecordType.SICK -> 0.0
            }
            listOf(
                job.name, Format.iso(r.epochDay), label(r.recordType),
                "%.2f".format(expected), "%.2f".format(r.hours), r.breakMinutes.toString(),
                "%.2f".format(rate), "%.2f".format(dayPay), r.note
            )
        }
        return listOf(HEADER) + body
    }

    fun writeCsv(context: Context, rows: List<List<String>>): Uri {
        val sb = StringBuilder()
        rows.forEach { row -> sb.append(row.joinToString(",") { csvEscape(it) }).append('\n') }
        return write(context, "worktracker_export.csv", sb.toString().toByteArray())
    }

    fun writeXlsx(context: Context, rows: List<List<String>>): Uri {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "worktracker_export.xlsx")
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            fun entry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name)); zip.write(content.toByteArray()); zip.closeEntry()
            }
            entry("[Content_Types].xml", CONTENT_TYPES)
            entry("_rels/.rels", RELS)
            entry("xl/workbook.xml", WORKBOOK)
            entry("xl/_rels/workbook.xml.rels", WORKBOOK_RELS)
            entry("xl/worksheets/sheet1.xml", sheetXml(rows))
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun shareIntent(uri: Uri, mime: String): Intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private fun write(context: Context, name: String, bytes: ByteArray): Uri {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, name); file.writeBytes(bytes)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun sheetXml(rows: List<List<String>>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { r, row ->
            sb.append("""<row r="${r + 1}">""")
            row.forEachIndexed { c, value ->
                val ref = "${colLetter(c)}${r + 1}"
                val asNumber = r > 0 && c in NUMERIC && value.toDoubleOrNull() != null
                if (asNumber) sb.append("""<c r="$ref"><v>$value</v></c>""")
                else sb.append("""<c r="$ref" t="inlineStr"><is><t xml:space="preserve">${xml(value)}</t></is></c>""")
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun colLetter(index: Int): String {
        var i = index; val sb = StringBuilder()
        do { sb.insert(0, ('A' + i % 26)); i = i / 26 - 1 } while (i >= 0)
        return sb.toString()
    }

    private fun xml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    private fun csvEscape(s: String) =
        if (s.contains(',') || s.contains('"') || s.contains('\n')) "\"" + s.replace("\"", "\"\"") + "\"" else s

    private fun label(t: RecordType) = when (t) {
        RecordType.WORKED -> "Worked"; RecordType.ANNUAL_LEAVE -> "Annual leave"; RecordType.SICK -> "Sick"
        RecordType.BANK_HOLIDAY -> "Bank holiday"; RecordType.INDUCTION -> "Induction"
    }

    private const val CONTENT_TYPES =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>"""
    private const val RELS =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""
    private const val WORKBOOK =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="WorkTimeTracker" sheetId="1" r:id="rId1"/></sheets></workbook>"""
    private const val WORKBOOK_RELS =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>"""
}
