@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.ruru.dandori.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ruru.dandori.R
import com.ruru.dandori.data.AppError
import com.ruru.dandori.data.Role
import com.ruru.dandori.data.today
import com.ruru.dandori.db.Clock_record
import com.ruru.dandori.db.Staff
import com.ruru.dandori.domain.PromotionKind
import com.ruru.dandori.domain.PromotionRule
import com.ruru.dandori.domain.PromotionScope
import com.ruru.dandori.domain.Rules
import com.ruru.dandori.ui.AppViewModel
import com.ruru.dandori.ui.LanguagePicker
import com.ruru.dandori.ui.ThemePicker
import com.ruru.dandori.ui.ManageTab
import com.ruru.dandori.ui.components.Body
import com.ruru.dandori.ui.components.Cell
import com.ruru.dandori.ui.components.CheckRow
import com.ruru.dandori.ui.components.EmptyText
import com.ruru.dandori.ui.components.ErrorText
import com.ruru.dandori.ui.components.Field
import com.ruru.dandori.ui.components.FormDialog
import com.ruru.dandori.ui.components.Heading
import com.ruru.dandori.ui.components.Muted
import com.ruru.dandori.ui.components.PageHeader
import com.ruru.dandori.ui.components.Panel
import com.ruru.dandori.ui.components.PrimaryButton
import com.ruru.dandori.ui.components.SecondaryButton
import com.ruru.dandori.ui.components.Segmented
import com.ruru.dandori.ui.components.SmallAction
import com.ruru.dandori.ui.components.SwitchRow
import com.ruru.dandori.ui.components.TableRow
import com.ruru.dandori.ui.components.Title
import com.ruru.dandori.ui.duration
import com.ruru.dandori.ui.hm
import com.ruru.dandori.ui.md
import com.ruru.dandori.ui.mdhm
import com.ruru.dandori.ui.message
import com.ruru.dandori.ui.money
import com.ruru.dandori.ui.roleRes
import com.ruru.dandori.ui.text
import com.ruru.dandori.ui.weekdayRes
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** 管理（老闆）：折扣、員工、報表、設定 */
@Composable
fun ManageScreen(vm: AppViewModel) {
    val tabs = listOf(
        ManageTab.PROMOTIONS to R.string.manage_promotions,
        ManageTab.STAFF to R.string.manage_staff,
        ManageTab.REPORTS to R.string.manage_reports,
        ManageTab.SETTINGS to R.string.manage_settings,
    )
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PrimaryTabRow(selectedTabIndex = tabs.indexOfFirst { it.first == vm.manageTab }) {
            tabs.forEach { (tab, label) ->
                Tab(vm.manageTab == tab, { vm.manageTab = tab }, Modifier.testTag("manage_${tab.name.lowercase()}"), text = { Text(stringResource(label)) })
            }
        }
        when (vm.manageTab) {
            ManageTab.PROMOTIONS -> PromotionsTab(vm)
            ManageTab.STAFF -> StaffTab(vm)
            ManageTab.REPORTS -> ReportsTab(vm)
            ManageTab.SETTINGS -> SettingsTab(vm)
        }
    }
}

// ---------- 折扣（F5） ----------

private fun daysText(mask: Int, names: List<String>): String? =
    if (mask == 0) null else (0..6).filter { mask and (1 shl it) != 0 }.joinToString("") { names[it] }

