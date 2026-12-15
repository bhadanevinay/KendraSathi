package `in`.kendrasathi.app.presentation

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.messaging.FirebaseMessaging
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import `in`.kendrasathi.app.core.network.ServiceException
import `in`.kendrasathi.app.data.firebase.AuthRepository
import `in`.kendrasathi.app.data.local.DraftDao
import `in`.kendrasathi.app.data.local.DraftEntity
import `in`.kendrasathi.app.data.local.Preferences
import `in`.kendrasathi.app.data.repository.AppRepository
import `in`.kendrasathi.app.domain.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject

data class UiState(
    val stage:String="splash",val language:String="mr",val me:Me=Me(),val busy:Boolean=false,val slow:Boolean=false,val error:String?=null,val message:String?=null,
    val forms:List<Form> = emptyList(),val liveForms:List<Form> = emptyList(),val schools:List<School> = emptyList(),val members:List<Membership> = emptyList(),val requests:List<Membership> = emptyList(),val notifications:List<AppNotification> = emptyList(),val schoolForms:List<Form> = emptyList(),
    val directory:List<Cluster> = emptyList(),val directorySchools:List<School> = emptyList(),val selectedForm:Form?=null,val selectedSchool:School?=null,
    val answers:Map<String,JsonElement> = emptyMap(),val submission:Submission?=null,val assignments:List<Assignment> = emptyList(),val builder:FormInput=FormInput(),val builderId:String?=null,
    val cursors:Map<String,String?> = emptyMap(),val schoolStats:Map<String,Int> = emptyMap(),val invalid:Set<String> = emptySet(),val onboarding:String?=null,val submissions:Map<String,Submission> = emptyMap(),val exportedUri:String?=null,val exportedMime:String?=null
) {val isHead get()=me.membership?.role==Role.CLUSTER_HEAD}

