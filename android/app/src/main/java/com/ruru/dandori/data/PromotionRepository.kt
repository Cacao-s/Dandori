package com.ruru.dandori.data

import com.ruru.dandori.db.DandoriDatabase
import com.ruru.dandori.domain.PromotionKind
import com.ruru.dandori.domain.PromotionRule
import com.ruru.dandori.domain.PromotionScope
import com.ruru.dandori.domain.Rules
import java.time.Clock

/** 折扣活動（F5，老闆） */
class PromotionRepository(private val db: DandoriDatabase, private val clock: Clock = Clock.systemDefaultZone()) {
    private val q get() = db.promotionQueries

    fun rules(): List<PromotionRule> {
        val targets = q.promotionTargets().executeAsList().groupBy({ it.promotion_id }, { it.target_id })
        return q.promotions().executeAsList().map { p ->
            PromotionRule(
                id = p.id,
                name = p.name,
                kind = PromotionKind.of(p.kind),
                scope = PromotionScope.of(p.scope),
                targetIds = targets[p.id].orEmpty().toSet(),
                payPercent = p.pay_percent.toInt(),
                daysMask = p.days_mask.toInt(),
                startTime = p.start_time,
                endTime = p.end_time,
                startDate = p.start_date,
                endDate = p.end_date,
                active = p.active.fromDb(),
            )
        }
    }

    /** rule.id 為空字串時新增 */
    fun save(actor: Actor, rule: PromotionRule): String {
        requireOwner(actor)
        val name = rule.name.trim()
        if (name.isEmpty()) fail(Problem.NAME_REQUIRED)
        if (rule.payPercent !in 0..100) fail(Problem.PERCENT_INVALID)
        if (rule.scope != PromotionScope.ALL && rule.targetIds.isEmpty()) fail(Problem.TARGETS_REQUIRED)
        val start = rule.startTime.blankToNull()
        val end = rule.endTime.blankToNull()
        if ((start == null) != (end == null)) fail(Problem.TIME_INVALID)
        if (start != null && end != null && (!Rules.isTime(start) || !Rules.isTime(end) || start >= end)) fail(Problem.TIME_INVALID)
        val startDate = rule.startDate.blankToNull()
        val endDate = rule.endDate.blankToNull()
        if (startDate != null && !Rules.isDate(startDate)) fail(Problem.DATE_INVALID)
        if (endDate != null && !Rules.isDate(endDate)) fail(Problem.DATE_INVALID)
        if (startDate != null && endDate != null && startDate > endDate) fail(Problem.DATE_INVALID)
        val targets = if (rule.scope == PromotionScope.ALL) emptySet() else rule.targetIds
        val now = clock.millis()
        val id = rule.id.ifEmpty { newId() }
        db.transaction {
            if (rule.id.isEmpty()) {
                q.insertPromotion(
                    id, name, rule.kind.code, rule.scope.code, rule.payPercent.toLong(), rule.daysMask.toLong(),
                    start, end, startDate, endDate, rule.active.toDb(), now, now,
                )
            } else {
                q.updatePromotion(
                    name, rule.kind.code, rule.scope.code, rule.payPercent.toLong(), rule.daysMask.toLong(),
                    start, end, startDate, endDate, rule.active.toDb(), now, id,
                )
                q.deleteTargets(id)
            }
            targets.forEach { q.insertTarget(id, it) }
        }
        return id
    }

    fun delete(actor: Actor, id: String) {
        requireOwner(actor)
        val now = clock.millis()
        q.deletePromotion(now, now, id)
    }
}
