package com.israadev.nuxlauncher.core.skin

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Gerakan karakter. [calm] = gerakan diam yang pelan; sisanya reaksi yang cepat. */
enum class SkinMove(val seconds: Float, val calm: Boolean = false) {
    WAVE(2.2f), CHEER(1.8f), NOD(1.0f), TILT(1.4f), SHAKE(1.2f), HOP(0.7f), SPIN(1.1f),
    LOOK_AROUND(3.8f, true), LOOK_MENU(2.8f, true), LOOK_SKY(2.6f, true), STRETCH(3.0f, true),
    SCRATCH(2.4f, true), MINE(2.0f)
}

enum class SkinTouch { HEAD, BODY, LEGS }

/**
 * Otak karakter: napas halus, gerakan acak saat diam, tertidur bila lama didiamkan, kepala mengikuti jari, reaksi
 * saat disentuh, dan diputar dengan geseran. Murni hitungan; pemanggil memanggil [update] tiap frame lalu menggambar
 * [pose]. [restYaw] = arah hadap bawaan.
 */
class SkinActor(private val restYaw: Float, private val random: Random = Random.Default) {
    val pose = SkinPose().also { it.yaw = restYaw }

    /** True selama tertidur; pemanggil boleh menurunkan jumlah frame. */
    var sleeping = false
        private set

    private var time = 0f
    private var move: SkinMove? = null
    private var moveTime = 0f
    private var nextIdle = 4f
    private var lastIdle: SkinMove? = null
    private var quiet = 0f

    private var looking = false
    private var lookX = 0f
    private var lookY = 0f
    private var lookHold = 0f

    private var dragYaw = 0f
    private var sinceDrag = 10f
    private var turn = 0f

    private var lastTap = -10f
    private var wokeAt = -10f
    private var streak = 0
    private var headTaps = 0
    private var bodyTaps = 0

    fun play(next: SkinMove) {
        sleeping = false
        quiet = 0f
        if (move == SkinMove.SPIN) return
        move = next
        moveTime = 0f
    }

    private fun wake() {
        wokeAt = time
        play(SkinMove.HOP)
    }

    fun tap(zone: SkinTouch) {
        if (sleeping) {
            wake()
            return
        }
        if (time - wokeAt < 0.6f) return
        streak = if (time - lastTap < 0.9f) streak + 1 else 1
        lastTap = time
        // Dicolek tiga kali beruntun: berputar
        if (streak >= 3) {
            streak = 0
            play(SkinMove.SPIN)
            return
        }
        play(
            when (zone) {
                SkinTouch.HEAD -> HEAD_MOVES[headTaps++ % HEAD_MOVES.size]
                SkinTouch.BODY -> BODY_MOVES[bodyTaps++ % BODY_MOVES.size]
                SkinTouch.LEGS -> SkinMove.HOP
            }
        )
    }

    /** Jari di layar, relatif terhadap tengah kepala, dalam satuan piksel skin ([dy] positif = di bawah). */
    fun lookAt(dx: Float, dy: Float) {
        if (sleeping) wake()
        looking = true
        quiet = 0f
        lookX = dx
        lookY = dy
        lookHold = 0.9f
    }

    fun stopLooking() {
        looking = false
    }

    fun drag(radians: Float) {
        sleeping = false
        quiet = 0f
        dragYaw += radians
        sinceDrag = 0f
    }

