package com.khader.ropewalker

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.os.Vibrator
import android.view.MotionEvent
import android.view.View
import kotlin.math.*
import kotlin.random.Random

private enum class Screen { MENU, LEVELS, PLAY, PAUSE, WIN, LOSE, ABOUT }

@SuppressLint("ClickableViewAccessibility")
class GameView(context: Context) : View(context) {
    var tilt = 0f
    private var screen = Screen.MENU
    private val prefs = context.getSharedPreferences("save", Context.MODE_PRIVATE)
    private fun img(id: Int) = BitmapFactory.decodeResource(resources, id)
    private val bgs = listOf(R.drawable.bg1, R.drawable.bg2, R.drawable.bg3, R.drawable.bg4, R.drawable.bg5).map { img(it) }
    private val ropeAt = floatArrayOf(.69f, .77f, .79f, .75f, .78f)
    private val walk = listOf(R.drawable.walk0, R.drawable.walk1, R.drawable.walk2, R.drawable.walk3,
        R.drawable.walk4, R.drawable.walk5).map { img(it) }
    private val jumpImg = img(R.drawable.jump)
    private val fallImg = img(R.drawable.fall)
    private val winImg = img(R.drawable.win)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val buttons = mutableListOf<Pair<RectF, () -> Unit>>()

    private val h = 720f
    private var w = 1600f
    private var scale = 1f
    private var last = 0L
    private var level = 0
    private var p = 0f
    private var lean = 0f
    private var speed = 0f
    private var air = 0f
    private var vy = 0f
    private var fall = 0f
    private var safe = 0f
    private var time = 0f
    private var lives = 3
    private var score = 0
    private var touchLean = 0f
    private var walking = false
    val sound = Sound(context)
    private var buffer = 0f
    private var wasWalking = false
    private var steps = 0
    private var creakT = 0f
    private var warnT = 0f
    private var gaspT = 0f
    private var thunderT = 5f
    private var downY = 0f
    private val coins = mutableListOf<Pair<Float, Float>>()
    private val spikes = mutableListOf<Float>()

    private val len = 20f

    private fun start(n: Int) {
        level = n; p = 0f; lean = 0f; air = 0f; vy = 0f; fall = 0f; safe = 2f; lives = 3; score = 0
        steps = 0; buffer = 0f; wasWalking = false
        coins.clear(); spikes.clear()
        for (i in 1..9) coins.add(i * 2f to if (i % 3 == 0) 1.8f else .9f)
        for (i in 1..n + 1) spikes.add(len * i / (n + 2) + 1.5f)
        sound.ambience(if (n == 4) 0f else .25f)
        screen = Screen.PLAY
    }

    fun pause() { if (screen == Screen.PLAY) screen = Screen.PAUSE; walking = false; touchLean = 0f }

    fun back(): Boolean {
        when (screen) {
            Screen.MENU -> return false
            Screen.PLAY -> pause()
            else -> screen = Screen.MENU
        }
        return true
    }

    private fun update(dt: Float) {
        time += dt
        if (fall > 0f) {
            fall += dt
            if (fall > 1.8f) {
                fall = 0f; lean = 0f; air = 0f; vy = 0f; safe = 2f; p = max(0f, p - 2.5f / len)
                if (lives <= 0) screen = Screen.LOSE
            }
            return
        }
        safe -= dt; buffer -= dt; creakT -= dt; warnT -= dt; gaspT -= dt
        if (buffer > 0f && air == 0f) { vy = 4.6f; air = .001f; buffer = 0f; sound.play(sound.jump) }
        val airborne = air > 0f
        val speed = if (airborne) 2.2f else if (walking) 1.3f + level * .1f else 0f
        p += speed * dt / len
        if (airborne) {
            air += vy * dt; vy -= 11f * dt
            if (air <= 0f) { air = 0f; vy = 0f; sound.play(sound.land, .8f) }
        }
        val s = p * len
        if (walking && air == 0f) {
            val n = (s / .54f).toInt()
            if (n != steps) { steps = n; sound.play(sound.step, .7f, .92f + Random.nextFloat() * .16f) }
        }
        if (wasWalking && !walking && air == 0f) sound.play(sound.skid, .5f)
        wasWalking = walking
        val wind = sin(time * 1.3f) * .5f + sin(time * 2.6f) * .25f
        val control = if (touchLean != 0f) touchLean else tilt
        val push = wind * (.35f + level * .09f) * (if (airborne || safe > 0f) .3f else 1f)
        lean += (lean * .6f + push + control * 2.2f) * dt
        val danger = abs(lean)
        if (danger > .45f && creakT <= 0f) { sound.play(sound.creak, danger.coerceAtMost(1f), .9f + danger * .2f); creakT = 1.6f }
        if (danger > .7f && warnT <= 0f) { sound.play(sound.warning); warnT = 1f }
        if (danger > .85f && gaspT <= 0f) { sound.play(sound.gasp); gaspT = 4f }
        if (level == 4) {
            thunderT -= dt
            if (thunderT <= 0f) { sound.play(sound.thunder, .4f + Random.nextFloat() * .4f); thunderT = 8f + Random.nextFloat() * 10f }
        }
        coins.removeAll { (t, y) ->
            (abs(t - s) < .4f && abs(air + .9f - y) < .7f).also { if (it) { score += 10; sound.play(sound.coin) } }
        }
        if (danger > 1f || (safe <= 0f && air < .35f && spikes.any { abs(it - s) < .35f })) {
            lives--; fall = .01f; walking = false; touchLean = 0f
            sound.play(sound.whoosh); postDelayed({ sound.play(sound.shout) }, 250)
            @Suppress("DEPRECATION")
            (context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).vibrate(250)
        }
        if (p >= 1f) {
            screen = Screen.WIN; air = 0f
            repeat(3) { i -> postDelayed({ sound.play(sound.coin, 1f, 1f + i * .25f) }, i * 180L) }
            prefs.edit().putInt("open", max(prefs.getInt("open", 0), min(level + 1, 4)))
                .putInt("stars$level", max(lives, prefs.getInt("stars$level", 0))).apply()
        }
    }

