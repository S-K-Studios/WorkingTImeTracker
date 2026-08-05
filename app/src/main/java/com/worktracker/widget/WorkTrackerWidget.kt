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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.worktracker.MainActivity
import com.worktracker.data.DayRecord
import com.worktracker.data.RecordType
import com.worktracker.data.Repository
import com.worktracker.domain.DayStatus
import com.worktracker.domain.SummaryEngine
import com.worktracker.util.Dates
import com.worktracker.util.Format

private val WidgetBackground = Color(0xFF1C1C1E)
private val WidgetBlue = Color(0xFF0A84FF)
private val WidgetLabel = Color(0xFFAEAEB2)
private val WidgetWhite = Color(0xFFFFFFFF)

private val jobIdKey = ActionParameters.Key<Long>("jobId")
private val epochDayKey = ActionParameters.Key<Long>("epochDay")
private val hoursKey = ActionParameters.Key<Float>("hours")

class WorkTrackerWidget : GlanceAppWidget() {

    private data class WidgetData(
        val workedHours: Double,
        val takeHome: Double,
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
            WidgetData(summary.workedHours, summary.takeHome, job.name, pending, todayCell?.expectedHours ?: 0.0)
        } else WidgetData(0.0, 0.0, null, false, 0.0)

        provideContent {
            WidgetContent(
                jobName = data.jobName,
                workedHours = data.workedHours,
                takeHome = data.takeHome,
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
    takeHome: Double,
    canConfirmToday: Boolean,
    jobId: Long,
    today: Long,
    expectedHours: Double
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetBackground)
            .cornerRadius(20.dp)
            .padding(16.dp)
            .clickable(actionStartActivity<MainActivity>())
    ) {
        Text(
            text = jobName?.let { "This week · $it" } ?: "This week",
            style = TextStyle(color = ColorProvider(WidgetLabel), fontSize = 12.sp)
        )
        Spacer(modifier = GlanceModifier.height(6.dp))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = Format.hours(workedHours),
                    style = TextStyle(color = ColorProvider(WidgetWhite), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                )
                Text(text = "Worked", style = TextStyle(color = ColorProvider(WidgetLabel), fontSize = 11.sp))
            }
            Column {
                Text(
                    text = Format.money(takeHome),
                    style = TextStyle(color = ColorProvider(WidgetWhite), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                )
                Text(text = "Take-home", style = TextStyle(color = ColorProvider(WidgetLabel), fontSize = 11.sp))
            }
        }
        if (canConfirmToday) {
            Spacer(modifier = GlanceModifier.height(10.dp))
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .background(WidgetBlue)
                    .cornerRadius(10.dp)
                    .clickable(actionRunCallback<ConfirmTodayAction>(
                        actionParametersOf(
                            jobIdKey to jobId,
                            epochDayKey to today,
                            hoursKey to expectedHours.toFloat()
                        )
                    )),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Confirm today (${Format.hours(expectedHours)})",
                    style = TextStyle(color = ColorProvider(WidgetWhite), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                )
            }
        }
    }
}

class ConfirmTodayAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val jobId = parameters[jobIdKey] ?: return
        val day = parameters[epochDayKey] ?: return
        val hours = parameters[hoursKey]?.toDouble() ?: return
        val repo = Repository.get(context)
        repo.upsert(DayRecord(jobId, day, RecordType.WORKED.name, hours, confirmed = true))
        WorkTrackerWidget.refresh(context)
    }
}

class WorkTrackerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WorkTrackerWidget()
}
