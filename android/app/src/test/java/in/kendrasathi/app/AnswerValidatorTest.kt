package `in`.kendrasathi.app

import com.google.gson.JsonArray
import com.google.gson.JsonPrimitive
import `in`.kendrasathi.app.domain.model.*
import `in`.kendrasathi.app.presentation.AnswerValidator
import org.junit.Assert.*
import org.junit.Test

class AnswerValidatorTest {
    @Test fun requiredBooleanAcceptsFalse(){val q=Question(type=QuestionType.BOOLEAN);assertTrue(AnswerValidator.valid(q,JsonPrimitive(false)));assertFalse(AnswerValidator.valid(q,null))}
    @Test fun optionalValuesAndNumericBounds(){val q=Question(type=QuestionType.NUMBER,required=false,min=0.0,max=100.0);assertTrue(AnswerValidator.valid(q,null));assertTrue(AnswerValidator.valid(q,JsonPrimitive(0)));assertFalse(AnswerValidator.valid(q,JsonPrimitive(-1)));assertFalse(AnswerValidator.valid(q,JsonPrimitive("letters")));assertFalse(AnswerValidator.valid(q,JsonPrimitive(Double.NaN)))}
    @Test fun choiceIdsAndDuplicateCheckboxes(){val q=Question(type=QuestionType.MULTIPLE_CHOICE,options=listOf(Option("a","पहिला"),Option("b","दुसरा")));assertTrue(AnswerValidator.valid(q,JsonArray().apply{add("a")}));assertFalse(AnswerValidator.valid(q,JsonArray().apply{add("a");add("a")}));assertFalse(AnswerValidator.valid(q,JsonArray().apply{add("unknown")}))}
    @Test fun datesTimesAndTextLimits(){assertFalse(AnswerValidator.valid(Question(type=QuestionType.DATE),JsonPrimitive("2026-02-30")));assertTrue(AnswerValidator.valid(Question(type=QuestionType.DATE),JsonPrimitive("2026-12-13")));assertFalse(AnswerValidator.valid(Question(type=QuestionType.TIME),JsonPrimitive("25:00")));assertTrue(AnswerValidator.valid(Question(type=QuestionType.TIME),JsonPrimitive("23:59")));assertFalse(AnswerValidator.valid(Question(maxLength=3),JsonPrimitive("abcd")))}
}
