package `in`.kendrasathi.app.presentation.schools

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import `in`.kendrasathi.app.R
import `in`.kendrasathi.app.core.designsystem.*
import `in`.kendrasathi.app.domain.model.*
import `in`.kendrasathi.app.presentation.*
import `in`.kendrasathi.app.presentation.components.*

@Composable fun SchoolsScreen(s:UiState,vm:AppViewModel,navigate:(String)->Unit) {
    var search by rememberSaveable{mutableStateOf("")};var archived by rememberSaveable{mutableStateOf(false)}
    LaunchedEffect(Unit){vm.loadSchools()}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
        PageTitle(t(R.string.schools),s.me.cluster?.clusterName,action={IconButton({vm.selectSchool(School());navigate("school_edit")}){Icon(Icons.Outlined.Add,t(R.string.add_school))}})
        SearchField(search,{search=it});Row(verticalAlignment=Alignment.CenterVertically){FilterChip(archived,{archived=!archived},label={Text(t(R.string.archived))});Spacer(Modifier.weight(1f));IconButton({vm.loadSchools()}){Icon(Icons.Outlined.Refresh,t(R.string.refresh))}}
        val list=s.schools.filter{(it.schoolName+it.udiseCode+it.village).contains(search,true)&&(archived||it.status=="ACTIVE")}.sortedBy{it.schoolName}
        if(list.isEmpty()&&!s.busy)EmptyState(t(R.string.empty_schools),icon=Icons.Outlined.Apartment)
        list.forEach{school->PremiumCard(onClick={vm.selectSchool(school);navigate("school_detail")}){Row(verticalAlignment=Alignment.CenterVertically){IconTile(Icons.Outlined.Apartment);Spacer(Modifier.width(14.dp));Column(Modifier.weight(1f)){Text(school.schoolName,style=MaterialTheme.typography.titleMedium);Text(school.village,style=MaterialTheme.typography.bodySmall,color=Muted)}};Spacer(Modifier.height(16.dp));Text(school.udiseCode.ifBlank{"—"},style=MaterialTheme.typography.labelMedium,color=Muted);Spacer(Modifier.height(10.dp));Row{Pill("${school.teacherCount} ${t(R.string.teacher)}");Spacer(Modifier.width(8.dp));Pill("${school.principalCount} ${t(R.string.principal)}",Success)};if(school.status=="ARCHIVED")Text(t(R.string.archived),color=Muted)}}
        if(s.cursors["schools"]!=null)SoftButton(t(R.string.load_more),{vm.loadSchools(true)},Modifier.fillMaxWidth())
        PrimaryButton(t(R.string.add_school),{vm.selectSchool(School());navigate("school_edit")},Modifier.fillMaxWidth(),icon=Icons.Outlined.Add)
    }
}
@Composable fun SchoolEditorScreen(s:UiState,vm:AppViewModel,back:()->Unit) {
    val school=s.selectedSchool?.takeIf{it.schoolId.isNotBlank()}
    var name by rememberSaveable(school?.schoolId){mutableStateOf(school?.schoolName?:"")};var udise by rememberSaveable{mutableStateOf(school?.udiseCode?:"")};var village by rememberSaveable{mutableStateOf(school?.village?:"")};var type by rememberSaveable{mutableStateOf(school?.schoolType?:"PRIMARY")};var address by rememberSaveable{mutableStateOf(school?.address?:"")};var contact by rememberSaveable{mutableStateOf(school?.contactNumber?:"")};var principal by rememberSaveable{mutableStateOf(school?.principalName?:"")}
    val types=listOf("PRIMARY","UPPER_PRIMARY","SECONDARY","HIGHER_SECONDARY","OTHER")
    val labels=listOf(t(R.string.primary),t(R.string.upper_primary),t(R.string.secondary),t(R.string.higher_secondary),t(R.string.other))
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        PageTitle(t(if(school==null)R.string.add_school else R.string.edit),s.me.cluster?.let{"${it.district} • ${it.taluka}"},back)
        Field(t(R.string.school_name),name,{name=it});Field(t(R.string.udise),udise,{udise=it.filter(Char::isDigit).take(11)},keyboard=KeyboardType.Number);Field(t(R.string.village),village,{village=it});SearchSelector(t(R.string.school_type),labels[types.indexOf(type).coerceAtLeast(0)],types,{labels[types.indexOf(it)]},{type=it});Field(t(R.string.address),address,{address=it},lines=2);Field(t(R.string.contact),contact,{contact=it.filter(Char::isDigit).take(10)},keyboard=KeyboardType.Phone);Field(t(R.string.principal_name),principal,{principal=it})
        PrimaryButton(t(R.string.save),{vm.saveSchool(mapOf("schoolName" to name,"udiseCode" to udise,"village" to village,"schoolType" to type,"address" to address,"contactNumber" to contact,"principalName" to principal),school?.schoolId)},Modifier.fillMaxWidth(),enabled=!s.busy&&name.isNotBlank()&&village.isNotBlank()&&(udise.isBlank()||udise.length==11))
    }
}
@Composable fun SchoolDetailScreen(s:UiState,vm:AppViewModel,navigate:(String)->Unit,back:()->Unit) {
    val school=s.selectedSchool?:return;var archive by remember{mutableStateOf(false)}
    LaunchedEffect(school.schoolId){vm.loadSchoolHistory()}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        PageTitle(school.schoolName,school.village,back)
        PremiumCard{IconTile(Icons.Outlined.Apartment,size=72.dp);Spacer(Modifier.height(18.dp));Text(school.schoolName,style=MaterialTheme.typography.headlineSmall);Text(school.udiseCode.ifBlank{"—"},color=Muted);Text("${school.district} • ${school.taluka}",style=MaterialTheme.typography.bodyMedium,color=Muted);if(school.address.isNotBlank())Text(school.address);if(school.contactNumber.isNotBlank())Text(school.contactNumber);if(school.principalName.isNotBlank())Text(school.principalName)}
        SectionTitle(t(R.string.members));s.members.filter{it.schoolId==school.schoolId}.forEach{m->PremiumCard{Text(m.fullName,style=MaterialTheme.typography.titleMedium);Text(roleName(m.role),color=Muted);Text(m.status,style=MaterialTheme.typography.labelSmall,color=Muted)}}
        SectionTitle(t(R.string.school_history));s.schoolForms.forEach{f->FormCard(f,false,{vm.openForm(f.formId,school.schoolId.takeIf{f.submittedAt!=null})})};if(s.cursors["schoolHistory"]!=null)SoftButton(t(R.string.load_more),{vm.loadSchoolHistory(true)},Modifier.fillMaxWidth())
        if(school.status=="ACTIVE"){SoftButton(t(R.string.edit),{navigate("school_edit")},Modifier.fillMaxWidth(),Icons.Outlined.Edit);TextButton({archive=true},Modifier.fillMaxWidth()){Text(t(R.string.archive),color=MaterialTheme.colorScheme.error)}}
    }
    if(archive)Confirmation(t(R.string.archive_confirm),{archive=false},{archive=false;vm.archiveSchool(school.schoolId)})
}
