package np.com.sunilpr.nil

import android.app.Application
import androidx.room.Room
import np.com.sunilpr.nil.data.AppDatabase
import np.com.sunilpr.nil.data.ProviderRepository

class NilApp : Application() {
    private val database by lazy {
        Room.databaseBuilder(this, AppDatabase::class.java, "nil_player.db").addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6, AppDatabase.MIGRATION_6_7).build()
    }
    val repository by lazy { ProviderRepository(database) }
}
