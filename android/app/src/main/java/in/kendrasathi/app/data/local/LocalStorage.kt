package `in`.kendrasathi.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Entity(tableName="drafts")
data class DraftEntity(@PrimaryKey val key:String,val uid:String,val schoolId:String,val formId:String,val schemaVersion:Int,val payload:String,val requestId:String,val updatedAt:Long=System.currentTimeMillis())
@Dao interface DraftDao {
    @Query("SELECT * FROM drafts WHERE `key` = :key") suspend fun get(key:String):DraftEntity?
    @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun save(draft:DraftEntity)
    @Query("DELETE FROM drafts WHERE uid = :uid") suspend fun clearUser(uid:String)
    @Query("DELETE FROM drafts WHERE `key` = :key") suspend fun delete(key:String)
}
@Database(entities=[DraftEntity::class],version=1,exportSchema=true)
abstract class LocalDatabase:RoomDatabase(){abstract fun drafts():DraftDao}
private val Context.settingsDataStore by preferencesDataStore("settings")
@Singleton class Preferences @Inject constructor(@ApplicationContext private val context:Context) {
    private val languageKey=stringPreferencesKey("language")
    val language=context.settingsDataStore.data.map { it[languageKey]?:"mr" }
    suspend fun language(value:String){context.getSharedPreferences("locale",0).edit().putString("language",value).apply();context.settingsDataStore.edit{it[languageKey]=value}}
    suspend fun onboarding(uid:String,value:String){context.settingsDataStore.edit{it[stringPreferencesKey("onboarding_$uid")]=value}}
    suspend fun onboarding(uid:String):String? {return context.settingsDataStore.data.first()[stringPreferencesKey("onboarding_$uid")]}
    suspend fun clearOnboarding(uid:String){context.settingsDataStore.edit{it.remove(stringPreferencesKey("onboarding_$uid"))}}
}
