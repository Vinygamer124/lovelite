package dev.lovelite

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import java.io.File
import java.time.LocalDate
import kotlin.math.max

/** Vẽ "thẻ chuyện tình" 1080x1350 để lưu/chia sẻ, và các hàm lưu/chia sẻ file ảnh. */
object ShareCard {
    const val W = 1080
    const val H = 1350

    private class Look(
        val ink: Int, val soft: Int, val accent: Int, val chip: Int, val chipText: Int,
        val ring: Int, val deco: Int, val badgeText: Int,
    )

    private fun look(style: Int) = when (style) {
        Store.STYLE_TONAL -> Look(
            ink = Color.parseColor("#3A1220"), soft = Color.parseColor("#7D4A5A"), accent = Color.parseColor("#B0214F"),
            chip = Color.parseColor("#FFC9D7"), chipText = Color.parseColor("#3A1220"),
            ring = Color.parseColor("#FFE6EC"), deco = 0x2EB0214F, badgeText = Color.WHITE,
        )
        Store.STYLE_FILLED -> Look(
            ink = Color.WHITE, soft = Color.parseColor("#FFD9E2"), accent = Color.WHITE,
            chip = Color.parseColor("#33FFFFFF"), chipText = Color.WHITE,
            ring = Color.WHITE, deco = 0x2EFFFFFF, badgeText = Color.parseColor("#A31548"),
        )
        else -> Look(
            ink = Color.WHITE, soft = Color.parseColor("#FFE4EC"), accent = Color.WHITE,
            chip = Color.parseColor("#55000000"), chipText = Color.WHITE,
            ring = Color.WHITE, deco = 0, badgeText = Color.parseColor("#A31548"),
        )
    }

    private fun font(c: Context, id: Int, fallback: Typeface): Typeface = ResourcesCompat.getFont(c, id) ?: fallback

