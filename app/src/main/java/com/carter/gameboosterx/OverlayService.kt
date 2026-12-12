package com.carter.gameboosterx

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.IBinder
import android.view.*
import android.widget.*
import android.graphics.drawable.GradientDrawable

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private var panel: View? = null
    private val prefs by lazy { getSharedPreferences("gbx", Context.MODE_PRIVATE) }
    private val channelId = "gbx_overlay"

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        startForeground(701, notification())
        showBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP_GBX") {
            removeViews()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (bubble == null) showBubble()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "GAME BOOSTER X", NotificationManager.IMPORTANCE_LOW)
            channel.description = "إشعار استمرار الأيقونة العائمة"
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun notification(): Notification {
        val stopIntent = Intent(this, OverlayService::class.java).setAction("STOP_GBX")
        val stopPending = PendingIntent.getService(this, 702, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, channelId) else Notification.Builder(this)
        return builder.setContentTitle("GAME BOOSTER X")
            .setContentText("الأيقونة العائمة جاهزة. اضغط عليها لفتح اللوحة.")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "إيقاف", stopPending)
            .setOngoing(true).build()
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

    private fun bubbleParams(): WindowManager.LayoutParams =
        WindowManager.LayoutParams(dp(56), dp(56), overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(12); y = dp(210)
        }

    private fun showBubble() {
        if (bubble != null) return
        val b = TextView(this).apply {
            text = "⚡"; textSize = 25f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = shape(0xFFE32949.toInt(), 100)
            elevation = dp(8).toFloat()
            contentDescription = "فتح لوحة GAME BOOSTER X"
        }
        b.setOnClickListener { togglePanel() }
        b.setOnTouchListener(object : View.OnTouchListener {
            var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
            override fun onTouch(v: View, event: MotionEvent): Boolean {
                val lp = b.layoutParams as WindowManager.LayoutParams
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = event.rawX; downY = event.rawY; startX = lp.x; startY = lp.y; moved = false
                        return false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - downX).toInt()
                        val dy = (event.rawY - downY).toInt()
                        if (kotlin.math.abs(dx) > dp(5) || kotlin.math.abs(dy) > dp(5)) moved = true
                        if (moved) { lp.x = (startX - dx).coerceAtLeast(0); lp.y = (startY + dy).coerceAtLeast(0); wm.updateViewLayout(b, lp) }
                        return moved
                    }
                    MotionEvent.ACTION_UP -> return moved
                }
                return false
            }
        })
        bubble = b
        try { wm.addView(b, bubbleParams()) } catch (_: Exception) { bubble = null }
    }

    private fun togglePanel() {
        if (panel == null) showPanel() else hidePanel()
    }

    private fun showPanel() {
        if (panel != null) return
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = shape(0xF212141C.toInt(), 20, 0xFFB52A43.toInt())
            elevation = dp(14).toFloat()
        }
        val title = TextView(this).apply {
            text = "GAME BOOSTER X   ⚡"; textSize = 17f
            setTextColor(0xFFFF526B.toInt()); typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(title)
        val game = prefs.getString("game_name", "لم يتم اختيار لعبة") ?: "لم يتم اختيار لعبة"
        root.addView(text("اللعبة: $game", 12, Color.WHITE))
        val expiry = prefs.getLong("turbo_expiry", 0L)
        val remaining = (expiry - System.currentTimeMillis()).coerceAtLeast(0L)
        val hours = remaining / 3_600_000L
        val minutes = (remaining % 3_600_000L) / 60_000L
        root.addView(text(if (remaining > 0L) "جلسة Turbo: ${hours}س ${minutes}د متبقية" else "جلسة Turbo: غير مفعّلة", 11, 0xFFFFD58A.toInt()))
        root.addView(text("إعدادات وتوصيات اللعب", 11, 0xFF9BA1B2.toInt()))
        root.addView(divider())

        root.addView(text("نمط الأداء", 13, Color.WHITE))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("متوازن","أداء","حرارة أقل").forEachIndexed { index, name ->
            row.addView(actionButton(name) {
                val key = listOf("balanced","performance","cool")[index]
                prefs.edit().putString("preset", key).apply()
                Toast.makeText(this@OverlayService, "تم اختيار $name. طبّق ما يناسبك من إعدادات اللعبة.", Toast.LENGTH_SHORT).show()
            }, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(4) })
        }
        root.addView(row)
        root.addView(divider())

        root.addView(text("اقتراحات لتقليل التقطيع", 13, Color.WHITE))
        addInfoRow(root, "الجودة داخل اللعبة", "منخفضة أو متوسطة")
        addInfoRow(root, "الظلال والمؤثرات", "منخفضة أو إيقاف")
        addInfoRow(root, "FPS", "اختر أعلى قيمة مستقرة")
        addInfoRow(root, "الحرارة", "أوقف اللعب عند السخونة")
        root.addView(divider())
        root.addView(text("هذه توصيات فقط. لا يمكن للنافذة فرض FPS أو تغيير إعدادات لعبة أخرى.", 10, 0xFFFFD58A.toInt()))

        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        buttons.addView(actionButton("فتح اللعبة") { launchGame() }, LinearLayout.LayoutParams(0, dp(44), 1f).apply { marginEnd = dp(5) })
        buttons.addView(actionButton("إخفاء") { hidePanel() }, LinearLayout.LayoutParams(0, dp(44), 1f))
        root.addView(buttons)
        val close = TextView(this).apply {
            text = "إغلاق الخدمة"; textSize = 11f; gravity = Gravity.CENTER
            setTextColor(0xFFFF7889.toInt()); setPadding(0, dp(10), 0, 0)
            setOnClickListener { stopSelf() }
        }
        root.addView(close)

        val params = WindowManager.LayoutParams(
            dp(310), WindowManager.LayoutParams.WRAP_CONTENT, overlayType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        panel = root
        try { wm.addView(root, params) } catch (_: Exception) { panel = null }
    }

    private fun addInfoRow(parent: LinearLayout, left: String, right: String) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(text(left, 11, 0xFFE6E8EF.toInt()), LinearLayout.LayoutParams(0, dp(30), 1f))
        row.addView(text(right, 10, 0xFFFF9AA8.toInt()))
        parent.addView(row)
    }

    private fun launchGame() {
        val pkg = prefs.getString("game_package", null)
        if (pkg == null) {
            Toast.makeText(this, "اختر اللعبة من واجهة التطبيق أولاً", Toast.LENGTH_SHORT).show()
            return
        }
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        if (launch == null) {
            Toast.makeText(this, "تعذر فتح اللعبة", Toast.LENGTH_SHORT).show()
            return
        }
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launch)
    }

    private fun hidePanel() {
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        panel = null
    }

    private fun removeViews() {
        hidePanel()
        bubble?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        bubble = null
    }

    override fun onDestroy() {
        removeViews()
        super.onDestroy()
    }

    private fun text(value: String, size: Int, color: Int) = TextView(this).apply {
        text = value; textSize = size.toFloat(); setTextColor(color)
        setPadding(0, dp(5), dp(4), dp(5))
    }

    private fun actionButton(value: String, action: () -> Unit): Button =
        Button(this).apply {
            text = value; textSize = 10f; setTextColor(Color.WHITE)
            setPadding(dp(3), 0, dp(3), 0)
            background = shape(0xFF8F1B32.toInt(), 10)
            setOnClickListener { action() }
        }

    private fun divider() = View(this).apply {
        setBackgroundColor(0xFF343744.toInt())
        layoutParams = LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(8); bottomMargin = dp(8) }
    }

    private fun shape(color: Int, radius: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
