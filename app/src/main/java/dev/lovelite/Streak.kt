package dev.lovelite

import android.content.Context
import java.time.DayOfWeek
import java.time.LocalDate

/** current = chuỗi đang chạy (0 nếu đã đứt), week = 7 ngày của tuần này (T2..CN) đã điểm danh hay chưa. */
data class StreakState(
    val current: Int,
    val best: Int,
    val checkedToday: Boolean,
    val week: BooleanArray,
    val todayIndex: Int,
    val total: Int,
) {
    /** Đang có chuỗi nhưng hôm nay chưa điểm danh. */
    val atRisk: Boolean get() = !checkedToday && current > 0

    /** Từng có chuỗi nhưng đã đứt. */
    val broken: Boolean get() = !checkedToday && current == 0 && best > 0
}

/** Chuỗi lửa 🔥: mỗi ngày điểm danh một lần, bỏ lỡ một ngày thì chuỗi về 0. */
object Streak {
    private val MILESTONES = intArrayOf(3, 7, 14, 21, 30, 50, 75, 100, 150, 200, 250, 300, 365, 500, 730, 1000)

    fun isMilestone(n: Int): Boolean = MILESTONES.contains(n)

    fun state(c: Context, today: LocalDate = LocalDate.now()): StreakState {
        val days = Store.checkIns(c)
        val set = days.toHashSet()
        val t = today.toEpochDay()
        val done = set.contains(t)

        var d = if (done) t else t - 1
        var cur = 0
        while (set.contains(d)) { cur++; d-- }

        var best = Store.streakBest(c)
        var run = 0
        var prev = Long.MIN_VALUE
        for (x in days) {
            run = if (x == prev + 1) run + 1 else 1
            if (run > best) best = run
            prev = x
        }

        val monday = today.with(DayOfWeek.MONDAY).toEpochDay()
        val week = BooleanArray(7) { set.contains(monday + it) }
        return StreakState(cur, maxOf(best, cur), done, week, today.dayOfWeek.value - 1, days.size)
    }

    /** Điểm danh hôm nay (không làm gì nếu đã điểm danh). Trả về trạng thái mới. */
    fun checkIn(c: Context, today: LocalDate = LocalDate.now()): StreakState {
        val before = state(c, today)
        if (before.checkedToday) return before
        Store.setCheckIns(c, Store.checkIns(c) + today.toEpochDay())
        val after = state(c, today)
        Store.setStreakBest(c, after.best)
        Widgets.refresh(c)
        return after
    }
}
