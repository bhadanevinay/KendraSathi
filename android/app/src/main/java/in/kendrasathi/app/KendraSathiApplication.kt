package `in`.kendrasathi.app

import android.app.Application
import android.content.Context
import `in`.kendrasathi.app.core.localization.localizedContext
import `in`.kendrasathi.app.data.firebase.NotificationChannels
import dagger.hilt.android.HiltAndroidApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
@HiltAndroidApp class KendraSathiApplication:Application(){
    override fun attachBaseContext(base:Context){super.attachBaseContext(localizedContext(base))}
    override fun onCreate(){super.onCreate();NotificationChannels.ensure(this);if(BuildConfig.FIREBASE_CONFIGURED)FirebaseFirestore.getInstance().firestoreSettings=FirebaseFirestoreSettings.Builder().setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build()}
}
