package com.example.wire3d

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        )
        setContentView(GameView(this))
    }
}

class GameView(ctx: Context) : View(ctx) {

    private val RING_N     = 22
    private val RING_GAP   = 6f
    private val TOTAL_LEN  = RING_N * RING_GAP
    private val TUNNEL_R   = 3f
    private val PLAYER_Z   = 5f
    private val PLAYER_RCH = 2.2f
    private val PLAYER_SZ  = 0.4f
    private val OBST_HALF  = 0.45f
    private val HIT_R      = 0.62f
    private val START_SPD  = 12f
    private val MAX_SPD    = 42f

    private val rings = FloatArray(RING_N) { 6f + it * RING_GAP }
    private class Obs(var x: Float, var y: Float, var z: Float) { var passed = false }
    private val obstacles = ArrayList<Obs>()

    private var playerX = 0f
    private var playerY = 0f
    private var speed   = START_SPD
    private var score   = 0
    private var best    = 0
    private var gameOver = false
    private var started  = false
    private var spawnTimer = 0.8f

    private var w = 0f
    private var h = 0f
    private var F = 1f
    private var lastTime = 0L
    private var lastTX = 0f
    private var lastTY = 0f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 3f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
    }
    private val rnd = Random(System.nanoTime())
    private val tmpX = FloatArray(8)
    private val tmpY = FloatArray(8)

    override fun onSizeChanged(nw: Int, nh: Int, ow: Int, oh: Int) {
        w = nw.toFloat()
        h = nh.toFloat()
        F = min(w, h) * 1.0f
        textPaint.textSize = w * 0.06f
    }

    private fun sx(x: Float, z: Float) = w * 0.5f + F * x / z
    private fun sy(y: Float, z: Float) = h * 0.5f + F * y / z

    override fun onDraw(canvas: Canvas) {
        val now = System.nanoTime()
        if (lastTime == 0L) lastTime = now
        var dt = (now - lastTime) / 1_000_000_000f
        lastTime = now
        dt = dt.coerceIn(0f, 0.05f)

        if (started && !gameOver) update(dt)

        canvas.drawColor(Color.rgb(4, 7, 16))
        drawTunnel(canvas)
        drawObstacles(canvas)
        drawPlayer(canvas)
        drawHUD(canvas)

        postInvalidateOnAnimation()
    }

    private fun update(dt: Float) {
        speed = (speed + dt * 0.7f).coerceAtMost(MAX_SPD)
        score += (speed * dt * 1.2f).toInt()
        val dz = speed * dt

        for (i in rings.indices) {
            rings[i] -= dz
            if (rings[i] < 3f) rings[i] += TOTAL_LEN
        }

        var i = obstacles.size - 1
        while (i >= 0) {
            val o = obstacles[i]
            o.z -= dz
            if (!o.passed && o.z <= PLAYER_Z) {
                o.passed = true
                if (abs(o.x - playerX) < HIT_R && abs(o.y - playerY) < HIT_R) {
                    gameOver = true
                    if (score > best) best = score
                }
            }
            if (o.z < 3.5f || gameOver) obstacles.removeAt(i)
            i--
        }

        spawnTimer -= dt
        if (spawnTimer <= 0f && !gameOver) {
            spawnTimer = (0.78f - (speed - START_SPD) * 0.008f).coerceAtLeast(0.32f)
            val r = PLAYER_RCH
            obstacles.add(
                Obs(rnd.nextFloat() * 2 * r - r, rnd.nextFloat() * 2 * r - r, 130f)
            )
        }
    }

    private fun drawTunnel(canvas: Canvas) {
        for (i in rings.indices) {
            val z = rings[i]
            if (z < 3f) continue
            val t = ((z - 3f) / TOTAL_LEN).coerceIn(0f, 1f)
            paint.color = Color.rgb(
                10,
                (210 * (1f - t) + 25 * t).toInt(),
                (255 * (1f - t) + 70 * t).toInt()
            )
            paint.strokeWidth = 3f
            val s = TUNNEL_R
            val x0 = sx(-s, z); val y0 = sy(-s, z)
            val x1 = sx( s, z); val y1 = sy(-s, z)
            val x2 = sx( s, z); val y2 = sy( s, z)
            val x3 = sx(-s, z); val y3 = sy( s, z)
            canvas.drawLine(x0, y0, x1, y1, paint)
            canvas.drawLine(x1, y1, x2, y2, paint)
            canvas.drawLine(x2, y2, x3, y3, paint)
            canvas.drawLine(x3, y3, x0, y0, paint)
        }
    }

    private fun drawObstacles(canvas: Canvas) {
        paint.strokeWidth = 3f
       
