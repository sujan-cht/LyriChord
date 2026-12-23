package app.lyirichord.core.database.di

import android.content.Context
import androidx.room.Room
import app.lyirichord.core.database.AppDatabase
import app.lyirichord.core.database.dao.SetlistDao
import app.lyirichord.core.database.dao.SongDao
import app.lyirichord.core.database.dao.SubmissionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "lyirichord.db",
        ).fallbackToDestructiveMigration().build()

    @Provides
    fun provideSongDao(db: AppDatabase): SongDao = db.songDao()

    @Provides
    fun provideSetlistDao(db: AppDatabase): SetlistDao = db.setlistDao()

    @Provides
    fun provideSubmissionDao(db: AppDatabase): SubmissionDao = db.submissionDao()
}
