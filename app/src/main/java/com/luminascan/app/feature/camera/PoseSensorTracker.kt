package com.luminascan.app.feature.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import com.luminascan.app.base.LogUtil
import com.luminascan.app.common.PoseFusion
import com.luminascan.app.common.PoseSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 加速计与陀螺仪姿态跟踪器，传感器回调运行在独立线程。
 *
 * @author AI-Generated
 */
class PoseSensorTracker(context: Context) {

    private val mSensorManager = context.applicationContext
        .getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val mAccelerometer = mSensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val mGyroscope = mSensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val mFusion = PoseFusion()
    private val mState = MutableStateFlow<PoseSnapshot?>(null)
    private var mThread: HandlerThread? = null
    private var mLastPublishMs = 0L
    @Volatile
    private var mIsRunning = false
    private val mListener = object : SensorEventListener {

        override fun onSensorChanged(event: SensorEvent) {
            val values = event.values
            when (event.sensor.type) {
                Sensor.TYPE_ACCELEROMETER -> mFusion.onAccelerometer(
                    values[0].toDouble(), values[1].toDouble(), values[2].toDouble()
                )
                Sensor.TYPE_GYROSCOPE -> mFusion.onGyroscope(
                    values[0].toDouble(), values[1].toDouble(), values[2].toDouble(), event.timestamp
                )
                else -> return
            }
            val now = SystemClock.elapsedRealtime()
            if (now - mLastPublishMs >= PUBLISH_INTERVAL_MS) {
                mLastPublishMs = now
                mState.value = mFusion.snapshot(now)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    val pose: StateFlow<PoseSnapshot?> = mState.asStateFlow()

    val isAvailable: Boolean
        get() = mAccelerometer != null

    fun start() {
        if (mIsRunning) {
            return
        }
        val manager = mSensorManager
        val accel = mAccelerometer
        if (manager == null || accel == null) {
            LogUtil.w(TAG, "设备缺少加速计，姿态校正不可用")
            return
        }
        mFusion.reset()
        val thread = HandlerThread("lumina-pose").apply { start() }
        val handler = Handler(thread.looper)
        val accelRegistered = manager.registerListener(
            mListener, accel, SensorManager.SENSOR_DELAY_GAME, handler
        )
        if (!accelRegistered) {
            LogUtil.w(TAG, "加速计注册失败")
            thread.quitSafely()
            return
        }
        val gyroRegistered = mGyroscope?.let {
            manager.registerListener(mListener, it, SensorManager.SENSOR_DELAY_GAME, handler)
        } ?: false
        mThread = thread
        mLastPublishMs = 0L
        mIsRunning = true
        LogUtil.i(TAG, "姿态跟踪已启动: gyroscope=$gyroRegistered")
    }

    fun stop() {
        if (!mIsRunning) {
            return
        }
        mSensorManager?.unregisterListener(mListener)
        mThread?.quitSafely()
        mThread = null
        mIsRunning = false
        LogUtil.i(TAG, "姿态跟踪已停止")
    }

    fun currentPose(): PoseSnapshot? = mState.value

    companion object {

        private const val TAG = "PoseSensorTracker"
        private const val PUBLISH_INTERVAL_MS = 60L
    }
}
