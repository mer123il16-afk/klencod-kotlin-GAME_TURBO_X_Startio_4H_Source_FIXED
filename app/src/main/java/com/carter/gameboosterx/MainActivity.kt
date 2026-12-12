package com.carter.gameboosterx

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

import com.startapp.sdk.adsbase.Ad
import com.startapp.sdk.adsbase.AdMode
import com.startapp.sdk.adsbase.StartAppAd
import com.startapp.sdk.adsbase.StartAppSDK
import com.startapp.sdk.adsbase.adlisteners.AdEventListener
import com.startapp.sdk.adsbase.adlisteners.VideoListener

 data class LaunchableApp(val label: String, val packageName: String)

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("gbx", Context.MODE_PRIVATE) }
    private var apps: List<LaunchableApp> = emptyList()
    private lateinit var selectedText: TextView
    private lateinit var statusText: TextView
    private lateinit var rewardStatus: TextView
    private lateinit var rewardButton: Button
    private var rewardedAd: StartAppAd? = null
    private var adLoading = false

    companion object {
        private const val REWARD_DURATION_MS = 4L * 60L * 60L * 1000L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(8, 10, 17)
        window.navigationBarColor = Color.rgb(8, 10, 17)
        buildScreen()
        StartAppSDK.initParams(applicationContext, "211941551")
            .setReturnAdsEnabled(false)
            .setCallback { loadRewardedAd() }
            .init()
        loadApps()
        requestNotificationPermissionIfNeeded()
        refreshRewardState()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildScreen() {
        val scroll = ScrollView(this).apply { setBackgroundColor(0xFF080A11.toInt()) }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(26))
        }
        scroll.addView(page)
        setContentView(scroll)

        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val title = TextView(this).apply {
            text = "GAME TURBO X"; textSize = 25f; setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        }
        header.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(label("X  •  1.1.0", 11, 0xFFFF536B.toInt()))
        page.addView(header)
        page.addView(label("مركز تحكم الألعاب والأداء", 13, 0xFF9EA6B8.toInt()))
        page.addView(space(18))

        val hero = card()
        hero.addView(label("⚡  TURBO CONTROL", 12, 0xFFFF6378.toInt()))
        hero.addView(label("خلّ جلسة اللعب مرتبة", 21, Color.WHITE, true))
        statusText = label("الحالة: جاهز", 12, 0xFFB8C0D0.toInt())
        hero.addView(statusText)
        page.addView(hero)
        page.addView(space(14))

        val reward = card(0xFF171522.toInt(), 0xFFB52A43.toInt())
        reward.addView(label("مكافأة المشاهدة", 13, 0xFFFF6478.toInt(), true))
        reward.addView(label("شاهد إعلاناً واحصل على أربع ساعات من جلسة Turbo", 16, Color.WHITE, true))
        reward.addView(label("تُضاف المكافأة بعد تأكيد اكتمال الإعلان فقط.", 11, 0xFFB8C0D0.toInt()))
        rewardStatus = label("جاري تجهيز الإعلان...", 12, 0xFFFFD58A.toInt())
        reward.addView(rewardStatus)
        rewardButton = button("شاهد الإعلان واحصل على 4 ساعات", true) { showRewardedAd() }
        reward.addView(rewardButton)
        val remaining = button("تحديث حالة المكافأة", false) { refreshRewardState() }
        reward.addView(remaining)
        page.addView(reward)
        page.addView(space(15))

        page.addView(section("ألعابك"))
        selectedText = label("لم يتم اختيار لعبة", 14, Color.WHITE)
        page.addView(selectedText)
        page.addView(button("＋  إضافة / اختيار لعبة", true) { showAppPicker() })
        page.addView(button("تشغيل اللعبة المختارة", false) { launchSelectedGame() })
        page.addView(space(14))

        page.addView(section("أوضاع Turbo"))
        val presets = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("توفير", "متوازن", "تسريع").forEachIndexed { index, name ->
            val b = Button(this).apply {
                text = name; textSize = 11f; setTextColor(Color.WHITE)
                background = rounded(if (index == 2) 0xFFB51F37.toInt() else 0xFF242938.toInt(), 12)
                setOnClickListener {
                    val key = listOf("saving", "balanced", "performance")[index]
                    prefs.edit().putString("preset", key).apply()
                    Toast.makeText(this@MainActivity, "تم اختيار وضع $name كتوصية", Toast.LENGTH_SHORT).show()
                }
            }
            presets.addView(b, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(5) })
        }
        page.addView(presets)
        page.addView(label("الأوضاع تحفظ تفضيلاتك وتعرض توصيات مناسبة؛ لا ترفع تردد المعالج أو تفرض FPS على لعبة أخرى.", 11, 0xFF9EA6B8.toInt()))
        page.addView(space(14))

        page.addView(section("لوحة اللعب العائمة"))
        page.addView(button("السماح بالظهور فوق التطبيقات", false) { requestOverlayPermission() })
        page.addView(button("تشغيل لوحة التحكم العائمة", true) { startOverlay() })
        page.addView(button("إيقاف اللوحة العائمة", false) { stopOverlay() })
        page.addView(space(14))

        page.addView(section("إعدادات اللعب المقترحة"))
        val settings = card()
        listOf(
            "FPS" to "اختر أعلى معدل مستقر داخل اللعبة",
            "الجودة" to "متوسطة على الأجهزة ذات الذاكرة المحدودة",
            "الظلال" to "منخفضة أو إيقاف عند التقطيع",
            "الحرارة" to "اترك الجهاز يبرد عند ارتفاع حرارته",
            "الشبكة" to "استخدم اتصالاً مستقراً وقلل التنزيلات بالخلفية"
        ).forEach { (a, b) ->
            settings.addView(infoRow(a, b))
        }
        page.addView(settings)
        page.addView(space(12))
        page.addView(label("ملاحظة: أندرويد لا يمنح التطبيقات العادية صلاحية التحكم المباشر بتردد CPU/GPU أو دقة/FPS لعبة أخرى. تجنب ادعاء أرقام FPS غير مقاسة.", 11, 0xFFFFD58A.toInt()))
        page.addView(space(10))
        page.addView(label("GAME TURBO X  •  HIND GAME STUDIO", 10, 0xFF777E90.toInt()))
    }

    private fun loadRewardedAd() {
        if (adLoading || rewardedAd != null) return
        adLoading = true
        rewardButton.isEnabled = false
        rewardButton.text = "جاري تحميل الإعلان..."
        val ad = StartAppAd(this)
        ad.loadAd(AdMode.REWARDED_VIDEO, object : AdEventListener {
            override fun onReceiveAd(adResult: Ad) {
                rewardedAd = ad
                adLoading = false
                rewardButton.isEnabled = true
                rewardButton.text = "شاهد الإعلان واحصل على 4 ساعات"
                rewardStatus.text = "الإعلان جاهز للمشاهدة"
            }

            override fun onFailedToReceiveAd(adResult: Ad?) {
                rewardedAd = null
                adLoading = false
                rewardButton.isEnabled = true
                rewardButton.text = "إعادة تحميل الإعلان"
                rewardStatus.text = "لم يتوفر إعلان حالياً. حاول لاحقاً."
            }
        })
    }

    private fun showRewardedAd() {
        val ad = rewardedAd
        if (ad == null) {
            rewardStatus.text = "الإعلان غير جاهز، نحاول تحميله الآن"
            loadRewardedAd()
            return
        }
        rewardedAd = null
        var earned = false
        ad.setVideoListener(object : VideoListener {
            override fun onVideoCompleted() {
                if (earned) return
                earned = true
                val now = System.currentTimeMillis()
                val oldExpiry = prefs.getLong("turbo_expiry", 0L)
                val base = if (oldExpiry > now) oldExpiry else now
                prefs.edit().putLong("turbo_expiry", base + REWARD_DURATION_MS).apply()
                refreshRewardState()
                Toast.makeText(this@MainActivity, "تمت إضافة 4 ساعات إلى جلسة Turbo", Toast.LENGTH_LONG).show()
            }
        })
        ad.showAd()
        rewardStatus.text = "الإعلان قيد العرض..."
    }

    private fun refreshRewardState() {
        if (!::rewardStatus.isInitialized) return
        val expiry = prefs.getLong("turbo_expiry", 0L)
        val left = expiry - System.currentTimeMillis()
        if (left > 0) {
            val hours = left / 3_600_000
            val minutes = (left % 3_600_000) / 60_000
            rewardStatus.text = "جلسة Turbo مفعّلة: ${hours}س ${minutes}د متبقية"
        } else {
            rewardStatus.text = "لا توجد مكافأة فعّالة حالياً"
            prefs.edit().remove("turbo_expiry").apply()
        }
    }

    private fun card(color: Int = 0xFF141823.toInt(), stroke: Int = 0xFF343A4A.toInt()) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(15), dp(14), dp(15), dp(14))
        background = rounded(color, 18, stroke)
    }
    private fun rounded(color: Int, radius: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat(); if (stroke != null) setStroke(dp(1), stroke)
    }
    private fun infoRow(a: String, b: String) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        addView(label(a, 12, Color.WHITE, true), LinearLayout.LayoutParams(dp(82), -2))
        addView(label(b, 11, 0xFFB8C0D0.toInt()), LinearLayout.LayoutParams(0, -2, 1f))
    }
    private fun label(value: String, size: Int, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value; textSize = size.toFloat(); setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
        setPadding(0, dp(5), 0, dp(5))
    }
    private fun section(value: String) = label(value, 16, 0xFFFF536B.toInt(), true)
    private fun space(h: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }
    private fun button(value: String, primary: Boolean = true, action: () -> Unit): Button = Button(this).apply {
        text = value; textSize = 12f; setTextColor(Color.WHITE)
        background = rounded(if (primary) 0xFFB51F37.toInt() else 0xFF252B3A.toInt(), 12)
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(49)).apply {
            topMargin = dp(5); bottomMargin = dp(4)
        }
    }

    private fun loadApps() {
        val intent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .mapNotNull {
                val ai = it.activityInfo ?: return@mapNotNull null
                if (ai.packageName == packageName) null else LaunchableApp(it.loadLabel(packageManager).toString(), ai.packageName)
            }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
        refreshSelected()
    }
    private fun refreshSelected() {
        if (!::selectedText.isInitialized) return
        val name = prefs.getString("game_name", null)
        selectedText.text = if (name == null) "لم يتم اختيار لعبة" else "اللعبة المختارة: $name"
    }
    private fun showAppPicker() {
        if (apps.isEmpty()) loadApps()
        AlertDialog.Builder(this).setTitle("اختر اللعبة أو التطبيق")
            .setItems(apps.map { it.label }.toTypedArray()) { _, which ->
                val app = apps[which]
                prefs.edit().putString("game_name", app.label).putString("game_package", app.packageName).apply()
                refreshSelected()
            }.setNegativeButton("إلغاء", null).show()
    }
    private fun requestOverlayPermission() {
        if (Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "صلاحية الظهور فوق التطبيقات مفعّلة", Toast.LENGTH_SHORT).show(); return
        }
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
    }
    private fun startOverlay() {
        if (!Settings.canDrawOverlays(this)) { requestOverlayPermission(); Toast.makeText(this, "فعّل الصلاحية ثم ارجع", Toast.LENGTH_LONG).show(); return }
        val intent = Intent(this, OverlayService::class.java)
        if (Build.VERSION.SDK_INT >= 26) ContextCompat.startForegroundService(this, intent) else startService(intent)
        statusText.text = "الحالة: اللوحة العائمة قيد التشغيل"
    }
    private fun launchSelectedGame() {
        val pkg = prefs.getString("game_package", null)
        if (pkg == null) { Toast.makeText(this, "اختر لعبة أولاً", Toast.LENGTH_SHORT).show(); return }
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        if (launch == null) { Toast.makeText(this, "تعذر فتح اللعبة", Toast.LENGTH_SHORT).show(); return }
        startActivity(launch)
    }
    private fun stopOverlay() {
        stopService(Intent(this, OverlayService::class.java)); statusText.text = "الحالة: تم إيقاف اللوحة العائمة"
    }
    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 44)
    }
    override fun onResume() {
        super.onResume()
        if (::statusText.isInitialized && Settings.canDrawOverlays(this)) statusText.text = "الحالة: صلاحية الظهور فوق التطبيقات مفعّلة"
        refreshRewardState()
    }
}