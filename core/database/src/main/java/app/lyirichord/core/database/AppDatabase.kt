package app.lyirichord.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import app.lyirichord.core.database.dao.SetlistDao
import app.lyirichord.core.database.dao.SongDao
import app.lyirichord.core.database.dao.SubmissionDao
import app.lyirichord.core.database.entity.LyiriChordTypeConverters
import app.lyirichord.core.database.entity.SetlistEntity
import app.lyirichord.core.database.entity.SongEntity
import app.lyirichord.core.database.entity.SubmissionEntity

@Database(
    entities = [
        SongEntity::class,
        SetlistEntity::class,
        SubmissionEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
@TypeConverters(LyiriChordTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun setlistDao(): SetlistDao
    abstract fun submissionDao(): SubmissionDao
}
