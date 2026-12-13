package `in`.kendrasathi.app.presentation.auth

import android.app.Activity
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.kendrasathi.app.R
import `in`.kendrasathi.app.core.designsystem.*
import `in`.kendrasathi.app.presentation.AppViewModel
import `in`.kendrasathi.app.presentation.UiState
import `in`.kendrasathi.app.presentation.components.*

@Composable fun SplashScreen() {
    val transition=rememberInfiniteTransition(label="splash")
    val scale by transition.animateFloat(.94f,1.04f,infiniteRepeatable(tween(1300),RepeatMode.Reverse),label="logo")
    Box(Modifier.fillMaxSize()) {GradientArtwork(Modifier.fillMaxSize());Column(Modifier.align(Alignment.Center).padding(28.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)){Box(Modifier.graphicsLayer{scaleX=scale;scaleY=scale}){Logo(100.dp)};Text(t(R.string.app_name),style=MaterialTheme.typography.displaySmall,color=Color.White);Text(t(R.string.tagline),style=MaterialTheme.typography.bodyMedium,color=Color.White)} }
}
@Composable fun LoginScreen(state:UiState,vm:AppViewModel,activity:Activity) {
    var setup by remember{mutableStateOf(false)}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(22.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Logo(38.dp);Spacer(Modifier.width(10.dp));Text(t(R.string.app_name),style=MaterialTheme.typography.titleMedium);Spacer(Modifier.weight(1f));TextButton({vm.language(if(state.language=="mr")"en"else"mr")}){Text(if(state.language=="mr")"English"else"मराठी",style=MaterialTheme.typography.labelMedium)}}
        Box(Modifier.fillMaxWidth().heightIn(min=400.dp).clip(RoundedCornerShape(36.dp))) {
            GradientArtwork(Modifier.matchParentSize())
            Column(Modifier.padding(28.dp).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(20.dp)) {
                Row{Surface(color=Color.White.copy(.22f),shape=CircleShape){Text("MAHARASHTRA • महाराष्ट्र",Modifier.padding(horizontal=12.dp,vertical=7.dp),color=Color.White,style=MaterialTheme.typography.labelSmall)}}
                Spacer(Modifier.height(30.dp));Logo(82.dp)
                Text(t(R.string.welcome),style=MaterialTheme.typography.headlineLarge,color=Color.White)
                Text(t(R.string.welcome_sub),style=MaterialTheme.typography.titleLarge,color=Color.White)
                Spacer(Modifier.height(10.dp));Surface(shape=RoundedCornerShape(20.dp),color=Color.White.copy(.83f)) {Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Outlined.Hub,null,tint=Orange);Spacer(Modifier.width(12.dp));Text(t(R.string.tagline),style=MaterialTheme.typography.bodySmall)}}
            }
        }
        Text(t(R.string.role_sub),style=MaterialTheme.typography.bodyMedium,color=Muted)
        Surface(shape=CircleShape,border=BorderStroke(1.dp,Line),color=Color.White,shadowElevation=2.dp) {
            Row(Modifier.fillMaxWidth().heightIn(min=56.dp).clickable(enabled=!state.busy){if(vm.auth.configured)vm.signIn(activity)else setup=true}.padding(16.dp),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
                GoogleMark();Spacer(Modifier.width(12.dp));Text(t(R.string.google_sign_in),style=MaterialTheme.typography.labelLarge)
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){Icon(Icons.Outlined.Lock,null,Modifier.size(14.dp),tint=Muted);Spacer(Modifier.width(6.dp));Text(t(R.string.sign_in_note),style=MaterialTheme.typography.bodySmall,color=Muted)}
        if(!vm.auth.configured)TextButton({setup=true},Modifier.align(Alignment.CenterHorizontally)){Text(t(R.string.configuration),style=MaterialTheme.typography.bodySmall,color=Muted)}
        Spacer(Modifier.height(12.dp))
    }
    if(setup)AlertDialog(onDismissRequest={setup=false},icon={Icon(Icons.Outlined.Settings,null)},title={Text(t(R.string.setup_required))},text={Text(t(R.string.setup_details))},confirmButton={TextButton({setup=false}){Text(t(R.string.close))}})
}
@Composable private fun GoogleMark() {
    Canvas(Modifier.size(20.dp)) {
        val stroke=androidx.compose.ui.graphics.drawscope.Stroke(width=size.width*.17f)
        drawArc(Color(0xFF4285F4),-42f,92f,false,style=stroke)
        drawArc(Color(0xFF34A853),50f,82f,false,style=stroke)
        drawArc(Color(0xFFFBBC05),132f,96f,false,style=stroke)
        drawArc(Color(0xFFEA4335),228f,82f,false,style=stroke)
        drawLine(Color(0xFF4285F4),androidx.compose.ui.geometry.Offset(size.width*.55f,size.height*.5f),androidx.compose.ui.geometry.Offset(size.width,size.height*.5f),strokeWidth=size.width*.17f)
    }
}
@Composable fun MembershipStatusScreen(state:UiState,vm:AppViewModel,activity:Activity) {
    Column(Modifier.fillMaxSize().padding(28.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
        IconTile(if(state.stage=="pending")Icons.Outlined.HourglassTop else Icons.Outlined.Lock,Orange,84.dp);Spacer(Modifier.height(28.dp));Text(t(if(state.stage=="pending")R.string.request_pending else R.string.suspended),style=MaterialTheme.typography.headlineSmall);Spacer(Modifier.height(14.dp));if(state.stage=="pending")Text(t(R.string.request_pending_sub),color=Muted);Spacer(Modifier.height(28.dp));PrimaryButton(t(R.string.refresh),{vm.reconnect()},enabled=!state.busy);Spacer(Modifier.height(12.dp));TextButton({vm.signOut(activity)}){Text(t(R.string.sign_out))}
    }
}
