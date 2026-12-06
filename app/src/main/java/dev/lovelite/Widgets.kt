package dev.lovelite

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

/** Các hình vẽ sẵn cho widget: nền ảnh bo góc, trái tim mờ, vòng tiến độ. */
object WidgetArt {
    private const val RADIUS_DP = 28f

    /** Ảnh nền bo góc phủ lớp tối nhẹ để chữ trắng dễ đọc. */
    fun background(c: Context, wDp: Int, hDp: Int, photo: Bitmap): Bitmap {
        val d = c.resources.displayMetrics.density
        val rw = max(60, wDp) * d
        val rh = max(60, hDp) * d
        val k = min(1f, 640f / max(rw, rh))
        val w = max(2, (rw * k).toInt())
        val h = max(2, (rh * k).toInt())
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val r = RADIUS_DP * d * k
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val sh = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val s = max(w / photo.width.toFloat(), h / photo.height.toFloat())
        val m = Matrix()
        m.setScale(s, s)
        m.postTranslate((w - photo.width * s) / 2f, (h - photo.height * s) / 2f)
        sh.setLocalMatrix(m)
        p.shader = sh
        cv.drawRoundRect(rect, r, r, p)
        p.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            Color.parseColor("#33000000"), Color.parseColor("#99000000"), Shader.TileMode.CLAMP,
        )
        cv.drawRoundRect(rect, r, r, p)
        return bmp
    }

    /** Trái tim làm hình mờ trang trí (màu có thể kèm độ trong suốt). */
    fun heart(color: Int, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = color
        val w = size.toFloat()
        val path = Path()
        path.moveTo(0.5f * w, 0.92f * w)
        path.cubicTo(0.0f * w, 0.55f * w, 0.02f * w, 0.12f * w, 0.28f * w, 0.12f * w)
        path.cubicTo(0.42f * w, 0.12f * w, 0.5f * w, 0.22f * w, 0.5f * w, 0.30f * w)
        path.cubicTo(0.5f * w, 0.22f * w, 0.58f * w, 0.12f * w, 0.72f * w, 0.12f * w)
        path.cubicTo(0.98f * w, 0.12f * w, 1.0f * w, 0.55f * w, 0.5f * w, 0.92f * w)
        path.close()
        cv.drawPath(path, p)
        return bmp
    }

    /** Vòng tiến độ 0..1, bắt đầu từ đỉnh, đầu bo tròn. */
    fun ring(size: Int, progress: Float, track: Int, bar: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val stroke = size * 0.11f
        val rect = RectF(stroke / 2, stroke / 2, size - stroke / 2, size - stroke / 2)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = stroke
        p.strokeCap = Paint.Cap.ROUND
        p.color = track
        cv.drawArc(rect, 0f, 360f, false, p)
        if (progress > 0.01f) {
            p.color = bar
            cv.drawArc(rect, -90f, 360f * progress.coerceAtMost(1f), false, p)
        }
        return bmp
    }
}

object Widgets {
    const val ACTION_CHECKIN = "dev.lovelite.action.CHECKIN"
    const val ACTION_NEXT = "dev.lovelite.action.NEXT_GREETING"

    /** Các loại widget. Tên lớp WideWidget/SmallWidget giữ nguyên để widget đã thêm từ bản cũ vẫn dùng được. */
    enum class Kind(val cls: Class<*>, val layout: Int, val nameRes: Int, val defW: Int, val defH: Int) {
        WIDE(WideWidget::class.java, R.layout.widget_wide, R.string.widget_wide, 250, 110),
        SMALL(SmallWidget::class.java, R.layout.widget_small, R.string.widget_small, 110, 110),
        STREAK(StreakWidget::class.java, R.layout.widget_streak, R.string.widget_streak, 250, 110),
        QUOTE(QuoteWidget::class.java, R.layout.widget_quote, R.string.widget_quote, 250, 110),
        COUNTDOWN(CountdownWidget::class.java, R.layout.widget_countdown, R.string.widget_countdown, 110, 110),
        BAR(BarWidget::class.java, R.layout.widget_bar, R.string.widget_bar, 250, 50),
        PHOTO(PhotoWidget::class.java, R.layout.widget_photo, R.string.widget_photo_frame, 250, 180),
    }

