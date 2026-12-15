package `in`.kendrasathi.app

import com.google.gson.Gson
import com.google.gson.JsonParser
import `in`.kendrasathi.app.domain.model.*
import `in`.kendrasathi.app.presentation.forms.buildResponseSheet
import org.junit.Assert.*
import org.junit.Test

class ResponseSheetTest {
    private val gson = Gson()

    @Test
    fun buildsSchoolWiseRowsWithPendingSchoolsAtEndingAndFormatsAllTypes() {
        val form = Form(
            formId = "f1",
            title = "शालेय माहिती",
            questions = listOf(
                Question(questionId = "q_short", title = "मुख्याध्यापक", type = QuestionType.SHORT_TEXT),
                Question(questionId = "q_long", title = "अभिप्राय", type = QuestionType.LONG_TEXT),
                Question(questionId = "q_num", title = "पटसंख्या", type = QuestionType.NUMBER),
                Question(questionId = "q_bool", title = "पाणी", type = QuestionType.BOOLEAN),
                Question(questionId = "q_date", title = "दिनांक", type = QuestionType.DATE),
                Question(questionId = "q_time", title = "वेळ", type = QuestionType.TIME),
                Question(
                    questionId = "q_single",
                    title = "प्रकार",
                    type = QuestionType.SINGLE_CHOICE,
                    options = listOf(Option("a", "मराठी"), Option("b", "सेमी"))
                ),
                Question(
                    questionId = "q_drop",
                    title = "श्रेणी",
                    type = QuestionType.DROPDOWN,
                    options = listOf(Option("g1", "अ"), Option("g2", "ब"))
                ),
                Question(
                    questionId = "q_multi",
                    title = "सुविधा",
                    type = QuestionType.MULTIPLE_CHOICE,
                    options = listOf(Option("lib", "ग्रंथालय"), Option("lab", "प्रयोगशाळा"))
                )
            ),
            assignedSchoolCount = 4,
            submittedSchoolCount = 2
        )

        val assignments = listOf(
            Assignment(schoolId = "s_p2", schoolNameSnapshot = "Z.P. School Wadi", udiseCodeSnapshot = "2701004", status = "PENDING"),
            Assignment(
                schoolId = "s_sub2",
                schoolNameSnapshot = "Bright School Borgaon",
                udiseCodeSnapshot = "2701002",
                status = "SUBMITTED",
                submittedByName = "Sunil",
                submittedByRole = "TEACHER",
                submittedAt = "2026-12-10T05:30:00.000Z"
            ),
            Assignment(schoolId = "s_p1", schoolNameSnapshot = "Adarsh School Koparde", udiseCodeSnapshot = "2701001", status = "PENDING"),
            Assignment(
                schoolId = "s_sub1",
                schoolNameSnapshot = "Anganwadi Ambegaon",
                udiseCodeSnapshot = "2701003",
                status = "SUBMITTED",
                submittedByName = "Meera",
                submittedByRole = "PRINCIPAL",
                submittedAt = "2026-12-10T06:00:00.000Z"
            )
        )

        val rawAnswers = JsonParser.parseString(
            """{
              "q_short": "Meera Deshmukh",
              "q_long": "सर्व ठीक",
              "q_num": 120,
              "q_bool": true,
              "q_date": "2026-12-10",
              "q_time": "10:30",
              "q_single": "a",
              "q_drop": "g2",
              "q_multi": ["lib", "lab"]
            }"""
        ).asJsonObject.entrySet().associate { it.key to it.value }

        val submissions = mapOf(
            "s_sub1" to Submission("s_sub1", "Meera", "PRINCIPAL", "2026-12-10T06:00:00.000Z", rawAnswers),
            "s_sub2" to Submission(
                "s_sub2",
                "Sunil",
                "TEACHER",
                "2026-12-10T05:30:00.000Z",
                mapOf("q_bool" to JsonParser.parseString("false"))
            )
        )

        val mrSheet = buildResponseSheet(form, assignments, submissions, "mr")
        assertEquals(listOf("s_sub1", "s_sub2"), mrSheet.submittedRows.map { it.schoolId })
        assertEquals(listOf("s_p1", "s_p2"), mrSheet.pendingRows.map { it.schoolId })
        assertEquals("प्रलंबित शाळा (2)", mrSheet.pendingTitle)
        assertEquals("मुख्याध्यापक", mrSheet.submittedRows[0].submittedByRole)
        assertEquals(
            listOf("Meera Deshmukh", "सर्व ठीक", "120", "होय", "2026-12-10", "10:30", "मराठी", "ब", "ग्रंथालय; प्रयोगशाळा"),
            mrSheet.submittedRows[0].answers
        )
        assertEquals("नाही", mrSheet.submittedRows[1].answers[3])

        val enSheet = buildResponseSheet(form, assignments, submissions, "en")
        assertEquals("Pending Schools (2)", enSheet.pendingTitle)
        assertEquals("Principal", enSheet.submittedRows[0].submittedByRole)
        assertEquals("Yes", enSheet.submittedRows[0].answers[3])
        assertEquals("No", enSheet.submittedRows[1].answers[3])
    }

    @Test
    fun decodesEnrichedAssignmentPageFromBackend() {
        val json = JsonParser.parseString(
            """{"items":[{"schoolId":"s1","schoolNameSnapshot":"Z.P. School","udiseCodeSnapshot":"2701","status":"SUBMITTED","submittedByName":"Patil","submittedByRole":"TEACHER","submittedAt":"2026-12-10T06:00:00.000Z","answers":{"q1":"उत्तर","q2":45}}],"nextCursor":null}"""
        )
        val pageType = com.google.gson.reflect.TypeToken.getParameterized(Page::class.java, Assignment::class.java).type
        val page: Page<Assignment> = gson.fromJson(json, pageType)
        assertEquals(1, page.items.size)
        assertEquals("TEACHER", page.items[0].submittedByRole)
        assertEquals("उत्तर", page.items[0].answers?.get("q1")?.asString)
        assertEquals(45, page.items[0].answers?.get("q2")?.asInt)
    }
}
