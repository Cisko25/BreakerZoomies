package com.breakerzoomies.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.breakerzoomies.game.arena.ArenaActivity
import com.breakerzoomies.shared.model.Faction
import com.breakerzoomies.shared.model.HeroDef
import com.breakerzoomies.shared.model.HeroRegistry

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF0E0F14),
                    surface = Color(0xFF171923),
                    primary = Color(0xFF22C55E),
                    secondary = Color(0xFFA855F7)
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    LobbyScreen(
                        onLaunchArena = { faction, hero ->
                            startActivity(ArenaActivity.createIntent(this, faction, hero.id))
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LobbyScreen(
    onLaunchArena: (Faction, HeroDef) -> Unit
) {
    var selectedFaction by remember { mutableStateOf(Faction.CATS) }
    val factionHeroes = remember(selectedFaction) { HeroRegistry.byFaction(selectedFaction) }
    var selectedHero by remember(selectedFaction) { mutableStateOf(factionHeroes.first()) }

    val accent = if (selectedFaction == Faction.CATS) Color(0xFFA855F7) else Color(0xFFF59E0B)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Text(
            text = "BREAKER ZOOMIES",
            fontSize = 26.sp,
            fontWeight = FontWeight.Black,
            color = Color.White,
            letterSpacing = 1.5.sp
        )
        Text(
            text = "M2 Offline 3v3 vs Bots  •  The Owner, Noise & Treat Time",
            fontSize = 13.sp,
            color = Color(0xFF94A3B8)
        )

        Spacer(Modifier.height(14.dp))

        // Faction switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FactionTab(
                label = "TEAM CATS",
                subtitle = "Climb Furniture",
                selected = selectedFaction == Faction.CATS,
                accent = Color(0xFFA855F7),
                modifier = Modifier.weight(1f),
                onClick = { selectedFaction = Faction.CATS }
            )
            FactionTab(
                label = "TEAM DOGS",
                subtitle = "Pack & Sniff",
                selected = selectedFaction == Faction.DOGS,
                accent = Color(0xFFF59E0B),
                modifier = Modifier.weight(1f),
                onClick = { selectedFaction = Faction.DOGS }
            )
        }

        Spacer(Modifier.height(12.dp))

        // Hero list
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(factionHeroes, key = { it.id }) { hero ->
                val isSelected = hero.id == selectedHero.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) Color(0xFF232736) else Color(0xFF161922))
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) accent else Color(0xFF272B3B),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { selectedHero = hero }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF000000 or hero.primaryColorHex.toLong()))
                            .border(2.dp, Color(0xFF000000 or hero.accentColorHex.toLong()), CircleShape)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${hero.name} — ${hero.breed}",
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 15.sp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = hero.role.label.uppercase(),
                                color = accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = hero.tagline,
                            color = Color(0xFF94A3B8),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = { onLaunchArena(selectedFaction, selectedHero) },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accent)
        ) {
            Text(
                text = "PLAY 3v3 VS BOTS AS ${selectedHero.name.uppercase()}",
                fontWeight = FontWeight.Black,
                fontSize = 15.sp,
                color = Color.White
            )
        }
    }
}

@Composable
private fun FactionTab(
    label: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accent.copy(alpha = 0.22f) else Color(0xFF161922))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accent else Color(0xFF272B3B),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, fontWeight = FontWeight.Black, color = if (selected) Color.White else Color(0xFF94A3B8), fontSize = 14.sp)
        Text(subtitle, color = if (selected) accent else Color(0xFF64748B), fontSize = 11.sp)
    }
}
