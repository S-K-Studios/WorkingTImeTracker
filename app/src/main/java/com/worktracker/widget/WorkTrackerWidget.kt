package com.worktracker.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.color.ColorProvider
import com.worktracker.MainActivity
import com.worktracker.data.DayRecord
import com.worktracker.data.RecordType
import com.worktracker.data.Repository
import com.worktracker.domain.DayStatus
import com.worktracker.domain.SummaryEngine
import com.worktracker.util.Dates
import com.worktracker.util.Format

// Same slate / teal-emerald palette as the app theme (ui/theme/Color.kt), light and dark.
private val WidgetBackground = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF16222A))
private val WidgetAccent = ColorProvider(day = Color(0xFF0B7A63), night = Color(0xFF3DD6A5))
private val WidgetOnAccent = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF06231B))
private val WidgetLabel = ColorProvider(day = Color(0xFF4A5B67), night = Color(0xFFA9B8C1))
private val WidgetText = ColorProvider(day = Color(0xFF0F1B24), night = Color(0xFFEAF1F4))

private val jobIdKey = ActionParameters.Key<Long>("jobId")
private val epochDayKey = ActionParameters.Key<Long>("epochDay")
// Passed as text: a Float would turn 7.3 into 7.300000190734863 when stored as the day's hours.
private val hoursKey = ActionParameters.Key<String>("hours")

class WorkTrackerWidget : GlanceAppWidget() {

    private data class WidgetData(
        val workedHours: Double,
        val figure: com.worktracker.domain.WidgetPrivacy.Figure?,
        val jobName: String?,
        val canConfirmToday: Boolean,
        val expectedHours: Double
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = Repository.get(context)
        val today = Dates.today()
        val week = Dates.weekOf(today)
        val job = repo.currentJob()
        val configSet = repo.settings.taxConfigSet.value
        val config = configSet.forEpochDay(week.startEpochDay)

        val data = if (job != null) {
            val records = repo.allRecordsOnce().filter { it.jobId == job.id }
            val byDay = records.associateBy { it.epochDay }
            val rota = job.rota()
            val settings = job.paySettings()
            val summary = SummaryEngine.weekSummary(week, records, rota, settings, config, configSet)
            val cells = SummaryEngine.buildCells(week.days(), byDay, rota, settings.workStartEpochDay)
            val todayCell = cells.firstOrNull { it.epochDay == today }
            val pending = todayCell?.status == DayStatus.WORKED_PENDING && todayCell.expectedHours > 0.0
            WidgetData(
                summary.workedHours,
                com.worktracker.domain.WidgetPrivacy.figure(repo.settings.appLockEnabled.value, settings.showTakeHome, summary.gross, summary.takeHome),
                job.name, pending, todayCell?.expectedHours ?: 0.0
            )
        } else WidgetData(0.0, null, null, false, 0.0)

        provideContent {
            WidgetContent(
                jobName = data.jobName,
                workedHours = data.workedHours,
                figure = data.figure,
                canConfirmToday = data.canConfirmToday,
                jobId = job?.id ?: 0L,
                today = today,
                expectedHours = data.expectedHours
            )
        }
    }

    companion object {
        suspend fun refresh(context: Context) = WorkTrackerWidget().updateAll(context)
    }
}

@Composable
private fun WidgetContent(
    jobName: String?,
    workedHours: Double,
    figure: com.worktracker.domain.WidgetPrivacy.Figure?,
    canConfirmToday: Boolean,
    jobId: Long,
    today: Long,
    expectedHours: Double
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetBackground)
            .cornerRadius(24.dp)
            .padding(16.dp)
            .clickable(actionStartActivity<MainActivity>())
    ) {
        Text(
            text = jobName?.let { "This week · $it" } ?: "This week",
            style = TextStyle(color = WidgetLabel, fontSize = 12.sp),
            maxLines = 1
        )
        Spacer(modifier = GlanceModifier.height(6.dp))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(text = Format.hours(workedHours), style = FigureStyle)
                Text(text = "Worked", style = TextStyle(color = WidgetLabel, fontSize = 12.sp))
            }
            Column {
                if (figure != null) {
                    Text(text = Format.money(figure.amount), style = FigureStyle)
                    Text(text = figure.label, style = TextStyle(color = WidgetLabel, fontSize = 12.sp))
                } else {
                    Text(text = "Locked", style = FigureStyle)
                    Text(text = "Open app to view pay", style = TextStyle(color = WidgetLabel, fontSize = 12.sp))
                }
            }
        }
        if (canConfirmToday) {
            Spacer(modifier = GlanceModifier.height(10.dp))
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(WidgetAccent)
                    .cornerRadius(14.dp)
                    .clickable(actionRunCallback<ConfirmTodayAction>(
                        actionParametersOf(
                            jobIdKey to jobId,
                            epochDayKey to today,
                            hoursKey to expectedHours.toString()
                        )
                    )),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Confirm today (${Format.hours(expectedHours)})",
                    style = TextStyle(color = WidgetOnAccent, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                )
            }
        }
    }
}

// Glance cannot set OpenType features, so figures use a monospaced face: every digit is the same
// width, the same effect as the app's "tnum" tabular numerals.
private val FigureStyle = TextStyle(
    color = WidgetText, fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace
)

class ConfirmTodayAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val jobId = parameters[jobIdKey] ?: return
        val day = parameters[epochDayKey] ?: return
        val hours = parameters[hoursKey]?.toDoubleOrNull() ?: return
        val repo = Repository.get(context)
        // The widget can be stale: never overwrite leave/sick/etc. recorded since it last drew.
        val existing = repo.getByDay(jobId, day)
        if (existing == null || (existing.recordType == RecordType.WORKED && !existing.confirmed)) {
            repo.upsert(DayRecord(jobId, day, RecordType.WORKED.name, hours, confirmed = true))
        }
        WorkTrackerWidget.refresh(context)
    }
}

class WorkTrackerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WorkTrackerWidget()
}
