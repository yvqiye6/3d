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
        for (o in obstacles) {
            val z = o.z
            if (z < 3.2f) continue
            val s = OBST_HALF
            val zn = z - s
            val zf = z + s
            if (zn < 0.6f) continue

            tmpX[0] = sx(o.x - s, zn); tmpY[0] = sy(o.y - s, zn)
            tmpX[1] = sx(o.x + s, zn); tmpY[1] = sy(o.y - s, zn)
            tmpX[2] = sx(o.x + s, zn); tmpY[2] = sy(o.y + s, zn)
            tmpX[3] = sx(o.x - s, zn); tmpY[3] = sy(o.y + s, zn)
            tmpX[4] = sx(o.x - s, zf); tmpY[4] = sy(o.y - s, zf)
            tmpX[5] = sx(o.x + s, zf); tmpY[5] = sy(o.y - s, zf)
            tmpX[6] = sx(o.x + s, zf); tmpY[6] = sy(o.y + s, zf)
            tmpX[7] = sx(o.x - s, zf); tmpY[7] = sy(o.y + s, zf)

            val t = ((z - PLAYER_Z) / 125f).coerceIn(0f, 1f)
            paint.color = Color.rgb(
                (255 * (1f - t) + 70 * t).toInt(),
                (95 * (1f - t) + 20 * t).toInt(),
                (65 * (1f - t) + 20 * t).toInt()
            )
            canvas.drawLine(tmpX[0], tmpY[0], tmpX[1], tmpY[1], paint)
            canvas.drawLine(tmpX[1], tmpY[1], tmpX[2], tmpY[2], paint)
            canvas.drawLine(tmpX[2], tmpY[2], tmpX[3], tmpY[3], paint)
            canvas.drawLine(tmpX[3], tmpY[3], tmpX[0], tmpY[0], paint)
            canvas.drawLine(tmpX[4], tmpY[4], tmpX[5], tmpY[5], paint)
            canvas.drawLine(tmpX[5], tmpY[5], tmpX[6], tmpY[6], paint)
            canvas.drawLine(tmpX[6], tmpY[6], tmpX[7], tmpY[7], paint)
            canvas.drawLine(tmpX[7], tmpY[7], tmpX[4], tmpY[4], paint)
            canvas.drawLine(tmpX[0], tmpY[0], tmpX[4], tmpY[4], paint)
            canvas.drawLine(tmpX[1], tmpY[1], tmpX[5], tmpY[5], paint)
            canvas.drawLine(tmpX[2], tmpY[2], tmpX[6], tmpY[6], paint)
            canvas.drawLine(tmpX[3], tmpY[3], tmpX[7], tmpY[7], paint)
        }
    }    
       
    private fun drawPlayer(canvas: Canvas) {
        val s = PLAYER_SZ
        val px = playerX
        val py = playerY
        val pz = PLAYER_Z
        val vx = floatArrayOf(px + s, px - s, px, px, px, px)
        val vy = floatArrayOf(py, py, py + s, py - s, py, py)
        val vz = floatArrayOf(pz, pz, pz, pz, pz + s, pz - s)
        val sxArr = FloatArray(6)
        val syArr = FloatArray(6)
        for (i in 0..5) {
            if (vz[i] < 0.6f) return
            sxArr[i] = sx(vx[i], vz[i])
            syArr[i] = sy(vy[i], vz[i])
        }
        val edges = intArrayOf(
            0, 2, 0, 3, 0, 4, 0, 5,
            1, 2, 1, 3, 1, 4, 1, 5,
            2, 4, 2, 5, 3, 4, 3, 5
        )
        paint.strokeWidth = 3.5f
        paint.color = Color.rgb(120, 255, 255)
        var k = 0
        while (k < edges.size) {
            val a = edges[k]; val b = edges[k + 1]
            canvas.drawLine(sxArr[a], syArr[a], sxArr[b], syArr[b], paint)
            k += 2
        }
        paint.strokeWidth = 8f
        paint.color = Color.argb(60, 120, 255, 255)
        k = 0
        while (k < edges.size) {
            val a = edges[k]; val b = edges[k + 1]
            canvas.drawLine(sxArr[a], syArr[a], sxArr[b], syArr[b], paint)
            k += 2
        }
    }
    private fun drawHUD(canvas: Canvas) {
        textPaint.color = Color.argb(220, 120, 220, 255)
        textPaint.textSize = w * 0.05f
        canvas.drawText("SCORE $score", w / 2f, h * 0.09f, textPaint)

        textPaint.color = Color.argb(160, 255, 255, 255)
        textPaint.textSize = w * 0.035f
        canvas.drawText("BEST $best", w / 2f, h * 0.15f, textPaint)

        if (!started) {
            textPaint.color = Color.argb(230, 160, 255, 255)
            textPaint.textSize = w * 0.07f
            canvas.drawText("TOUCH TO START", w / 2f, h * 0.5f, textPaint)
            textPaint.textSize = w * 0.04f
            textPaint.color = Color.argb(160, 255, 255, 255)
            canvas.drawText("Drag to dodge the blocks", w / 2f, h * 0.58f, textPaint)
        }

        if (gameOver) {
            textPaint.color = Color.argb(235, 255, 90, 90)
            textPaint.textSize = w * 0.1f
            canvas.drawText("GAME OVER", w / 2f, h * 0.45f, textPaint)
            textPaint.color = Color.WHITE
            textPaint.textSize = w * 0.06f
            canvas.drawText("Score $score", w / 2f, h * 0.53f, textPaint)
            textPaint.color = Color.argb(200, 160, 255, 255)
            textPaint.textSize = w * 0.045f
            canvas.drawText("TAP TO RESTART", w / 2f, h * 0.62f, textPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!started) {
                    started = true
                    reset()
                } else if (gameOver) {
                    reset()
                    gameOver = false
                }
                lastTX = event.x
                lastTY = event.y
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastTX
                val dy = event.y - lastTY
                lastTX = event.x
                lastTY = event.y
                if (started && !gameOver) {
                    val k = PLAYER_Z / F * 2.0f
                    playerX = (playerX + dx * k).coerceIn(-PLAYER_RCH, PLAYER_RCH)
                    playerY = (playerY + dy * k).coerceIn(-PLAYER_RCH, PLAYER_RCH)
                }
            }
        }
        return true
    }

    private fun reset() {
        for (i in rings.indices) rings[i] = 6f + i * RING_GAP
        obstacles.clear()
        playerX = 0f
        playerY = 0f
        speed = START_SPD
        score = 0
        spawnTimer = 0.8f
        gameOver = false
    }
}
   
