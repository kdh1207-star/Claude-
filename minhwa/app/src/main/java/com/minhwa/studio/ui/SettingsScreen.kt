package com.minhwa.studio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.minhwa.studio.App
import com.minhwa.studio.data.ReadException
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(app: App, onBack: () -> Unit) {
    var key by remember { mutableStateOf(app.settings.apiKey) }
    var status by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberMainScope()

    Screen("설정", onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("신청서 사진 읽기 (AI)", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                key,
                // 붙여넣을 때 섞여 들어온 공백·줄바꿈 등은 버린다.
                { key = it.filter { c -> c in '!'..'~' }; status = "" },
                Modifier.fillMaxWidth(),
                label = { Text("Claude API 키") },
                placeholder = { Text("sk-ant-…") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            Button(
                {
                    app.settings.apiKey = key
                    if (key.isEmpty()) {
                        status = "API 키를 지웠어요."
                        return@Button
                    }
                    checking = true
                    status = "저장했어요. 키를 확인하는 중…"
                    scope.launch {
                        status = try {
                            app.formReader.checkKey(key)
                            "저장했어요. 정상적으로 연결돼요."
                        } catch (e: ReadException) {
                            e.message!!
                        }
                        checking = false
                    }
                },
                Modifier.fillMaxWidth().heightIn(min = 54.dp),
                enabled = !checking,
            ) { Text("저장하고 확인") }
            if (status.isNotEmpty()) Text(status)
            Text(
                "키는 이 폰에만 저장돼요. 신청서를 읽을 때 사진(이름·연락처 포함)이 Anthropic의 AI 서버로 전송돼요. 직접 적으면 전송되지 않아요.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
