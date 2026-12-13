package `in`.kendrasathi.app.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import `in`.kendrasathi.app.R

val Charcoal=Color(0xFF302D2C)
val Orange=Color(0xFFEF784A)
val Peach=Color(0xFFFFE2CB)
val Cream=Color(0xFFFCFAF7)
val Muted=Color(0xFF89837F)
val Line=Color(0xFFEDE8E3)
val Success=Color(0xFF4C8067)
private val font=FontFamily(Font(R.font.noto_devanagari))
private fun style(size:Int,weight:FontWeight=FontWeight.Normal)=TextStyle(fontFamily=font,fontSize=size.sp,lineHeight=(size*1.48).sp,fontWeight=weight)
@Composable fun KendraTheme(content:@Composable ()->Unit) {
    MaterialTheme(colorScheme=lightColorScheme(primary=Charcoal,onPrimary=Color.White,secondary=Orange,onSecondary=Color.White,background=Cream,onBackground=Charcoal,surface=Color.White,onSurface=Charcoal,surfaceVariant=Color(0xFFF4F0EC),onSurfaceVariant=Muted,outline=Line,error=Color(0xFFB44035)),
        typography=Typography(displaySmall=style(32,FontWeight.SemiBold),headlineLarge=style(28,FontWeight.SemiBold),headlineMedium=style(24,FontWeight.SemiBold),headlineSmall=style(21,FontWeight.SemiBold),titleLarge=style(19,FontWeight.SemiBold),titleMedium=style(16,FontWeight.SemiBold),titleSmall=style(14,FontWeight.Medium),bodyLarge=style(16),bodyMedium=style(14),bodySmall=style(12),labelLarge=style(14,FontWeight.Medium),labelMedium=style(12,FontWeight.Medium),labelSmall=style(11)),content=content)
}
