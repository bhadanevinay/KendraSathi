package `in`.kendrasathi.app.presentation

import com.google.gson.JsonElement
import `in`.kendrasathi.app.domain.model.Question
import `in`.kendrasathi.app.domain.model.QuestionType
import java.time.LocalDate
object AnswerValidator {
    fun valid(q:Question,a:JsonElement?):Boolean {
        val empty=a==null||a.isJsonNull||(a.isJsonPrimitive&&a.asString.isBlank())||(a.isJsonArray&&a.asJsonArray.size()==0)
        if(empty)return !q.required
        return runCatching {
            when(q.type){
                QuestionType.NUMBER->a!!.asDouble.let{it.isFinite()&&(q.min==null||it>=q.min)&&(q.max==null||it<=q.max)}
                QuestionType.BOOLEAN->a!!.isJsonPrimitive&&a.asJsonPrimitive.isBoolean
                QuestionType.DATE->Regex("\\d{4}-\\d{2}-\\d{2}").matches(a!!.asString)&&runCatching{LocalDate.parse(a.asString)}.isSuccess
                QuestionType.TIME->Regex("([01]\\d|2[0-3]):[0-5]\\d").matches(a!!.asString)
                QuestionType.SINGLE_CHOICE,QuestionType.DROPDOWN->q.options.any{it.id==a!!.asString}
                QuestionType.MULTIPLE_CHOICE->a!!.isJsonArray&&a.asJsonArray.all{v->q.options.any{it.id==v.asString}}&&a.asJsonArray.map{it.asString}.distinct().size==a.asJsonArray.size()
                else->a!!.asString.length<=q.maxLength
            }
        }.getOrDefault(false)
    }
}
