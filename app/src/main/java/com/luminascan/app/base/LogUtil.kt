package com.luminascan.app.base

import android.util.Log
import com.luminascan.app.BuildConfig

/**
 * 统一日志工具，生产环境不输出调试日志。
 *
 * @author AI-Generated
 */
object LogUtil {

    private const val TAG = "LuminaScan"

    fun d(tag: String, msg: String) {
        if (BuildConfig.DEBUG) {
            Log.d("$TAG/$tag", msg)
        }
    }

    fun i(tag: String, msg: String) {
        Log.i("$TAG/$tag", msg)
    }

    fun w(tag: String, msg: String) {
        Log.w("$TAG/$tag", msg)
    }

    fun e(tag: String, msg: String, throwable: Throwable? = null) {
        if (throwable == null) {
            Log.e("$TAG/$tag", msg)
        } else {
            Log.e("$TAG/$tag", msg, throwable)
        }
    }
}
