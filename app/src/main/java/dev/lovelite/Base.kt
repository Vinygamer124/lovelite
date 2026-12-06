package dev.lovelite

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

/** Ngôn ngữ trong app: mặc định tiếng Việt, không phụ thuộc ngôn ngữ hệ thống. */
object Lang {
    @Volatile var code: String = "vi"

    fun wrap(base: Context): Context {
        code = Store.lang(base)
        val loc = Locale(code)
        Locale.setDefault(loc)
        val cfg = Configuration(base.resources.configuration)
        cfg.setLocale(loc)
        return base.createConfigurationContext(cfg)
    }
}

class LoveApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Lang.code = Store.lang(this)
    }
}

open class BaseActivity : AppCompatActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(Lang.wrap(newBase))

    /** AppCompat có thể ghi đè cấu hình bằng ngôn ngữ hệ thống: luôn giữ ngôn ngữ đã chọn trong app. */
    override fun applyOverrideConfiguration(overrideConfiguration: Configuration?) {
        overrideConfiguration?.setLocale(Locale(Lang.code))
        super.applyOverrideConfiguration(overrideConfiguration)
    }

    fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    fun toast(id: Int) = Toast.makeText(this, id, Toast.LENGTH_SHORT).show()
}
