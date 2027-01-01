package np.com.sunilpr.nil.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Provider::class, Channel::class, Recent::class], version = 7, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun providerDao(): ProviderDao
    abstract fun channelDao(): ChannelDao

    companion object {
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE channels ADD COLUMN altUrls TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE providers ADD COLUMN proxyType TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE providers ADD COLUMN proxyHost TEXT")
                db.execSQL("ALTER TABLE providers ADD COLUMN proxyPort INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE providers ADD COLUMN proxyUser TEXT")
                db.execSQL("ALTER TABLE providers ADD COLUMN proxyPass TEXT")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `recents` (`providerId` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                        "`streamUrl` TEXT NOT NULL, `playedAt` INTEGER NOT NULL, PRIMARY KEY(`providerId`, `name`, `streamUrl`), " +
                        "FOREIGN KEY(`providerId`) REFERENCES `providers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE providers ADD COLUMN userAgentMode TEXT NOT NULL DEFAULT 'SOURCE'")
                db.execSQL("ALTER TABLE providers ADD COLUMN userAgent TEXT")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE providers ADD COLUMN updateMinutes INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE providers ADD COLUMN isFavourite INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
