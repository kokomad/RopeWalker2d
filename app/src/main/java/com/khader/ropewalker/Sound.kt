package com.khader.ropewalker

import android.content.Context
import android.media.*

class Sound(context: Context) {
    private val prefs = context.getSharedPreferences("save", Context.MODE_PRIVATE)
    var muted = prefs.getBoolean("muted", false)
        private set
    private val pool = SoundPool.Builder().setMaxStreams(8).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).build()
    private fun load(c: Context, id: Int) = pool.load(c, id, 1)
    val step = load(context, R.raw.s_walking_footsteps)
    val skid = load(context, R.raw.s_stop_skid)
    val whoosh = load(context, R.raw.s_fall_whoosh_impact)
    val shout = load(context, R.raw.s_character_shout)
    val gasp = load(context, R.raw.s_fear_gasp)
    val jump = load(context, R.raw.s_jump_takeoff)
    val land = load(context, R.raw.s_landing_impact)
    val creak = load(context, R.raw.s_rope_creak_tension)
    val coin = load(context, R.raw.s_coin_collect)
    val thunder = load(context, R.raw.s_thunder_rumble)
    val warning = load(context, R.raw.s_balance_warning)
    private val wind = MediaPlayer.create(context, R.raw.s_wind_ambient_loop)?.apply { isLooping = true }
    private val water = MediaPlayer.create(context, R.raw.s_waterfall_ambience_loop)?.apply { isLooping = true }
    private var waterLevel = .25f

    fun play(id: Int, volume: Float = 1f, rate: Float = 1f) {
        if (!muted) pool.play(id, volume, volume, 1, 0, rate)
    }

    fun ambience(waterVolume: Float) {
        waterLevel = waterVolume
        val m = if (muted) 0f else 1f
        wind?.setVolume(.3f * m, .3f * m)
        water?.setVolume(waterLevel * m, waterLevel * m)
    }

    fun toggle() {
        muted = !muted
        prefs.edit().putBoolean("muted", muted).apply()
        if (muted) pool.autoPause() else pool.autoResume()
        ambience(waterLevel)
    }

    fun resume() { ambience(waterLevel); wind?.start(); water?.start(); pool.autoResume() }
    fun pause() { wind?.pause(); water?.pause(); pool.autoPause() }
    fun release() { pool.release(); wind?.release(); water?.release() }
}
