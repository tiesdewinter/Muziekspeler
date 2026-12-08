package nl.muziekslot

import android.app.Activity
import android.app.KeyguardManager
import android.content.*
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.*
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.*
import android.os.*
import android.view.*
import android.widget.*
import kotlin.math.abs

class LockActivity : Activity() {
    private lateinit var bg: ImageView
    private lateinit var art: ImageView
    private lateinit var clock: TextClock
    private lateinit var title: TextView
    private lateinit var artist: TextView
    private lateinit var seek: SeekBar
    private lateinit var play: ImageView
    private lateinit var col: LinearLayout
    private lateinit var row: LinearLayout
    private lateinit var hint: TextView
    private lateinit var shade: View
    private var dim = false
    private var demo = false
    private fun hideBars() {
        if (Build.VERSION.SDK_INT >= 30) window.insetsController?.let {
            it.hide(WindowInsets.Type.systemBars())
            it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideBars()
    }

    private fun lockedNow() = getSystemService(KeyguardManager::class.java).isKeyguardLocked
    private lateinit var date: TextClock
    private lateinit var spacerA: View
    private lateinit var spacerB: View
    private lateinit var dimmer: View
    private var radiusDp = 24
    private var blurOn = true
    private var dimNormal = 0
    private var aodBright = 1
    private var aodDim = 0
    private var aodDelay = 30
    private lateinit var root: FrameLayout
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var ignoreGesture = false
    private var vt: VelocityTracker? = null
    private var ctrl: MediaController? = null
    private val h = Handler(Looper.getMainLooper())
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private val cb = object : MediaController.Callback() {
        override fun onMetadataChanged(m: MediaMetadata?) = showMeta(m)
        override fun onPlaybackStateChanged(s: PlaybackState?) = showState(s)
    }
    private val tick = object : Runnable {
        override fun run() {
            if (!demo && !lockedNow()) { finish(); return }
            ctrl?.playbackState?.let { s ->
                val pos = if (s.state == PlaybackState.STATE_PLAYING)
                    s.position + ((SystemClock.elapsedRealtime() - s.lastPositionUpdateTime) * s.playbackSpeed).toLong()
                else s.position
                seek.progress = pos.toInt()
            }
            h.postDelayed(this, 500)
        }
    }
    private val unlocked = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = finish()
    }

    private fun label(t: String, size: Float, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
    }

