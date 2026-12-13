package `in`.kendrasathi.app.data.firebase

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.ClearCredentialStateRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await
import `in`.kendrasathi.app.BuildConfig
import javax.inject.Inject
import javax.inject.Singleton

@Singleton class AuthRepository @Inject constructor() {
    val configured get()=BuildConfig.FIREBASE_CONFIGURED && BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank() && !BuildConfig.BACKEND_URL.contains("YOUR-SERVICE")
    val auth:FirebaseAuth? get()=if(BuildConfig.FIREBASE_CONFIGURED)FirebaseAuth.getInstance() else null
    val uid get()=auth?.currentUser?.uid
    suspend fun signIn(activity:Activity) {
        check(configured){"CONFIGURATION_REQUIRED"}
        val option=GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
        val credential=CredentialManager.create(activity).getCredential(activity,GetCredentialRequest.Builder().addCredentialOption(option).build()).credential
        check(credential.type==GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL||credential.type==GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_SIWG_CREDENTIAL)
        val google=GoogleIdTokenCredential.createFrom(credential.data)
        auth!!.signInWithCredential(GoogleAuthProvider.getCredential(google.idToken,null)).await()
    }
    suspend fun token(force:Boolean=false):String?=auth?.currentUser?.getIdToken(force)?.await()?.token
    suspend fun signOut(activity:Activity) {
        auth?.signOut()
        runCatching { CredentialManager.create(activity).clearCredentialState(ClearCredentialStateRequest()) }
    }
}
