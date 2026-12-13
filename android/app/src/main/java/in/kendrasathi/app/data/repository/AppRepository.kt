package `in`.kendrasathi.app.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import `in`.kendrasathi.app.BuildConfig
import `in`.kendrasathi.app.core.network.*
import `in`.kendrasathi.app.data.firebase.AuthRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.callbackFlow
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton class AppRepository @Inject constructor(val api:Api,val gson:Gson,val auth:AuthRepository) {
    fun json(value:Any):JsonObject=gson.toJsonTree(value).asJsonObject
    suspend fun call(path:String,method:String="GET",body:Any=emptyMap<String,String>()):JsonElement {
        val attempts=if(method=="GET")2 else 1
        repeat(attempts){attempt->try{return callOnce(path,method,body)}catch(e:Exception){
            if(e is kotlinx.coroutines.CancellationException)throw e
            if(attempt==attempts-1 || (e !is java.io.IOException && (e as? ServiceException)?.code!="SERVICE_UNAVAILABLE"))throw e
            delay(1200)
        }}
        throw ServiceException("SERVICE_UNAVAILABLE")
    }
    private suspend fun callOnce(path:String,method:String,body:Any):JsonElement {
        try {
            val response=when(method){"POST"->api.post("api/v1/$path",json(body));"PATCH"->api.patch("api/v1/$path",json(body));"DELETE"->api.delete("api/v1/$path");else->api.get("api/v1/$path")}
            if(!response.success)throw ServiceException(response.error?.code?:"SERVICE_UNAVAILABLE")
            return response.data?:JsonObject()
        }catch(e:HttpException){
            val code=runCatching {gson.fromJson(e.response()?.errorBody()?.string(),Envelope::class.java).error?.code}.getOrNull()
            throw ServiceException(code?:if(e.code()==401)"UNAUTHENTICATED" else "SERVICE_UNAVAILABLE")
        }
    }
    inline fun <reified T> decode(json:JsonElement):T=gson.fromJson(json,T::class.java)
    inline fun <reified T> decodePage(json:JsonElement):`in`.kendrasathi.app.domain.model.Page<T> = gson.fromJson(json,TypeToken.getParameterized(`in`.kendrasathi.app.domain.model.Page::class.java,T::class.java).type)
    fun document(path:String)=callbackFlow<JsonObject?> {
        if(!BuildConfig.FIREBASE_CONFIGURED){close();return@callbackFlow}
        val registration=FirebaseFirestore.getInstance().document(path).addSnapshotListener { snapshot,error->
            if(error!=null)close(ServiceException(if(error.code==com.google.firebase.firestore.FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED)"QUOTA_EXCEEDED" else "PERMISSION_DENIED"))
            else trySend(snapshot?.data?.let{json(it)})
        }
        awaitClose { registration.remove() }
    }
    fun collection(path:String,clusterId:String?=null,orderField:String?=null,maxLimit:Long=50)=callbackFlow<List<JsonObject>> {
        if(!BuildConfig.FIREBASE_CONFIGURED){close();return@callbackFlow}
        var query:Query=FirebaseFirestore.getInstance().collection(path)
        if(clusterId!=null)query=query.whereEqualTo("clusterId",clusterId)
        if(orderField!=null)query=query.orderBy(orderField,Query.Direction.DESCENDING)
        val registration=query.limit(maxLimit.coerceIn(1,100)).addSnapshotListener { snapshot,error->
            if(error!=null)close(ServiceException(if(error.code==com.google.firebase.firestore.FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED)"QUOTA_EXCEEDED" else "PERMISSION_DENIED"))
            else trySend(snapshot?.documents?.map{json(it.data?:emptyMap<String,String>())}?:emptyList())
        }
        awaitClose {registration.remove()}
    }
}
