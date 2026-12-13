package `in`.kendrasathi.app.presentation.forms

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import `in`.kendrasathi.app.R
import `in`.kendrasathi.app.core.designsystem.*
import `in`.kendrasathi.app.domain.model.*
import `in`.kendrasathi.app.presentation.*
import `in`.kendrasathi.app.presentation.components.*
import java.time.Instant

@Composable fun FormsScreen(s:UiState,vm:AppViewModel) {
    var search by rememberSaveable{mutableStateOf("")};var tab by rememberSaveable{mutableIntStateOf(0)}
    LaunchedEffect(Unit){vm.loadForms()}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
        PageTitle(t(R.string.forms),s.me.cluster?.clusterName,action={if(s.isHead)IconButton({vm.startBuilder()}){Icon(Icons.Outlined.Add,t(R.string.create_form))}else IconButton({vm.loadForms()}){Icon(Icons.Outlined.Refresh,t(R.string.refresh))}})
        SearchField(search,{search=it})
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf(t(R.string.all),t(R.string.pending),t(if(s.isHead)R.string.draft else R.string.submitted)).forEachIndexed{i,label->FilterChip(tab==i,{tab=i},label={Text(label)})}}
        val list=s.forms.filter{it.title.contains(search,true)&&(tab==0||(tab==1&&it.status=="ACTIVE"&&it.submittedAt==null)||(tab==2&&if(s.isHead)it.status=="DRAFT"else it.submittedAt!=null))}
        if(list.isEmpty()&&!s.busy)EmptyState(t(R.string.empty_forms),t(R.string.empty_forms_sub))
        list.forEach{form->FormCard(form,s.isHead,{if(s.isHead&&form.status=="DRAFT")vm.startBuilder(form)else vm.openForm(form.formId)},{vm.startBuilder(form)})}
        if(s.cursors["forms"]!=null)SoftButton(t(R.string.load_more),{vm.loadForms(true)},Modifier.fillMaxWidth())
    }
}
@Composable fun FillFormScreen(s:UiState,vm:AppViewModel,back:()->Unit,preview:Boolean=false) {
    val form=s.selectedForm?:return
    DisposableEffect(form.formId){onDispose{if(!preview)vm.stopFormWatch()}}
    var confirm by remember{mutableStateOf(false)}
    val readOnly=s.submission!=null
    val expired=form.deadline!=null&&runCatching{Instant.parse(form.deadline).isBefore(Instant.now())}.getOrDefault(false)
    val scroll=rememberScrollState()
    val filled=form.questions.count{val a=s.answers[it.questionId];a!=null&&!a.isJsonNull&&(!a.isJsonPrimitive||a.asString.isNotBlank())&&(!a.isJsonArray||a.asJsonArray.size()>0)}
    val progress=if(form.questions.isEmpty())0f else filled.toFloat()/form.questions.size
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(18.dp),verticalArrangement=Arrangement.spacedBy(18.dp)){
        PageTitle(if(preview)t(R.string.preview)else form.title,if(preview)null else s.me.school?.schoolName,back)
        PremiumCard{
            Pill(if(preview)t(R.string.preview_note)else if(readOnly)t(R.string.submitted)else t(R.string.fill_form),if(readOnly)Success else Orange)
            Spacer(Modifier.height(14.dp));Text(form.title,style=MaterialTheme.typography.headlineSmall)
            if(form.description.isNotBlank()){Spacer(Modifier.height(8.dp));Text(form.description,color=Muted)}
            Spacer(Modifier.height(16.dp));Text("${t(R.string.deadline)}: ${form.deadline?.let{prettyDate(it)}?:t(R.string.no_deadline)}",style=MaterialTheme.typography.bodySmall,color=Muted)
            if(!readOnly){Spacer(Modifier.height(14.dp));LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth().height(5.dp),color=Orange,trackColor=Line);Spacer(Modifier.height(7.dp));Text("${(progress*100).toInt()}% ${t(R.string.completion)}",style=MaterialTheme.typography.labelSmall,color=Muted)}
        }
        if(readOnly)PremiumCard{Icon(Icons.Outlined.TaskAlt,null,tint=Success);Spacer(Modifier.height(8.dp));Text(t(R.string.already_submitted),style=MaterialTheme.typography.titleMedium);Spacer(Modifier.height(8.dp));Text("${t(R.string.submitted_by)}: ${s.submission?.submittedByName}",style=MaterialTheme.typography.bodySmall,color=Muted);Text(s.submission?.submittedByRole?.let{runCatching{Role.valueOf(it)}.getOrNull()}?.let{roleName(it)}?:"",style=MaterialTheme.typography.bodySmall,color=Muted);Text(prettyDate(s.submission?.submittedAt),style=MaterialTheme.typography.bodySmall,color=Muted)}
        QuestionTable(form.questions,s.answers,readOnly,s.invalid,vm::answer)
        if(!readOnly&&!preview){
            SoftButton(t(R.string.save_draft),{vm.saveResponseDraft()},Modifier.fillMaxWidth(),Icons.Outlined.Save,enabled=!s.busy)
            PrimaryButton(t(R.string.submit),{if(vm.validate())confirm=true},Modifier.fillMaxWidth(),enabled=!s.busy&&form.status=="ACTIVE"&&!expired,icon=Icons.Outlined.Check)
            if(expired||form.status!="ACTIVE")Text(t(if(expired)R.string.expired else R.string.closed),color=Muted)
        }
        Spacer(Modifier.height(20.dp))
    }
    if(confirm)Confirmation(t(R.string.submit_confirm),{confirm=false},{confirm=false;vm.submit()})
}
@Composable fun ResponsesScreen(s:UiState,vm:AppViewModel,back:()->Unit) {
    val form=s.selectedForm?:return;var search by rememberSaveable{mutableStateOf("")};var tab by rememberSaveable{mutableIntStateOf(0)};var close by remember{mutableStateOf(false)}
    DisposableEffect(form.formId){vm.watchResponses(form.formId);onDispose{vm.stopResponses()}}
    val context=LocalContext.current
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){uri->if(uri!=null)vm.export(uri,form.formId)}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
        PageTitle(t(R.string.responses),form.title,back,action={IconButton({vm.loadResponses()}){Icon(Icons.Outlined.Refresh,t(R.string.refresh))}})
        PremiumCard{Text(form.title,style=MaterialTheme.typography.titleLarge);Spacer(Modifier.height(16.dp));Text("${form.submittedSchoolCount} / ${form.assignedSchoolCount}",style=MaterialTheme.typography.headlineLarge);Text(t(R.string.received_responses),color=Muted);Spacer(Modifier.height(12.dp));LinearProgressIndicator(progress={if(form.assignedSchoolCount==0)0f else form.submittedSchoolCount.toFloat()/form.assignedSchoolCount},modifier=Modifier.fillMaxWidth().height(6.dp),color=Orange,trackColor=Line);Spacer(Modifier.height(16.dp));SoftButton(t(R.string.export),{export.launch("KendraSathi-${form.formId}.csv")},Modifier.fillMaxWidth(),Icons.Outlined.Download)}
        s.exportedUri?.let{uri->SoftButton(t(R.string.share),{val intent=android.content.Intent(android.content.Intent.ACTION_SEND).apply{type="text/csv";putExtra(android.content.Intent.EXTRA_STREAM,android.net.Uri.parse(uri));addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)};context.startActivity(android.content.Intent.createChooser(intent,null))},Modifier.fillMaxWidth(),Icons.Outlined.Share)}
        SearchField(search,{search=it});Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf(t(R.string.all),t(R.string.submitted),t(R.string.pending)).forEachIndexed{i,label->FilterChip(tab==i,{tab=i},label={Text(label)})}}
        s.assignments.filter{(it.schoolNameSnapshot+it.udiseCodeSnapshot).contains(search,true)&&(tab==0||(tab==1&&it.status=="SUBMITTED")||(tab==2&&it.status!="SUBMITTED"))}.forEach{a->PremiumCard(onClick=if(a.status=="SUBMITTED")({vm.openForm(form.formId,a.schoolId)})else null){Row(verticalAlignment=Alignment.CenterVertically){IconTile(if(a.status=="SUBMITTED")Icons.Outlined.TaskAlt else Icons.Outlined.Schedule,if(a.status=="SUBMITTED")Success else Orange);Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(a.schoolNameSnapshot,style=MaterialTheme.typography.titleMedium);Text(a.udiseCodeSnapshot,style=MaterialTheme.typography.bodySmall,color=Muted)}};Spacer(Modifier.height(12.dp));Pill(t(if(a.status=="SUBMITTED")R.string.submitted else R.string.pending),if(a.status=="SUBMITTED")Success else Orange);if(a.submittedByName!=null){Spacer(Modifier.height(8.dp));Text(a.submittedByName,style=MaterialTheme.typography.bodySmall,color=Muted);Text(prettyDate(a.submittedAt),style=MaterialTheme.typography.bodySmall,color=Muted)}}}
        if(s.cursors["responses"]!=null)SoftButton(t(R.string.load_more),{vm.loadResponses(true)},Modifier.fillMaxWidth())
        SoftButton(t(R.string.duplicate),{vm.formAction(form,"duplicate")},Modifier.fillMaxWidth(),Icons.Outlined.ContentCopy)
        if(form.status=="ACTIVE")TextButton({close=true},Modifier.fillMaxWidth()){Text(t(R.string.close_form))}
    }
    if(close)Confirmation(t(R.string.close_confirm),{close=false},{close=false;vm.formAction(form,"close")})
}