@Composable
private fun PromotionsTab(vm: AppViewModel) {
    val rules = remember(vm.dataVersion) { vm.promotions.rules() }
    val categories = remember(vm.dataVersion) { vm.menu.categories() }
    val items = remember(vm.dataVersion) { vm.menu.items() }
    val names = (0..6).map { stringResource(weekdayRes(it)) }
    var editing by remember { mutableStateOf<PromotionRule?>(null) }
    val targetName = (categories.associate { it.id to it.name } + items.associate { it.id to it.name })

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PageHeader(stringResource(R.string.manage_promotions)) {
            PrimaryButton(stringResource(R.string.promo_add), "promo_add") {
                editing = PromotionRule("", "", PromotionKind.SECOND, PromotionScope.ALL, emptySet(), 50)
            }
        }
        if (rules.isEmpty()) EmptyText(stringResource(R.string.promo_empty))
        LazyColumn {
            items(rules, key = { it.id }) { r ->
                val scope = when (r.scope) {
                    PromotionScope.ALL -> stringResource(R.string.scope_all)
                    else -> r.targetIds.mapNotNull { targetName[it] }.joinToString("、")
                }
                val time = listOfNotNull(
                    daysText(r.daysMask, names) ?: stringResource(R.string.promo_every_day),
                    if (r.startTime != null) "${r.startTime}–${r.endTime}" else null,
                    if (r.startDate != null || r.endDate != null) "${r.startDate ?: ""}～${r.endDate ?: ""}" else null,
                ).joinToString(" ")
                TableRow(Modifier.testTag("promo_${r.name}")) {
                    Cell(r.name, 2f, bold = true)
                    Cell(stringResource(if (r.kind == PromotionKind.SECOND) R.string.kind_second else R.string.kind_timed), 1.5f)
                    Cell(stringResource(R.string.promo_pay, r.payPercent), 1f)
                    Cell(scope, 2f)
                    Cell(time, 2f, muted = true)
                    Row(Modifier.weight(0.8f)) { Switch(r.active, { on -> vm.act { vm.promotions.save(vm.actor, r.copy(active = on)) } }, Modifier.testTag("promo_active_${r.name}")) }
                    Row(Modifier.weight(0.8f)) { SmallAction(stringResource(R.string.edit), "promo_edit_${r.name}") { editing = r } }
                }
            }
        }
    }
    editing?.let { PromotionDialog(vm, it, names) { editing = null } }
}