    /** Bảng màu theo kiểu nền: chữ, màu nhấn, nền các nút/chấm. */
    private class Pal(
        val ink: Int, val soft: Int, val accent: Int,
        val rootBg: Int, val chipBg: Int, val ovalBg: Int,
        val dotOn: Int, val dotOff: Int, val dotToday: Int, val dotOnText: Int,
        val btnOn: Int, val btnOnText: Int, val btnOffBg: Int,
        val ring: Int, val track: Int, val deco: Int,
    )

    private fun palette(c: Context, style: Int): Pal = when (style) {
        Store.STYLE_TONAL -> Pal(
            ink = c.getColor(R.color.w_ink), soft = c.getColor(R.color.w_soft), accent = c.getColor(R.color.w_accent),
            rootBg = R.drawable.w_bg_tonal, chipBg = R.drawable.w_chip_tonal, ovalBg = R.drawable.w_oval_tonal,
            dotOn = R.drawable.w_dot_on_tonal, dotOff = R.drawable.w_dot_off_tonal, dotToday = R.drawable.w_dot_today_tonal,
            dotOnText = c.getColor(R.color.md_on_primary),
            btnOn = R.drawable.w_chip_accent, btnOnText = c.getColor(R.color.md_on_primary), btnOffBg = R.drawable.w_chip_tonal,
            ring = c.getColor(R.color.w_surface), track = c.getColor(R.color.w_chip),
            deco = (c.getColor(R.color.w_accent) and 0xFFFFFF) or 0x2E000000,
        )
        Store.STYLE_FILLED -> Pal(
            ink = Color.WHITE, soft = Color.parseColor("#FFD9E2"), accent = Color.WHITE,
            rootBg = R.drawable.w_bg_filled, chipBg = R.drawable.w_chip_filled, ovalBg = R.drawable.w_oval_filled,
            dotOn = R.drawable.w_dot_on_light, dotOff = R.drawable.w_dot_off_dark, dotToday = R.drawable.w_dot_today_light,
            dotOnText = Color.parseColor("#A31548"),
            btnOn = R.drawable.w_chip_white, btnOnText = Color.parseColor("#A31548"), btnOffBg = R.drawable.w_chip_filled,
            ring = Color.WHITE, track = Color.parseColor("#33FFFFFF"),
            deco = 0x2EFFFFFF,
        )
        else -> Pal( // ảnh nền
            ink = Color.WHITE, soft = Color.parseColor("#FFE4EC"), accent = Color.WHITE,
            rootBg = 0, chipBg = R.drawable.w_chip_photo, ovalBg = R.drawable.w_oval_photo,
            dotOn = R.drawable.w_dot_on_light, dotOff = R.drawable.w_dot_off_dark, dotToday = R.drawable.w_dot_today_light,
            dotOnText = Color.parseColor("#A31548"),
            btnOn = R.drawable.w_chip_white, btnOnText = Color.parseColor("#A31548"), btnOffBg = R.drawable.w_chip_photo,
            ring = Color.WHITE, track = Color.parseColor("#55FFFFFF"),
            deco = 0,
        )
    }

