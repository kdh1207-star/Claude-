package com.minhwa.studio.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Entity
data class Student(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startDate: LocalDate,
    /** 0.1.0에서 직접 입력한 신청서 내용(JSON). 이제 화면에는 쓰지 않지만 기록을 잃지 않도록 남겨 둔다. */
    val form: String = "{}",
    /** 0.1.0의 신청서 사진. 지금은 [FormPhoto]를 쓴다. */
    val formPhoto: String? = null,
)

@Entity(
    foreignKeys = [ForeignKey(Student::class, ["id"], ["studentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("studentId")],
)
data class FormPhoto(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studentId: Long,
    val file: String,
)

data class StudentWithForms(
    @Embedded val student: Student,
    @Relation(parentColumn = "id", entityColumn = "studentId") val forms: List<FormPhoto>,
) {
    /** 최근에 등록한 신청서가 먼저. */
    val formFiles get() = forms.sortedByDescending { it.id }.map { it.file }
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
}

@Dao
abstract class StudioDao {
    @Transaction
    @Query("SELECT * FROM Student ORDER BY startDate DESC, id DESC")
    abstract fun students(): Flow<List<StudentWithForms>>

    @Transaction
    @Query("SELECT * FROM Student WHERE id = :id")
    abstract fun student(id: Long): Flow<StudentWithForms?>

    @Insert abstract suspend fun addStudent(s: Student): Long

    @Query("UPDATE Student SET name = :name, startDate = :startDate WHERE id = :id")
    abstract suspend fun updateStudent(id: Long, name: String, startDate: LocalDate)

    @Insert protected abstract suspend fun insertForms(p: List<FormPhoto>)

    suspend fun addFormPhotos(studentId: Long, files: List<String>) =
        insertForms(files.map { FormPhoto(studentId = studentId, file = it) })

    @Query("DELETE FROM FormPhoto WHERE file = :file")
    abstract suspend fun deleteFormPhoto(file: String)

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

    @Transaction
    @Query("SELECT * FROM Lesson")
    abstract fun lessons(): Flow<List<LessonInfo>>

    @Query("SELECT * FROM Lesson WHERE id = :id")
    abstract suspend fun lesson(id: Long): Lesson?

    @Insert protected abstract suspend fun insertLesson(l: Lesson): Long
    @Update protected abstract suspend fun updateLesson(l: Lesson)

    suspend fun saveLesson(l: Lesson) {
        if (l.id == 0L) insertLesson(l) else updateLesson(l)
    }

    @Query("UPDATE Lesson SET name = :name WHERE id IN (:ids)")
    abstract suspend fun nameLessons(ids: List<Long>, name: String)

    @Query("DELETE FROM Lesson WHERE id = :id")
    abstract suspend fun deleteLesson(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE) protected abstract suspend fun insertSkip(s: LessonSkip)
    @Delete protected abstract suspend fun deleteSkip(s: LessonSkip)

    suspend fun setSkipped(lessonId: Long, date: LocalDate, skipped: Boolean) {
        val skip = LessonSkip(lessonId, date)
        if (skipped) insertSkip(skip) else deleteSkip(skip)
    }

    @Transaction
    @Query("SELECT * FROM PrepItem ORDER BY date, studentId, id")
    abstract fun preps(): Flow<List<PrepInfo>>

    @Insert abstract suspend fun addPrep(p: PrepItem): Long

    @Query("UPDATE PrepItem SET done = :done WHERE id = :id")
    abstract suspend fun setPrepDone(id: Long, done: Boolean)

    @Query("DELETE FROM PrepItem WHERE id = :id")
    abstract suspend fun deletePrep(id: Long)

    @Query("SELECT file FROM ArtworkPhoto UNION SELECT file FROM FormPhoto")
    abstract suspend fun usedFiles(): List<String>
}

@Database(
    entities = [
        Student::class, Artwork::class, ArtworkPhoto::class, FormPhoto::class,
        Lesson::class, LessonSkip::class, PrepItem::class,
    ],
    version = 3,
)
@TypeConverters(Converters::class)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): StudioDao

    companion object {
        // 구조를 바꿀 때는 version을 올리고 반드시 Migration을 추가할 것 (데이터 보존).
        fun open(context: Context) = Room.databaseBuilder(context, AppDb::class.java, "studio.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .build()

        /** 신청서를 여러 장의 사진으로 보관한다. 기존 신청서 사진은 새 표로 옮긴다. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `FormPhoto` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`studentId` INTEGER NOT NULL, `file` TEXT NOT NULL, " +
                        "FOREIGN KEY(`studentId`) REFERENCES `Student`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_FormPhoto_studentId` ON `FormPhoto` (`studentId`)")
                db.execSQL("INSERT INTO FormPhoto (studentId, file) SELECT id, formPhoto FROM Student WHERE formPhoto IS NOT NULL")
                db.execSQL("UPDATE Student SET formPhoto = NULL")
            }
        }

        /** 수업 일정, 휴강, 준비물 추가. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `Lesson` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`studentId` INTEGER NOT NULL, `date` INTEGER NOT NULL, `start` INTEGER NOT NULL, " +
                        "`end` INTEGER NOT NULL, `weekly` INTEGER NOT NULL, `until` INTEGER, `name` TEXT NOT NULL DEFAULT '', " +
                        "FOREIGN KEY(`studentId`) REFERENCES `Student`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_Lesson_studentId` ON `Lesson` (`studentId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `LessonSkip` (`lessonId` INTEGER NOT NULL, `date` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`lessonId`, `date`), " +
                        "FOREIGN KEY(`lessonId`) REFERENCES `Lesson`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `PrepItem` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`studentId` INTEGER NOT NULL, `date` INTEGER NOT NULL, `text` TEXT NOT NULL, `done` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`studentId`) REFERENCES `Student`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_PrepItem_studentId` ON `PrepItem` (`studentId`)")
            }
        }
    }
}
