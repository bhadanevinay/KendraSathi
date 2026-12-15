package `in`.kendrasathi.app.presentation.components

import androidx.annotation.StringRes
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.*
import coil.compose.AsyncImage
import `in`.kendrasathi.app.R
import `in`.kendrasathi.app.core.designsystem.*
import `in`.kendrasathi.app.domain.model.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable fun t(@StringRes id:Int)=stringResource(id)
@Composable fun PrimaryButton(label:String,onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,icon:ImageVector?=null) {
    Button(onClick,modifier.heightIn(min=52.dp),enabled=enabled,shape=CircleShape,contentPadding=PaddingValues(horizontal=24.dp,vertical=13.dp),elevation=ButtonDefaults.buttonElevation(defaultElevation=3.dp),colors=ButtonDefaults.buttonColors(containerColor=Charcoal)) {
        if(icon!=null){Icon(icon,null,Modifier.size(18.dp));Spacer(Modifier.width(9.dp))};Text(label)
    }
}
@Composable fun SoftButton(label:String,onClick:()->Unit,modifier:Modifier=Modifier,icon:ImageVector?=null,enabled:Boolean=true) {
    OutlinedButton(onClick,modifier.heightIn(min=48.dp),enabled=enabled,shape=CircleShape,border=BorderStroke(1.dp,Line),colors=ButtonDefaults.outlinedButtonColors(containerColor=Color.White)) {if(icon!=null){Icon(icon,null,Modifier.size(17.dp));Spacer(Modifier.width(7.dp))};Text(label)}
}
@Composable fun PremiumCard(modifier:Modifier=Modifier,onClick:(()->Unit)?=null,content:@Composable ColumnScope.()->Unit) {
    Surface(modifier.then(if(onClick!=null)Modifier.clickable(onClick=onClick)else Modifier),shape=RoundedCornerShape(26.dp),color=Color.White,shadowElevation=3.dp,border=BorderStroke(1.dp,Color.White)) {Column(Modifier.padding(20.dp),content=content)}
}
@Composable fun Field(label:String,value:String,onChange:(String)->Unit,modifier:Modifier=Modifier,keyboard:KeyboardType=KeyboardType.Text,lines:Int=1,enabled:Boolean=true) {
    OutlinedTextField(value,onChange,modifier.fillMaxWidth(),label={Text(label)},singleLine=lines==1,minLines=lines,maxLines=if(lines==1)1 else 6,enabled=enabled,shape=RoundedCornerShape(17.dp),keyboardOptions=KeyboardOptions(keyboardType=keyboard),colors=OutlinedTextFieldDefaults.colors(unfocusedBorderColor=Line,focusedBorderColor=Orange,unfocusedContainerColor=Color.White,focusedContainerColor=Color.White))
}
@Composable fun PageTitle(title:String,subtitle:String?=null,back:(()->Unit)?=null,action:(@Composable ()->Unit)?=null) {
    Row(Modifier.fillMaxWidth().padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
        if(back!=null){IconButton(back,Modifier.size(48.dp).background(Color.White,CircleShape)){Icon(Icons.AutoMirrored.Outlined.ArrowBack,t(R.string.back))};Spacer(Modifier.width(12.dp))}
        Column(Modifier.weight(1f)){Text(title,style=MaterialTheme.typography.headlineMedium);if(subtitle!=null)Text(subtitle,style=MaterialTheme.typography.bodySmall,color=Muted)}
        action?.invoke()
    }
}
@Composable fun SectionTitle(title:String,action:String?=null,onAction:()->Unit={}) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);if(action!=null)TextButton(onAction){Text(action,color=Muted,style=MaterialTheme.typography.labelMedium)}}
}
@Composable fun Pill(text:String,color:Color=Orange) {Surface(shape=CircleShape,color=color.copy(alpha=.13f)){Text(text,Modifier.padding(horizontal=12.dp,vertical=5.dp),style=MaterialTheme.typography.labelSmall,color=color)}}
private fun resolvedPhotoUrl(url:String):String=if(url.contains("googleusercontent.com")&&url.contains("=s96-c"))url.replace("=s96-c","=s400-c") else url
@Composable fun Avatar(name:String,url:String="",size:Dp=44.dp) {
    val hdUrl=remember(url){resolvedPhotoUrl(url)}
    var failed by remember(hdUrl){mutableStateOf(false)}
    Box(Modifier.size(size).clip(CircleShape).background(Peach),contentAlignment=Alignment.Center){if(hdUrl.isNotBlank()&&!failed)AsyncImage(hdUrl,name,Modifier.fillMaxSize(),contentScale=ContentScale.Crop,onError={failed=true})else Text(name.take(1).ifBlank{"क"},style=MaterialTheme.typography.titleLarge,color=Charcoal)}
}
@Composable fun PassportPhoto(name:String,url:String="",width:Dp=92.dp,height:Dp=114.dp,onClick:(()->Unit)?=null) {
    val hdUrl=remember(url){resolvedPhotoUrl(url)}
    var failed by remember(hdUrl){mutableStateOf(false)}
    Surface(modifier=Modifier.size(width,height).let{if(onClick!=null)it.clickable(onClick=onClick)else it},shape=RoundedCornerShape(14.dp),color=Color.White,shadowElevation=8.dp,border=BorderStroke(3.dp,Color.White)) {
        Box(Modifier.fillMaxSize().padding(2.dp).clip(RoundedCornerShape(11.dp)).background(Peach),contentAlignment=Alignment.Center) {
            if(hdUrl.isNotBlank()&&!failed){
                AsyncImage(model=hdUrl,contentDescription=name,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop,onError={failed=true})
            } else {
                Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    Icon(Icons.Outlined.Person,name,Modifier.size(width*.44f),tint=Orange)
                    if(name.isNotBlank())Text(name.take(1),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,color=Charcoal)
                }
            }
        }
    }
}
@Composable fun IconTile(icon:ImageVector,color:Color=Orange,size:Dp=48.dp) {Box(Modifier.size(size).background(color.copy(alpha=.10f),RoundedCornerShape(16.dp)),contentAlignment=Alignment.Center){Icon(icon,null,Modifier.size(size*.47f),tint=color)}}
@Composable fun EmptyState(title:String,subtitle:String?=null,icon:ImageVector=Icons.Outlined.Inbox) {
    Column(Modifier.fillMaxWidth().padding(vertical=32.dp,horizontal=18.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)){
        IconTile(icon,Muted,64.dp);Text(title,style=MaterialTheme.typography.titleMedium);if(subtitle!=null)Text(subtitle,style=MaterialTheme.typography.bodyMedium,color=Muted)
    }
}
@Composable fun Confirmation(message:String,onDismiss:()->Unit,onConfirm:()->Unit) {
    AlertDialog(onDismissRequest=onDismiss,title={Text(t(R.string.app_name))},text={Text(message)},confirmButton={TextButton(onConfirm){Text(t(R.string.continue_action))}},dismissButton={TextButton(onDismiss){Text(t(R.string.cancel))}},containerColor=Color.White,shape=RoundedCornerShape(28.dp))
}
@Composable fun GradientArtwork(modifier:Modifier=Modifier) {
    Canvas(modifier){
        drawRect(Brush.linearGradient(listOf(Color(0xFFD9522C),Color(0xFFFF8B56),Color(0xFFFFDDBB),Color(0xFFF4E1D6)),start=Offset(size.width*.1f,0f),end=Offset(size.width,size.height)))
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFA461F).copy(.9f),Color.Transparent)),radius=size.width*.85f,center=Offset(size.width*.28f,size.height*.14f))
        val ribbon=Path().apply{moveTo(-size.width*.1f,size.height*.85f);cubicTo(size.width*.5f,size.height*.3f,-size.width*.05f,-size.height*.2f,size.width*.8f,-size.height*.1f);lineTo(size.width*.55f,-size.height*.1f);cubicTo(-size.width*.25f,size.height*.4f,size.width*.1f,size.height*.4f,-size.width*.1f,size.height*1.2f);close()}
        drawPath(ribbon,Brush.linearGradient(listOf(Color.White.copy(.6f),Color(0xFFFACDAA).copy(.06f))))
        val ribbon2=Path().apply{moveTo(size.width*.75f,-30f);cubicTo(size.width*.6f,size.height*.4f,size.width*1.25f,size.height*.4f,size.width*.7f,size.height*1.3f);lineTo(size.width*1.2f,size.height*1.3f);lineTo(size.width*1.2f,-30f);close()}
        drawPath(ribbon2,Brush.linearGradient(listOf(Color(0xFFB83A21).copy(.20f),Color.White.copy(.42f))))
    }
}
@Composable fun Logo(size:Dp=56.dp) {Box(Modifier.size(size).clip(RoundedCornerShape(size*.3f))){GradientArtwork(Modifier.fillMaxSize());Icon(painterResource(R.drawable.ic_logo),null,Modifier.fillMaxSize(),tint=Color.Unspecified)}}
@Composable fun roleName(role:Role)=t(when(role){Role.CLUSTER_HEAD->R.string.cluster_head;Role.TEACHER->R.string.teacher;Role.PRINCIPAL->R.string.principal})
@Composable fun questionTypeName(type:QuestionType)=t(when(type){QuestionType.SHORT_TEXT->R.string.short_text;QuestionType.LONG_TEXT->R.string.long_text;QuestionType.NUMBER->R.string.number;QuestionType.SINGLE_CHOICE->R.string.single_choice;QuestionType.MULTIPLE_CHOICE->R.string.multiple_choice;QuestionType.DROPDOWN->R.string.dropdown;QuestionType.DATE->R.string.date;QuestionType.TIME->R.string.time;QuestionType.BOOLEAN->R.string.boolean_type})
fun prettyDate(value:String?):String=runCatching{DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm",Locale.getDefault()).withZone(ZoneId.of("Asia/Kolkata")).format(Instant.parse(value))}.getOrDefault(value?.take(10)?:"—")
@Composable fun formStatus(form:Form):String=when{form.submittedAt!=null->t(R.string.submitted);form.status=="DRAFT"->t(R.string.draft);form.status=="CLOSED"||form.status=="COMPLETED"->t(R.string.closed);form.deadline!=null&&runCatching{Instant.parse(form.deadline).isBefore(Instant.now())}.getOrDefault(false)->t(R.string.expired);else->t(R.string.pending)}
@Composable fun FormCard(form:Form,head:Boolean,onOpen:()->Unit,onEdit:()->Unit={}) {
    PremiumCard(onClick=onOpen){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){IconTile(Icons.Outlined.Description,if(form.submittedAt!=null)Success else Orange);Spacer(Modifier.weight(1f));Pill(formStatus(form),if(form.submittedAt!=null)Success else if(form.status=="DRAFT")Muted else Orange)}
        Spacer(Modifier.height(18.dp));Text(form.title,style=MaterialTheme.typography.titleMedium);val description=form.description.ifBlank{form.shortDescription};if(description.isNotBlank()){Spacer(Modifier.height(4.dp));Text(description,style=MaterialTheme.typography.bodySmall,color=Muted)}
        Spacer(Modifier.height(18.dp));HorizontalDivider(color=Line);Spacer(Modifier.height(12.dp))
        Row(verticalAlignment=Alignment.CenterVertically){Icon(Icons.Outlined.Schedule,null,Modifier.size(15.dp),tint=Muted);Spacer(Modifier.width(6.dp));Text(form.deadline?.let{prettyDate(it).substringBefore(',')}?:t(R.string.no_deadline),Modifier.weight(1f),style=MaterialTheme.typography.bodySmall,color=Muted);IconButton(if(head&&form.status=="DRAFT")onEdit else onOpen,Modifier.size(40.dp).background(Cream,CircleShape)){Icon(Icons.AutoMirrored.Outlined.ArrowForward,t(R.string.open),Modifier.size(18.dp))}}
        if(head&&form.status!="DRAFT"){Spacer(Modifier.height(8.dp));LinearProgressIndicator(progress={if(form.assignedSchoolCount==0)0f else form.submittedSchoolCount.toFloat()/form.assignedSchoolCount},modifier=Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),color=Orange,trackColor=Line);Spacer(Modifier.height(5.dp));Text("${form.submittedSchoolCount} / ${form.assignedSchoolCount} ${t(R.string.response_count)}",style=MaterialTheme.typography.labelSmall,color=Muted)}
    }
}
@Composable fun SearchField(value:String,onChange:(String)->Unit) {OutlinedTextField(value,onChange,Modifier.fillMaxWidth(),placeholder={Text(t(R.string.search))},leadingIcon={Icon(Icons.Outlined.Search,null,tint=Muted)},singleLine=true,shape=CircleShape,colors=OutlinedTextFieldDefaults.colors(unfocusedBorderColor=Line,focusedBorderColor=Orange,unfocusedContainerColor=Color.White,focusedContainerColor=Color.White))}
@Composable fun <T> SearchSelector(label:String,value:String,options:List<T>,name:(T)->String,onSelect:(T)->Unit,enabled:Boolean=true) {
    var show by remember{mutableStateOf(false)};var search by remember{mutableStateOf("")}
    SoftButton(value.ifBlank{label},{show=true},Modifier.fillMaxWidth(),icon=Icons.Outlined.ExpandMore,enabled=enabled)
    if(show)AlertDialog(onDismissRequest={show=false},title={Text(label)},text={Column{SearchField(search,{search=it});Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState())){options.filter{name(it).contains(search,true)}.forEach{option->TextButton({onSelect(option);show=false;search=""},Modifier.fillMaxWidth()){Text(name(option),Modifier.fillMaxWidth())}}}}},confirmButton={TextButton({show=false}){Text(t(R.string.close))}})
}
