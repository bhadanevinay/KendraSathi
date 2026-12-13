package `in`.kendrasathi.app

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import `in`.kendrasathi.app.core.designsystem.KendraTheme
import `in`.kendrasathi.app.domain.model.*
import `in`.kendrasathi.app.presentation.components.QuestionTable
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import com.google.gson.JsonElement

class QuestionLayoutTest {
    @get:Rule val compose=createComposeRule()
    @Test fun longMarathiQuestionAlwaysStaysBesideAnswerAcrossWidthsAndFontScales(){
        val width=mutableStateOf(320);val scale=mutableStateOf(1f)
        val q=Question(questionId="layout",title="इयत्ता पहिली ते चौथीमध्ये शिकणाऱ्या विद्यार्थ्यांची एकूण संख्या किती आहे? शाळेतील सर्व विद्यार्थ्यांची माहिती द्या.",type=QuestionType.NUMBER)
        compose.setContent{CompositionLocalProvider(LocalDensity provides Density(1f,scale.value)){KendraTheme{Box(Modifier.requiredWidth(width.value.dp)){QuestionTable(listOf(q),emptyMap(),onAnswer={_,_->})}}}}
        for(w in listOf(320,360,393,480,600))for(font in listOf(1f,1.5f,2f)){
            compose.runOnIdle{width.value=w;scale.value=font};compose.waitForIdle()
            val left=compose.onNodeWithTag("question-layout").getUnclippedBoundsInRoot()
            val right=compose.onNodeWithTag("answer-layout").getUnclippedBoundsInRoot()
            assertTrue("$w dp, font $font",left.right.value<=right.left.value+1f)
            assertEquals(left.top.value,right.top.value,1f);assertTrue(left.height.value>24f)
            compose.onNodeWithText(q.title+" *").assertExists()
        }
    }
    @Test fun allQuestionTypesRenderInAnswerColumn(){
        val questions=QuestionType.entries.map{Question(questionId=it.name,title=it.name,type=it,options=listOf(Option("a","A"),Option("b","B")))}
        compose.setContent{KendraTheme{QuestionTable(questions,emptyMap(),onAnswer={_,_->})}}
        questions.forEach{q->compose.onNodeWithTag("question-${q.questionId}").assertExists();compose.onNodeWithTag("answer-${q.questionId}").assertExists()}
    }
    @Test fun decimalInputPreservesIntermediateDecimalPoint(){
        val answers=mutableStateOf<Map<String,JsonElement>>(emptyMap())
        val q=Question(questionId="decimal",title="संख्या",type=QuestionType.NUMBER)
        compose.setContent{KendraTheme{QuestionTable(listOf(q),answers.value,onAnswer={id,value->answers.value=answers.value+(id to value)})}}
        compose.onNode(hasSetTextAction()).performTextInput("1.")
        compose.onNode(hasSetTextAction()).performTextInput("5")
        compose.runOnIdle{assertEquals(1.5,answers.value["decimal"]!!.asDouble,0.00001)}
    }
}
