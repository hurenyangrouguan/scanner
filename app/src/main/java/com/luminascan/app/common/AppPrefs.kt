package com.luminascan.app.common

import android.content.Context
import androidx.core.content.edit

/**
 * 应用偏好设置。
 *
 * @author AI-Generated
 */
class AppPrefs(context: Context) {

    private val mPrefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isAutoCropEnabled(): Boolean = mPrefs.getBoolean(KEY_AUTO_CROP, true)

    fun setAutoCropEnabled(isEnabled: Boolean) {
        mPrefs.edit { putBoolean(KEY_AUTO_CROP, isEnabled) }
    }

    companion object {

        private const val PREFS_NAME = "lumina_prefs"
        private const val KEY_AUTO_CROP = "auto_crop"
    }
}
