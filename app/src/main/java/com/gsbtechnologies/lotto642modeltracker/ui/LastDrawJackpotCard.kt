package com.gsbtechnologies.lotto642modeltracker.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gsbtechnologies.lotto642modeltracker.SectionCard
import com.gsbtechnologies.lotto642modeltracker.data.DrawEntity
import com.gsbtechnologies.lotto642modeltracker.data.DrawPrize

@Composable
fun LastDrawJackpotCard(draw: DrawEntity?) {
    SectionCard("LAST DRAW JACKPOT") {
        Text("Jackpot amount",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Text(draw?.jackpotCentavos?.let(DrawPrize::formatCentavos) ?: "Not yet imported",fontSize=26.sp,fontWeight=FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Jackpot winner(s): ${draw?.jackpotWinners?.toString() ?: "Not yet imported"}",fontWeight=FontWeight.Medium)
        Text("Last draw date: ${draw?.drawDate ?: "—"}",fontSize=14.sp)
        if(draw!=null && (draw.jackpotCentavos==null || draw.jackpotWinners==null)) {
            Spacer(Modifier.height(6.dp))
            Text("Import the latest PCSO result to load jackpot details.",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
