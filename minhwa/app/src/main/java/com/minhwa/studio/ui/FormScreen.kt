package com.minhwa.studio.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.minhwa.studio.App
import kotlinx.coroutines.launch

/** 종이 수강신청서 사진 보관. 사진을 고르면 바로 저장된다. */
@Composable
fun FormScreen(app: App, studentId: Long, onBack: () -> Unit) {
    val dao = app.db.dao()
    val item by remember(studentId) { dao.student(studentId) }.collectAsStateWithLifecycle(null)
    val scope = rememberMainScope()
    val snackbar = remember { SnackbarHostState() }
    var viewing by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    val picker = rememberPhotoPicker(app, { scope.launch { snackbar.showSnackbar(it) } }) { files ->
        scope.launch { dao.addFormPhotos(studentId, files) }
    }

    Screen("수강신청서", onBack, snackbar) { padding ->
        val current = item ?: return@Screen
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { PhotoButtons(picker) }
            if (current.formFiles.isEmpty()) {
                item { Empty("${current.student.name} 님의 종이 신청서를\n사진으로 등록해 주세요.", Modifier.height(240.dp)) }
            }
            items(current.formFiles, key = { it }) { name ->
                Column {
                    AsyncImage(
                        app.photos.file(name), "신청서 사진 크게 보기",
                        Modifier.fillMaxWidth().heightIn(min = 120.dp).clip(RoundedCornerShape(12.dp)).clickable { viewing = name },
                        contentScale = ContentScale.FillWidth,
                    )
                    TextButton({ deleting = name }, Modifier.align(Alignment.End)) {
                        Text("사진 삭제", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    viewing?.let { PhotoViewer(app, it) { viewing = null } }
    deleting?.let { name ->
        ConfirmDialog(
            "정말 삭제할까요?", "이 신청서 사진이 지워지고 되돌릴 수 없어요. 다시 보려면 사진을 새로 등록해야 해요.", "삭제",
            onConfirm = {
                deleting = null
                scope.launch { dao.deleteFormPhoto(name) }
            },
            onDismiss = { deleting = null },
        )
    }
}