@Composable
private fun PromotionDialog(vm: AppViewModel, rule: PromotionRule, dayNames: List<String>, onDismiss: () -> Unit) {
    val categories = remember { vm.menu.categories() }
    val items = remember { vm.menu.items() }
    var name by remember { mutableStateOf(rule.name) }
    var kind by remember { mutableStateOf(rule.kind) }
    var scope by remember { mutableStateOf(rule.scope) }
    val targets = remember { mutableStateListOf<String>().apply { addAll(rule.targetIds) } }
    var percent by remember { mutableStateOf(rule.payPercent.toString()) }
    var mask by remember { mutableStateOf(rule.daysMask) }
    var start by remember { mutableStateOf(rule.startTime.orEmpty()) }
    var end by remember { mutableStateOf(rule.endTime.orEmpty()) }
    var startDate by remember { mutableStateOf(rule.startDate.orEmpty()) }
    var endDate by remember { mutableStateOf(rule.endDate.orEmpty()) }
    var active by remember { mutableStateOf(rule.active) }
    var error by remember { mutableStateOf<AppError?>(null) }
    val pay = percent.toIntOrNull()

    FormDialog(
        stringResource(if (rule.id.isEmpty()) R.string.promo_add else R.string.promo_edit),
        stringResource(R.string.save),
        error?.message()?.text(),
        onConfirm = {
            error = vm.attempt {
                vm.promotions.save(
                    vm.actor,
                    rule.copy(
                        name = name, kind = kind, scope = scope, targetIds = targets.toSet(), payPercent = pay ?: -1, daysMask = mask,
                        startTime = start, endTime = end, startDate = startDate, endDate = endDate, active = active,
                    ),
                )
            }
            if (error == null) onDismiss()
        },
        onDismiss = onDismiss,
        extra = if (rule.id.isEmpty()) null else {
            { SmallAction(stringResource(R.string.delete), "promo_delete", danger = true) { vm.act { vm.promotions.delete(vm.actor, rule.id) }; onDismiss() } }
        },
    ) {
        Field(stringResource(R.string.promo_name), name, { name = it }, "promo_name", Modifier.fillMaxWidth())
        Segmented(listOf(PromotionKind.SECOND to stringResource(R.string.kind_second), PromotionKind.TIMED to stringResource(R.string.kind_timed)), kind, "promo_kind") { kind = it }
        Segmented(
            listOf(
                PromotionScope.ALL to stringResource(R.string.scope_all),
                PromotionScope.CATEGORY to stringResource(R.string.scope_category),
                PromotionScope.ITEM to stringResource(R.string.scope_item),
            ),
            scope,
            "promo_scope",
        ) { scope = it; targets.clear() }
        if (scope != PromotionScope.ALL) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val options = if (scope == PromotionScope.CATEGORY) categories.map { it.id to it.name } else items.map { it.id to it.name }
                options.forEach { (id, label) ->
                    FilterChip(id in targets, { if (id in targets) targets.remove(id) else targets.add(id) }, { Text(label) }, Modifier.testTag("promo_target_$label"))
                }
            }
        }
        Field(stringResource(R.string.promo_percent), percent, { percent = it.filter(Char::isDigit).take(3) }, "promo_percent", number = true)
        if (pay != null && pay in 0..100) {
            Muted(
                when {
                    kind == PromotionKind.SECOND && pay == 0 -> stringResource(R.string.promo_explain_free)
                    kind == PromotionKind.SECOND -> stringResource(R.string.promo_explain_second, pay)
                    else -> stringResource(R.string.promo_explain_timed, pay)
                },
            )
        }
        Heading(stringResource(R.string.promo_time_optional))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 2, 3, 4, 5, 6, 0).forEach { bit ->
                FilterChip(mask and (1 shl bit) != 0, { mask = mask xor (1 shl bit) }, { Text(dayNames[bit]) }, Modifier.testTag("promo_day_$bit"))
            }
        }
        Muted(stringResource(R.string.promo_days_hint))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Field(stringResource(R.string.promo_start_time), start, { start = it }, "promo_start_time", Modifier.weight(1f), placeholder = "14:00")
            Field(stringResource(R.string.promo_end_time), end, { end = it }, "promo_end_time", Modifier.weight(1f), placeholder = "17:00")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Field(stringResource(R.string.promo_start_date), startDate, { startDate = it }, "promo_start_date", Modifier.weight(1f), placeholder = "2026-12-01")
            Field(stringResource(R.string.promo_end_date), endDate, { endDate = it }, "promo_end_date", Modifier.weight(1f), placeholder = "2026-12-31")
        }
        SwitchRow(stringResource(R.string.promo_active), active, "promo_active") { active = it }
    }
}

// ---------- 員工、打卡（F8） ----------

private enum class Range { TODAY, WEEK, MONTH }

private fun rangeOf(range: Range, today: LocalDate): Pair<LocalDate, LocalDate> = when (range) {
    Range.TODAY -> today to today
    Range.WEEK -> Rules.weekStart(today) to Rules.weekStart(today).plusDays(6)
    Range.MONTH -> Rules.monthStart(today) to Rules.monthStart(today).plusMonths(1).minusDays(1)
}

@Composable
private fun RangePicker(range: Range, from: LocalDate, to: LocalDate, tag: String, onChange: (Range) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Segmented(
            listOf(Range.TODAY to stringResource(R.string.range_today), Range.WEEK to stringResource(R.string.range_week), Range.MONTH to stringResource(R.string.range_month)),
            range,
            tag,
            onSelect = onChange,
        )
        Body(if (from == to) from.toString() else "$from～$to")
    }
}