    private class Data(c: Context) {
        val ctx: Context = Lang.wrap(c)
        val p = arrayOf(Store.person(ctx, 0), Store.person(ctx, 1))
        val start = Store.start(ctx)
        val style = Store.widgetStyle(ctx)
        val photo: Bitmap? by lazy { Photo.loadBg(ctx) }
        val streak = Streak.state(ctx)
        private val avCache = HashMap<Int, Array<Bitmap>>()
        fun avatars(ring: Int): Array<Bitmap> = avCache.getOrPut(ring) {
            Array(2) { Photo.circle(Photo.loadAvatar(ctx, it), 128, Info.initial(p[it]), p[it].gender, ring) }
        }
        val names: String get() = Info.name(ctx, 0, p[0]) + " & " + Info.name(ctx, 1, p[1])
        val days: String get() = start?.let { Milestones.daysTogether(it).toString() } ?: "♥"
    }

    fun refresh(c: Context) {
        val m = AppWidgetManager.getInstance(c)
        val jobs = Kind.values().map { it to m.getAppWidgetIds(ComponentName(c, it.cls)) }.filter { it.second.isNotEmpty() }
        if (jobs.isEmpty()) return
        val d = Data(c)
        for ((k, ids) in jobs) for (id in ids) m.updateAppWidget(id, build(d, m, id, k))
    }

    fun update(c: Context, m: AppWidgetManager, id: Int, k: Kind) {
        m.updateAppWidget(id, build(Data(c), m, id, k))
    }

    /** Xin launcher ghim widget ra màn hình chính. Trả về false nếu launcher không hỗ trợ. */
    fun pin(c: Context, k: Kind): Boolean {
        val m = AppWidgetManager.getInstance(c)
        if (!m.isRequestPinAppWidgetSupported) return false
        return m.requestPinAppWidget(ComponentName(c, k.cls), null, null)
    }