    private fun icon(res: Int, box: Int, pad: Int, filled: Boolean) = ImageView(this).apply {
        setImageResource(res)
        setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
        layoutParams = LinearLayout.LayoutParams(dp(box), dp(box)).apply { marginStart = dp(10); marginEnd = dp(10) }
        fun oval(c: Int) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(c) }
        if (filled) {
            setColorFilter(0xFF1B1B1F.toInt())
            background = RippleDrawable(ColorStateList.valueOf(0x33000000), oval(Color.WHITE), oval(Color.WHITE))
        } else {
            setColorFilter(Color.WHITE)
            background = RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), null, oval(Color.WHITE))
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_STABLE

        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        bg = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; scaleX = 1.5f; scaleY = 1.5f }
        if (Build.VERSION.SDK_INT >= 31) bg.setRenderEffect(RenderEffect.createBlurEffect(90f, 90f, Shader.TileMode.CLAMP))
        root.addView(bg, -1, -1)
        shade = View(this).apply { setBackgroundColor(0x99000000.toInt()) }
        root.addView(shade, -1, -1)

        art = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(0x33FFFFFF)
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, o: Outline) = o.setRoundRect(0, 0, v.width, v.height, dp(radiusDp).toFloat())
            }
        }
        clock = TextClock(this).apply {
            format24Hour = "HH:mm"; format12Hour = "HH:mm"
            textSize = 80f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            letterSpacing = -0.03f; includeFontPadding = false
        }
        date = TextClock(this).apply {
            format24Hour = "EEE d MMM"; format12Hour = "EEE d MMM"
            textSize = 18f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        }
        title = label("", 24f, true); artist = label("", 18f).apply { alpha = 0.7f }
        seek = SeekBar(this).apply {
            progressTintList = ColorStateList.valueOf(Color.WHITE)
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            progressBackgroundTintList = ColorStateList.valueOf(0x55FFFFFF)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {}
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) { ctrl?.transportControls?.seekTo(progress.toLong()) }
            })
        }
        val prev = icon(R.drawable.ic_prev, 64, 16, false).apply { setOnClickListener { ctrl?.transportControls?.skipToPrevious() } }
        play = icon(R.drawable.ic_pause, 80, 20, true).apply { setOnClickListener {
            if (ctrl?.playbackState?.state == PlaybackState.STATE_PLAYING) ctrl?.transportControls?.pause()
            else ctrl?.transportControls?.play() } }
        val next = icon(R.drawable.ic_next, 64, 16, false).apply { setOnClickListener { ctrl?.transportControls?.skipToNext() } }
        row = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            for (v in listOf(prev, play, next)) addView(v)
        }
        hint = label("Veeg omhoog om te ontgrendelen", 12f).apply { alpha = 0.5f }

        spacerA = View(this); spacerB = View(this)
        col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(32), dp(72), dp(32), dp(40))
            addView(clock, LinearLayout.LayoutParams(-1, -2))
            addView(date, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(16) })
            addView(spacerA, LinearLayout.LayoutParams(-1, 0, 0f))
            addView(art, LinearLayout.LayoutParams(-1, 0, 1f).apply { bottomMargin = dp(28) })
            addView(spacerB, LinearLayout.LayoutParams(-1, 0, 0f))
            addView(title); addView(artist); addView(seek, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(20) })
            addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
            addView(hint, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(24) })
        }
        root.addView(col, -1, -1)
        dimmer = View(this).apply { setBackgroundColor(Color.BLACK); alpha = 0f }
        root.addView(dimmer, -1, -1)
        setContentView(root)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 28) {
            val wa = window.attributes
            wa.layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30)
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = wa
        }
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            hideBars()
        }

        registerReceiver(unlocked, IntentFilter(Intent.ACTION_USER_PRESENT))
    }

    override fun onStart() {
        super.onStart()
        root.translationY = 0f
        applyPrefs()
        demo = intent.getBooleanExtra("demo", false)
        if (!demo && !lockedNow()) { finish(); return }
        try {
            val list = getSystemService(MediaSessionManager::class.java)
                .getActiveSessions(ComponentName(this, MediaListener::class.java))
            ctrl = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
        } catch (e: SecurityException) { Toast.makeText(this, "Geef eerst toegang tot meldingen", Toast.LENGTH_LONG).show() }
        val c = ctrl
        if (c == null) {
            if (demo) {
                title.text = "Speed of Love"; artist.text = "Takanaka"; seek.max = 100; seek.progress = 40
                resetDim()
            } else finish()
            return
        }
        c.registerCallback(cb); showMeta(c.metadata); showState(c.playbackState); h.post(tick); resetDim()
    }

    override fun onStop() { ctrl?.unregisterCallback(cb); h.removeCallbacks(tick); h.removeCallbacks(goDim); h.removeCallbacks(stop); super.onStop() }
    override fun onDestroy() { try { unregisterReceiver(unlocked) } catch (_: Exception) {}; super.onDestroy() }

    private fun showMeta(m: MediaMetadata?) {
        title.text = m?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: ""
        artist.text = m?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: m?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: ""
        val bmp = m?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: m?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: m?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        art.setImageBitmap(bmp); bg.setImageBitmap(bmp)
        seek.max = (m?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).toInt().coerceAtLeast(1)
    }

    private fun showState(s: PlaybackState?) {
        val p = s?.state == PlaybackState.STATE_PLAYING
        play.setImageResource(if (p) R.drawable.ic_pause else R.drawable.ic_play)
        h.removeCallbacks(stop)
        if (!p) h.postDelayed(stop, 60_000)
    }

    private val goDim = Runnable { setDim(true) }
    private val stop = Runnable { finish() }
    private fun resetDim() { h.removeCallbacks(goDim); h.postDelayed(goDim, aodDelay * 1000L) }

    private fun setDim(d: Boolean) {
        dim = d
        val a = window.attributes
        a.screenBrightness = if (d) (aodBright / 100f) else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window.attributes = a
        // Achtergrond weg; bediening onzichtbaar maar behoudt zijn plek, zodat hoes, tijd en titel niet verschuiven
        val gone = if (d) View.GONE else View.VISIBLE
        val invis = if (d) View.INVISIBLE else View.VISIBLE
        val bgVis = if (d || !blurOn) View.GONE else View.VISIBLE
        bg.visibility = bgVis; shade.visibility = bgVis
        seek.visibility = invis; row.visibility = invis; hint.visibility = invis
        // Hoes zwart-wit
        art.colorFilter = if (d) ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }) else null
        clock.alpha = if (d) 0.7f else 1f
        date.alpha = if (d) 0.5f else 0.8f
        dimmer.alpha = (if (d) aodDim else dimNormal) / 100f
        title.alpha = if (d) 0.7f else 1f
        artist.alpha = if (d) 0.5f else 0.7f
        art.alpha = if (d) 0.6f else 1f
    }

    private fun applyPrefs() {
        fun g(k: String, d: Int) = Prefs.get(this, k, d)
        when (g("hours", 0)) {
            1 -> { clock.format12Hour = "h:mm"; clock.format24Hour = "h:mm" }
            2 -> { clock.format12Hour = "HH:mm"; clock.format24Hour = "HH:mm" }
            else -> { clock.format12Hour = "h:mm"; clock.format24Hour = "HH:mm" }
        }
        clock.textSize = g("clockSize", 80).toFloat()
        clock.visibility = if (g("clockOn", 1) == 1) View.VISIBLE else View.GONE
        date.visibility = if (g("date", 1) == 1) View.VISIBLE else View.GONE
        radiusDp = g("radius", 24); art.invalidateOutline()
        val square = g("artMode", 0) == 0
        val dm = resources.displayMetrics
        val side = minOf(dm.widthPixels - dp(64), (dm.heightPixels * 0.42f).toInt())
        val lp = art.layoutParams as LinearLayout.LayoutParams
        if (square) { lp.width = side; lp.height = side; lp.weight = 0f; lp.gravity = Gravity.CENTER_HORIZONTAL }
        else { lp.width = -1; lp.height = 0; lp.weight = 1f; lp.gravity = -1 }
        art.layoutParams = lp
        for (sp in listOf(spacerA, spacerB)) {
            val l = sp.layoutParams as LinearLayout.LayoutParams
            l.weight = if (square) 1f else 0f; sp.layoutParams = l
        }
        blurOn = g("blur", 1) == 1; dimNormal = g("dimNormal", 0)
        aodBright = g("aodBright", 1); aodDim = g("aodDim", 0); aodDelay = g("aodDelay", 30)
        setDim(dim)
    }

    private fun onSeek(x: Float, y: Float): Boolean {
        val r = Rect()
        if (!seek.getGlobalVisibleRect(r)) return false
        r.inset(0, -dp(24))
        return r.contains(x.toInt(), y.toInt())
    }

    private fun dismissAnim() {
        getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() { finish() }
            override fun onDismissCancelled() { root.animate().translationY(0f).setDuration(200).start() }
            override fun onDismissError() { finish() }
        })
        root.animate().translationY(-root.height.toFloat()).setDuration(220).start()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val was = dim
                setDim(false); resetDim()
                downX = ev.rawX; downY = ev.rawY; dragging = false
                vt?.recycle(); vt = VelocityTracker.obtain(); vt?.addMovement(ev)
                ignoreGesture = was
                if (was) return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (ignoreGesture) return true
                vt?.addMovement(ev)
                val dy = ev.rawY - downY
                if (!dragging && -dy > ViewConfiguration.get(this).scaledTouchSlop &&
                    abs(dy) > abs(ev.rawX - downX) && !onSeek(downX, downY)) {
                    dragging = true
                    val c = MotionEvent.obtain(ev); c.action = MotionEvent.ACTION_CANCEL
                    super.dispatchTouchEvent(c); c.recycle()
                }
                if (dragging) { root.translationY = minOf(0f, dy); return true }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (ignoreGesture) { ignoreGesture = false; return true }
                if (dragging) {
                    dragging = false
                    vt?.addMovement(ev); vt?.computeCurrentVelocity(1000)
                    val vy = vt?.yVelocity ?: 0f
                    val dy = ev.rawY - downY
                    if (-dy > root.height * 0.25f || vy < -1500f) dismissAnim()
                    else root.animate().translationY(0f).setDuration(200).start()
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }
}
