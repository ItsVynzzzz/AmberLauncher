package com.israadev.nuxlauncher.core.skin

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Kerangka model skin bersendi untuk karakter di Home Panel. Murni hitungan (tanpa Android), sehingga satu frame hanya
 * berupa daftar sisi kotak (jajar genjang) yang tinggal digambar di Canvas. Satuannya piksel skin: x ke kanan penonton,
 * y ke atas dari telapak kaki, z ke arah penonton. Sudut dalam radian.
 */

/** Putaran satu sendi: x = angguk/ayun depan-belakang, y = menoleh, z = miring/angkat ke samping. */
class SkinAngles(var x: Float = 0f, var y: Float = 0f, var z: Float = 0f)

class SkinPose {
    var yaw = 0f
    var bob = 0f
    var breathe = 0f
    var cape = 0.12f
    val head = SkinAngles()
    val torso = SkinAngles()
    val rightArm = SkinAngles()
    val leftArm = SkinAngles()
    val rightLeg = SkinAngles()
    val leftLeg = SkinAngles()
}

/** Satu sisi siap gambar: petak sumber (satuan tekstur 64) dan jajar genjang tujuan (kiri atas + vektor kanan + bawah). */
class SkinQuad(
    val u: Int, val v: Int, val w: Int, val h: Int,
    val x: Float, val y: Float,
    val ux: Float, val uy: Float,
    val vx: Float, val vy: Float,
    val shade: Float,
    val cape: Boolean
)

object SkinRig {
    private const val HIP = 12f
    private const val CAMERA_PITCH = 0.04f
    private const val CAMERA_PIVOT = 16f

    private class Part(
        val pivotX: Float, val pivotY: Float, val pivotZ: Float,
        val x0: Float, val x1: Float, val y0: Float, val y1: Float, val z0: Float, val z1: Float,
        val w: Int, val h: Int, val d: Int,
        val u: Int, val v: Int,
        val overlayU: Int, val overlayV: Int, val grow: Float,
        val rot: SkinAngles,
        val upper: Boolean,
        val mirror: Boolean = false,
        val cape: Boolean = false
    )

    /** Putar [p] di tempat: x dulu, lalu z, lalu y. */
    private fun rotate(p: FloatArray, a: SkinAngles) {
        val y1 = p[1] * cos(a.x) - p[2] * sin(a.x)
        val z1 = p[1] * sin(a.x) + p[2] * cos(a.x)
        val x2 = p[0] * cos(a.z) - y1 * sin(a.z)
        val y2 = p[0] * sin(a.z) + y1 * cos(a.z)
        p[0] = x2 * cos(a.y) + z1 * sin(a.y)
        p[1] = y2
        p[2] = -x2 * sin(a.y) + z1 * cos(a.y)
    }

    /** Titik lokal sebuah bagian ke ruang kamera. */
    private fun place(part: Part, pose: SkinPose, x: Float, y: Float, z: Float): FloatArray {
        val p = floatArrayOf(x, y, z)
        rotate(p, part.rot)
        p[0] += part.pivotX
        p[1] += part.pivotY
        p[2] += part.pivotZ
        if (part.upper) {
            p[1] -= HIP
            rotate(p, pose.torso)
            p[1] += HIP + pose.breathe
        }
        p[1] += pose.bob
        val yx = p[0] * cos(pose.yaw) + p[2] * sin(pose.yaw)
        val yz = -p[0] * sin(pose.yaw) + p[2] * cos(pose.yaw)
        val height = p[1] - CAMERA_PIVOT
        p[0] = yx
        p[1] = CAMERA_PIVOT + height * cos(CAMERA_PITCH) - yz * sin(CAMERA_PITCH)
        p[2] = height * sin(CAMERA_PITCH) + yz * cos(CAMERA_PITCH)
        return p
    }

    private fun parts(pose: SkinPose, slim: Boolean, legacy: Boolean, hasCape: Boolean): List<Part> {
        val arm = if (slim) 3 else 4
        val list = ArrayList<Part>(7)
        if (hasCape) {
            list += Part(
                0f, 24f, -2f, -5f, 5f, -16f, 0f, -1f, 0f, 10, 16, 1, 0, 0, 0, 0, 0f,
                SkinAngles(x = pose.cape), upper = true, cape = true
            )
        }
        // kaki kanan dan kiri (kanan/kiri milik karakter, jadi kanan = sisi kiri penonton)
        list += Part(
            -2f, 12f, 0f, -2f, 2f, -12f, 0f, -2f, 2f, 4, 12, 4, 0, 16, 0, 32, if (legacy) 0f else 0.25f,
            pose.rightLeg, upper = false
        )
        list += Part(
            2f, 12f, 0f, -2f, 2f, -12f, 0f, -2f, 2f, 4, 12, 4,
            if (legacy) 0 else 16, if (legacy) 16 else 48, 0, 48, if (legacy) 0f else 0.25f,
            pose.leftLeg, upper = false, mirror = legacy
        )
        list += Part(
            0f, 12f, 0f, -4f, 4f, 0f, 12f, -2f, 2f, 8, 12, 4, 16, 16, 16, 32, if (legacy) 0f else 0.25f,
            SkinAngles(), upper = true
        )
        list += Part(
            -5f, 22f, 0f, 1f - arm, 1f, -10f, 2f, -2f, 2f, arm, 12, 4, 40, 16, 40, 32, if (legacy) 0f else 0.25f,
            pose.rightArm, upper = true
        )
        list += Part(
            5f, 22f, 0f, -1f, arm - 1f, -10f, 2f, -2f, 2f, arm, 12, 4,
            if (legacy) 40 else 32, if (legacy) 16 else 48, 48, 48, if (legacy) 0f else 0.25f,
            pose.leftArm, upper = true, mirror = legacy
        )
        list += Part(
            0f, 24f, 0f, -4f, 4f, 0f, 8f, -4f, 4f, 8, 8, 8, 0, 0, 32, 0, 0.5f,
            pose.head, upper = true
        )
        return list
    }

