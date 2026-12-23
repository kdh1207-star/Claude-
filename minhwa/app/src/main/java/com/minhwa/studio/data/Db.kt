package com.minhwa.studio.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import java.time.LocalDate

@Entity
data class Student(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startDate: LocalDate,
    /** 수강신청서 내용. [FORM_FIELDS]의 key → 값. 양식 칸이 바뀌어도 DB 구조는 그대로다. */
    val form: Map<String, String> = emptyMap(),
    val formPhoto: String? = null,
) {
    val hasForm get() = form.isNotEmpty() || formPhoto != null
}

@Entity(
    foreignKeys = [ForeignKey(Student::class, ["id"], ["studentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("studentId")],
)
data class Artwork(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studentId: Long,
    val title: String,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val memo: String,
)

@Entity(
    foreignKeys = [ForeignKey(Artwork::class, ["id"], ["artworkId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("artworkId")],
)
data class ArtworkPhoto(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val artworkId: Long,
    val file: String,
)

data class ArtworkWithPhotos(
    @Embedded val artwork: Artwork,
    @Relation(parentColumn = "id", entityColumn = "artworkId") val photos: List<ArtworkPhoto>,
) {
    val files get() = photos.sortedBy { it.id }.map { it.file }
}

class Converters {
    @TypeConverter fun dateToLong(d: LocalDate?): Long? = d?.toEpochDay()
    @TypeConverter fun longToDate(v: Long?): LocalDate? = v?.let(LocalDate::ofEpochDay)
    @TypeConverter fun mapToJson(m: Map<String, String>): String = JSONObject(m).toString()
    @TypeConverter fun jsonToMap(s: String): Map<String, String> =
        JSONObject(s).let { o -> o.keys().asSequence().associateWith { o.getString(it) } }
}

@Dao
abstract class StudioDao {
    @Query("SELECT * FROM Student ORDER BY startDate DESC, id DESC")
    abstract fun students(): Flow<List<Student>>

    @Query("SELECT * FROM Student WHERE id = :id")
    abstract fun student(id: Long): Flow<Student?>

    @Insert abstract suspend fun addStudent(s: Student): Long

    @Query("UPDATE Student SET name = :name, startDate = :startDate WHERE id = :id")
    abstract suspend fun updateStudent(id: Long, name: String, startDate: LocalDate)

    @Query("UPDATE Student SET form = :form, formPhoto = :photo WHERE id = :id")
    abstract suspend fun updateForm(id: Long, form: Map<String, String>, photo: String?)

    @Query("DELETE FROM Student WHERE id = :id")
    abstract suspend fun deleteStudent(id: Long)

    /** 최신순: 최근에 시작한 작품이 위. 시작일을 안 적은 작품은 방금 추가한 것으로 보고 맨 위에 둔다. */
    @Transaction
    @Query("SELECT * FROM Artwork WHERE studentId = :studentId ORDER BY startDate IS NULL DESC, startDate DESC, id DESC")
    abstract fun artworks(studentId: Long): Flow<List<ArtworkWithPhotos>>

    @Transaction
    @Query("SELECT * FROM Artwork WHERE id = :id")
    abstract suspend fun artwork(id: Long): ArtworkWithPhotos?

    @Insert protected abstract suspend fun insertArtwork(a: Artwork): Long
    @Update protected abstract suspend fun updateArtwork(a: Artwork)
    @Insert protected abstract suspend fun insertPhotos(p: List<ArtworkPhoto>)

    @Query("DELETE FROM ArtworkPhoto WHERE artworkId = :artworkId")
    protected abstract suspend fun clearPhotos(artworkId: Long)

    @Transaction
    open suspend fun saveArtwork(a: Artwork, files: List<String>) {
        val id = if (a.id == 0L) insertArtwork(a) else a.id.also { updateArtwork(a) }
        clearPhotos(id)
        insertPhotos(files.map { ArtworkPhoto(artworkId = id, file = it) })
    }

    @Query("DELETE FROM Artwork WHERE id = :id")
    abstract suspend fun deleteArtwork(id: Long)

    @Query("SELECT file FROM ArtworkPhoto UNION SELECT formPhoto FROM Student WHERE formPhoto IS NOT NULL")
    abstract suspend fun usedFiles(): List<String>
}

@Database(entities = [Student::class, Artwork::class, ArtworkPhoto::class], version = 1)
@TypeConverters(Converters::class)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): StudioDao

    companion object {
        // 구조를 바꿀 때는 version을 올리고 반드시 Migration을 추가할 것 (데이터 보존).
        fun open(context: Context) = Room.databaseBuilder(context, AppDb::class.java, "studio.db").build()
    }
}