    /**
     * Maju [dt] detik. [idle] = boleh bergerak sendiri (napas, gerakan acak, tidur). Mengembalikan false bila
     * semuanya sudah diam, sehingga pemanggil boleh berhenti meminta frame.
     */
    fun update(dt: Float, idle: Boolean): Boolean {
        time += dt
        sinceDrag += dt
        if (!looking && lookHold > 0f) lookHold -= dt
        val follow = looking || lookHold > 0f

        if (idle) {
            quiet += dt
            if (quiet > SLEEP_AFTER && move == null && !follow) sleeping = true
            if (!sleeping && move == null && !follow && time >= nextIdle) {
                var pick = IDLE_MOVES[random.nextInt(IDLE_MOVES.size)]
                if (pick == lastIdle) pick = IDLE_MOVES[(IDLE_MOVES.indexOf(pick) + 1) % IDLE_MOVES.size]
                lastIdle = pick
                move = pick
                moveTime = 0f
            }
        }

        val t = SkinPose()
        var turnTarget = 0f
        var spin = 0f
        var bob = 0f

        if (sleeping) {
            val slow = sin(time * 1.2f)
            t.head.x = 0.42f + 0.05f * slow
            t.head.z = 0.14f
            t.torso.x = 0.07f
            t.breathe = 0.22f * slow
        } else if (idle) {
            val breath = sin(time * 1.9f)
            t.breathe = 0.16f * breath
            t.rightArm.z = -(0.06f + 0.035f * breath)
            t.leftArm.z = 0.06f + 0.035f * breath
            t.rightArm.x = 0.04f * sin(time * 0.9f)
            t.leftArm.x = -t.rightArm.x
            t.head.x = 0.03f * sin(time * 1.9f - 0.8f)
            t.torso.z = 0.014f * sin(time * 0.55f)
            t.cape = 0.12f + 0.05f * breath
        }

        if (follow && !sleeping) {
            val facing = restYaw + dragYaw
            t.head.y = (atan(lookX / 22f) - facing).coerceIn(-0.95f, 0.95f)
            t.head.x = atan(lookY / 30f).coerceIn(-0.45f, 0.45f)
        }

        val current = move
        if (current != null) {
            moveTime += dt
            val s = moveTime
            val p = (s / current.seconds).coerceIn(0f, 1f)
            val arc = sin(PI.toFloat() * p)
            fun ease(rise: Float, fall: Float) = max(0f, min(1f, min(s / rise, (current.seconds - s) / fall)))
            val e = ease(0.22f, 0.3f)
            when (current) {
                SkinMove.WAVE -> {
                    t.rightArm.z = (-2.4f + 0.42f * sin(s * 12f)) * e
                    t.rightArm.x = -0.15f * e
                    t.head.z = 0.11f * e
                }
                SkinMove.CHEER -> {
                    t.rightArm.z = -2.5f * e
                    t.leftArm.z = 2.5f * e
                    t.head.x = -0.16f * e
                    bob = 1.6f * abs(sin(s * 6.5f)) * e
                }
                SkinMove.NOD -> t.head.x = 0.45f * max(0f, sin(s * 12.5f))
                SkinMove.TILT -> {
                    t.head.z = -0.3f * e
                    t.breathe += 0.25f * e
                }
                SkinMove.SHAKE -> t.head.y = 0.65f * sin(s * 13f) * e
                SkinMove.HOP -> {
                    bob = 3.2f * arc
                    t.rightArm.z = -0.55f * arc
                    t.leftArm.z = 0.55f * arc
                    t.rightLeg.x = -0.18f * arc
                    t.leftLeg.x = 0.18f * arc
                }
                SkinMove.SPIN -> {
                    spin = 2f * PI.toFloat() * p * p * (3f - 2f * p)
                    bob = 2.4f * arc
                    t.rightArm.z = -0.8f * arc
                    t.leftArm.z = 0.8f * arc
                }
                SkinMove.LOOK_AROUND -> if (!follow) {
                    t.head.y = if (s < 1.6f) -0.75f else if (s < 3.1f) 0.55f else 0f
                }
                SkinMove.LOOK_MENU -> if (!follow) {
                    t.head.y = 0.7f * ease(0.3f, 0.4f)
                    turnTarget = 0.2f * ease(0.3f, 0.4f)
                }
                SkinMove.LOOK_SKY -> if (!follow) {
                    t.head.x = -0.42f * ease(0.4f, 0.5f)
                    t.head.z = 0.08f
                }
                SkinMove.STRETCH -> {
                    val slow = ease(0.8f, 0.7f)
                    t.rightArm.z = -2.65f * slow
                    t.leftArm.z = 2.65f * slow
                    t.torso.x = -0.13f * slow
                    t.head.x = -0.24f * slow
                }
                SkinMove.SCRATCH -> {
                    val slow = ease(0.4f, 0.4f)
                    t.rightArm.z = -2.45f * slow
                    t.rightArm.x = (-0.4f + 0.14f * sin(s * 19f)) * slow
                    t.head.z = -0.15f * slow
                    t.head.x = 0.1f * slow
                }
                SkinMove.MINE -> {
                    t.rightArm.x = (-1.05f - 0.6f * sin(s * 12f)) * e
                    t.head.x = 0.18f * e
                    turnTarget = -0.18f * e
                }
            }
            if (moveTime >= current.seconds) {
                move = null
                nextIdle = time + 3f + random.nextFloat() * 3.5f
            }
        }

        // Semua sendi mengejar sasarannya, jadi pergantian gerakan selalu mulus
        val rate = if (current == null || current.calm) 7f else 18f
        val k = 1f - exp(-dt * rate)
        var rest = 0f
        fun chase(from: SkinAngles, to: SkinAngles) {
            rest = max(rest, max(abs(to.x - from.x), max(abs(to.y - from.y), abs(to.z - from.z))))
            from.x += (to.x - from.x) * k
            from.y += (to.y - from.y) * k
            from.z += (to.z - from.z) * k
        }
        chase(pose.head, t.head)
        chase(pose.torso, t.torso)
        chase(pose.rightArm, t.rightArm)
        chase(pose.leftArm, t.leftArm)
        chase(pose.rightLeg, t.rightLeg)
        chase(pose.leftLeg, t.leftLeg)
        pose.breathe += (t.breathe - pose.breathe) * k
        pose.cape += (t.cape + bob * 0.12f + abs(spin % 6.28f) * 0.05f - pose.cape) * k
        turn += (turnTarget - turn) * k

        // Sesudah diputar jari, kembali menghadap depan dengan pelan (lewat arah terdekat)
        if (sinceDrag > 2.5f && dragYaw != 0f) {
            val full = 2f * PI.toFloat()
            var off = dragYaw % full
            if (off > PI) off -= full
            if (off < -PI) off += full
            off *= exp(-dt * 3f)
            dragYaw = if (abs(off) < 0.005f) 0f else off
        }
        pose.yaw = restYaw + dragYaw + turn + spin
        pose.bob = bob

        return move != null || follow || dragYaw != 0f || rest > 0.01f
    }

    private companion object {
        const val SLEEP_AFTER = 45f
        val HEAD_MOVES = listOf(SkinMove.TILT, SkinMove.SHAKE, SkinMove.NOD)
        val BODY_MOVES = listOf(SkinMove.WAVE, SkinMove.CHEER, SkinMove.MINE)
        val IDLE_MOVES = listOf(
            SkinMove.LOOK_AROUND, SkinMove.LOOK_MENU, SkinMove.LOOK_SKY, SkinMove.STRETCH,
            SkinMove.SCRATCH, SkinMove.WAVE, SkinMove.MINE
        )
    }
}
