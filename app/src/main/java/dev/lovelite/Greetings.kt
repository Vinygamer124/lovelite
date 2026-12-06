package dev.lovelite

import android.content.Context
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** special: ngày đặc biệt; fire: lời nhắn về chuỗi lửa 🔥 (giao diện đổi màu theo hai cờ này). */
data class Greeting(val title: String, val body: String, val special: Boolean, val fire: Boolean = false)

/**
 * Lời chúc từ app. Thứ tự ưu tiên:
 * sinh nhật > kỷ niệm tháng/năm > mốc ngày (100, 520, 1314...) > ngày lễ > mốc chuỗi 🔥 > sắp tới (sinh nhật, mốc ngày)
 * > lời nhắn thường, xoay vòng giữa: tình yêu, theo buổi, theo thứ trong tuần và chuỗi 🔥.
 * Lời nhắn thường đổi theo ngày và theo buổi; `shift` > 0 là người dùng bấm "Lời chúc khác".
 */
object Greetings {
    private const val KIND_LOVE = 0
    private const val KIND_SLOT = 1
    private const val KIND_WEEK = 2
    private const val KIND_STREAK = 3

    private val TITLES = intArrayOf(R.array.t_morning, R.array.t_noon, R.array.t_afternoon, R.array.t_evening, R.array.t_night)
    private val SLOTS = intArrayOf(R.array.slot_morning, R.array.slot_noon, R.array.slot_afternoon, R.array.slot_evening, R.array.slot_night)
    private val WEEK = intArrayOf(R.array.wk_mon, R.array.wk_tue, R.array.wk_wed, R.array.wk_thu, R.array.wk_fri, R.array.wk_sat, R.array.wk_sun)

    /** Mùng 1 Tết Nguyên Đán (dương lịch) giai đoạn 2026–2035. */
    private fun tet(year: Int): LocalDate? = when (year) {
        2026 -> LocalDate.of(2026, 2, 17)
        2027 -> LocalDate.of(2027, 2, 6)
        2028 -> LocalDate.of(2028, 1, 26)
        2029 -> LocalDate.of(2029, 2, 13)
        2030 -> LocalDate.of(2030, 2, 3)
        2031 -> LocalDate.of(2031, 1, 23)
        2032 -> LocalDate.of(2032, 2, 11)
        2033 -> LocalDate.of(2033, 1, 31)
        2034 -> LocalDate.of(2034, 2, 19)
        2035 -> LocalDate.of(2035, 2, 8)
        else -> null
    }

    private fun isNiceDay(n: Long) = n > 0 && (n % 100 == 0L || n == 520L || n == 1314L)

    private fun holiday(c: Context, today: LocalDate, p0: Person, p1: Person, n1: String): Greeting? {
        fun h(t: Int, b: Int) = Greeting(c.getString(t), c.getString(b, n1), true)
        val md = today.monthValue * 100 + today.dayOfMonth
        return when (md) {
            214 -> h(R.string.hol_valentine_t, R.string.hol_valentine)
            314 -> h(R.string.hol_white_t, R.string.hol_white)
            1224 -> h(R.string.hol_xmas_eve_t, R.string.hol_xmas_eve)
            1225 -> h(R.string.hol_xmas_t, R.string.hol_xmas)
            1231 -> h(R.string.hol_nye_t, R.string.hol_nye)
            101 -> h(R.string.hol_newyear_t, R.string.hol_newyear)
            308, 1020 -> {
                val label = if (md == 308) "8/3" else "20/10"
                val title = c.getString(if (md == 308) R.string.hol_women_intl_t else R.string.hol_women_vn_t)
                when {
                    p1.gender == 2 -> Greeting(title, c.getString(R.string.hol_women_partner, n1, label), true)
                    p0.gender == 2 -> Greeting(title, c.getString(R.string.hol_women_self, n1, label), true)
                    else -> null
                }
            }
            else -> if (tet(today.year) == today) h(R.string.hol_tet_t, R.string.hol_tet) else null
        }
    }