    fun render(ctx: Context, style: Int, showStreak: Boolean): Bitmap {
        val c = Lang.wrap(ctx)
        val photo = if (style == Store.STYLE_PHOTO) Photo.loadBg(c) else null
        val eff = if (style == Store.STYLE_PHOTO && photo == null) Store.STYLE_FILLED else style
        val lk = look(eff)
        val bold = font(c, R.font.sf_pro_bold, Typeface.DEFAULT_BOLD)
        val semi = font(c, R.font.sf_pro_semibold, Typeface.DEFAULT_BOLD)
        val medium = font(c, R.font.sf_pro_medium, Typeface.DEFAULT)
        val regular = font(c, R.font.sf_pro_regular, Typeface.DEFAULT)

        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val full = RectF(0f, 0f, W.toFloat(), H.toFloat())

        // Nền
        when {
            photo != null -> {
                val sh = BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                val s = max(W / photo.width.toFloat(), H / photo.height.toFloat())
                val m = Matrix()
                m.setScale(s, s)
                m.postTranslate((W - photo.width * s) / 2f, (H - photo.height * s) / 2f)
                sh.setLocalMatrix(m)
                p.shader = sh
                cv.drawRect(full, p)
                p.shader = LinearGradient(0f, 0f, 0f, H.toFloat(), Color.parseColor("#33000000"), Color.parseColor("#B3000000"), Shader.TileMode.CLAMP)
                cv.drawRect(full, p)
            }
            eff == Store.STYLE_FILLED -> {
                p.shader = LinearGradient(0f, 0f, W.toFloat(), H.toFloat(), Color.parseColor("#D6336C"), Color.parseColor("#8E1342"), Shader.TileMode.CLAMP)
                cv.drawRect(full, p)
            }
            else -> {
                p.shader = LinearGradient(0f, 0f, 0f, H.toFloat(), Color.parseColor("#FFF3F6"), Color.parseColor("#FFCFDC"), Shader.TileMode.CLAMP)
                cv.drawRect(full, p)
            }
        }
        p.shader = null
        if (lk.deco != 0) {
            val heart = WidgetArt.heart(lk.deco, 900)
            cv.drawBitmap(heart, W - 620f, H - 640f, null)
            heart.recycle()
        }

        val cx = W / 2f
        fun textAt(t: String, y: Float, size: Float, tf: Typeface, color: Int, maxW: Float = W - 140f) {
            p.typeface = tf; p.color = color; p.textAlign = Paint.Align.CENTER; p.textSize = size
            val w = p.measureText(t)
            if (w > maxW) p.textSize = size * maxW / w
            cv.drawText(t, cx, y, p)
        }
        fun chip(t: String, cy: Float, size: Float) {
            p.typeface = semi; p.textSize = size
            val w = p.measureText(t)
            val padX = size * 1.1f
            val r = RectF(cx - w / 2 - padX, cy - size * 1.0f, cx + w / 2 + padX, cy + size * 0.55f)
            p.color = lk.chip
            cv.drawRoundRect(r, r.height() / 2, r.height() / 2, p)
            p.color = lk.chipText; p.textAlign = Paint.Align.CENTER
            cv.drawText(t, cx, cy, p)
        }

        // Hai ảnh đại diện chồng nhẹ và trái tim ở giữa
        val d = 300
        val av = Array(2) { Photo.circle(Photo.loadAvatar(c, it), d, Info.initial(Store.person(c, it)), Store.person(c, it).gender, lk.ring) }
        cv.drawBitmap(av[0], cx - d + 50f, 120f, null)
        cv.drawBitmap(av[1], cx - 50f, 120f, null)
        p.color = lk.ring
        cv.drawCircle(cx, 120f + d - 10f, 62f, p)
        p.color = lk.accent.let { if (eff == Store.STYLE_TONAL) it else Color.WHITE }
        cv.drawCircle(cx, 120f + d - 10f, 52f, p)
        p.typeface = bold; p.textSize = 60f; p.textAlign = Paint.Align.CENTER; p.color = lk.badgeText
        cv.drawText("♥", cx, 120f + d + 10f, p)

        // Tên
        val n0 = Info.name(c, 0, Store.person(c, 0))
        val n1 = Info.name(c, 1, Store.person(c, 1))
        textAt("$n0 & $n1", 600f, 66f, semi, lk.ink, W - 160f)

        // Số ngày
        val start = Store.start(c)
        val days = start?.let { Milestones.daysTogether(it).toString() } ?: "♥"
        val size = when { days.length <= 3 -> 340f; days.length == 4 -> 280f; else -> 220f }
        textAt(days, 930f, size, bold, lk.ink)
        textAt(if (start == null) c.getString(R.string.tap_setup) else c.getString(R.string.days_together), 1010f, 58f, medium, lk.soft)

        var y = 1110f
        if (start != null) { chip(c.getString(R.string.since, start.format(Milestones.fmt)), y, 40f); y += 96f }
        val st = Streak.state(c)
        if (showStreak && st.current > 0) chip("🔥 " + c.getString(R.string.card_streak, st.current), y, 40f)

        textAt(c.getString(R.string.card_footer), 1306f, 32f, regular, lk.soft)
        return bmp
    }

    private fun fileName() = "lovelite-" + LocalDate.now().toString() + ".png"

    /** Ghi ảnh ra file tạm trong cache và trả về Uri để chia sẻ. */
    fun cacheForShare(c: Context, b: Bitmap): Uri {
        val dir = File(c.cacheDir, "share").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val f = File(dir, fileName())
        f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return FileProvider.getUriForFile(c, c.packageName + ".fileprovider", f)
    }

    val needsPicker: Boolean get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
    fun suggestedName() = fileName()

    /** Android 10+: lưu thẳng vào Thư viện ảnh (Pictures/NgayYeuLite), không cần quyền. */
    fun saveToGallery(c: Context, b: Bitmap): Boolean {
        if (needsPicker) return false
        return try {
            val v = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName())
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/NgayYeuLite")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = c.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return false
            c.contentResolver.openOutputStream(uri)?.use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: return false
            v.clear()
            v.put(MediaStore.Images.Media.IS_PENDING, 0)
            c.contentResolver.update(uri, v, null, null)
            true
        } catch (e: Exception) { false }
    }
}
