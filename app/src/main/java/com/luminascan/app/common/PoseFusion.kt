package com.luminascan.app.common

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 手机姿态快照，角度单位为度。
 *
 * @param tiltDeg 屏幕法线与竖直方向的夹角，0 为水平平放，90 为竖直
 * @param rollDeg 图像平面内相对重力的顺时针横滚角
 * @param upX 图像坐标系（x 向右、y 向下）中重力反方向单位向量 x 分量
 * @param upY 图像坐标系（x 向右、y 向下）中重力反方向单位向量 y 分量
 * @param timestampMs 采样时间
 * @author AI-Generated
 */
data class PoseSnapshot(
    val tiltDeg: Float,
    val rollDeg: Float,
    val upX: Float,
    val upY: Float,
    val timestampMs: Long = 0L
) {

    val isValid: Boolean
        get() = tiltDeg in 0f..180f && upX.isFinite() && upY.isFinite()

    companion object {

        const val INVALID_TILT = -1f
    }
}

/**
 * 加速计与陀螺仪互补滤波姿态解算。
 *
 * @author AI-Generated
 */
class PoseFusion {

    private var mQw = 1.0
    private var mQx = 0.0
    private var mQy = 0.0
    private var mQz = 0.0
    private var mHasOrientation = false
    private var mLastGyroNs = 0L
    private var mHasGyroTime = false

    fun reset() {
        mQw = 1.0
        mQx = 0.0
        mQy = 0.0
        mQz = 0.0
        mHasOrientation = false
        mLastGyroNs = 0L
        mHasGyroTime = false
    }

    fun onAccelerometer(ax: Double, ay: Double, az: Double) {
        val norm = sqrt(ax * ax + ay * ay + az * az)
        if (norm < 1e-3 || !norm.isFinite()) {
            return
        }
        val ux = ax / norm
        val uy = ay / norm
        val uz = az / norm
        if (!mHasOrientation) {
            val initial = quaternionFromTo(ux, uy, uz, 0.0, 0.0, 1.0)
            setQuaternion(initial[0], initial[1], initial[2], initial[3])
            mHasOrientation = true
            return
        }
        val r = rotationMatrix()
        val cx = r[0] * ux + r[1] * uy + r[2] * uz
        val cy = r[3] * ux + r[4] * uy + r[5] * uz
        val cz = r[6] * ux + r[7] * uy + r[8] * uz
        val dot = cz.coerceIn(-1.0, 1.0)
        val crossX = cy
        val crossY = -cx
        val crossNorm = hypot(crossX, crossY)
        if (crossNorm < 1e-9) {
            return
        }
        val angle = atan2(crossNorm, dot) * ACCEL_GAIN
        if (angle < 1e-9) {
            return
        }
        val inv = 1.0 / crossNorm
        val correction = quaternionFromAxisAngle(crossX * inv, crossY * inv, 0.0, angle)
        val next = multiply(correction, doubleArrayOf(mQw, mQx, mQy, mQz))
        setQuaternion(next[0], next[1], next[2], next[3])
    }

    fun onGyroscope(gx: Double, gy: Double, gz: Double, timestampNs: Long) {
        if (!mHasOrientation) {
            return
        }
        if (!mHasGyroTime) {
            mLastGyroNs = timestampNs
            mHasGyroTime = true
            return
        }
        val dt = (timestampNs - mLastGyroNs) * 1e-9
        mLastGyroNs = timestampNs
        if (dt <= 0.0 || dt > MAX_GYRO_DT) {
            return
        }
        val omega = sqrt(gx * gx + gy * gy + gz * gz)
        if (omega < 1e-9 || !omega.isFinite()) {
            return
        }
        val delta = quaternionFromAxisAngle(gx / omega, gy / omega, gz / omega, omega * dt)
        val next = multiply(doubleArrayOf(mQw, mQx, mQy, mQz), delta)
        setQuaternion(next[0], next[1], next[2], next[3])
    }