    fun get(
        c: Context,
        today: LocalDate = LocalDate.now(),
        hour: Int = LocalTime.now().hour,
        shift: Int = Store.shift(c, today),
    ): Greeting {
        val res = c.resources
        val p0 = Store.person(c, 0)
        val p1 = Store.person(c, 1)
        val start = Store.start(c)
        val n0 = Info.ref(c, 0, p0)
        val n1 = Info.ref(c, 1, p1)
        val st = Streak.state(c, today)

        fun special(body: String, title: String = c.getString(R.string.sp_title), fire: Boolean = false) =
            Greeting(title, body, true, fire)

        // 1) Sinh nhật
        val b0 = p0.birth?.let { Milestones.nextBirthday(it, today) }
        val b1 = p1.birth?.let { Milestones.nextBirthday(it, today) }
        if (b0 == today) return special(c.getString(R.string.sp_bday_self, n0, today.year - p0.birth!!.year))
        if (b1 == today) return special(c.getString(R.string.sp_bday_partner, n1, today.year - p1.birth!!.year))

        // 2) Kỷ niệm tháng/năm và mốc ngày
        if (start != null && !start.isAfter(today)) {
            val m = ChronoUnit.MONTHS.between(start, today)
            if (m > 0 && start.plusMonths(m) == today) {
                return special(
                    if (m % 12 == 0L) c.getString(R.string.sp_year, (m / 12).toInt())
                    else c.getString(R.string.sp_month, m.toInt())
                )
            }
            val n = Milestones.daysTogether(start, today)
            when {
                n == 520L -> return special(c.getString(R.string.sp_days_520))
                n == 1314L -> return special(c.getString(R.string.sp_days_1314))
                isNiceDay(n) -> return special(c.getString(R.string.sp_days, n.toInt()))
            }
        }

        // 3) Ngày lễ
        holiday(c, today, p0, p1, n1)?.let { return it }

        // 4) Vừa đạt mốc chuỗi 🔥 hôm nay
        if (st.checkedToday && Streak.isMilestone(st.current)) {
            val seed0 = today.toEpochDay() + st.current
            val specific = when (st.current) {
                7 -> R.string.streak_ms_7
                30 -> R.string.streak_ms_30
                100 -> R.string.streak_ms_100
                365 -> R.string.streak_ms_365
                else -> 0
            }
            val body = if (specific != 0) c.getString(specific) else {
                val arr = res.getStringArray(R.array.streak_ms)
                arr[Math.floorMod(seed0, arr.size.toLong()).toInt()].format(st.current, n1)
            }
            return special(body, c.getString(R.string.sp_streak_title, st.current), true)
        }

        // 5) Sắp tới: sinh nhật trong 7 ngày, mốc ngày vào ngày mai
        val soon = listOfNotNull(
            b0?.let { Triple(ChronoUnit.DAYS.between(today, it).toInt(), n0, 0) },
            b1?.let { Triple(ChronoUnit.DAYS.between(today, it).toInt(), n1, 1) },
        ).filter { it.first in 1..7 }.minByOrNull { it.first }
        if (soon != null) {
            return Greeting(
                c.getString(R.string.sp_soon_title),
                res.getQuantityString(R.plurals.sp_bday_soon, soon.first, soon.second, soon.first),
                true,
            )
        }
        if (start != null && !start.isAfter(today)) {
            val tmr = Milestones.daysTogether(start, today.plusDays(1))
            if (isNiceDay(tmr)) {
                return Greeting(c.getString(R.string.sp_soon_title), c.getString(R.string.sp_tomorrow, tmr.toInt()), true)
            }
        }

        // 6) Lời nhắn thường
        val slot = when (hour) {
            in 5..10 -> 0
            in 11..12 -> 1
            in 13..17 -> 2
            in 18..21 -> 3
            else -> 4
        }
        val seed = today.toEpochDay() * 5 + slot + shift
        fun pick(arr: Array<String>, salt: Long = 0L): String =
            arr[Math.floorMod(seed + salt, arr.size.toLong()).toInt()]

        // Chuỗi sắp đứt vào buổi tối thì nhắc ngay.
        val kind = if (st.atRisk && hour >= 19) KIND_STREAK else when (Math.floorMod(seed, 7L).toInt()) {
            0, 3 -> KIND_STREAK
            1, 5 -> KIND_LOVE
            2, 6 -> KIND_SLOT
            else -> KIND_WEEK
        }

        val timeTitle = pick(res.getStringArray(TITLES[slot]), 7L).format(n0)
        return when (kind) {
            KIND_STREAK -> {
                val arrId = when {
                    st.checkedToday && st.current >= 2 -> R.array.streak_done
                    st.checkedToday -> R.array.streak_first
                    st.atRisk -> R.array.streak_pending
                    st.broken -> R.array.streak_broken
                    else -> R.array.streak_none
                }
                val body = pick(res.getStringArray(arrId), 3L).format(st.current, n1, st.best)
                val title = if (st.current > 0) c.getString(R.string.streak_title, st.current) else timeTitle
                Greeting(title, body, false, true)
            }
            KIND_LOVE -> Greeting(timeTitle, pick(res.getStringArray(R.array.daily_msgs)).format(n1, n0), false)
            KIND_SLOT -> Greeting(timeTitle, pick(res.getStringArray(SLOTS[slot])).format(n1, n0), false)
            else -> {
                val day = today.dayOfWeek.value - 1
                Greeting(timeTitle, pick(res.getStringArray(WEEK[day]), 5L).format(n1, n0), false)
            }
        }
    }
}
