package com.hamed.delivery2

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import com.hamed.delivery2.map.MapScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DeliveryApp() }
    }
}

@androidx.compose.runtime.Composable
private fun DeliveryApp() {
    var arabic by rememberSaveable { mutableStateOf(true) }\n    var mapStatus by rememberSaveable { mutableStateOf("اضغط مطولاً على الخريطة لاختيار وجهة") }
    val background = Color(0xFF07111F)
    val accent = Color(0xFF43D9D0)
    MaterialTheme(colorScheme = darkColorScheme(primary = accent, background = background, surface = Color(0xFF101F31))) {
        Surface(Modifier.fillMaxSize(), color = background) {
            Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("HAMED", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                        Text("AI DELIVERY 2", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Button(onClick = { arabic = !arabic }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF17283B))) {
                        Text(if (arabic) "EN" else "عربي")
                    }
                }
                Text(if (arabic) "خريطة الرياض المباشرة" else "Live Riyadh map", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF101F31), RoundedCornerShape(20.dp))) {
                    MapScreen(Modifier.fillMaxSize()) { mapStatus = it }
                }
                Text(
                    if (arabic) "الخريطة من OpenStreetMap. موقعك يظهر بعد منح إذن الموقع وتوفر إشارة GPS؛ مركز الرياض هو موضع ابتدائي للخريطة فقط." else "Map data from OpenStreetMap. Your position appears after location permission and a GPS fix; Riyadh is only the initial map viewport.",
                    color = Color(0xFF9FB2C8), fontSize = 11.sp, lineHeight = 16.sp
                )
            }
        }
    }
}