@Composable
private fun StaffTab(vm: AppViewModel) {
    val v = vm.dataVersion
    val people = remember(v) { vm.staff.all() }
    var editing by remember { mutableStateOf<Staff?>(null) }
    var creating by remember { mutableStateOf(false) }
    var resetting by remember { mutableStateOf<Staff?>(null) }
    var range by remember { mutableStateOf(Range.TODAY) }
    val (from, to) = rangeOf(range, vm.clock.today())
    val records = remember(v, from, to) { vm.staff.clockRecords(from, to) }
    var fixing by remember { mutableStateOf<Clock_record?>(null) }
    val byId = people.associateBy { it.id }

    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            PageHeader(stringResource(R.string.manage_staff)) {
                PrimaryButton(stringResource(R.string.staff_add), "staff_add") { creating = true }
            }
            people.forEach { p ->
                TableRow(Modifier.testTag("staff_${p.code}")) {
                    Cell(p.code, 0.6f, bold = true)
                    Cell(p.name, 1.5f)
                    Cell(stringResource(roleRes(p.role)), 1f)
                    Cell(stringResource(if (p.active == 1L) R.string.staff_active else R.string.staff_inactive), 1f, muted = p.active == 0L)
                    Row(Modifier.weight(2f)) {
                        SmallAction(stringResource(R.string.edit), "staff_edit_${p.code}") { editing = p }
                        SmallAction(stringResource(R.string.staff_reset_pin), "staff_reset_${p.code}") { resetting = p }
                    }
                }
            }
            Muted(stringResource(R.string.staff_two_owners_hint))
        }
        Panel(Modifier.fillMaxWidth()) {
            Heading(stringResource(R.string.clock_records))
            RangePicker(range, from, to, "clock_range") { range = it }
            if (records.isEmpty()) EmptyText(stringResource(R.string.clock_records_empty))
            records.forEach { r ->
                TableRow(Modifier.testTag("clock_${byId[r.staff_id]?.code}")) {
                    Cell(byId[r.staff_id]?.name.orEmpty(), 1.5f)
                    Cell("${md(r.in_at)} ${hm(r.in_at)}–${r.out_at?.let { hm(it) } ?: stringResource(R.string.clock_not_out)}", 2f)
                    Cell(r.out_at?.let { duration(Rules.workMinutes(r.in_at, it)) }.orEmpty(), 1.5f)
                    Row(Modifier.weight(1f)) {
                        if (r.out_at == null) SmallAction(stringResource(R.string.clock_fix), "clock_fix_${byId[r.staff_id]?.code}") { fixing = r }
                    }
                }
            }
            val totals = records.filter { it.out_at != null }.groupBy { it.staff_id }.mapValues { (_, rs) -> rs.sumOf { Rules.workMinutes(it.in_at, it.out_at!!) } }
            if (totals.isNotEmpty()) {
                val res = LocalContext.current.resources
                val parts = totals.entries.joinToString("、") { (id, minutes) ->
                    "${byId[id]?.name.orEmpty()} ${res.getString(R.string.duration_hm, minutes / 60, minutes % 60)}"
                }
                Body(stringResource(R.string.clock_totals, parts), Modifier.testTag("clock_totals"), bold = true)
            }
        }
    }

    if (creating || editing != null) StaffDialog(vm, editing) { creating = false; editing = null }
    resetting?.let { p -> ResetPinDialog(vm, p) { resetting = null } }
    fixing?.let { r -> FixClockDialog(vm, r) { fixing = null } }
}

