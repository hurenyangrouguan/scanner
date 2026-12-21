package com.luminascan.app.feature.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.luminascan.app.database.ScanPage
import com.luminascan.app.database.ScanRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 首页状态。
 *
 * @author AI-Generated
 */
data class HomeUiState(
    val pages: List<ScanPage> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val isSelectionMode: Boolean = false
)

/**
 * 首页图库与多选导出状态管理。
 *
 * @author AI-Generated
 */
class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val mRepository = ScanRepository.getInstance(application)
    private val mSelectedIds = MutableStateFlow<Set<String>>(emptySet())
    private val mIsSelectionMode = MutableStateFlow(false)

    val uiState: StateFlow<HomeUiState> = combine(
        mRepository.pages,
        mSelectedIds,
        mIsSelectionMode
    ) { pages, selectedIds, isSelectionMode ->
        val validIds = if (isSelectionMode) {
            selectedIds.filterTo(HashSet()) { id -> pages.any { it.id == id } }
        } else {
            emptySet()
        }
        HomeUiState(pages = pages, selectedIds = validIds, isSelectionMode = isSelectionMode)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    init {
        viewModelScope.launch {
            mRepository.ensureLoaded()
        }
    }

    fun enterSelection(initialId: String? = null) {
        mIsSelectionMode.value = true
        if (initialId != null) {
            mSelectedIds.value = setOf(initialId)
        }
    }

    fun exitSelection() {
        mIsSelectionMode.value = false
        mSelectedIds.value = emptySet()
    }

    fun toggleSelection(id: String) {
        mSelectedIds.update { current ->
            if (id in current) current - id else current + id
        }
    }

    fun selectAll() {
        mSelectedIds.value = mRepository.pages.value.map { it.id }.toSet()
    }

    fun deleteSelected() {
        val ids = mSelectedIds.value
        if (ids.isEmpty()) {
            return
        }
        viewModelScope.launch {
            mRepository.deletePages(ids)
            exitSelection()
        }
    }

    companion object {

        fun factory(application: Application): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HomeViewModel(application) as T
                }
            }
        }
    }
}
