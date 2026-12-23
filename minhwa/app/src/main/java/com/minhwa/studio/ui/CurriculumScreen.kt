package com.minhwa.studio.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minhwa.studio.App
import kotlinx.coroutines.launch

@Composable
fun CurriculumScreen(app: App, tabs: @Composable () -> Unit) {
    val doc by app.curriculum.doc.collectAsStateWithLifecycle()
    val scope = rememberMainScope()
    val snackbar = remember { SnackbarHostState() }
    var viewing by remember { mutableStateOf<Bitmap?>(null) }
    var resetting by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                snackbar.showSnackbar(if (app.curriculum.replace(uri)) "커리큘럼을 바꿨어요." else "열 수 없는 파일이에요. PDF나 사진을 골라 주세요.")
            }
        }
    }
    LaunchedEffect(Unit) { if (doc == null) app.curriculum.load() }

    Screen("커리큘럼", snackbar = snackbar, bottomBar = tabs) { padding ->
        val current = doc ?: return@Screen
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (current.pages == 0) item { Empty("등록된 커리큘럼이 없어요.\n아래에서 파일을 올려 주세요.", Modifier.height(300.dp)) }
            items(current.pages, key = { "${current.version}-$it" }) { index ->
                val page by produceState<Result<Bitmap?>?>(null) { value = Result.success(app.curriculum.page(index)) }
                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = CardDefaults.outlinedCardBorder(),
                ) {
                    val bitmap = page?.getOrNull()
                    when {
                        bitmap != null -> Image(
                            bitmap.asImageBitmap(), "커리큘럼 ${index + 1}쪽 크게 보기",
                            Modifier.fillMaxWidth().clickable { viewing = bitmap },
                            contentScale = ContentScale.FillWidth,
                        )
                        page != null -> Text("이 쪽을 표시하지 못했어요.", Modifier.padding(24.dp))
                        else -> Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    val small = MaterialTheme.typography.bodySmall
                    Text(if (current.pages > 0) "누르면 크게 볼 수 있어요" else "", style = small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row {
                        if (current.custom) TextButton({ resetting = true }) { Text("처음 파일로", style = small) }
                        TextButton({ picker.launch(arrayOf("application/pdf", "image/*")) }) { Text("파일 바꾸기", style = small) }
                    }
                }
            }
        }
    }

    viewing?.let { ImageViewer(it) { viewing = null } }
    if (resetting) {
        ConfirmDialog(
            "처음 파일로 되돌릴까요?", "올린 커리큘럼 파일은 앱에서 지워져요.", "되돌리기",
            onConfirm = {
                resetting = false
                scope.launch { app.curriculum.reset() }
            },
            onDismiss = { resetting = false },
        )
    }
}
