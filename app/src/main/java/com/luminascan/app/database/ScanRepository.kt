package com.luminascan.app.database

import android.content.Context
import com.luminascan.app.common.ImageStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 扫描图库仓库，维护内存状态与本地索引。
 *
 * @author AI-Generated
 */
class ScanRepository private constructor(context: Context) {

    private val mAppContext = context.applicationContext
    private val mStore = LibraryStore(mAppContext)
    private val mMutex = Mutex()
    private val mPages = MutableStateFlow<List<ScanPage>>(emptyList())
    private var mIsLoaded = false

    val pages: StateFlow<List<ScanPage>> = mPages.asStateFlow()

    suspend fun ensureLoaded() {
        mMutex.withLock {
            if (!mIsLoaded) {
                loadLocked()
            }
        }
    }

    suspend fun getPage(id: String): ScanPage? {
        mMutex.withLock {
            if (!mIsLoaded) {
                loadLocked()
            }
            return mPages.value.firstOrNull { it.id == id }
        }
    }

    suspend fun addPage(page: ScanPage) {
        mMutex.withLock {
            if (!mIsLoaded) {
                loadLocked()
            }
            val next = (mPages.value.filterNot { it.id == page.id } + page).sortedByDescending { it.createdAt }
            mPages.value = next
            persistLocked()
        }
    }

    suspend fun updatePage(page: ScanPage) {
        mMutex.withLock {
            if (!mIsLoaded) {
                loadLocked()
            }
            val next = mPages.value.map { if (it.id == page.id) page else it }
                .sortedByDescending { it.createdAt }
            mPages.value = next
            persistLocked()
        }
    }

    suspend fun deletePage(page: ScanPage) {
        mMutex.withLock {
            if (!mIsLoaded) {
                loadLocked()
            }
            mPages.value = mPages.value.filterNot { it.id == page.id }
            persistLocked()
            deleteFilesLocked(page)
        }
    }

    suspend fun deletePages(ids: Set<String>) {
        if (ids.isEmpty()) {
            return
        }
        mMutex.withLock {
            if (!mIsLoaded) {
                loadLocked()
            }
            val removed = mPages.value.filter { it.id in ids }
            if (removed.isEmpty()) {
                return
            }
            mPages.value = mPages.value.filterNot { it.id in ids }
            persistLocked()
            withContext(Dispatchers.IO) {
                removed.forEach { page ->
                    ImageStore.deleteQuietly(ImageStore.originalFile(mAppContext, page.originalName))
                    page.processedName?.let { ImageStore.deleteQuietly(ImageStore.processedFile(mAppContext, it)) }
                }
            }
        }
    }

    private suspend fun loadLocked() {
        val loaded = withContext(Dispatchers.IO) {
            mStore.load()
                .map { page ->
                    if (page.isPrepared && page.renderVersion < ScanPage.CURRENT_RENDER_VERSION) {
                        page.copy(isPrepared = false)
                    } else {
                        page
                    }
                }
                .sortedByDescending { it.createdAt }
        }
        mPages.value = loaded
        mIsLoaded = true
    }

    private suspend fun persistLocked() {
        withContext(Dispatchers.IO) {
            mStore.save(mPages.value)
        }
    }

    private suspend fun deleteFilesLocked(page: ScanPage) {
        withContext(Dispatchers.IO) {
            ImageStore.deleteQuietly(ImageStore.originalFile(mAppContext, page.originalName))
            page.processedName?.let { ImageStore.deleteQuietly(ImageStore.processedFile(mAppContext, it)) }
        }
    }

    fun originalFile(page: ScanPage): File = ImageStore.originalFile(mAppContext, page.originalName)

    fun processedFile(page: ScanPage): File? {
        return page.processedName?.let { ImageStore.processedFile(mAppContext, it) }
    }

    companion object {

        @Volatile
        private var sInstance: ScanRepository? = null

        fun getInstance(context: Context): ScanRepository {
            return sInstance ?: synchronized(this) {
                sInstance ?: ScanRepository(context.applicationContext).also { sInstance = it }
            }
        }
    }
}