@Composable
private fun StaffDialog(vm: AppViewModel, staff: Staff?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(staff?.name.orEmpty()) }
    var role by remember { mutableStateOf(staff?.let { Role.of(it.role) } ?: Role.STAFF) }
    var active by remember { mutableStateOf(staff?.active != 0L) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<AppError?>(null) }
    FormDialog(
        if (staff == null) stringResource(R.string.staff_add) else stringResource(R.string.staff_edit, staff.code),
        stringResource(R.string.save),
        error?.message()?.text(),
        onConfirm = {
            error = vm.attempt {
                if (staff == null) vm.staff.add(vm.actor, name, role, pin) else vm.staff.update(vm.actor, staff.id, name, role, active)
            }
            if (error == null) onDismiss()
        },
        onDismiss = onDismiss,
    ) {
        Field(stringResource(R.string.staff_name), name, { name = it }, "staff_name", Modifier.fillMaxWidth())
        Segmented(listOf(Role.STAFF to stringResource(R.string.role_staff), Role.OWNER to stringResource(R.string.role_owner)), role, "staff_role") { role = it }
        if (staff == null) {
            Field(stringResource(R.string.setup_pin), pin, { pin = it.filter(Char::isDigit).take(4) }, "staff_pin", secret = true)
            Muted(stringResource(R.string.staff_code_auto))
        } else {
            SwitchRow(stringResource(R.string.staff_active), active, "staff_active_switch") { active = it }
        }
    }
}

@Composable
private fun ResetPinDialog(vm: AppViewModel, staff: Staff, onDismiss: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<AppError?>(null) }
    FormDialog(
        stringResource(R.string.staff_reset_pin_title, staff.name),
        stringResource(R.string.save),
        error?.message()?.text(),
        onConfirm = { error = vm.attempt { vm.staff.resetPin(vm.actor, staff.id, pin) }; if (error == null) onDismiss() },
        onDismiss = onDismiss,
    ) {
        Field(stringResource(R.string.staff_new_pin), pin, { pin = it.filter(Char::isDigit).take(4) }, "reset_pin", secret = true)
    }
}

@Composable
private fun FixClockDialog(vm: AppViewModel, record: Clock_record, onDismiss: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val inTime = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(record.in_at), zone)
    var date by remember { mutableStateOf(inTime.toLocalDate().toString()) }
    var time by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<AppError?>(null) }
    var formatError by remember { mutableStateOf(false) }
    FormDialog(
        stringResource(R.string.clock_fix_title, mdhm(record.in_at)),
        stringResource(R.string.save),
        error?.message()?.text(),
        onConfirm = {
            formatError = !Rules.isDate(date) || !Rules.isTime(time)
            if (!formatError) {
                val out = LocalDate.parse(date).atTime(Rules.parseTime(time)).atZone(zone).toInstant().toEpochMilli()
                error = vm.attempt { vm.staff.fixClockOut(vm.actor, record.id, out) }
                if (error == null) onDismiss()
            }
        },
        onDismiss = onDismiss,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Field(stringResource(R.string.shift_date), date, { date = it }, "fix_date", Modifier.weight(1f))
            Field(stringResource(R.string.clock_out_time), time, { time = it }, "fix_time", Modifier.weight(1f), placeholder = "17:30")
        }
        if (formatError) ErrorText(stringResource(R.string.problem_time_invalid))
    }
}

// ---------- 報表（F9） ----------

@Composable
private fun ReportsTab(vm: AppViewModel) {
    var range by remember { mutableStateOf(Range.TODAY) }
    val (from, to) = rangeOf(range, vm.clock.today())
    val report = remember(vm.dataVersion, from, to) { vm.orders.report(vm.actor, from, to) }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        RangePicker(range, from, to, "report_range") { range = it }
        if (report.orderCount == 0 && report.voidCount == 0) {
            EmptyText(stringResource(R.string.report_empty))
            return@Column
        }
        Panel(Modifier.fillMaxWidth().testTag("report_summary")) {
            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                Title(stringResource(R.string.report_revenue, money(report.revenue)), Modifier.testTag("report_revenue"))
                Title(stringResource(R.string.report_orders, report.orderCount))
                Title(stringResource(R.string.report_average, money(report.averageTicket)))
            }
            Body(stringResource(R.string.report_payments, money(report.cash), money(report.mobile)))
            Body(stringResource(R.string.report_discount, money(-report.discount), report.redeemedQty))
            Body(stringResource(R.string.report_voids, report.voidCount, money(report.voidAmount)))
        }
        Panel(Modifier.fillMaxWidth()) {
            Heading(stringResource(R.string.report_top_items))
            TableRow(header = true) {
                Cell(stringResource(R.string.menu_col_name), 2f, bold = true)
                Cell(stringResource(R.string.report_qty), 1f, bold = true)
                Cell(stringResource(R.string.report_amount), 1f, bold = true)
            }
            report.topItems.forEach { t ->
                TableRow {
                    Cell(t.name, 2f)
                    Cell(t.qty.toString(), 1f)
                    Cell(money(t.amount), 1f)
                }
            }
        }
    }
}

