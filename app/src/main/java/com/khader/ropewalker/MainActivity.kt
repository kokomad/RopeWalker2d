package com.khader.ropewalker

import android.app.Activity
import android.hardware.*
import android.os.Bundle
import android.view.Surface
import android.view.View
import android.view.WindowManager

class MainActivity : Activity(), SensorEventListener {
    private lateinit var game: GameView
    private lateinit var sensors: SensorManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        game = GameView(this)
        setContentView(game)
        sensors = getSystemService(SENSOR_SERVICE) as SensorManager
    }

    override fun onDestroy() { game.sound.release(); super.onDestroy() }

    @Suppress("DEPRECATION")
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
    }

    override fun onResume() {
        super.onResume()
        game.sound.resume()
        sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    override fun onPause() {
        sensors.unregisterListener(this)
        game.pause()
        game.sound.pause()
        super.onPause()
    }

    @Suppress("DEPRECATION")
    override fun onSensorChanged(e: SensorEvent) {
        val sign = if (windowManager.defaultDisplay.rotation == Surface.ROTATION_270) -1 else 1
        game.tilt = (sign * e.values[1] / 4f).coerceIn(-1f, 1f)
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (!game.back()) super.onBackPressed()
    }
}