@HiltViewModel class AppViewModel @Inject constructor(
    val repo:AppRepository,val auth:AuthRepository,private val drafts:DraftDao,private val preferences:Preferences,@ApplicationContext private val context:Context
):ViewModel() {
    private val _state=MutableStateFlow(UiState(language=context.getSharedPreferences("locale",0).getString("language","mr")?:"mr"));val state=_state.asStateFlow()
    val navigation=MutableSharedFlow<String>(extraBufferCapacity=8)
    private var membershipJob:Job?=null;private var liveJobs=mutableListOf<Job>();private var formJob:Job?=null;private var binding="";private var requestId=UUID.randomUUID().toString()
    private val deviceId=context.getSharedPreferences("device",0).let{p->p.getString("id",null)?:UUID.randomUUID().toString().also{p.edit().putString("id",it).apply()}}
    private var operation:Job?=null
    private var responseJobs=mutableListOf<Job>()
    private var autoSave:Job?=null
    private fun update(block:(UiState)->UiState){_state.update(block)}
    init {
        viewModelScope.launch {preferences.language.collect{language->update{it.copy(language=language)}}}
        viewModelScope.launch {delay(700);if(auth.uid==null)update{it.copy(stage="login")}else runOperation{refreshMe();watchMembership();registerDevice()}}
    }
    fun clearError(){update{it.copy(error=null)}}
    fun clearMessage(){update{it.copy(message=null)}}
    fun action(block:suspend ()->Unit){if(_state.value.busy)return;operation=viewModelScope.launch{runOperation(block)}}
    private suspend fun runOperation(block:suspend()->Unit) {
        update{it.copy(busy=true,error=null)}
        val slow=viewModelScope.launch{delay(2200);update{it.copy(slow=true)}}
        try{block()}catch(e:CancellationException){throw e}catch(e:Exception){android.util.Log.w("KendraSathi","Operation failed: ${e::class.java.simpleName}",e);if(e !is androidx.credentials.exceptions.GetCredentialCancellationException)update{it.copy(error=(e as? ServiceException)?.code?:"NETWORK_ERROR",stage=if(it.stage=="splash")"reconnect" else it.stage)}}
        finally{slow.cancel();update{it.copy(busy=false,slow=false)}}
    }
    fun signIn(activity:Activity)=action {auth.signIn(activity);refreshMe();watchMembership();registerDevice()}
    fun reconnect()=action{refreshMe();watchMembership();registerDevice()}
    suspend fun refreshMe() {
        val me:Me=repo.decode(repo.call("me"))
        val stage=when(me.membership?.status){"APPROVED"->"dashboard";"PENDING"->"pending";"SUSPENDED"->"suspended";else->"onboarding"}
        val saved=auth.uid?.let{preferences.onboarding(it)}
        update{it.copy(me=me,stage=stage,onboarding=saved)}
        if(stage=="dashboard")bind(me)
        else {liveJobs.forEach{it.cancel()};liveJobs.clear();binding="";formJob?.cancel();stopResponses();autoSave?.cancel();update{it.copy(forms=emptyList(),liveForms=emptyList(),schools=emptyList(),members=emptyList(),requests=emptyList(),notifications=emptyList(),schoolForms=emptyList(),assignments=emptyList(),selectedForm=null,selectedSchool=null,submission=null,answers=emptyMap(),builder=FormInput(),builderId=null,exportedUri=null)}}
    }
    private fun watchMembership() {
        membershipJob?.cancel();val uid=auth.uid?:return
        membershipJob=viewModelScope.launch {
            repo.document("memberships/$uid").catch {e->update{it.copy(error=(e as? ServiceException)?.code?:"SERVICE_UNAVAILABLE")}}.collect{data->
                if(data!=null){val m:Membership=repo.decode(data);val old=_state.value.me.membership
                    if(m.status!=old?.status||m.clusterId!=old?.clusterId||m.schoolId!=old?.schoolId){
                        if(m.status!="APPROVED")drafts.clearUser(uid)
                        runCatching {refreshMe()}.onFailure{update{it.copy(error="NETWORK_ERROR")}}
                    }
                }
            }
        }
    }
    private fun bind(me:Me) {
        val m=me.membership?:return;val key="${m.userId}|${m.clusterId}|${m.schoolId}"
        if(binding==key)return;binding=key;liveJobs.forEach{it.cancel()};liveJobs.clear()
        fun collect(flow:Flow<List<JsonObject>>,block:(List<JsonObject>)->Unit){liveJobs+=viewModelScope.launch{flow.catch{e->update{it.copy(error=(e as? ServiceException)?.code?:"SERVICE_UNAVAILABLE")}}.collect(block)}}
        collect(repo.collection(if(m.role==Role.CLUSTER_HEAD)"forms" else "schools/${m.schoolId}/assignedForms",if(m.role==Role.CLUSTER_HEAD)m.clusterId else null,orderField=if(m.role==Role.CLUSTER_HEAD)"createdAt"else"publishedAt")){values->
            val list=values.map{repo.decode<Form>(it)}.sortedByDescending{it.publishedAt?:""}
            update{it.copy(liveForms=list,forms=(list+it.forms).distinctBy{f->f.formId}.sortedByDescending{f->f.publishedAt?:""})}
        }
        collect(repo.collection("users/${m.userId}/notifications",orderField="createdAt")){values->update{it.copy(notifications=(values.map{v->repo.decode<AppNotification>(v)}+it.notifications).distinctBy{n->n.notificationId}.sortedByDescending{n->n.createdAt})}}
        if(m.role==Role.CLUSTER_HEAD)liveJobs+=viewModelScope.launch{
            repo.document("clusters/${m.clusterId}").catch{update{it.copy(error="SERVICE_UNAVAILABLE")}}.collect{c->if(c!=null)update{it.copy(me=it.me.copy(cluster=repo.decode(c)))}}
        }
    }
    suspend fun registerDevice(strict:Boolean=false) {
        if(auth.uid==null||!auth.configured)return
        try {val token=FirebaseMessaging.getInstance().token.await();repo.call("devices/register","POST",mapOf("deviceId" to deviceId,"fcmToken" to token,"language" to _state.value.language))}
        catch(e:CancellationException){throw e}catch(e:Exception){if(strict)throw e}
    }
    fun notificationsEnabled(){viewModelScope.launch{registerDevice()}}
    fun sendTestNotification()=action {
        registerDevice(true)
        repo.call("notifications/test","POST",mapOf("deviceId" to deviceId,"requestId" to UUID.randomUUID().toString()))
        update{it.copy(message="notification_test_queued")}
    }
    fun language(language:String)=action {preferences.language(language);if(auth.uid!=null){repo.call("me/language","PATCH",mapOf("language" to language));registerDevice()}}
    fun signOut(activity:Activity)=action {
        val uid=auth.uid
        runCatching{repo.call("devices/$deviceId","DELETE")}
        membershipJob?.cancel();liveJobs.forEach{it.cancel()};formJob?.cancel();stopResponses();autoSave?.cancel();binding=""
        uid?.let{drafts.clearUser(it);preferences.clearOnboarding(it)}
        context.getSystemService(android.app.NotificationManager::class.java).cancelAll()
        uid?.let{context.getSharedPreferences("push_dedupe",0).edit().remove(it).apply()}
        auth.signOut(activity);update{UiState(stage="login",language=it.language)}
    }
    fun saveOnboarding(value:String){viewModelScope.launch{auth.uid?.let{preferences.onboarding(it,value)}}}
    fun onboardHead(data:Map<String,String>)=action {repo.call("onboarding/cluster-head","POST",data);auth.uid?.let{preferences.clearOnboarding(it)};refreshMe();navigation.emit("cluster_success")}
    fun onboardMember(data:Map<String,String>)=action {repo.call("onboarding/member","POST",data);auth.uid?.let{preferences.clearOnboarding(it)};refreshMe()}
    private fun encoded(s:String)=java.net.URLEncoder.encode(s,"UTF-8")
    fun directory(district:String,taluka:String,more:Boolean=false)=action {
        val cursor=if(more)_state.value.cursors["directory"] else null
        val page:Page<Cluster> = repo.decodePage(repo.call("directory/clusters?district=${encoded(district)}&taluka=${encoded(taluka)}&limit=100"+(cursor?.let{"&after=$it"}?:"")))
        update{it.copy(directory=(if(more)it.directory else emptyList())+page.items,cursors=it.cursors+("directory" to page.nextCursor))}
    }
    fun directorySchools(clusterId:String,more:Boolean=false)=action {
        val cursor=if(more)_state.value.cursors["directorySchools"] else null
        val page:Page<School> = repo.decodePage(repo.call("directory/clusters/$clusterId/schools?limit=100"+(cursor?.let{"&after=$it"}?:"")))
        update{it.copy(directorySchools=(if(more)it.directorySchools else emptyList())+page.items,cursors=it.cursors+("directorySchools" to page.nextCursor))}
    }
    inline fun <reified T> parsePage(data:JsonElement):Page<T> = repo.decodePage(data)
    fun loadSchools(more:Boolean=false)=action{fetchSchools(more)}
    private suspend fun fetchSchools(more:Boolean=false) {
        val c=if(more)_state.value.cursors["schools"] else null
        val page:Page<School> = repo.decodePage(repo.call("schools?limit=100"+(c?.let{"&after=$it"}?:"")))
        update{it.copy(schools=(if(more)it.schools else emptyList())+page.items,cursors=it.cursors+("schools" to page.nextCursor))}
    }
    fun saveSchool(data:Map<String,String>,schoolId:String?)=action {repo.call("schools"+(schoolId?.let{"/$it"}?:""),if(schoolId==null)"POST" else "PATCH",data);fetchSchools();navigation.emit("back")}
    fun archiveSchool(id:String)=action{repo.call("schools/$id/archive","POST");fetchSchools();navigation.emit("back")}
    fun selectSchool(school:School){update{it.copy(selectedSchool=school)}}
    fun loadSchoolHistory(more:Boolean=false)=action {
        val school=_state.value.selectedSchool?:return@action
        val cursor=if(more)_state.value.cursors["schoolHistory"] else null
        val page:Page<Form> =repo.decodePage(repo.call("schools/${school.schoolId}/history?limit=50"+(cursor?.let{"&after=$it"}?:"")))
        val members:Page<Membership> =repo.decodePage(repo.call("members?schoolId=${school.schoolId}&limit=100"))
        update{it.copy(members=members.items,schoolForms=(if(more)it.schoolForms else emptyList())+page.items,cursors=it.cursors+("schoolHistory" to page.nextCursor))}
    }
    fun loadMembers(more:Boolean=false)=action {
        val c=if(more)_state.value.cursors["members"] else null
        val page:Page<Membership> =repo.decodePage(repo.call("members?limit=100"+(c?.let{"&after=$it"}?:"")))
        val rc=if(more)_state.value.cursors["requests"] else null
        val requests:Page<Membership> =repo.decodePage(repo.call("membership-requests?limit=100"+(rc?.let{"&after=$it"}?:"")))
        update{it.copy(members=((if(more)it.members else emptyList())+page.items).distinctBy{m->m.userId},requests=((if(more)it.requests else emptyList())+requests.items).distinctBy{m->m.requestId},cursors=it.cursors+("members" to page.nextCursor)+("requests" to requests.nextCursor))}
    }
    fun memberAction(m:Membership,action:String)=action {
        val path=if(action=="approve"||action=="reject")"membership-requests/${m.requestId}/$action" else "members/${m.userId}/$action"
        repo.call(path,"POST");val members:Page<Membership> =repo.decodePage(repo.call("members?limit=100"));val requests:Page<Membership> =repo.decodePage(repo.call("membership-requests?limit=100"));update{it.copy(members=members.items,requests=requests.items)}
    }
    fun loadForms(more:Boolean=false)=action {
        val c=if(more)_state.value.cursors["forms"] else null
        val page:Page<Form> =repo.decodePage(repo.call("forms?limit=50"+(c?.let{"&after=$it"}?:"")))
        update{it.copy(forms=((if(more)it.forms else emptyList())+page.items).distinctBy{it.formId},cursors=it.cursors+("forms" to page.nextCursor))}
    }
    private fun draftKey(form:Form)="${auth.uid}|${_state.value.me.membership?.schoolId}|${form.formId}|${form.schemaVersion}"
    fun openForm(id:String,schoolId:String?=null)=action {
        formJob?.cancel();val form:Form=repo.decode(repo.call("forms/$id"));val m=_state.value.me.membership
        var answers=emptyMap<String,JsonElement>();requestId=UUID.randomUUID().toString()
        val draft=drafts.get(draftKey(form))
        if(draft!=null){answers=repo.gson.fromJson(draft.payload,TypeToken.getParameterized(Map::class.java,String::class.java,JsonElement::class.java).type);requestId=draft.requestId}
        val isHeadResponses=m?.role==Role.CLUSTER_HEAD&&schoolId==null
        update{it.copy(selectedForm=form,answers=answers,submission=null,invalid=emptySet(),assignments=if(isHeadResponses)emptyList() else it.assignments,submissions=if(isHeadResponses)emptyMap() else it.submissions,exportedUri=if(isHeadResponses)null else it.exportedUri,exportedMime=if(isHeadResponses)null else it.exportedMime)}
        if(isHeadResponses){fetchResponses(id);navigation.emit("responses")}
        else {
            val sid=schoolId?:m?.schoolId
            val result=runCatching{repo.call("forms/$id/responses/$sid")}
            if(result.isSuccess){val submission:Submission=repo.decode(result.getOrThrow());update{it.copy(submission=submission,answers=submission.answers)}}
            else if((result.exceptionOrNull() as? ServiceException)?.code!="NOT_FOUND")throw result.exceptionOrNull()!!
            navigation.emit("fill")
            if(m?.role!=Role.CLUSTER_HEAD&&sid!=null)formJob=viewModelScope.launch{
                repo.document("schools/$sid/assignedForms/$id").catch{update{it.copy(error="SERVICE_UNAVAILABLE")}}.collect {feed->
                    if(feed?.get("submittedAt")?.isJsonNull==false){runCatching{repo.decode<Submission>(repo.call("forms/$id/responses/$sid"))}.onSuccess{sub->update{it.copy(submission=sub,answers=sub.answers,invalid=emptySet())};drafts.delete(draftKey(form))}}
                    if(feed!=null){val status=feed.get("status")?.asString?:form.status;update{it.copy(selectedForm=it.selectedForm?.copy(status=status))}}
                }
            }
        }
    }
    fun answer(id:String,value:JsonElement){update{it.copy(answers=it.answers+(id to value),invalid=it.invalid-id)};autoSave?.cancel();autoSave=viewModelScope.launch{delay(600);val s=_state.value;if(s.selectedForm?.formId?.isNotBlank()==true&&s.submission==null&&s.me.membership?.role!=Role.CLUSTER_HEAD)persistResponseDraft()}}
    fun stopFormWatch(){formJob?.cancel();formJob=null}
    suspend fun persistResponseDraft(){val s=_state.value;val f=s.selectedForm?:return;val uid=auth.uid?:return;drafts.save(DraftEntity(draftKey(f),uid,s.me.membership?.schoolId?:"",f.formId,f.schemaVersion,repo.gson.toJson(s.answers),requestId))}
    fun saveResponseDraft()=action{persistResponseDraft();update{it.copy(message="local_draft")}}
    fun validate():Boolean {
        val s=_state.value;val invalid=s.selectedForm?.questions?.filter{!AnswerValidator.valid(it,s.answers[it.questionId])}?.map{it.questionId}?.toSet()?:emptySet()
        update{it.copy(invalid=invalid)};return invalid.isEmpty()
    }
    fun submit()=action {
        val manager=context.getSystemService(ConnectivityManager::class.java);val caps=manager.getNetworkCapabilities(manager.activeNetwork)
        if(caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)!=true)throw ServiceException("OFFLINE_SUBMIT")
        if(!validate())throw ServiceException("INVALID_ANSWERS")
        persistResponseDraft();val s=_state.value;val f=s.selectedForm?:return@action
        val result=repo.call("forms/${f.formId}/submit","POST",mapOf("requestId" to requestId,"answers" to s.answers))
        val submission:Submission=repo.decode(result)
        update{it.copy(submission=submission,answers=submission.answers,message="submitted_success")};drafts.delete(draftKey(f))
    }
    fun startBuilder(form:Form?=null)=action {
        fetchSchools()
        if(form!=null) {
            val full:Form=repo.decode(repo.call("forms/${form.formId}"))
            update{it.copy(builderId=full.formId,builder=FormInput(full.title,full.description,full.deadline,full.allSchools,full.schoolIds,full.questions))}
        }else {
            val key="builder|${auth.uid}|${_state.value.me.membership?.clusterId}";val d=drafts.get(key)
            update{it.copy(builderId=d?.formId?.takeIf{it!="new"},builder=if(d!=null)repo.gson.fromJson(d.payload,FormInput::class.java)else FormInput())}
        }
        navigation.emit("builder")
    }
    fun builder(value:FormInput){update{it.copy(builder=value)};viewModelScope.launch{saveBuilderLocal()}}
    private suspend fun saveBuilderLocal(){val s=_state.value;val uid=auth.uid?:return;val cluster=s.me.membership?.clusterId?:return;drafts.save(DraftEntity("builder|$uid|$cluster",uid,"",s.builderId?:"new",1,repo.gson.toJson(s.builder),""))}
    fun saveBuilder(publish:Boolean)=action {
        val s=_state.value
        val form:Form=repo.decode(repo.call("forms"+(s.builderId?.let{"/$it"}?:""),if(s.builderId==null)"POST" else "PATCH",s.builder))
        update{it.copy(builderId=form.formId)}
        saveBuilderLocal()
        if(publish){repo.call("forms/${form.formId}/publish","POST");drafts.delete("builder|${auth.uid}|${s.me.membership?.clusterId}");navigation.emit("forms")}else update{it.copy(message="form_saved")}
    }
    fun preview(){val b=_state.value.builder;update{it.copy(selectedForm=Form(title=b.title,description=b.description,questions=b.questions,deadline=b.deadline),answers=emptyMap(),submission=null,invalid=emptySet())};navigation.tryEmit("preview")}
    private suspend fun fetchResponses(id:String,more:Boolean=false) {
        val c=if(more)_state.value.cursors["responses"] else null
        val page:Page<Assignment> =repo.decodePage(repo.call("forms/$id/responses?limit=100"+(c?.let{"&after=$it"}?:"")))
        val pageSubs=page.items.mapNotNull{item->item.answers?.let{ans->item.schoolId to Submission(item.schoolId,item.submittedByName?:"",item.submittedByRole?:"",item.submittedAt?:"",ans)}}.toMap()
        update{it.copy(assignments=(if(more)it.assignments else emptyList())+page.items,submissions=it.submissions+pageSubs,cursors=it.cursors+("responses" to page.nextCursor))}
    }
    private suspend fun ensureAllResponses(formId:String) {
        if(_state.value.assignments.isEmpty())fetchResponses(formId,false)
        while(_state.value.cursors["responses"]!=null)fetchResponses(formId,true)
    }
    fun loadResponses(more:Boolean=false)=action{_state.value.selectedForm?.let{fetchResponses(it.formId,more)}}
    fun watchResponses(formId:String){
        stopResponses()
        responseJobs+=viewModelScope.launch{repo.collection("forms/$formId/assignments",maxLimit=100).catch{update{it.copy(error="SERVICE_UNAVAILABLE")}}.collect{values->update{it.copy(assignments=values.map{v->repo.decode<Assignment>(v)})}}}
        responseJobs+=viewModelScope.launch{repo.collection("forms/$formId/submissions",maxLimit=100).catch{update{it.copy(error="SERVICE_UNAVAILABLE")}}.collect{values->val map=values.map{v->repo.decode<Submission>(v)}.associateBy{it.schoolId};update{it.copy(submissions=it.submissions+map)}}}
        responseJobs+=viewModelScope.launch{repo.document("forms/$formId").catch{update{it.copy(error="SERVICE_UNAVAILABLE")}}.collect{value->if(value!=null)update{it.copy(selectedForm=repo.decode(value))}}}
    }
    fun stopResponses(){responseJobs.forEach{it.cancel()};responseJobs.clear()}
    fun formAction(form:Form,command:String)=action {
        if(command=="duplicate") {val f:Form=repo.decode(repo.call("forms/${form.formId}/duplicate","POST"));update{it.copy(builderId=f.formId,builder=FormInput(f.title,f.description,null,f.allSchools,f.schoolIds,f.questions))};fetchSchools();navigation.emit("builder")}
        else {repo.call("forms/${form.formId}"+if(command=="delete")"/draft" else "/$command",if(command=="delete")"DELETE" else "POST");navigation.emit("forms")}
    }
    fun markRead(n:AppNotification)=action {repo.call("notifications/${n.notificationId}/read","PATCH");if(n.relatedFormId!=null){navigation.emit("open:${n.relatedFormId}:${n.relatedSchoolId?:""}")}else if(_state.value.isHead&&n.type=="MEMBERSHIP_REQUEST")navigation.emit("members")}
    fun loadNotifications(more:Boolean=false)=action {
        val cursor=if(more)_state.value.cursors["notifications"] else null
        val page:Page<AppNotification> =repo.decodePage(repo.call("notifications?limit=50"+(cursor?.let{"&after=$it"}?:"")))
        update{it.copy(notifications=(it.notifications+page.items).distinctBy{n->n.notificationId}.sortedByDescending{n->n.createdAt},cursors=it.cursors+("notifications" to page.nextCursor))}
    }
    fun markAllRead()=action{repo.call("notifications/read-all","POST")}
    fun exportExcel(uri:android.net.Uri,formId:String)=action {
        val lang=_state.value.language
        withContext(Dispatchers.IO){repo.api.export("api/v1/forms/$formId/export?format=xlsx&lang=$lang").use{body->context.contentResolver.openOutputStream(uri)?.use{out->body.byteStream().use{it.copyTo(out)}}?:throw ServiceException("SERVICE_UNAVAILABLE")}}
        update{it.copy(message="export_saved",exportedUri=uri.toString(),exportedMime="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")}
    }
    fun exportPdf(uri:android.net.Uri,formId:String)=action {
        ensureAllResponses(formId)
        val s=_state.value
        val form=s.selectedForm?:repo.decode<Form>(repo.call("forms/$formId"))
        val sheet=`in`.kendrasathi.app.presentation.forms.buildResponseSheet(form,s.assignments,s.submissions,s.language)
        withContext(Dispatchers.IO){context.contentResolver.openOutputStream(uri)?.use{out->`in`.kendrasathi.app.presentation.forms.ResponsePdfExporter.write(context,sheet,out)}?:throw ServiceException("SERVICE_UNAVAILABLE")}
        update{it.copy(message="export_saved",exportedUri=uri.toString(),exportedMime="application/pdf")}
    }
}