    /** Semua sisi yang menghadap kamera, urut dari yang terjauh. */
    fun build(pose: SkinPose, slim: Boolean, legacy: Boolean, hasCape: Boolean): List<SkinQuad> {
        val out = ArrayList<SkinQuad>(48)
        val sorted = parts(pose, slim, legacy, hasCape).sortedBy {
            place(it, pose, (it.x0 + it.x1) / 2f, (it.y0 + it.y1) / 2f, (it.z0 + it.z1) / 2f)[2]
        }
        for (part in sorted) {
            box(out, part, pose, part.u, part.v, 0f)
            if (part.grow > 0f) box(out, part, pose, part.overlayU, part.overlayV, part.grow)
        }
        return out
    }

    private fun box(out: MutableList<SkinQuad>, part: Part, pose: SkinPose, u: Int, v: Int, e: Float) {
        val x0 = part.x0 - e
        val x1 = part.x1 + e
        val y0 = part.y0 - e
        val y1 = part.y1 + e
        val z0 = part.z0 - e
        val z1 = part.z1 + e
        val w = part.w
        val h = part.h
        val d = part.d

        // Sudut kiri atas, kanan atas, dan kiri bawah sebuah sisi, dilihat dari luar
        fun face(su: Int, sv: Int, sw: Int, sh: Int, tl: FloatArray, tr: FloatArray, bl: FloatArray) {
            val a = place(part, pose, tl[0], tl[1], tl[2])
            val b = place(part, pose, tr[0], tr[1], tr[2])
            val c = place(part, pose, bl[0], bl[1], bl[2])
            var ux = b[0] - a[0]
            var uy = b[1] - a[1]
            val uz = b[2] - a[2]
            val vx = c[0] - a[0]
            val vy = c[1] - a[1]
            val vz = c[2] - a[2]
            // normal keluar = v × u
            val nx = vy * uz - vz * uy
            val ny = vz * ux - vx * uz
            val nz = vx * uy - vy * ux
            if (nz <= 0.01f) return
            val length = sqrt(nx * nx + ny * ny + nz * nz)
            val shade = min(1f, 0.72f + 0.28f * (nz / length) + 0.08f * max(0f, ny / length))
            var x = a[0]
            var y = a[1]
            if (part.mirror) {
                x = b[0]
                y = b[1]
                ux = -ux
                uy = -uy
            }
            out += SkinQuad(su, sv, sw, sh, x, y, ux, uy, vx, vy, shade, part.cape)
        }

        // Jubah dipasang terbalik: sisi "depan" teksturnya menghadap ke belakang
        val frontU = if (part.cape) u + d + w + d else u + d
        val backU = if (part.cape) u + d else u + d + w + d
        // Anggota badan cermin (skin lama 64x32): sisi samping ditukar
        val leftSide = if (part.mirror) u + d + w else u
        val rightSide = if (part.mirror) u else u + d + w

        face(frontU, v + d, w, h, floatArrayOf(x0, y1, z1), floatArrayOf(x1, y1, z1), floatArrayOf(x0, y0, z1))
        face(backU, v + d, w, h, floatArrayOf(x1, y1, z0), floatArrayOf(x0, y1, z0), floatArrayOf(x1, y0, z0))
        face(leftSide, v + d, d, h, floatArrayOf(x0, y1, z0), floatArrayOf(x0, y1, z1), floatArrayOf(x0, y0, z0))
        face(rightSide, v + d, d, h, floatArrayOf(x1, y1, z1), floatArrayOf(x1, y1, z0), floatArrayOf(x1, y0, z1))
        face(u + d, v, w, d, floatArrayOf(x0, y1, z0), floatArrayOf(x1, y1, z0), floatArrayOf(x0, y1, z1))
        face(u + d + w, v, w, d, floatArrayOf(x0, y0, z1), floatArrayOf(x1, y0, z1), floatArrayOf(x0, y0, z0))
    }
}