    private fun text(c: Canvas, s: String, tx: Float, ty: Float, size: Float, color: Int = Color.WHITE) {
        paint.style = Paint.Style.FILL
        paint.textSize = size; paint.color = color; paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.setShadowLayer(6f, 0f, 3f, Color.BLACK)
        c.drawText(s, tx, ty, paint)
        paint.clearShadowLayer()
    }

    private fun button(c: Canvas, s: String, cx: Float, cy: Float, bw: Float = 380f, main: Boolean = false, bh: Float = 84f, act: () -> Unit) {
        val r = RectF(cx - bw / 2, cy - bh / 2, cx + bw / 2, cy + bh / 2)
        paint.color = if (main) Color.rgb(245, 166, 20) else Color.argb(220, 28, 38, 56)
        c.drawRoundRect(r, 26f, 26f, paint)
        text(c, s, cx, cy + 14f, 40f)
        buttons.add(r to act)
    }

    private fun sprite(c: Canvas, b: Bitmap, cx: Float, feet: Float, height: Float, angle: Float) {
        val bw = height * b.width / b.height
        c.save(); c.rotate(angle, cx, feet - height / 2)
        c.drawBitmap(b, null, RectF(cx - bw / 2, feet - height, cx + bw / 2, feet), paint)
        c.restore()
    }

    override fun onDraw(c: Canvas) {
        val now = System.nanoTime()
        val dt = if (last == 0L) 0f else min((now - last) / 1e9f, .04f)
        last = now
        scale = height / h; w = width / scale
        if (screen == Screen.PLAY) update(dt)
        buttons.clear()
        c.scale(scale, scale)
        val mid = w / 2
        val inMenu = screen == Screen.MENU || screen == Screen.LEVELS || screen == Screen.ABOUT
        if (inMenu) {
            paint.color = Color.WHITE
            c.drawBitmap(bgs[0], null, RectF(0f, 0f, w, h), paint)
        }
        when (screen) {
            Screen.MENU -> {
                text(c, "Rope Walker", mid, 130f, 100f, Color.rgb(255, 190, 40))
                button(c, "ابدأ اللعبة", mid, 240f, main = true) { screen = Screen.LEVELS }
                button(c, "عن المطوّر", mid, 345f) { screen = Screen.ABOUT }
                button(c, if (sound.muted) "الصوت: متوقف" else "الصوت: يعمل", mid, 450f) { sound.toggle() }
                text(c, "تطوير: khader abo salha", mid, h - 30f, 34f)
            }
            Screen.ABOUT -> {
                text(c, "المطوّر", mid, 160f, 60f)
                text(c, "khader abo salha", mid, 260f, 64f, Color.rgb(255, 190, 40))
                text(c, "mankhader@gmail.com", mid, 340f, 44f)
                button(c, "رجوع", mid, 440f) { screen = Screen.MENU }
            }
            Screen.LEVELS -> {
                text(c, "اختر المرحلة", mid, 150f, 70f)
                val open = prefs.getInt("open", 0)
                for (i in 0..4) {
                    val cx = mid + (i - 2) * 190f
                    button(c, if (i <= open) "${i + 1}" else "🔒", cx, 300f, 150f, i <= open) { if (i <= open) start(i) }
                    text(c, "★".repeat(prefs.getInt("stars$i", 0)), cx, 390f, 40f, Color.YELLOW)
                }
                button(c, "رجوع", mid, 480f) { screen = Screen.MENU }
            }
            else -> drawPlay(c, mid)
        }
        postInvalidateOnAnimation()
    }

