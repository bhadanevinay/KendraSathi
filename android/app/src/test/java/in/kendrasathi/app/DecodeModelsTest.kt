package `in`.kendrasathi.app

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import `in`.kendrasathi.app.core.network.Api
import `in`.kendrasathi.app.core.network.Envelope
import `in`.kendrasathi.app.data.firebase.AuthRepository
import `in`.kendrasathi.app.data.repository.AppRepository
import `in`.kendrasathi.app.domain.model.Cluster
import `in`.kendrasathi.app.domain.model.Me
import `in`.kendrasathi.app.domain.model.Role
import `in`.kendrasathi.app.presentation.onboarding.LocationEntry
import okhttp3.ResponseBody
import org.junit.Assert.*
import org.junit.Test

class DecodeModelsTest {
    private val repo = AppRepository(
        object : Api {
            override suspend fun get(path: String) = Envelope(true, null)
            override suspend fun post(path: String, body: JsonObject) = Envelope(true, null)
            override suspend fun patch(path: String, body: JsonObject) = Envelope(true, null)
            override suspend fun delete(path: String) = Envelope(true, null)
            override suspend fun export(path: String): ResponseBody = throw UnsupportedOperationException()
        },
        Gson(),
        AuthRepository()
    )

    @Test
    fun decodesMeAndPagedClusterWithoutAnonymousTypeToken() {
        val meJson = JsonParser.parseString(
            """{"profile":{"uid":"u1","fullName":"Test User"},"membership":{"userId":"u1","role":"CLUSTER_HEAD","clusterId":"c1","status":"APPROVED"}}"""
        )
        val me: Me = repo.decode(meJson)
        assertEquals("u1", me.profile.uid)
        assertEquals(Role.CLUSTER_HEAD, me.membership?.role)

        val pageJson = JsonParser.parseString(
            """{"items":[{"clusterId":"c1","clusterName":"केंद्र","district":"पुणे","taluka":"हवेली"}],"nextCursor":"c1"}"""
        )
        val page = repo.decodePage<Cluster>(pageJson)
        assertEquals(1, page.items.size)
        assertEquals("केंद्र", page.items[0].clusterName)
        assertEquals("c1", page.nextCursor)
    }

    @Test
    fun decodesDraftAnswerMapAndLocationEntry() {
        val mapType = TypeToken.getParameterized(Map::class.java, String::class.java, JsonElement::class.java).type
        val answers: Map<String, JsonElement> = repo.gson.fromJson("""{"q1":42,"q2":"उत्तर"}""", mapType)
        assertEquals(42, answers["q1"]?.asInt)
        assertEquals("उत्तर", answers["q2"]?.asString)

        val loc = repo.gson.fromJson("""{"code":"521","name":"पुणे","talukas":["हवेली"]}""", LocationEntry::class.java)
        assertEquals("पुणे", loc.name)
        assertEquals(listOf("हवेली"), loc.talukas)
    }
}
