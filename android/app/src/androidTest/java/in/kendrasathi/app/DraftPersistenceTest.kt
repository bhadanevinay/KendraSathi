package `in`.kendrasathi.app

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import `in`.kendrasathi.app.data.local.DraftEntity
import `in`.kendrasathi.app.data.local.LocalDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class DraftPersistenceTest {
    @Test fun draftsSurviveDatabaseReopenAndAccountCleanupIsScoped()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val name="draft-persistence-test.db"
        context.deleteDatabase(name)
        fun database()=Room.databaseBuilder(context,LocalDatabase::class.java,name).build()
        val key="uid-a|school-a|form|1"
        database().let{db->db.drafts().save(DraftEntity(key,"uid-a","school-a","form",1,"{}","operation-a"));db.drafts().save(DraftEntity("uid-b|school-b|form|1","uid-b","school-b","form",1,"{}","operation-b"));db.close()}
        database().let{db->assertEquals("operation-a",db.drafts().get(key)?.requestId);assertNull(db.drafts().get("uid-a|school-a|form|2"));db.drafts().clearUser("uid-a");assertNull(db.drafts().get(key));assertNotNull(db.drafts().get("uid-b|school-b|form|1"));db.close()}
        context.deleteDatabase(name)
        Unit
    }
}
