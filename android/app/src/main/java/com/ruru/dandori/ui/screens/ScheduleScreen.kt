package com.ruru.dandori.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ruru.dandori.R
import com.ruru.dandori.data.AppError
import com.ruru.dandori.data.today
import com.ruru.dandori.db.Shift
import com.ruru.dandori.db.Staff
import com.ruru.dandori.domain.Rules
import com.ruru.dandori.ui.AppViewModel
import com.ruru.dandori.ui.components.Body
import com.ruru.dandori.ui.components.EmptyText
import com.ruru.dandori.ui.components.Field
import com.ruru.dandori.ui.components.FormDialog
import com.ruru.dandori.ui.components.Muted
import com.ruru.dandori.ui.components.PageHeader
import com.ruru.dandori.ui.components.Panel
import com.ruru.dandori.ui.components.SecondaryButton
import com.ruru.dandori.ui.components.Segmented
import com.ruru.dandori.ui.components.SmallAction
import com.ruru.dandori.ui.message
import com.ruru.dandori.ui.text
import com.ruru.dandori.ui.theme.LocalTokens
import com.ruru.dandori.ui.weekdayRes
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val MD = DateTimeFormatter.ofPattern("MM/dd")

/** 班表（F8）：週檢視全員可看；排班、改班、刪班限老闆 */
@Composable
fun ScheduleScreen(vm: AppViewModel) {
    val v = vm.dataVersion
    var anchor by remember { mutableStateOf(vm.clock.today()) }
    val days = Rules.weekDates(anchor)
    val people = remember(v) { vm.staff.all().filter { it.active == 1L } }
    val shifts = remember(v, anchor) { vm.staff.shifts(days.first(), days.last()) }
    var editing by remember { mutableStateOf<Pair<Shift?, Pair<String, LocalDate>>?>(null) }
    val c = LocalTokens.current.colors
    val today = vm.clock.today()

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PageHeader(stringResource(R.string.schedule_title, MD.format(days.first()), MD.format(days.last()))) {
            SecondaryButton("<", "week_prev") { anchor = anchor.minusWeeks(1) }
            SecondaryButton(stringResource(R.string.schedule_this_week), "week_this") { anchor = vm.clock.today() }
            SecondaryButton(">", "week_next") { anchor = anchor.plusWeeks(1) }
        }
        if (shifts.isEmpty()) Muted(stringResource(R.string.schedule_empty))
        Panel(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Body("", Modifier.weight(1.2f))
                // 今天那一欄用主色標出來
                days.forEach { d ->
                    Text(
                        "${stringResource(weekdayRes(d.dayOfWeek.value % 7))} ${MD.format(d)}",
                        Modifier.weight(1f).then(if (d == today) Modifier.background(c.primary, MaterialTheme.shapes.small) else Modifier).padding(horizontal = 6.dp, vertical = 2.dp),
                        color = if (d == today) c.onPrimary else c.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            people.forEach { person ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Body(person.name, Modifier.weight(1.2f).padding(top = 8.dp), bold = true)
                    days.forEach { d ->
                        val mine = shifts.filter { it.staff_id == person.id && it.date == d.toString() }
                        Column(
                            Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .border(if (d == today) 2.dp else 1.dp, if (d == today) c.primary else c.outline, MaterialTheme.shapes.small)
                                .then(if (vm.isOwner) Modifier.clickable { editing = null to (person.id to d) } else Modifier)
                                .padding(4.dp)
                                .testTag("cell_${person.code}_$d"),
                        ) {
                            // 老闆看到空格子有「＋」，知道可以點
                            if (mine.isEmpty() && vm.isOwner) Text("＋", Modifier.fillMaxWidth().padding(top = 10.dp), color = c.muted, textAlign = TextAlign.Center)
                            mine.forEach { s ->
                                Body(
                                    "${s.start_time}–${s.end_time}",
                                    Modifier
                                        .fillMaxWidth()
                                        .background(c.surfaceAlt, MaterialTheme.shapes.small)
                                        .then(if (vm.isOwner) Modifier.clickable { editing = s to (person.id to d) } else Modifier)
                                        .padding(2.dp),
                                )
                                s.note?.let { Muted(it) }
                            }
                        }
                    }
                }
            }
            if (people.isEmpty()) EmptyText(stringResource(R.string.schedule_no_staff))
        }
    }

    editing?.let { (shift, target) ->
        ShiftDialog(vm, people, shift, target.first, target.second) { editing = null }
    }
}

@Composable
private fun ShiftDialog(vm: AppViewModel, people: List<Staff>, shift: Shift?, staffId: String, date: LocalDate, onDismiss: () -> Unit) {
    var who by remember { mutableStateOf(shift?.staff_id ?: staffId) }
    var day by remember { mutableStateOf(shift?.date ?: date.toString()) }
    var start by remember { mutableStateOf(shift?.start_time ?: "09:00") }
    var end by remember { mutableStateOf(shift?.end_time ?: "17:00") }
    var note by remember { mutableStateOf(shift?.note.orEmpty()) }
    var error by remember { mutableStateOf<AppError?>(null) }
    FormDialog(
        stringResource(if (shift == null) R.string.shift_add else R.string.shift_edit),
        stringResource(R.string.save),
        error?.message()?.text(),
        onConfirm = { error = vm.attempt { vm.staff.saveShift(vm.actor, shift?.id, who, day, start, end, note) }; if (error == null) onDismiss() },
        onDismiss = onDismiss,
        extra = shift?.let { { SmallAction(stringResource(R.string.delete), "shift_delete", danger = true) { vm.act { vm.staff.deleteShift(vm.actor, it.id) }; onDismiss() } } },
    ) {
        Segmented(people.map { it.id to it.name }, who, "shift_staff") { who = it }
        Field(stringResource(R.string.shift_date), day, { day = it }, "shift_date", placeholder = "2026-12-15")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Field(stringResource(R.string.shift_start), start, { start = it }, "shift_start", Modifier.weight(1f), placeholder = "09:00")
            Field(stringResource(R.string.shift_end), end, { end = it }, "shift_end", Modifier.weight(1f), placeholder = "17:00")
        }
        Field(stringResource(R.string.shift_note), note, { note = it }, "shift_note", Modifier.fillMaxWidth())
    }
}