// ---------- 設定與備份（F10、F11） ----------

@Composable
private fun SettingsTab(vm: AppViewModel) {
    val shop = remember(vm.dataVersion) { vm.shop.shop() }
    var name by remember(shop) { mutableStateOf(shop?.shop_name.orEmpty()) }
    var threshold by remember(shop) { mutableStateOf(shop?.redeem_threshold?.toString().orEmpty()) }
    val notes = remember(vm.dataVersion) { mutableStateListOf<String>().apply { addAll(vm.shop.quickNotes()) } }
    var newNote by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<AppError?>(null) }
    var saved by remember { mutableStateOf(false) }
    val now = remember(vm.dataVersion) { vm.clock.millis() }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Panel(Modifier.weight(1f)) {
            Heading(stringResource(R.string.manage_settings))
            Field(stringResource(R.string.setup_shop_name), name, { name = it; saved = false }, "settings_shop", Modifier.fillMaxWidth())
            Field(stringResource(R.string.settings_threshold), threshold, { threshold = it.filter(Char::isDigit).take(4); saved = false }, "settings_threshold", number = true)
            Body(stringResource(R.string.settings_quick_notes))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                notes.forEach { n -> FilterChip(true, { notes.remove(n); saved = false }, { Text("$n ×") }, Modifier.testTag("settings_note_$n")) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(stringResource(R.string.settings_new_note), newNote, { newNote = it }, "settings_new_note", Modifier.width(240.dp))
                SecondaryButton(stringResource(R.string.settings_add_note), "settings_add_note") {
                    if (newNote.isNotBlank() && newNote.trim() !in notes) notes.add(newNote.trim())
                    newNote = ""
                    saved = false
                }
            }
            error?.let { ErrorText(it.message().text()) }
            if (saved) Body(stringResource(R.string.saved))
            PrimaryButton(stringResource(R.string.save), "settings_save") {
                error = vm.attempt { vm.shop.updateSettings(vm.actor, name, threshold.toLongOrNull() ?: 0, notes.toList()) }
                saved = error == null
            }
        }
        Column(Modifier.width(420.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Panel(Modifier.fillMaxWidth()) {
            Heading(stringResource(R.string.backup_title))
            val last = shop?.last_backup_at
            Body(
                if (last == null) stringResource(R.string.backup_never)
                else stringResource(R.string.backup_last, mdhm(last), ((now - last) / 86_400_000L).toInt()),
                Modifier.testTag("backup_last"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(stringResource(R.string.backup_export), "backup_export") {
                    val stamp = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmm").format(LocalDateTime.now(vm.clock))
                    vm.requestExport?.invoke("dandori-$stamp.db")
                }
                SecondaryButton(stringResource(R.string.backup_restore), "backup_restore") { vm.requestImport?.invoke() }
            }
            Muted(stringResource(R.string.backup_privacy))
        }
        // 主題、語言是這台平板的設定，不存進備份
        Panel(Modifier.fillMaxWidth()) {
            Heading(stringResource(R.string.device_title))
            Body(stringResource(R.string.theme_label))
            ThemePicker(vm, Modifier.fillMaxWidth())
            Body(stringResource(R.string.language_label))
            LanguagePicker(Modifier.fillMaxWidth())
            Muted(stringResource(R.string.device_hint))
        }
        }
    }
}
