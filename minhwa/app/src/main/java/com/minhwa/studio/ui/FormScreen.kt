package com.minhwa.studio.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.minhwa.studio.App
import com.minhwa.studio.data.FORM_FIELDS
import com.minhwa.studio.data.FieldType
import com.minhwa.studio.data.FormField
import com.minhwa.studio.data.ReadException
import com.minhwa.studio.data.Student
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun FormScreen(app: App, studentId: Long, onBack: () -> Unit, onSettings: () -> Unit) {
    var student by remember { mutableStateOf<Student?>(null) }
    LaunchedEffect(studentId) { student = app.db.dao().student(studentId).first() }
    student?.let { FormEditor(app, it, onBack, onSettings) }
}

@Composable
private fun FormEditor(app: App, student: Student, onBack: () -> Unit, onSettings: () -> Unit) {
    // 처음 작성할 때는 이미 아는 이름을 채워 준다.
    val initial = if (student.hasForm) student.form else mapOf("name" to student.name)
    var values by rememberSaveable { mutableStateOf(HashMap(initial)) }
    var photo by rememberSaveable { mutableStateOf(student.formPhoto) }
    var aiFilled by rememberSaveable { mutableStateOf(ArrayList<String>()) }
    var conflicts by rememberSaveable { mutableStateOf(HashMap<String, String>()) }
    var viewing by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    var needKey by rememberSaveable { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val scope = rememberMainScope()
    val snackbar = remember { SnackbarHostState() }
    fun message(text: String) { scope.launch { snackbar.showSnackbar(text) } }

    fun fill(found: Map<String, String>) {
        values = HashMap(values + found)
        aiFilled = ArrayList((aiFilled + found.keys).distinct())
    }

    fun read(name: String) {
        val key = app.settings.apiKey
        if (key.isEmpty()) {
            needKey = true
            return
        }
        reading = true
        scope.launch {
            try {
                val found = app.formReader.read(app.photos.file(name), key)
                // 빈칸은 바로 채우고, 이미 적힌 내용과 다르면 물어본다.
                val (blank, written) = found.entries.partition { values[it.key].isNullOrBlank() }
                fill(blank.associate { it.toPair() })
                conflicts = HashMap(written.filter { values[it.key] != it.value }.associate { it.toPair() })
                if (found.isEmpty()) message("읽을 수 있는 글씨를 찾지 못했어요.")
            } catch (e: ReadException) {
                message(e.message!!)
            } finally {
                reading = false
            }
        }
    }

    val picker = rememberPhotoPicker(app, ::message) { files ->
        photo = files.first()
        read(files.first())
    }
    val cleaned = values.filterValues { it.isNotBlank() }
    val dirty = cleaned != initial || photo != student.formPhoto
    val back = { if (dirty) leaving = true else onBack() }
    BackHandler(dirty) { leaving = true }

    Screen(
        title = "수강신청서",
        onBack = back,
        snackbar = snackbar,
        bottomBar = {
            SaveBar(enabled = (dirty || !student.hasForm) && !reading && !saving) {
                saving = true
                scope.launch {
                    app.db.dao().updateForm(student.id, cleaned, photo)
                    onBack()
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            photo?.let {
                AsyncImage(
                    app.photos.file(it), "신청서 사진 크게 보기",
                    Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp)).clickable { viewing = true },
                    contentScale = ContentScale.Crop,
                )
            }
            PhotoButtons(picker, enabled = !reading)
            when {
                reading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(Modifier.size(26.dp))
                    Text("신청서를 읽고 있어요…")
                }
                photo != null -> Button({ read(photo!!) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("사진 읽어서 칸 채우기") }
                else -> Text("종이 신청서를 찍으면 AI가 읽어서 아래 칸을 채워 줘요. 직접 적어도 돼요.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            FORM_FIELDS.forEach { field ->
                if (field.key == "tuition") Text("납부내역", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
                FieldInput(field, values[field.key].orEmpty(), field.key in aiFilled) {
                    values = HashMap(values + (field.key to it))
                    aiFilled = ArrayList(aiFilled - field.key)
                }
            }
        }
    }

    photo?.takeIf { viewing }?.let { PhotoViewer(app, it) { viewing = false } }
    if (leaving) LeaveDialog(onLeave = { leaving = false; onBack() }, onStay = { leaving = false })
    if (needKey) {
        ConfirmDialog(
            "API 키가 필요해요", "사진은 첨부됐어요. 설정에서 API 키를 한 번 등록하면 AI가 칸을 채워 줘요.", "설정 열기",
            onConfirm = { needKey = false; onSettings() },
            onDismiss = { needKey = false },
            dismiss = "직접 적기",
        )
    }
    if (conflicts.isNotEmpty()) {
        ConfirmDialog(
            title = "이미 적힌 내용과 달라요",
            text = FORM_FIELDS.filter { it.key in conflicts }
                .joinToString("\n\n") { "${it.label}\n${values[it.key]} → ${conflicts[it.key]}" },
            confirm = "사진 내용으로",
            onConfirm = { fill(conflicts); conflicts = HashMap() },
            onDismiss = { conflicts = HashMap() },
            dismiss = "그대로 두기",
        )
    }
}

@Composable
private fun FieldInput(field: FormField, value: String, fromAi: Boolean, onChange: (String) -> Unit) {
    val hint = if (fromAi) "AI가 채운 칸이에요. 맞는지 확인해 주세요." else null
    val tint = MaterialTheme.colorScheme.tertiaryContainer
    val colors = if (fromAi) OutlinedTextFieldDefaults.colors(focusedContainerColor = tint, unfocusedContainerColor = tint)
    else OutlinedTextFieldDefaults.colors()
    when (field.type) {
        FieldType.DATE -> DateField(
            field.label,
            value.takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
            { onChange(it?.toString().orEmpty()) },
            supporting = hint, colors = colors,
        )
        FieldType.CHOICE -> Column {
            Text(field.label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                field.options.forEach { option ->
                    FilterChip(
                        selected = value == option,
                        onClick = { onChange(if (value == option) "" else option) },
                        label = { Text(option, Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) },
                    )
                }
            }
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall)
        }
        else -> OutlinedTextField(
            value = value,
            onValueChange = { onChange(if (field.type == FieldType.MONEY) it.filter { c -> c in '0'..'9' }.take(9) else it) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(field.label) },
            singleLine = true,
            suffix = if (field.type == FieldType.MONEY) ({ Text("원") }) else null,
            supportingText = hint?.let { { Text(it) } },
            visualTransformation = if (field.type == FieldType.MONEY) ThousandsSeparator else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(
                keyboardType = when (field.type) {
                    FieldType.PHONE -> KeyboardType.Phone
                    FieldType.MONEY -> KeyboardType.Number
                    else -> KeyboardType.Text
                },
            ),
            colors = colors,
        )
    }
}

/** 150000을 150,000으로 보여 준다. 저장되는 값은 숫자 그대로다. */
internal object ThousandsSeparator : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val n = text.length
        val shown = text.text.reversed().chunked(3).joinToString(",").reversed()
        // 원본 위치 i 앞에 들어간 쉼표 수 = 전체 쉼표 - i 뒤에 남은 쉼표
        fun commas(rest: Int) = if (rest > 0) (rest - 1) / 3 else 0
        fun toShown(i: Int) = i + commas(n) - commas(n - i)
        return TransformedText(
            AnnotatedString(shown),
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int) = toShown(offset)
                override fun transformedToOriginal(offset: Int) = (0..n).last { toShown(it) <= offset }
            },
        )
    }
}
