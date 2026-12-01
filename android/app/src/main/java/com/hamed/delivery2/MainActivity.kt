package com.hamed.delivery2

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DeliveryApp() }
    }
}

@androidx.compose.runtime.Composable
private fun DeliveryApp() {
    var arabic by rememberSaveable { mutableStateOf(true) }
    val background = Color(0xFF07111F)
    val panel = Color(0xFF101F31)
    val accent = Color(0xFF43D9D0)
    MaterialTheme(colorScheme = darkColorScheme(
        primary = accent,
        background = background,
        surface = panel,
        onPrimary = Color(0xFF06201F),
        onBackground = Color(0xFFF2F7FC),
        onSurface = Color(0xFFF2F7FC)
    )) {
        Surface(modifier = Modifier.fillMaxSize(), color = background) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("HAMED", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                        Text("AI DELIVERY 2", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Button(
                        onClick = { arabic = !arabic },
                        colors = ButtonDefaults.buttonColors(containerColor = panel)
                    ) { Text(if (arabic) "EN" else "عربي") }
                }

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        if (arabic) "مساحتك الذكية للعمل" else "Your intelligent driver workspace",
                        color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (arabic) "ملاحة أوضح. قرارات أذكى. قيادة أكثر هدوءًا." else "Clearer navigation. Smarter decisions. Calmer driving.",
                        color = Color(0xFF9FB2C8), fontSize = 14.sp
                    )
                }

                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f)
                        .background(panel, RoundedCornerShape(28.dp)).padding(22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("⌖", color = accent, fontSize = 52.sp)
                        Text(
                            if (arabic) "محرك الخريطة قيد البناء" else "Map engine is being built",
                            color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (arabic) "لن نعرض موقعًا وهميًا أو مسارًا غير محسوب. ستظهر الخريطة بعد ربط مصدرها ومحرك التوجيه واختبارهما." else "No simulated location or fabricated route. The map will appear after its provider and routing engine are integrated and tested.",
                            color = Color(0xFF9FB2C8), fontSize = 13.sp, lineHeight = 20.sp
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().background(panel, RoundedCornerShape(22.dp)).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(if (arabic) "حالة الأنظمة" else "System readiness", color = accent, fontWeight = FontWeight.Bold)
                    StatusLine(if (arabic) "قاعدة بيانات الرياض" else "Riyadh database", if (arabic) "تم التحقق من المصدر" else "Source verified")
                    StatusLine(if (arabic) "الموقع والملاحة" else "Location & navigation", if (arabic) "لم يتم تفعيلهما بعد" else "Not enabled yet")
                    StatusLine(if (arabic) "البحث عن التجمعات" else "Cluster discovery", if (arabic) "بانتظار ربط البيانات" else "Awaiting data integration")
                }

                Button(
                    onClick = { },
                    enabled = false,
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text(if (arabic) "ابدأ الوردية — قريبًا" else "Start shift — coming soon", fontSize = 15.sp)
                }
                Spacer(Modifier.height(2.dp))
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun StatusLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color(0xFFDCE7F2), fontSize = 13.sp)
        Text(value, color = Color(0xFF9FB2C8), fontSize = 12.sp)
    }
}
