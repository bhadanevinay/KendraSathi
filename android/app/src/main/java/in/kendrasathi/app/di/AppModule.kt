package `in`.kendrasathi.app.di

import android.content.Context
import androidx.room.Room
import com.google.gson.Gson
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import `in`.kendrasathi.app.BuildConfig
import `in`.kendrasathi.app.core.network.Api
import `in`.kendrasathi.app.data.firebase.AuthRepository
import `in`.kendrasathi.app.data.local.LocalDatabase
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrl
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module @InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton fun gson()=Gson()
    @Provides @Singleton fun api(auth:AuthRepository,gson:Gson):Api {
        val backendUrl=BuildConfig.BACKEND_URL.toHttpUrl()
        require(backendUrl.isHttps || (BuildConfig.DEBUG && backendUrl.scheme=="http" && backendUrl.host=="127.0.0.1")){"Backend must use HTTPS, or debug-only USB loopback"}
        val client=OkHttpClient.Builder().connectTimeout(90,TimeUnit.SECONDS).readTimeout(90,TimeUnit.SECONDS).callTimeout(110,TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .addInterceptor { chain ->
                val token=runBlocking {auth.token()}
                val request=chain.request().newBuilder().apply{if(token!=null)header("Authorization","Bearer $token")}.build()
                chain.proceed(request)
            }.build()
        return Retrofit.Builder().baseUrl(BuildConfig.BACKEND_URL).client(client).addConverterFactory(GsonConverterFactory.create(gson)).build().create(Api::class.java)
    }
    @Provides @Singleton fun database(@ApplicationContext context:Context)=Room.databaseBuilder(context,LocalDatabase::class.java,"kendrasathi.db").build()
    @Provides fun drafts(db:LocalDatabase)=db.drafts()
}
