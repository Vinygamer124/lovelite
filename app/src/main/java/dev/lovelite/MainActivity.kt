package dev.lovelite

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import java.time.LocalDate
import com.google.android.material.R as MR

class MainActivity : BaseActivity() {
    private companion object {
        const val REQ_BG = 1
        const val REQ_EXPORT = 2
        const val REQ_IMPORT = 3
        const val REQ_AV = 4 // 4 = bạn, 5 = người ấy
        val DOT_LABEL = intArrayOf(R.id.sk_l0, R.id.sk_l1, R.id.sk_l2, R.id.sk_l3, R.id.sk_l4, R.id.sk_l5, R.id.sk_l6)
        val DOT = intArrayOf(R.id.sk_d0, R.id.sk_d1, R.id.sk_d2, R.id.sk_d3, R.id.sk_d4, R.id.sk_d5, R.id.sk_d6)
    }

    private lateinit var subWidgets: TextView
    private lateinit var subStyle: TextView
    private lateinit var subLang: TextView
    private lateinit var subPin: TextView

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        setContentView(R.layout.activity_main)

        findViewById<View>(R.id.btn_info).setOnClickListener { startActivity(Intent(this, InfoActivity::class.java)) }
        findViewById<View>(R.id.btn_photo).setOnClickListener { pickImage(REQ_BG) }
        findViewById<View>(R.id.btn_diary).setOnClickListener { startActivity(Intent(this, DiaryActivity::class.java)) }
        findViewById<View>(R.id.btn_share_card).setOnClickListener { startActivity(Intent(this, ShareActivity::class.java)) }
        findViewById<View>(R.id.col_a).setOnClickListener { pickImage(REQ_AV) }
        findViewById<View>(R.id.col_b).setOnClickListener { pickImage(REQ_AV + 1) }
        findViewById<View>(R.id.btn_checkin).setOnClickListener { checkIn() }
        findViewById<View>(R.id.btn_greet_more).setOnClickListener {
            Store.bumpShift(this, LocalDate.now())
            renderGreeting()
            Widgets.refresh(this)
        }
        buildOptions()
    }

    override fun onStart() {
        super.onStart()
        if (!Guard.check(this)) render()
    }

    override fun onPause() { super.onPause(); Guard.touch() }

    private fun pickImage(req: Int) {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
        }, req)
    }

    private fun attrColor(view: View, attr: Int) = MaterialColors.getColor(view, attr)

    // ---------- Danh sách tuỳ chọn ----------

    private fun addRow(parent: LinearLayout, icon: Int, title: Int, onClick: () -> Unit): TextView {
        val row = layoutInflater.inflate(R.layout.row_option, parent, false)
        row.findViewById<ImageView>(R.id.o_icon).setImageResource(icon)
        row.findViewById<TextView>(R.id.o_title).setText(title)
        row.setOnClickListener { onClick() }
        parent.addView(row)
        return row.findViewById(R.id.o_sub)
    }

    private fun setSub(tv: TextView, text: String) {
        tv.text = text
        tv.visibility = if (text.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun buildOptions() {
        val list = findViewById<LinearLayout>(R.id.list_options)
        list.removeAllViews()
        subWidgets = addRow(list, R.drawable.ic_widgets, R.string.row_add_widget) { chooseWidget() }
        subStyle = addRow(list, R.drawable.ic_palette, R.string.row_widget_style) { chooseStyle() }
        subLang = addRow(list, R.drawable.ic_language, R.string.lang_title) { chooseLang() }
        subPin = addRow(list, R.drawable.ic_lock, R.string.btn_pin) { editPin() }
        addRow(list, R.drawable.ic_backup, R.string.btn_export) {
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"
                putExtra(Intent.EXTRA_TITLE, "lovelite-backup.json")
            }, REQ_EXPORT)
        }
        addRow(list, R.drawable.ic_restore, R.string.btn_import) {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
            }, REQ_IMPORT)
        }
    }

    // ---------- Vẽ màn hình ----------

    private fun render() {
        val start = Store.start(this)
        val people = listOf(Store.person(this, 0), Store.person(this, 1))

        renderHero(start)
        bind(0, people[0], R.id.av_a, R.id.name_a, R.id.meta_a, R.id.zodiac_a)
        bind(1, people[1], R.id.av_b, R.id.name_b, R.id.meta_b, R.id.zodiac_b)
        renderStreak()
        renderGreeting()
        renderUpcoming(start, people)

        setSub(subWidgets, getString(R.string.row_add_widget_sub))
        setSub(subStyle, getString(when (Store.widgetStyle(this)) {
            Store.STYLE_FILLED -> R.string.style_filled
            Store.STYLE_PHOTO -> R.string.style_photo
            else -> R.string.style_tonal
        }))
        setSub(subLang, getString(if (Store.lang(this) == "en") R.string.lang_en else R.string.lang_vi))
        setSub(subPin, getString(if (Store.hasPin(this)) R.string.pin_on else R.string.pin_off))
    }

    private fun renderHero(start: LocalDate?) {
        val hero = findViewById<MaterialCardView>(R.id.hero)
        val photo = Photo.loadBg(this)
        val hasPhoto = photo != null
        findViewById<ImageView>(R.id.bg).setImageBitmap(photo)
        findViewById<View>(R.id.scrim).visibility = if (hasPhoto) View.VISIBLE else View.GONE
        findViewById<View>(R.id.hero_deco).visibility = if (hasPhoto) View.GONE else View.VISIBLE

        val fg = if (hasPhoto) Color.WHITE else attrColor(hero, MR.attr.colorOnPrimaryContainer)
        val days = findViewById<TextView>(R.id.days)
        days.text = start?.let { Milestones.daysTogether(it).toString() } ?: "♥"
        days.setTextColor(fg)
        findViewById<TextView>(R.id.days_label).apply {
            text = if (start == null) getString(R.string.tap_setup) else getString(R.string.days_together)
            setTextColor(fg)
        }
        findViewById<TextView>(R.id.since).apply {
            val t = start?.let { getString(R.string.since, it.format(Milestones.fmt)) } ?: ""
            text = t
            visibility = if (t.isEmpty()) View.GONE else View.VISIBLE
            setBackgroundResource(if (hasPhoto) R.drawable.bg_chip_photo else R.drawable.bg_chip)
            setTextColor(if (hasPhoto) Color.WHITE else attrColor(hero, MR.attr.colorOnSecondaryContainer))
        }
    }

    private fun bind(i: Int, p: Person, av: Int, name: Int, meta: Int, zod: Int) {
        val ring = MaterialColors.getColor(this, MR.attr.colorSurfaceContainerLow, Color.WHITE)
        findViewById<ImageView>(av).setImageBitmap(
            Photo.circle(Photo.loadAvatar(this, i), dp(88), Info.initial(p), p.gender, ring)
        )
        findViewById<TextView>(name).text = Info.name(this, i, p)
        fun set(id: Int, t: String) = findViewById<TextView>(id).apply {
            text = t
            visibility = if (t.isEmpty()) View.GONE else View.VISIBLE
        }
        set(meta, Info.meta(this, p))
        set(zod, Info.zodiac(this, p))
    }

    private fun renderStreak() {
        val st = Streak.state(this)
        findViewById<TextView>(R.id.sk_count).text = st.current.toString()
        findViewById<TextView>(R.id.sk_label).setText(if (st.current > 0) R.string.streak_unit else R.string.streak_unit_none)
        findViewById<TextView>(R.id.sk_best).text = getString(R.string.streak_best_fmt, st.best)
        val letters = resources.getStringArray(R.array.week_short)
        for (i in 0..6) {
            findViewById<TextView>(DOT_LABEL[i]).text = letters[i]
            findViewById<TextView>(DOT[i]).apply {
                val on = st.week[i]
                text = if (on) "♥" else ""
                setBackgroundResource(
                    when {
                        on -> R.drawable.dot_on
                        i == st.todayIndex -> R.drawable.dot_today
                        else -> R.drawable.dot_off
                    }
                )
            }
        }
        findViewById<MaterialButton>(R.id.btn_checkin).apply {
            setText(if (st.checkedToday) R.string.btn_checked else R.string.btn_checkin)
            isEnabled = !st.checkedToday
        }
    }

    private fun checkIn() {
        if (Streak.state(this).checkedToday) return
        val st = Streak.checkIn(this)
        render()
        Snackbar.make(findViewById(R.id.root), getString(R.string.checkin_ok, st.current), Snackbar.LENGTH_SHORT).show()
    }

    private fun renderGreeting() {
        val g = Greetings.get(this)
        val card = findViewById<MaterialCardView>(R.id.card_greet)
        val (bgAttr, fgAttr) = when {
            g.fire -> MR.attr.colorTertiaryContainer to MR.attr.colorOnTertiaryContainer
            g.special -> MR.attr.colorPrimaryContainer to MR.attr.colorOnPrimaryContainer
            else -> MR.attr.colorSecondaryContainer to MR.attr.colorOnSecondaryContainer
        }
        val fg = attrColor(card, fgAttr)
        card.setCardBackgroundColor(attrColor(card, bgAttr))
        findViewById<TextView>(R.id.greet_title).apply { text = g.title; setTextColor(fg) }
        findViewById<TextView>(R.id.greet_msg).apply { text = g.body; setTextColor(fg) }
        findViewById<MaterialButton>(R.id.btn_greet_more).apply {
            visibility = if (g.special) View.GONE else View.VISIBLE
            setTextColor(fg)
            iconTint = ColorStateList.valueOf(fg)
        }
    }

    private fun renderUpcoming(start: LocalDate?, people: List<Person>) {
        val list = findViewById<LinearLayout>(R.id.list_upcoming)
        list.removeAllViews()
        val items = Milestones.upcoming(this, start, people)
        if (items.isEmpty()) {
            list.addView(TextView(this).apply {
                text = getString(R.string.upcoming_empty)
                setTextColor(attrColor(list, MR.attr.colorOnSurfaceVariant)); textSize = 14f
                setPadding(dp(16), dp(14), dp(16), dp(14))
            })
        }
        for (u in items) {
            val row = layoutInflater.inflate(R.layout.item_upcoming, list, false)
            row.findViewById<TextView>(R.id.u_icon).text = if (u.birthday) "🎂" else "♥"
            row.findViewById<TextView>(R.id.u_label).text = u.label
            row.findViewById<TextView>(R.id.u_date).text = u.date.format(Milestones.fmt)
            row.findViewById<TextView>(R.id.u_when).text = u.whenText
            list.addView(row)
        }
    }

    // ---------- Hộp thoại ----------

    private fun chooseWidget() {
        val kinds = Widgets.Kind.values()
        MaterialAlertDialogBuilder(this).setTitle(R.string.widget_pick_title)
            .setItems(Array(kinds.size) { getString(kinds[it].nameRes) }) { _, i ->
                if (!Widgets.pin(this, kinds[i])) {
                    MaterialAlertDialogBuilder(this).setMessage(R.string.widget_pin_unsupported)
                        .setPositiveButton(android.R.string.ok, null).show()
                }
            }.show()
    }

    private fun chooseStyle() {
        val cur = Store.widgetStyle(this)
        val names = arrayOf(getString(R.string.style_tonal), getString(R.string.style_filled), getString(R.string.style_photo))
        MaterialAlertDialogBuilder(this).setTitle(R.string.row_widget_style)
            .setSingleChoiceItems(names, cur) { d, which ->
                d.dismiss()
                Store.setWidgetStyle(this, which)
                Widgets.refresh(this)
                render()
            }.show()
    }

    private fun chooseLang() {
        val cur = if (Store.lang(this) == "en") 1 else 0
        MaterialAlertDialogBuilder(this).setTitle(R.string.lang_title)
            .setSingleChoiceItems(arrayOf(getString(R.string.lang_vi), getString(R.string.lang_en)), cur) { d, which ->
                d.dismiss()
                if (which != cur) {
                    Store.setLang(this, if (which == 1) "en" else "vi")
                    Widgets.refresh(this)
                    recreate()
                }
            }.show()
    }

    private fun editPin() {
        val v = layoutInflater.inflate(R.layout.dialog_pin, null)
        val et = v.findViewById<EditText>(R.id.pin_input)
        MaterialAlertDialogBuilder(this).setTitle(R.string.btn_pin).setView(v)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val p = et.text.toString()
                if (p.isEmpty() || p.length in 4..8) { Store.setPin(this, p); Guard.touch(); toast(R.string.saved); render() }
                else toast(R.string.failed)
            }
            .setNegativeButton(android.R.string.cancel, null).show()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (res != RESULT_OK) return
        val uri: Uri = data?.data ?: return
        when (req) {
            REQ_BG -> Thread {
                val ok = Photo.saveBg(this, uri)
                runOnUiThread { if (ok) { render(); Widgets.refresh(this) } else toast(R.string.failed) }
            }.start()
            REQ_AV, REQ_AV + 1 -> Thread {
                val ok = Photo.saveAvatar(this, req - REQ_AV, uri)
                runOnUiThread { if (ok) { render(); Widgets.refresh(this) } else toast(R.string.failed) }
            }.start()
            REQ_EXPORT -> try {
                contentResolver.openOutputStream(uri)?.use { it.write(Store.export(this).toByteArray()) }
                toast(R.string.saved)
            } catch (e: Exception) { toast(R.string.failed) }
            REQ_IMPORT -> try {
                val json = contentResolver.openInputStream(uri)?.use { String(it.readBytes()) } ?: ""
                if (Store.import(this, json)) { render(); toast(R.string.saved) } else toast(R.string.failed)
            } catch (e: Exception) { toast(R.string.failed) }
        }
    }
}
