package `in`.kendrasathi.app.presentation.formbuilder

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import `in`.kendrasathi.app.R
import `in`.kendrasathi.app.core.designsystem.*
import `in`.kendrasathi.app.domain.model.*
import `in`.kendrasathi.app.presentation.*
import `in`.kendrasathi.app.presentation.components.*
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun FormBuilderScreen(s:UiState,vm:AppViewModel,back:()->Unit) {
    val b=s.builder;var showTypes by remember{mutableStateOf(false)};var publish by remember{mutableStateOf(false)};var delete by remember{mutableStateOf(false)}
    fun updateQuestion(q:Question){vm.builder(b.copy(questions=b.questions.map{if(it.questionId==q.questionId)q else it}))}
    val currentBuilder by rememberUpdatedState(b)
    fun move(id:String,direction:Int){val data=currentBuilder;val index=data.questions.indexOfFirst{it.questionId==id};val to=index+direction;if(to in data.questions.indices){val list=data.questions.toMutableList();list.add(to,list.removeAt(index));vm.builder(data.copy(questions=list))}}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        PageTitle(t(R.string.create_form),t(R.string.form_limit),back,action={IconButton({vm.preview()}){Icon(Icons.Outlined.Visibility,t(R.string.preview))}})
        PremiumCard{
            Field(t(R.string.form_title),b.title,{vm.builder(b.copy(title=it))});Spacer(Modifier.height(12.dp));Field(t(R.string.form_description),b.description,{vm.builder(b.copy(description=it))},lines=2);Spacer(Modifier.height(12.dp))
            Field(t(R.string.deadline_hint),b.deadline?.take(10)?:"",{value->val deadline=if(value.isBlank())null else runCatching{LocalDate.parse(value).atTime(23,59,59).atZone(ZoneId.of("Asia/Kolkata")).toInstant().toString()}.getOrDefault(value);vm.builder(b.copy(deadline=deadline))})
        }
        PremiumCard{
            SectionTitle(t(R.string.assign_schools));Row(verticalAlignment=Alignment.CenterVertically){Switch(b.allSchools,{vm.builder(b.copy(allSchools=it))});Spacer(Modifier.width(12.dp));Text(t(R.string.all_schools),style=MaterialTheme.typography.bodyMedium)}
            if(!b.allSchools){s.schools.filter{it.status=="ACTIVE"}.forEach{school->Row(Modifier.fillMaxWidth().clickable{val list=b.schoolIds.toMutableSet();if(!list.add(school.schoolId))list.remove(school.schoolId);vm.builder(b.copy(schoolIds=list.toList()))},verticalAlignment=Alignment.CenterVertically){Checkbox(school.schoolId in b.schoolIds,{selected->vm.builder(b.copy(schoolIds=if(selected)(b.schoolIds+school.schoolId).distinct()else b.schoolIds-school.schoolId))});Text(school.schoolName,style=MaterialTheme.typography.bodySmall)}};if(s.cursors["schools"]!=null)SoftButton(t(R.string.load_more),{vm.loadSchools(true)})}
        }
        b.questions.forEachIndexed{index,q->key(q.questionId){
            QuestionEditor(q,index,{updateQuestion(it)},{vm.builder(b.copy(questions=b.questions.filterNot{it.questionId==q.questionId}))},{val duplicate=q.copy(questionId=UUID.randomUUID().toString(),options=q.options.map{it.copy(id=UUID.randomUUID().toString())});val list=b.questions.toMutableList();list.add(index+1,duplicate);vm.builder(b.copy(questions=list))},{move(q.questionId,it)},index>0,index<b.questions.lastIndex)
        }}
        SoftButton(t(R.string.add_question),{showTypes=true},Modifier.fillMaxWidth(),Icons.Outlined.Add,enabled=b.questions.size<50)
        SoftButton(t(R.string.preview),{vm.preview()},Modifier.fillMaxWidth(),Icons.Outlined.Visibility)
        SoftButton(t(R.string.save_draft),{vm.saveBuilder(false)},Modifier.fillMaxWidth(),Icons.Outlined.Save,enabled=!s.busy&&b.title.isNotBlank()&&b.questions.isNotEmpty())
        PrimaryButton(t(R.string.publish),{publish=true},Modifier.fillMaxWidth(),enabled=!s.busy&&b.title.isNotBlank()&&b.questions.isNotEmpty(),icon=Icons.Outlined.Publish)
        if(s.builderId!=null){SoftButton(t(R.string.duplicate),{vm.formAction(Form(formId=s.builderId),"duplicate")},Modifier.fillMaxWidth(),Icons.Outlined.ContentCopy);TextButton({delete=true},Modifier.fillMaxWidth()){Text(t(R.string.delete),color=MaterialTheme.colorScheme.error)}}
        Spacer(Modifier.height(20.dp))
    }
    if(showTypes)ModalBottomSheet(onDismissRequest={showTypes=false},containerColor=androidx.compose.ui.graphics.Color.White){Column(Modifier.padding(horizontal=22.dp).verticalScroll(rememberScrollState())){Text(t(R.string.add_question),style=MaterialTheme.typography.headlineSmall);Spacer(Modifier.height(12.dp));QuestionType.entries.forEach{type->ListItem(headlineContent={Text(questionTypeName(type))},leadingContent={Icon(Icons.Outlined.AddCircleOutline,null,tint=Orange)},modifier=Modifier.clickable{val options=if(type in listOf(QuestionType.SINGLE_CHOICE,QuestionType.MULTIPLE_CHOICE,QuestionType.DROPDOWN))listOf(Option(),Option())else emptyList();vm.builder(b.copy(questions=b.questions+Question(type=type,options=options)));showTypes=false})};Spacer(Modifier.height(28.dp))}}
    if(publish)Confirmation(t(R.string.publish_confirm),{publish=false},{publish=false;vm.saveBuilder(true)})
    if(delete)Confirmation(t(R.string.delete_confirm),{delete=false},{delete=false;vm.formAction(Form(formId=s.builderId?:""),"delete")})
}
@Composable private fun QuestionEditor(q:Question,index:Int,onChange:(Question)->Unit,onDelete:()->Unit,onDuplicate:()->Unit,onMove:(Int)->Unit,canUp:Boolean,canDown:Boolean) {
    var drag by remember{mutableFloatStateOf(0f)};val move by rememberUpdatedState(onMove)
    PremiumCard{
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Pill("${index+1}");Spacer(Modifier.width(10.dp));Text(questionTypeName(q.type),Modifier.weight(1f),style=MaterialTheme.typography.labelMedium,color=Muted);Icon(Icons.Outlined.DragIndicator,t(R.string.drag_reorder),Modifier.size(48.dp).pointerInput(q.questionId){detectDragGesturesAfterLongPress(onDragEnd={drag=0f},onDragCancel={drag=0f}){change,amount->change.consume();drag+=amount.y;if(abs(drag)>90f){move(if(drag>0)1 else -1);drag=0f}}},tint=Muted)}
        Spacer(Modifier.height(12.dp));Field(t(R.string.question_title),q.title,{onChange(q.copy(title=it))},lines=2)
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(t(R.string.required),Modifier.weight(1f),style=MaterialTheme.typography.bodySmall);Switch(q.required,{onChange(q.copy(required=it))})}
        if(q.type in listOf(QuestionType.SHORT_TEXT,QuestionType.LONG_TEXT,QuestionType.NUMBER)){
            Field(t(R.string.placeholder),q.placeholder,{onChange(q.copy(placeholder=it))});Spacer(Modifier.height(10.dp))
            if(q.type==QuestionType.NUMBER) {Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Field(t(R.string.minimum),q.min?.toString()?:"",{onChange(q.copy(min=it.toDoubleOrNull()))},Modifier.weight(1f),KeyboardType.Decimal);Field(t(R.string.maximum),q.max?.toString()?:"",{onChange(q.copy(max=it.toDoubleOrNull()))},Modifier.weight(1f),KeyboardType.Decimal)}}
            else Field(t(R.string.max_length),q.maxLength.toString(),{onChange(q.copy(maxLength=it.toIntOrNull()?.coerceIn(1,4000)?:1))},keyboard=KeyboardType.Number)
        }
        if(q.type in listOf(QuestionType.SINGLE_CHOICE,QuestionType.MULTIPLE_CHOICE,QuestionType.DROPDOWN)) {
            q.options.forEachIndexed{index,option->Row(verticalAlignment=Alignment.CenterVertically){Field("${t(R.string.options)} ${index+1}",option.label,{label->onChange(q.copy(options=q.options.map{if(it.id==option.id)it.copy(label=label)else it}))},Modifier.weight(1f));IconButton({onChange(q.copy(options=q.options.filterNot{it.id==option.id}))}){Icon(Icons.Outlined.Close,t(R.string.delete))}};Spacer(Modifier.height(8.dp))}
            TextButton({onChange(q.copy(options=q.options+Option()))},enabled=q.options.size<20){Icon(Icons.Outlined.Add,null,Modifier.size(16.dp));Text(t(R.string.add_option))}
        }
        Spacer(Modifier.height(12.dp));HorizontalDivider(color=Line);Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){IconButton({onMove(-1)},enabled=canUp){Icon(Icons.Outlined.ArrowUpward,t(R.string.move_up))};IconButton({onMove(1)},enabled=canDown){Icon(Icons.Outlined.ArrowDownward,t(R.string.move_down))};Spacer(Modifier.weight(1f));IconButton(onDuplicate){Icon(Icons.Outlined.ContentCopy,t(R.string.duplicate))};IconButton(onDelete){Icon(Icons.Outlined.DeleteOutline,t(R.string.delete),tint=Muted)}}
    }
}