    private fun drawPlay(c: Canvas, mid: Float) {
        val s = p * len
        val rope = h * ropeAt[level]
        fun x(t: Float) = w * (.13f + .74f * t / len)
        paint.color = Color.WHITE
        c.drawBitmap(bgs[level], null, RectF(0f, 0f, w, h), paint)
        for (t in spikes) {
            val path = Path()
            path.moveTo(x(t) - 24f, rope)
            for (i in 0..2) { path.lineTo(x(t) - 16f + i * 16f, rope - 40f); path.lineTo(x(t) - 8f + i * 16f, rope) }
            path.close(); paint.color = Color.rgb(190, 30, 40); c.drawPath(path, paint)
        }
        for ((t, y) in coins) {
            val cy = rope - 100f - (y - .9f) * 150f
            paint.color = Color.rgb(255, 193, 7); c.drawCircle(x(t), cy, 20f, paint)
            text(c, "★", x(t), cy + 10f, 28f)
        }
        val b = when {
            screen == Screen.WIN -> winImg
            fall > 0f -> fallImg
            air > 0f -> jumpImg
            walking -> walk[(s / .18f).toInt() % walk.size]
            else -> walk[0]
        }
        val drop = if (fall > 0f) fall * fall * 350f else 0f
        sprite(c, b, x(min(s, len)), rope + 8f - air * 150f + drop, if (fall > 0f) 160f else 230f,
            if (screen == Screen.WIN) 0f else lean * 25f)

        text(c, "❤ $lives    🪙 $score    المرحلة ${level + 1}    ${(min(p, 1f) * 100).toInt()}%", mid, 55f, 38f)
        paint.color = Color.argb(150, 0, 0, 0); c.drawRoundRect(mid - 200f, 80f, mid + 200f, 104f, 12f, 12f, paint)
        paint.color = if (abs(lean) > .7f) Color.RED else Color.GREEN
        c.drawCircle(mid + lean.coerceIn(-1f, 1f) * 188f, 92f, 18f, paint)

        when (screen) {
            Screen.PLAY -> {
                button(c, "❚❚", w - 90f, 70f, 100f) { pause() }
                button(c, "⤒ قفز", 160f, h - 110f, 260f, true, 160f) { if (fall == 0f) buffer = .25f }
                button(c, "▲ امشِ", w - 160f, h - 110f, 260f, false, 160f) {}
            }
            Screen.PAUSE -> {
                button(c, "متابعة", mid, 230f, main = true) { screen = Screen.PLAY }
                button(c, if (sound.muted) "الصوت: متوقف" else "الصوت: يعمل", mid, 340f) { sound.toggle() }
                button(c, "القائمة", mid, 450f) { screen = Screen.MENU }
            }
            else -> {
                val won = screen == Screen.WIN
                text(c, if (won) "أحسنت! " + "★".repeat(lives) else "انتهت المحاولات", mid, 200f, 70f)
                if (won && level < 4) button(c, "المرحلة التالية", mid, 300f, main = true) { start(level + 1) }
                else button(c, "إعادة اللعب", mid, 300f, main = true) { start(level) }
                button(c, "القائمة", mid, 410f) { screen = Screen.MENU }
            }
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val action = e.actionMasked
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            val i = e.actionIndex
            downY = e.getY(i) / scale
            buttons.lastOrNull { it.first.contains(e.getX(i) / scale, e.getY(i) / scale) }?.second?.invoke()
        }
        // swipe up also jumps
        if (screen == Screen.PLAY && action == MotionEvent.ACTION_UP && downY - e.y / scale > 80f) buffer = .25f
        walking = false; touchLean = 0f
        if (screen == Screen.PLAY && action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL) {
            for (i in 0 until e.pointerCount) {
                if (action == MotionEvent.ACTION_POINTER_UP && i == e.actionIndex) continue
                val tx = e.getX(i) / scale
                val ty = e.getY(i) / scale
                if (ty > h - 200f && tx > w - 300f) walking = fall == 0f
                else if (ty > 130f && !(ty > h - 200f && tx < 300f)) touchLean = if (tx < w / 2) -1f else 1f
            }
        }
        return true
    }
}