    private fun pending(c: Context, action: String, code: Int): PendingIntent =
        PendingIntent.getBroadcast(
            c, code, Intent(c, StreakWidget::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun daysSize(text: String, base: Int): Float = when {
        text.length <= 3 -> base.toFloat()
        text.length == 4 -> base * 0.82f
        else -> base * 0.66f
    }

    private fun build(d: Data, m: AppWidgetManager, id: Int, k: Kind): RemoteViews {
        val c = d.ctx
        val v = RemoteViews(c.packageName, k.layout)
        val o = m.getAppWidgetOptions(id)
        val wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, k.defW)
        val hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, k.defH)

        // Khung ảnh luôn dùng ảnh nền; các widget khác theo kiểu người dùng chọn. Chưa có ảnh thì dùng nền hồng đậm.
        var style = if (k == Kind.PHOTO) Store.STYLE_PHOTO else d.style
        if (style == Store.STYLE_PHOTO && d.photo == null) style = Store.STYLE_FILLED
        val pal = palette(c, style)

        // Luôn đặt lại mọi thuộc tính (launcher có thể giữ trạng thái cũ của cùng một layout).
        v.setInt(R.id.w_root, "setBackgroundResource", pal.rootBg)
        if (style == Store.STYLE_PHOTO) {
            v.setViewVisibility(R.id.w_bg, View.VISIBLE)
            v.setImageViewBitmap(R.id.w_bg, WidgetArt.background(c, wDp, hDp, d.photo!!))
        } else {
            v.setViewVisibility(R.id.w_bg, View.GONE)
        }
        if (k.hasDeco()) {
            v.setViewVisibility(R.id.w_deco, if (pal.deco == 0) View.GONE else View.VISIBLE)
            if (pal.deco != 0) v.setImageViewBitmap(R.id.w_deco, WidgetArt.heart(pal.deco, 200))
        }
        val av = d.avatars(pal.ring)
        fun txt(viewId: Int, t: CharSequence, color: Int) {
            v.setTextViewText(viewId, t)
            v.setTextColor(viewId, color)
        }
        fun chip(viewId: Int) {
            txt(viewId, "🔥 ${d.streak.current}", pal.ink)
            v.setInt(viewId, "setBackgroundResource", pal.chipBg)
        }
        fun days(viewId: Int, base: Int) {
            txt(viewId, d.days, pal.ink)
            v.setTextViewTextSize(viewId, TypedValue.COMPLEX_UNIT_SP, daysSize(d.days, base))
        }
        val label = if (d.start == null) c.getString(R.string.tap_setup) else c.getString(R.string.days_together)

        when (k) {
            Kind.SMALL -> {
                v.setImageViewBitmap(R.id.w_av_a, av[0]); v.setImageViewBitmap(R.id.w_av_b, av[1])
                days(R.id.w_days, 34)
                txt(R.id.w_label, label, pal.soft)
            }
            Kind.WIDE -> {
                v.setImageViewBitmap(R.id.w_av_a, av[0]); v.setImageViewBitmap(R.id.w_av_b, av[1])
                days(R.id.w_days, 44)
                txt(R.id.w_label, label, pal.soft)
                val since = d.start?.let { c.getString(R.string.since, it.format(Milestones.fmt)) } ?: ""
                txt(R.id.w_since, since, pal.accent)
                v.setViewVisibility(R.id.w_since, if (since.isEmpty()) View.GONE else View.VISIBLE)
                txt(R.id.w_names, d.names, pal.ink)
                val meta = listOf(Info.short(c, d.p[0]), Info.short(c, d.p[1])).filter { it.isNotEmpty() }.joinToString("  ♥  ")
                txt(R.id.w_meta, meta, pal.soft)
                v.setViewVisibility(R.id.w_meta, if (meta.isEmpty()) View.GONE else View.VISIBLE)
                txt(R.id.w_msg, Greetings.get(c).body, pal.ink)
            }
            Kind.BAR -> {
                v.setImageViewBitmap(R.id.w_av_a, av[0]); v.setImageViewBitmap(R.id.w_av_b, av[1])
                days(R.id.w_days, 24)
                txt(R.id.w_label, label, pal.soft)
                chip(R.id.w_chip)
            }
            Kind.PHOTO -> {
                v.setImageViewBitmap(R.id.w_av_a, av[0]); v.setImageViewBitmap(R.id.w_av_b, av[1])
                days(R.id.w_days, 54)
                txt(R.id.w_label, label, pal.soft)
                txt(R.id.w_names, d.names, pal.ink)
                chip(R.id.w_chip)
            }
            Kind.QUOTE -> {
                val g = Greetings.get(c)
                txt(R.id.w_title, g.title, pal.accent)
                txt(R.id.w_msg, g.body, pal.ink)
                chip(R.id.w_chip)
                txt(R.id.w_refresh, "↻", pal.ink)
                v.setInt(R.id.w_refresh, "setBackgroundResource", pal.ovalBg)
                v.setOnClickPendingIntent(R.id.w_refresh, pending(c, ACTION_NEXT, 2))
            }
            Kind.STREAK -> streak(v, c, d, pal) { id, t, col -> txt(id, t, col) }
            Kind.COUNTDOWN -> {
                val u = Milestones.upcoming(c, d.start, d.p.toList(), 1).firstOrNull()
                val px = (68 * c.resources.displayMetrics.density).toInt().coerceIn(60, 220)
                if (u == null) {
                    v.setImageViewBitmap(R.id.w_ring, WidgetArt.ring(px, 0f, pal.track, pal.accent))
                    txt(R.id.w_cd_num, "♥", pal.ink)
                    txt(R.id.w_cd_unit, "", pal.soft)
                    txt(R.id.w_label, c.getString(R.string.tap_setup), pal.ink)
                } else {
                    val frac = 1f - (u.left.toFloat() / u.span).coerceIn(0f, 1f)
                    v.setImageViewBitmap(R.id.w_ring, WidgetArt.ring(px, frac, pal.track, pal.accent))
                    if (u.left == 0) {
                        txt(R.id.w_cd_num, "🎉", pal.ink)
                        txt(R.id.w_cd_unit, c.getString(R.string.today), pal.soft)
                    } else {
                        txt(R.id.w_cd_num, u.left.toString(), pal.ink)
                        txt(R.id.w_cd_unit, c.getString(R.string.unit_days), pal.soft)
                    }
                    txt(R.id.w_label, u.label, pal.ink)
                }
            }
        }

        val open = PendingIntent.getActivity(
            c, 0, Intent(c, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        v.setOnClickPendingIntent(R.id.w_root, open)
        return v
    }

    private fun Kind.hasDeco() = this == Kind.SMALL || this == Kind.WIDE || this == Kind.STREAK || this == Kind.QUOTE || this == Kind.PHOTO

    private val DOT_TEXT = intArrayOf(R.id.w_dd0, R.id.w_dd1, R.id.w_dd2, R.id.w_dd3, R.id.w_dd4, R.id.w_dd5, R.id.w_dd6)
    private val DOT_LABEL = intArrayOf(R.id.w_dl0, R.id.w_dl1, R.id.w_dl2, R.id.w_dl3, R.id.w_dl4, R.id.w_dl5, R.id.w_dl6)

    private fun streak(v: RemoteViews, c: Context, d: Data, pal: Pal, txt: (Int, CharSequence, Int) -> Unit) {
        val st = d.streak
        txt(R.id.w_streak, st.current.toString(), pal.ink)
        txt(R.id.w_label, c.getString(if (st.current > 0) R.string.streak_unit else R.string.streak_unit_none), pal.soft)
        txt(R.id.w_best, c.getString(R.string.streak_best_fmt, st.best), pal.accent)
        val letters = c.resources.getStringArray(R.array.week_short)
        for (i in 0..6) {
            val on = st.week[i]
            val bg = when {
                on -> pal.dotOn
                i == st.todayIndex -> pal.dotToday
                else -> pal.dotOff
            }
            txt(DOT_LABEL[i], letters[i], if (i == st.todayIndex) pal.ink else pal.soft)
            txt(DOT_TEXT[i], if (on) "♥" else "", pal.dotOnText)
            v.setInt(DOT_TEXT[i], "setBackgroundResource", bg)
        }
        if (st.checkedToday) {
            txt(R.id.w_checkin, c.getString(R.string.streak_done_btn), pal.ink)
            v.setInt(R.id.w_checkin, "setBackgroundResource", pal.btnOffBg)
        } else {
            txt(R.id.w_checkin, c.getString(R.string.streak_btn), pal.btnOnText)
            v.setInt(R.id.w_checkin, "setBackgroundResource", pal.btnOn)
        }
        v.setOnClickPendingIntent(R.id.w_checkin, pending(c, ACTION_CHECKIN, 1))
    }
}

/** Widget cập nhật khi qua ngày mới, đổi giờ/múi giờ, đổi kích thước hoặc khi người dùng sửa dữ liệu. */
open class BaseWidget(private val kind: Widgets.Kind) : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = Widgets.refresh(c)

    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(c, m, id, newOptions)
        Widgets.update(c, m, id, kind)
    }

    override fun onReceive(c: Context, i: Intent) {
        when (i.action) {
            Widgets.ACTION_CHECKIN -> { Streak.checkIn(c); return }
            Widgets.ACTION_NEXT -> { Store.bumpShift(c, LocalDate.now()); Widgets.refresh(c); return }
        }
        super.onReceive(c, i)
        when (i.action) {
            Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> Widgets.refresh(c)
        }
    }
}

class WideWidget : BaseWidget(Widgets.Kind.WIDE)
class SmallWidget : BaseWidget(Widgets.Kind.SMALL)
class StreakWidget : BaseWidget(Widgets.Kind.STREAK)
class QuoteWidget : BaseWidget(Widgets.Kind.QUOTE)
class CountdownWidget : BaseWidget(Widgets.Kind.COUNTDOWN)
class BarWidget : BaseWidget(Widgets.Kind.BAR)
class PhotoWidget : BaseWidget(Widgets.Kind.PHOTO)
