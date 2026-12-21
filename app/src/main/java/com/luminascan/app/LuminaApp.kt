package com.luminascan.app

import android.app.Application
import com.luminascan.app.database.ScanRepository

/**
 * 应用入口，初始化图库仓库单例。
 *
 * @author AI-Generated
 */
class LuminaApp : Application() {

    override fun onCreate() {
        super.onCreate()
        ScanRepository.getInstance(this)
    }
}
