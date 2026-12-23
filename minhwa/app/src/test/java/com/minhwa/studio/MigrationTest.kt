package com.minhwa.studio

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.minhwa.studio.data.AppDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** 이전 버전(0.1.0은 DB 1, 0.2.0은 DB 2)을 쓰던 폰에 업데이트해도 기록이 남는지 확인한다. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = android.app.Application::class)
class MigrationTest {
    @Test fun keepsDataFromVersion1() = upgradeFrom(1)

    @Test fun keepsDataFromVersion2() = upgradeFrom(2)

    private fun upgradeFrom(version: Int) {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        val schema = JSONObject(File("schemas/com.minhwa.studio.data.AppDb/$version.json").readText()).getJSONObject("database")
        val path = context.getDatabasePath("studio.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(path, null).use { db ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val e = entities.getJSONObject(i)
                val table = e.getString("tableName")
                db.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = e.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            db.execSQL("""INSERT INTO Student VALUES (1, '홍길동', 20000, '{"course":"민화"}', ${if (version == 1) "'form.jpg'" else "NULL"}), (2, '김민화', 20001, '{}', NULL)""")
            db.execSQL("INSERT INTO Artwork VALUES (1, 1, '모란도', 20000, NULL, '')")
            if (version == 2) db.execSQL("INSERT INTO FormPhoto VALUES (1, 1, 'form.jpg')")
            db.version = version
        }
        val room = AppDb.open(context)
        val students = runBlocking { room.dao().students().first() }.associateBy { it.student.name }
        assertEquals(listOf("form.jpg"), students["홍길동"]!!.formFiles)
        assertEquals("""{"course":"민화"}""", students["홍길동"]!!.student.form)
        assertEquals(emptyList<String>(), students["김민화"]!!.formFiles)
        assertEquals("모란도", runBlocking { room.dao().artworks(1).first() }.single().artwork.title)
        assertEquals(0, runBlocking { room.dao().lessons().first() }.size)
        assertEquals(0, runBlocking { room.dao().preps().first() }.size)
        room.close()
    }
}
