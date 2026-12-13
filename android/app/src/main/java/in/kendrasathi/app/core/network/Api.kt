package `in`.kendrasathi.app.core.network

import com.google.gson.JsonObject
import okhttp3.ResponseBody
import retrofit2.http.*

data class Envelope(val success:Boolean,val data:com.google.gson.JsonElement?,val error:ApiError?=null)
data class ApiError(val code:String,val message:String)
class ServiceException(val code:String):Exception(code)
interface Api {
    @GET suspend fun get(@Url path:String):Envelope
    @POST suspend fun post(@Url path:String,@Body body:JsonObject=JsonObject()):Envelope
    @PATCH suspend fun patch(@Url path:String,@Body body:JsonObject):Envelope
    @DELETE suspend fun delete(@Url path:String):Envelope
    @GET @Streaming suspend fun export(@Url path:String):ResponseBody
}
