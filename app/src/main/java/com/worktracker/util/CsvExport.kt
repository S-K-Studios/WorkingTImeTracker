package com.worktracker.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.worktracker.data.DayRecord
import com.worktracker.data.RecordType
import com.worktracker.domain.SummaryEngine
import com.worktracker.pay.PaySettings
import com.worktracker.pay.TaxYearConfig
import com.worktracker.pay.WeeklySchedule
import java.io.File

object CsvExport {

    /** Writes all recorded days (worked / annual leave / sick) with pay to a shareable CSV. */
    fun writeCsv(
        context: Context,
        records: List<DayRecord>,
        schedule: WeeklySchedule,
        settings: PaySettings,
        config: TaxYearConfig
    ): Uri {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "worktracker_export.csv")

        val sb = StringBuilder()
        sb.append("Date,Type,Expected hours,Hours,Rate,Day pay,Note\n")
        for (r in records.sortedBy { it.epochDay }) {
            val expected = schedule.expectedFor(Dates.mondayIndex(r.epochDay))
            val rate = SummaryEngine.rateFor(r, settings)
            val dayPay = when (r.recordType) {
                RecordType.WORKED, RecordType.ANNUAL_LEAVE, RecordType.BANK_HOLIDAY, RecordType.INDUCTION -> r.hours * rate
                RecordType.SICK -> 0.0 // SSP is computed weekly, not per day
            }
            sb.append(Format.iso(r.epochDay)).append(',')
                .append(label(r.recordType)).append(',')
                .append("%.2f".format(expected)).append(',')
                .append("%.2f".format(r.hours)).append(',')
                .append("%.2f".format(rate)).append(',')
                .append("%.2f".format(dayPay)).append(',')
                .append(csvEscape(r.note)).append('\n')
        }
        file.writeText(sb.toString())
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun shareIntent(uri: Uri): Intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private fun label(t: RecordType) = when (t) {
        RecordType.WORKED -> "Worked"
        RecordType.ANNUAL_LEAVE -> "Annual leave"
        RecordType.SICK -> "Sick"
        RecordType.BANK_HOLIDAY -> "Bank holiday"
        RecordType.INDUCTION -> "Induction"
    }

    private fun csvEscape(s: String): String =
        if (s.contains(',') || s.contains('"') || s.contains('\n'))
            "\"" + s.replace("\"", "\"\"") + "\""
        else s
}
