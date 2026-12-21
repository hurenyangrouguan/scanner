package com.luminascan.app.feature.batch

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luminascan.app.R
import com.luminascan.app.common.ImageStore
import com.luminascan.app.database.ScanPage
import com.luminascan.app.feature.export.ExportSheet
import com.luminascan.app.ui.components.AuroraBackground
import com.luminascan.app.ui.theme.Danger

/**
 * 多页扫描结果页：逐页展示 AI 裁切结果，支持逐页微调与批量导出。
 *
 * @author AI-Generated
 */
@Composable
fun BatchScreen(
    viewModel: BatchViewModel,
    onBackHome: () -> Unit,
    onOpenPage: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var exportPages by remember { mutableStateOf<List<ScanPage>?>(null) }
    val readyPages = state.pages.filter { page ->
        val file = page.processedName?.let { ImageStore.processedFile(context, it) }
        page.isPrepared && file != null && file.exists() && file.length() > 0L
    }
    BackHandler(onBack = onBackHome)
    Box(modifier = Modifier.fillMaxSize()) {
        AuroraBackground()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            BatchTopBar(state = state, onBack = onBackHome)
            Spacer(Modifier.height(8.dp))
            val fatal = state.fatalMessage
            if (fatal != null) {
                BatchFatalCard(message = fatal, onHome = onBackHome)
            } else {
                BatchGridArea(
                    state = state,
                    readyPages = readyPages,
                    onOpenPage = onOpenPage,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
                BatchBottomPanel(
                    state = state,
                    readyCount = readyPages.size,
                    onHome = onBackHome,
                    onExport = { if (readyPages.isNotEmpty()) exportPages = readyPages }
                )
            }
        }
    }
    ExportSheet(pages = exportPages, onDismiss = { exportPages = null })
}

@Composable
private fun BatchGridArea(
    state: BatchUiState,
    readyPages: List<ScanPage>,
    onOpenPage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        if (state.isProcessing) {
            BatchProgressCard(state = state, modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(8.dp))
        }
        if (state.failedCount > 0) {
            Text(
                text = stringResource(R.string.batch_failed_note, state.failedCount),
                style = MaterialTheme.typography.bodySmall.copy(color = Danger),
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 2.dp)
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(items = state.pages, key = { _, page -> page.id }) { index, page ->
                BatchPageCard(
                    page = page,
                    pageNumber = index + 1,
                    isCurrent = state.isProcessing && state.currentPageId == page.id,
                    isPrepared = readyPages.any { it.id == page.id },
                    onClick = { onOpenPage(page.id) }
                )
            }
        }
    }
}
