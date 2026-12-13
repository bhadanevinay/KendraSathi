package `in`.kendrasathi.app.presentation.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonPrimitive
import `in`.kendrasathi.app.R
import `in`.kendrasathi.app.core.designsystem.*
import `in`.kendrasathi.app.domain.model.*
import java.time.LocalDate
import java.util.Locale

@Composable fun QuestionTable(questions:List<Question>,answers:Map<String,JsonElement>,readOnly:Boolean=false,invalid:Set<String> = emptySet(),onAnswer:(String,JsonElement)->Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val scale=LocalDensity.current.fontScale
        val width=if(maxWidth<340.dp||scale>1.3f)maxOf(maxWidth,420.dp*(scale/1.3f).coerceAtLeast(1f))else maxWidth
        Column(Modifier.horizontalScroll(rememberScrollState()).width(width).background(androidx.compose.ui.graphics.Color.White,RoundedCornerShape(22.dp)).padding(12.dp)) {
            Row(Modifier.padding(horizontal=6.dp,vertical=10.dp)){Text(t(R.string.question),Modifier.weight(.58f),style=MaterialTheme.typography.labelMedium,color=Muted);Text(t(R.string.answer),Modifier.weight(.42f),style=MaterialTheme.typography.labelMedium,color=Muted)}
            val firstInvalid=questions.firstOrNull{it.questionId in invalid}?.questionId
            questions.forEachIndexed{index,q->QuestionAnswerRow(q,index+1,answers[q.questionId],readOnly,q.questionId in invalid,firstInvalid==q.questionId){onAnswer(q.questionId,it)};if(index<questions.lastIndex)HorizontalDivider(color=Line)}
        }
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable fun QuestionAnswerRow(question:Question,index:Int,value:JsonElement?,readOnly:Boolean=false,error:Boolean=false,showError:Boolean=false,onChange:(JsonElement)->Unit) {
    val requester=remember{BringIntoViewRequester()}
    LaunchedEffect(showError){if(showError)requester.bringIntoView()}
    Row(Modifier.fillMaxWidth().bringIntoViewRequester(requester).padding(vertical=14.dp),verticalAlignment=Alignment.Top) {
        Column(Modifier.weight(.58f).padding(end=14.dp).testTag("question-${question.questionId}")) {
            Text(String.format(Locale.getDefault(),"%02d",index),style=MaterialTheme.typography.labelSmall,color=Orange)
            Text(question.title+(if(question.required)" *" else ""),style=MaterialTheme.typography.bodyMedium)
        }
        Column(Modifier.weight(.42f).testTag("answer-${question.questionId}")) {
            if(readOnly) {
                val answer=when{value==null||value.isJsonNull->"—";question.type==QuestionType.BOOLEAN->if(value.asBoolean)t(R.string.yes)else t(R.string.no);value.isJsonArray->value.asJsonArray.joinToString(", "){v->question.options.find{it.id==v.asString}?.label?:v.asString};else->question.options.find{it.id==value.asString}?.label?:value.asString}
                Text(answer,style=MaterialTheme.typography.bodyMedium)
            }else when(question.type) {
                QuestionType.BOOLEAN->{ listOf(true,false).forEach {choice->Row(Modifier.fillMaxWidth().clickable{onChange(JsonPrimitive(choice))}.heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically){RadioButton(value?.takeUnless{it.isJsonNull}?.asBoolean==choice,{onChange(JsonPrimitive(choice))},Modifier.size(32.dp));Text(if(choice)t(R.string.yes)else t(R.string.no),style=MaterialTheme.typography.bodySmall)}} }
                QuestionType.SINGLE_CHOICE,QuestionType.MULTIPLE_CHOICE->{question.options.forEach{option->
                    val multi=question.type==QuestionType.MULTIPLE_CHOICE
                    val selected=if(multi)value?.takeIf{it.isJsonArray}?.asJsonArray?.any{it.asString==option.id}==true else value?.takeUnless{it.isJsonNull}?.asString==option.id
                    val click={if(multi){val ids=value?.takeIf{it.isJsonArray}?.asJsonArray?.map{it.asString}?.toMutableSet()?:mutableSetOf();if(selected)ids.remove(option.id)else ids.add(option.id);onChange(JsonArray().apply{ids.forEach{add(it)}})}else onChange(JsonPrimitive(option.id))}
                    Row(Modifier.fillMaxWidth().clickable(onClick=click).heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically){if(multi)Checkbox(selected,{click()},Modifier.size(32.dp))else RadioButton(selected,{click()},Modifier.size(32.dp));Text(option.label,style=MaterialTheme.typography.bodySmall)}
                }}
                QuestionType.DROPDOWN->{var open by remember{mutableStateOf(false)};Box{OutlinedButton({open=true},Modifier.fillMaxWidth(),shape=RoundedCornerShape(12.dp),contentPadding=PaddingValues(8.dp)){Text(question.options.find{it.id==value?.takeUnless{it.isJsonNull}?.asString}?.label?:t(R.string.select),style=MaterialTheme.typography.bodySmall)};DropdownMenu(open,{open=false}){question.options.forEach{option->DropdownMenuItem(text={Text(option.label)},onClick={onChange(JsonPrimitive(option.id));open=false})}}}}
                QuestionType.DATE,QuestionType.TIME->{val context=LocalContext.current;val date=LocalDate.now();OutlinedButton({if(question.type==QuestionType.DATE)DatePickerDialog(context,{_,y,m,d->onChange(JsonPrimitive(String.format(Locale.US,"%04d-%02d-%02d",y,m+1,d)))},date.year,date.monthValue-1,date.dayOfMonth).show()else TimePickerDialog(context,{_,h,m->onChange(JsonPrimitive(String.format(Locale.US,"%02d:%02d",h,m)))},9,0,true).show()},Modifier.fillMaxWidth(),shape=RoundedCornerShape(12.dp),contentPadding=PaddingValues(8.dp)){Text(value?.takeUnless{it.isJsonNull}?.asString?:t(R.string.select),style=MaterialTheme.typography.bodySmall)}}
                else->{
                    val canonical=value?.takeUnless{it.isJsonNull}?.asString?:""
                    var raw by remember(question.questionId){mutableStateOf(canonical)}
                    LaunchedEffect(canonical){if(question.type!=QuestionType.NUMBER||raw.toDoubleOrNull()==null||raw.toDoubleOrNull()!=canonical.toDoubleOrNull())raw=canonical}
                    OutlinedTextField(raw,{text->raw=text;if(question.type==QuestionType.NUMBER)onChange(text.toDoubleOrNull()?.let{JsonPrimitive(it)}?:JsonPrimitive(text))else onChange(JsonPrimitive(text))},Modifier.fillMaxWidth(),placeholder={Text(question.placeholder.ifBlank{t(R.string.answer)},style=MaterialTheme.typography.bodySmall)},minLines=if(question.type==QuestionType.LONG_TEXT)3 else 1,singleLine=question.type!=QuestionType.LONG_TEXT,isError=error,shape=RoundedCornerShape(12.dp),textStyle=MaterialTheme.typography.bodySmall,keyboardOptions=KeyboardOptions(keyboardType=if(question.type==QuestionType.NUMBER)KeyboardType.Decimal else KeyboardType.Text),colors=OutlinedTextFieldDefaults.colors(unfocusedBorderColor=Line,focusedBorderColor=Orange))
                }
            }
            if(error)Text(t(R.string.required_error),color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.labelSmall)
        }
    }
}
