package com.minhwa.studio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.minhwa.studio.data.Student

/*
 * 화면 공통 규칙
 * - 그 화면에서 할 일은 언제나 맨 아래 파란 버튼 하나
 * - 수정, 삭제처럼 가끔 쓰는 일은 오른쪽 위 ⋮ 메뉴
 * - 같은 수강생은 어디서나 같은 색
 */

// 민화 안료 느낌의 옅은 색.
private val PIGMENTS = listOf(
    0xFFF3C9BB, 0xFFC5DAC9, 0xFFC9D7E8, 0xFFF3DDA6, 0xFFDDCBE3, 0xFFBFDDDD, 0xFFEBCAD6, 0xFFDAD9B0,
).map { Color(it) }

fun pigment(key: Int) = PIGMENTS[Math.floorMod(key, PIGMENTS.size)]

/** 이름 첫 글자를 넣은 동그라미. */
@Composable
fun Avatar(student: Student, size: Int = 44) = Box(
    Modifier.size(size.dp).clip(CircleShape).background(pigment(student.id.toInt())).clearAndSetSemantics {},
    contentAlignment = Alignment.Center,
) {
    Text(student.name.take(1), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
}

/** 화면 맨 아래의 큰 버튼. [aboveTabs]면 하단 탭 바로 위에 놓인다. */
@Composable
fun ActionBar(
    label: String,
    enabled: Boolean = true,
    icon: ImageVector? = Icons.Default.Add,
    aboveTabs: Boolean = false,
    hint: String? = null,
    onClick: () -> Unit,
) = Surface {
    val insets = if (aboveTabs) Modifier else Modifier.navigationBarsPadding().imePadding()
    Column(insets.padding(horizontal = 16.dp, vertical = 10.dp)) {
        if (hint != null) {
            Text(
                hint, Modifier.fillMaxWidth().padding(bottom = 8.dp), MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
            )
        }
        Button(onClick, Modifier.fillMaxWidth().heightIn(min = 54.dp), enabled) { IconLabel(icon, label) }
    }
}

@Composable
fun SaveBar(enabled: Boolean, onSave: () -> Unit) = ActionBar("저장", enabled, icon = null, onClick = onSave)

/** 사진을 올리는 화면의 맨 아래 버튼 두 개. */
@Composable
fun PhotoBar(picker: PhotoPicker) = Surface {
    Row(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), Arrangement.spacedBy(10.dp)) {
        val modifier = Modifier.weight(1f).heightIn(min = 54.dp)
        Button(picker.camera, modifier) { Text("사진 찍기") }
        OutlinedButton(picker.gallery, modifier) { Text("앨범에서 선택") }
    }
}

@Composable
private fun IconLabel(icon: ImageVector?, label: String) {
    if (icon != null) {
        Icon(icon, null)
        Spacer(Modifier.width(8.dp))
    }
    Text(label)
}

/** 오른쪽 위 ⋮. 글로 된 메뉴를 연다. */
@Composable
fun MoreMenu(vararg items: Pair<String, () -> Unit>) = Box {
    var open by remember { mutableStateOf(false) }
    IconButton({ open = true }) { Icon(Icons.Default.MoreVert, "더보기") }
    DropdownMenu(open, { open = false }) {
        items.forEach { (label, action) ->
            DropdownMenuItem(
                { Text(label, style = MaterialTheme.typography.bodyLarge) },
                { open = false; action() },
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
fun SectionTitle(text: String) =
    Text(text, Modifier.padding(start = 4.dp, top = 6.dp), style = MaterialTheme.typography.titleMedium)

/** Material의 Image 아이콘. 기본 아이콘 묶음에 없어서 직접 그린다. */
val PictureIcon: ImageVector = ImageVector.Builder("Picture", 24.dp, 24.dp, 24f, 24f).addPath(
    addPathNodes("M21,19V5c0,-1.1 -0.9,-2 -2,-2H5c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2zM8.5,13.5l2.5,3.01L14.5,12l4.5,6H5l3.5,-4.5z"),
    fill = SolidColor(Color.Black),
).build()
