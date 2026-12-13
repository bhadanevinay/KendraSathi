package `in`.kendrasathi.app.presentation.onboarding

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.google.gson.JsonParser
import `in`.kendrasathi.app.R
import `in`.kendrasathi.app.core.designsystem.*
import `in`.kendrasathi.app.domain.model.*
import `in`.kendrasathi.app.presentation.AppViewModel
import `in`.kendrasathi.app.presentation.UiState
import `in`.kendrasathi.app.presentation.components.*
import kotlinx.coroutines.delay

data class LocationEntry(val code:String="",val name:String="",val talukas:List<String> = emptyList())
@Composable fun OnboardingScreen(s:UiState,vm:AppViewModel) {
    val saved=remember(s.onboarding){runCatching{JsonParser.parseString(s.onboarding?:"{}").asJsonObject}.getOrNull()}
    fun restored(key:String,default:String="")=saved?.get(key)?.asString?:default
    var step by rememberSaveable{mutableIntStateOf(restored("step","0").toIntOrNull()?:0)}
    var role by rememberSaveable{mutableStateOf(restored("role","CLUSTER_HEAD"))}
    var name by rememberSaveable{mutableStateOf(restored("name",s.me.profile.fullName))}
    var phone by rememberSaveable{mutableStateOf(restored("phone",s.me.profile.phoneNumber))}
    var district by rememberSaveable{mutableStateOf(restored("district"))};var taluka by rememberSaveable{mutableStateOf(restored("taluka"))}
    var clusterName by rememberSaveable{mutableStateOf(restored("clusterName"))};var code by rememberSaveable{mutableStateOf(restored("code"))};var address by rememberSaveable{mutableStateOf(restored("address"))}
    var clusterId by rememberSaveable{mutableStateOf(restored("clusterId"))};var schoolId by rememberSaveable{mutableStateOf(restored("schoolId"))};var search by rememberSaveable{mutableStateOf("")}
    val context=LocalContext.current
    val locations=remember{runCatching{context.assets.open("maharashtra_locations.json").bufferedReader().use{vm.repo.gson.fromJson(it,Array<LocationEntry>::class.java).toList()}}.getOrDefault(emptyList())}
    LaunchedEffect(step,role,name,phone,district,taluka,clusterName,code,address,clusterId,schoolId){delay(500);vm.saveOnboarding(vm.repo.gson.toJson(mapOf("step" to step.toString(),"role" to role,"name" to name,"phone" to phone,"district" to district,"taluka" to taluka,"clusterName" to clusterName,"code" to code,"address" to address,"clusterId" to clusterId,"schoolId" to schoolId)))}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        PageTitle(t(if(step==0)R.string.role_title else if(role=="CLUSTER_HEAD")R.string.create_cluster else if(step==1)R.string.select_cluster else R.string.select_school),if(step==0)t(R.string.role_sub)else null,if(step>0)({step--;search=""})else null)
        if(s.me.membership?.status=="REJECTED")Text(t(R.string.request_rejected),color=MaterialTheme.colorScheme.error)
        if(step==0){
            Role.entries.forEach{r->val selected=r.name==role;Surface(Modifier.fillMaxWidth().clickable{role=r.name},shape=RoundedCornerShape(26.dp),border=BorderStroke(if(selected)2.dp else 1.dp,if(selected)Orange else Line),color=if(selected)Color(0xFFFFF2E8)else Color.White){Column(Modifier.padding(22.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){Row(verticalAlignment=Alignment.CenterVertically){IconTile(when(r){Role.CLUSTER_HEAD->Icons.Outlined.Hub;Role.TEACHER->Icons.Outlined.School;Role.PRINCIPAL->Icons.Outlined.Apartment});Spacer(Modifier.width(14.dp));Text(roleName(r),Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);RadioButton(selected,{role=r.name})};Text(t(when(r){Role.CLUSTER_HEAD->R.string.head_description;Role.TEACHER->R.string.teacher_description;Role.PRINCIPAL->R.string.principal_description}),style=MaterialTheme.typography.bodyMedium,color=Muted)}}}
            PrimaryButton(t(R.string.continue_action),{step=1},Modifier.fillMaxWidth())
        }else if(step==1){
            Pill(roleName(Role.valueOf(role)));Field(t(R.string.full_name),name,{name=it});Field(t(R.string.email),s.me.profile.email,{},enabled=false);Field(t(R.string.phone),phone,{phone=it.filter(Char::isDigit).take(10)},keyboard=KeyboardType.Phone)
            SearchSelector(t(R.string.district),district,locations,{it.name},{district=it.name;taluka="";clusterId="";schoolId=""})
            SearchSelector(t(R.string.taluka),taluka,locations.find{it.name==district}?.talukas?:emptyList(),{it},{taluka=it;clusterId="";schoolId=""},enabled=district.isNotBlank())
            if(role=="CLUSTER_HEAD"){
                Field(t(R.string.cluster_name),clusterName,{clusterName=it});Field(t(R.string.cluster_code),code,{code=it});Field(t(R.string.address),address,{address=it},lines=2)
                Text(t(R.string.unverified_cluster),style=MaterialTheme.typography.bodySmall,color=Muted)
                PrimaryButton(t(R.string.create_cluster),{vm.onboardHead(mapOf("fullName" to name,"phoneNumber" to phone,"district" to district,"taluka" to taluka,"clusterName" to clusterName,"clusterCode" to code,"address" to address))},Modifier.fillMaxWidth(),enabled=!s.busy&&name.isNotBlank()&&Regex("[6-9]\\d{9}").matches(phone)&&district.isNotBlank()&&taluka.isNotBlank()&&clusterName.isNotBlank())
            }else PrimaryButton(t(R.string.continue_action),{step=2;vm.directory(district,taluka)},Modifier.fillMaxWidth(),enabled=!s.busy&&name.isNotBlank()&&Regex("[6-9]\\d{9}").matches(phone)&&district.isNotBlank()&&taluka.isNotBlank())
        }else if(step==2){
            Text("$district • $taluka",color=Muted);SearchField(search,{search=it})
            if(s.directory.isEmpty()&&!s.busy)EmptyState(t(R.string.no_clusters),icon=Icons.Outlined.Hub)
            s.directory.filter{(it.clusterName+it.clusterCode).contains(search,true)}.forEach{c->PremiumCard(onClick={clusterId=c.clusterId;schoolId="";step=3;search="";vm.directorySchools(c.clusterId)}){Row(verticalAlignment=Alignment.CenterVertically){IconTile(Icons.Outlined.Hub);Spacer(Modifier.width(14.dp));Column{Text(c.clusterName,style=MaterialTheme.typography.titleMedium);Text("${c.clusterCode} • ${c.taluka}",style=MaterialTheme.typography.bodySmall,color=Muted)}}}}
            if(s.cursors["directory"]!=null)SoftButton(t(R.string.load_more),{vm.directory(district,taluka,true)},Modifier.fillMaxWidth())
        }else{
            SearchField(search,{search=it})
            if(s.directorySchools.isEmpty()&&!s.busy)EmptyState(t(R.string.no_directory_schools),icon=Icons.Outlined.School)
            s.directorySchools.filter{(it.schoolName+it.udiseCode+it.village).contains(search,true)}.forEach{school->PremiumCard(onClick={schoolId=school.schoolId}){Row(verticalAlignment=Alignment.CenterVertically){RadioButton(schoolId==school.schoolId,{schoolId=school.schoolId});Spacer(Modifier.width(6.dp));Column{Text(school.schoolName,style=MaterialTheme.typography.titleMedium);Text("${school.village} • ${school.udiseCode}",style=MaterialTheme.typography.bodySmall,color=Muted)}}}}
            if(s.cursors["directorySchools"]!=null)SoftButton(t(R.string.load_more),{vm.directorySchools(clusterId,true)},Modifier.fillMaxWidth())
            PrimaryButton(t(R.string.send_request),{vm.onboardMember(mapOf("fullName" to name,"phoneNumber" to phone,"role" to role,"clusterId" to clusterId,"schoolId" to schoolId))},Modifier.fillMaxWidth(),enabled=schoolId.isNotBlank()&&!s.busy)
        }
        Spacer(Modifier.height(18.dp))
    }
}
