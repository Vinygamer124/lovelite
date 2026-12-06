package dev.lovelite

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.ImageView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.snackbar.Snackbar

/** Xem trước "thẻ chuyện tình", chọn kiểu nền rồi lưu vào thư viện ảnh hoặc chia sẻ. */
class ShareActivity : BaseActivity() {
    private companion object { const val REQ_SAVE = 21 }

    private var style = Store.STYLE_TONAL
    private var bmp: Bitmap? = null
    private var gen = 0
    private lateinit var preview: ImageView
    private lateinit var streakSwitch: MaterialSwitch

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        setContentView(R.layout.activity_share)
        findViewById<MaterialToolbar>(R.id.toolbar).apply {
            setTitle(R.string.share_title)
            setNavigationOnClickListener { finish() }
        }
        preview = findViewById(R.id.preview)
        streakSwitch = findViewById(R.id.sw_streak)

        style = s?.getInt("style", -1)?.takeIf { it >= 0 } ?: Store.widgetStyle(this)
        val group = findViewById<MaterialButtonToggleGroup>(R.id.style_group)
        group.check(when (style) { Store.STYLE_FILLED -> R.id.st_filled; Store.STYLE_PHOTO -> R.id.st_photo; else -> R.id.st_tonal })
        group.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            style = when (id) { R.id.st_filled -> Store.STYLE_FILLED; R.id.st_photo -> Store.STYLE_PHOTO; else -> Store.STYLE_TONAL }
            render()
        }
        streakSwitch.setOnCheckedChangeListener { _, _ -> render() }
        findViewById<android.view.View>(R.id.btn_save_img).setOnClickListener { save() }
        findViewById<android.view.View>(R.id.btn_share_img).setOnClickListener { share() }
        render()
    }

    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); o.putInt("style", style) }

    override fun onStart() { super.onStart(); Guard.check(this) }
    override fun onPause() { super.onPause(); Guard.touch() }

    private fun render() {
        val id = ++gen
        val st = style
        val streak = streakSwitch.isChecked
        Thread {
            val b = try { ShareCard.render(this, st, streak) } catch (e: Throwable) { null }
            runOnUiThread {
                if (id != gen || isFinishing) return@runOnUiThread
                if (b == null) { toast(R.string.failed); return@runOnUiThread }
                bmp = b
                preview.setImageBitmap(b)
            }
        }.start()
    }

    private fun save() {
        val b = bmp ?: return
        if (ShareCard.needsPicker) {
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "image/png"
                putExtra(Intent.EXTRA_TITLE, ShareCard.suggestedName())
            }, REQ_SAVE)
        } else if (ShareCard.saveToGallery(this, b)) {
            Snackbar.make(findViewById(android.R.id.content), R.string.saved_gallery, Snackbar.LENGTH_SHORT).show()
        } else toast(R.string.failed)
    }

    private fun share() {
        val b = bmp ?: return
        try {
            val uri = ShareCard.cacheForShare(this, b)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, getString(R.string.share_text))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(send, getString(R.string.share_title)))
        } catch (e: Exception) { toast(R.string.failed) }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req != REQ_SAVE || res != RESULT_OK) return
        val uri = data?.data ?: return
        val b = bmp ?: return
        try {
            contentResolver.openOutputStream(uri)?.use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Snackbar.make(findViewById(android.R.id.content), R.string.saved_gallery, Snackbar.LENGTH_SHORT).show()
        } catch (e: Exception) { toast(R.string.failed) }
    }
}