    fun snapshot(timestampMs: Long = 0L): PoseSnapshot? {
        if (!mHasOrientation) {
            return null
        }
        val r = rotationMatrix()
        // 第三行为世界重力反方向在设备坐标系中的表示
        val ux = r[6]
        val uy = r[7]
        val uz = r[8].coerceIn(-1.0, 1.0)
        val tilt = Math.toDegrees(acos(uz)).toFloat()
        val horizontal = hypot(ux, uy)
        if (horizontal < 1e-4) {
            return PoseSnapshot(tilt, 0f, 0f, -1f, timestampMs)
        }
        val roll = Math.toDegrees(atan2(-ux, uy)).toFloat()
        val upX = (ux / horizontal).toFloat()
        val upY = (-uy / horizontal).toFloat()
        return PoseSnapshot(tilt, roll, upX, upY, timestampMs)
    }

    private fun setQuaternion(w: Double, x: Double, y: Double, z: Double) {
        val norm = sqrt(w * w + x * x + y * y + z * z)
        if (norm < 1e-12) {
            mQw = 1.0
            mQx = 0.0
            mQy = 0.0
            mQz = 0.0
            return
        }
        mQw = w / norm
        mQx = x / norm
        mQy = y / norm
        mQz = z / norm
    }

    private fun rotationMatrix(): DoubleArray {
        val xx = mQx * mQx
        val yy = mQy * mQy
        val zz = mQz * mQz
        val xy = mQx * mQy
        val xz = mQx * mQz
        val yz = mQy * mQz
        val wx = mQw * mQx
        val wy = mQw * mQy
        val wz = mQw * mQz
        return doubleArrayOf(
            1.0 - 2.0 * (yy + zz), 2.0 * (xy - wz), 2.0 * (xz + wy),
            2.0 * (xy + wz), 1.0 - 2.0 * (xx + zz), 2.0 * (yz - wx),
            2.0 * (xz - wy), 2.0 * (yz + wx), 1.0 - 2.0 * (xx + yy)
        )
    }

    private fun quaternionFromAxisAngle(ax: Double, ay: Double, az: Double, angle: Double): DoubleArray {
        val half = angle * 0.5
        val sinHalf = sin(half)
        return doubleArrayOf(cos(half), ax * sinHalf, ay * sinHalf, az * sinHalf)
    }

    private fun multiply(a: DoubleArray, b: DoubleArray): DoubleArray {
        val aw = a[0]
        val ax = a[1]
        val ay = a[2]
        val az = a[3]
        val bw = b[0]
        val bx = b[1]
        val by = b[2]
        val bz = b[3]
        return doubleArrayOf(
            aw * bw - ax * bx - ay * by - az * bz,
            aw * bx + ax * bw + ay * bz - az * by,
            aw * by - ax * bz + ay * bw + az * bx,
            aw * bz + ax * by - ay * bx + az * bw
        )
    }

    private fun quaternionFromTo(
        ax: Double,
        ay: Double,
        az: Double,
        bx: Double,
        by: Double,
        bz: Double
    ): DoubleArray {
        val dot = (ax * bx + ay * by + az * bz).coerceIn(-1.0, 1.0)
        if (dot > 1.0 - 1e-10) {
            return doubleArrayOf(1.0, 0.0, 0.0, 0.0)
        }
        val cx = ay * bz - az * by
        val cy = az * bx - ax * bz
        val cz = ax * by - ay * bx
        if (dot < -1.0 + 1e-10) {
            var ox = 1.0
            var oy = 0.0
            var oz = 0.0
            if (abs(ax) > 0.9) {
                ox = 0.0
                oy = 1.0
            }
            val px = ay * oz - az * oy
            val py = az * ox - ax * oz
            val pz = ax * oy - ay * ox
            val pnorm = sqrt(px * px + py * py + pz * pz).coerceAtLeast(1e-12)
            return doubleArrayOf(0.0, px / pnorm, py / pnorm, pz / pnorm)
        }
        return doubleArrayOf(1.0 + dot, cx, cy, cz)
    }

    companion object {

        private const val ACCEL_GAIN = 0.08
        private const val MAX_GYRO_DT = 0.1
    }
}
