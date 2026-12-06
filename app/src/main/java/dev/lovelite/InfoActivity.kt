package dev.lovelite

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.color.MaterialColors
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import com.google.android.material.R as MR

/** Màn hình nhập thông tin hai người: ảnh đại diện, tên, giới tính, ngày sinh và ngày bắt đầu yêu. */
class InfoActivity : BaseActivity() {
    private inner class Form(val i: Int, val root: View) {
        val avatar: ImageView = root.findViewById(R.id.f_avatar)
        val name: TextInputEditText = root.findViewById(R.id.f_name)
        val birthEdit: TextInputEditText = root.findViewById(R.id.f_birth)
        val birthTil: TextInputLayout = root.findViewById(R.id.f_birth_til)
        val hint: TextView = root.findViewById(R.id.f_hint)
        val group: MaterialButtonToggleGroup = root.findViewById(R.id.f_gender)
        val genderIds = listOf(1 to R.id.g_male, 2 to R.id.g_female, 3 to R.id.g_other)
        var gender = 0
        var birth: LocalDate? = null
        var syncing = false

        fun show() {
            val p = Person(name.text.toString(), gender, birth)
            val ring = MaterialColors.getColor(this@InfoActivity, MR.attr.colorSurfaceContainerLow, Color.WHITE)
            avatar.setImageBitmap(Photo.circle(Photo.loadAvatar(this@InfoActivity, i), dp(96), Info.initial(p), gender, ring))
            birthEdit.setText(birth?.format(Milestones.fmt) ?: "")
            birthTil.setEndIconDrawable(if (birth == null) R.drawable.ic_event else R.drawable.ic_close)
            val h = listOf(Info.meta(this@InfoActivity, p.copy(gender = 0)), Info.zodiac(this@InfoActivity, p))
                .filter { it.isNotEmpty() }.joinToString(" · ")
            hint.text = h
            hint.visibility = if (h.isEmpty()) View.GONE else View.VISIBLE
            syncing = true
            val id = genderIds.firstOrNull { it.first == gender }?.second
            if (id == null) group.clearChecked() else group.check(id)
            syncing = false
        }
    }

    private val forms = ArrayList<Form>()
    private var start: LocalDate? = null

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        setContentView(R.layout.activity_info)
        findViewById<MaterialToolbar>(R.id.toolbar).apply {
            setTitle(R.string.edit_info)
            setNavigationOnClickListener { finish() }
        }

        val host = findViewById<LinearLayout>(R.id.forms)
        for (i in 0..1) {
            val v = layoutInflater.inflate(R.layout.view_person_form, host, false)
            v.isSaveFromParentEnabled = false // hai form dùng chung id con
            host.addView(v)
            val f = Form(i, v)
            val p = Store.person(this, i)
            v.findViewById<TextView>(R.id.f_title).setText(if (i == 0) R.string.form_you else R.string.form_partner)
            f.name.setText(p.name)
            f.gender = p.gender
            f.birth = p.birth
            f.avatar.setOnClickListener {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"
                }, 10 + i)
            }
            f.name.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                override fun afterTextChanged(e: android.text.Editable?) { if (Store.avatarMissing(this@InfoActivity, i)) f.show() }
            })
            val pickBirth = { pickDate(f.birth ?: LocalDate.of(2000, 1, 1), true) { f.birth = it; f.show() } }
            f.birthEdit.setOnClickListener { pickBirth() }
            f.birthTil.setEndIconOnClickListener { if (f.birth == null) pickBirth() else { f.birth = null; f.show() } }
            f.group.addOnButtonCheckedListener { _, id, checked ->
                if (f.syncing) return@addOnButtonCheckedListener
                val g = f.genderIds.firstOrNull { it.second == id }?.first ?: 0
                if (checked) f.gender = g else if (f.gender == g) f.gender = 0
                f.show()
            }
            f.show()
            forms += f
        }

        start = Store.start(this)
        val sv = findViewById<TextInputEditText>(R.id.f_start)
        val til = findViewById<TextInputLayout>(R.id.til_start)
        fun showStart() { sv.setText(start?.format(Milestones.fmt) ?: "") }
        showStart()
        val pickStart = { pickDate(start ?: LocalDate.now(), false) { start = it; showStart() } }
        sv.setOnClickListener { pickStart() }
        til.setEndIconOnClickListener { pickStart() }

        findViewById<MaterialButton>(R.id.btn_save).setOnClickListener {
            val ps = forms.map { Person(it.name.text.toString().trim(), it.gender, it.birth) }
            Store.saveInfo(this, ps[0], ps[1], start)
            toast(R.string.saved)
            finish()
        }
    }

    override fun onStart() {
        super.onStart()
        if (Guard.check(this)) return
    }

    override fun onPause() { super.onPause(); Guard.touch() }

    private fun pickDate(cur: LocalDate, past: Boolean, done: (LocalDate) -> Unit) {
        val constraints = CalendarConstraints.Builder().apply {
            if (past) setValidator(DateValidatorPointBackward.now())
        }.build()
        val picker = MaterialDatePicker.Builder.datePicker()
            .setSelection(cur.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
            .setCalendarConstraints(constraints)
            .build()
        picker.addOnPositiveButtonClickListener { ms ->
            done(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate())
        }
        picker.show(supportFragmentManager, "date")
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        val uri = data?.data ?: return
        if (res != RESULT_OK || req !in 10..11) return
        val i = req - 10
        Thread {
            val ok = Photo.saveAvatar(this, i, uri)
            runOnUiThread { if (ok) { forms[i].show(); Widgets.refresh(this) } else toast(R.string.failed) }
        }.start()
    }
}
