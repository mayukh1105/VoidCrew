package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.CosmeticItem
import com.example.model.CosmeticsCatalog
import com.example.model.UserProfile
import com.example.ui.components.AstronautAvatar
import com.example.ui.theme.CyanPlasma
import com.example.ui.theme.ImpostorCrimson
import com.example.ui.theme.NebulaViolet
import com.example.ui.theme.ReactorAmber
import com.example.ui.theme.VoidCard
import com.example.ui.theme.VoidCardElevated
import com.example.ui.theme.VoidDeepSpace
import com.example.ui.theme.VoidOutline

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizeScreen(
    profile: UserProfile,
    isBusy: Boolean,
    onSave: (String, String, String, String, String, String, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var username by remember(profile.username) { mutableStateOf(profile.username) }
    var colorId by remember(profile.colorId) { mutableStateOf(profile.colorId) }
    var hatId by remember(profile.hatId) { mutableStateOf(profile.hatId) }
    var skinId by remember(profile.skinId) { mutableStateOf(profile.skinId) }
    var petId by remember(profile.petId) { mutableStateOf(profile.petId) }
    var accessoryId by remember(profile.accessoryId) { mutableStateOf(profile.accessoryId) }
    var nameplateId by remember(profile.nameplateId) { mutableStateOf(profile.nameplateId) }

    val tabs = listOf("Color", "Hat", "Skin", "Pet", "Accessory", "Nameplate")
    var selectedTab by remember { mutableIntStateOf(0) }

    val nameplateBrush = when (nameplateId) {
        "nebula" -> Brush.horizontalGradient(listOf(Color(0xFF31105E), Color(0xFF0E3A5D)))
        "reactor" -> Brush.horizontalGradient(listOf(Color(0xFF421807), Color(0xFF7C2D12)))
        "crimson" -> Brush.horizontalGradient(listOf(Color(0xFF5A0B1B), Color(0xFF1F1635)))
        "emerald" -> Brush.horizontalGradient(listOf(Color(0xFF064E3B), Color(0xFF0F2942)))
        "gold_nova" -> Brush.horizontalGradient(listOf(Color(0xFF713F12), Color(0xFF3B1D5E)))
        else -> Brush.horizontalGradient(listOf(VoidCard, VoidCardElevated))
    }

    Scaffold(
        containerColor = VoidDeepSpace,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Customize Astronaut", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = VoidDeepSpace,
                    titleContentColor = Color.White,
                    navigationIconContentColor = CyanPlasma
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live Character + Nameplate Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(nameplateBrush)
                    .border(1.dp, VoidOutline, RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    AstronautAvatar(
                        colorId = colorId,
                        hatId = hatId,
                        skinId = skinId,
                        petId = petId,
                        accessoryId = accessoryId,
                        moving = true,
                        size = 86.dp
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it.take(24) },
                            label = { Text("Callsign") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("callsign_input")
                        )
                        Text(
                            text = "Level ${profile.level} • ${CosmeticsCatalog.colorById(colorId).label} Suit",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanPlasma
                        )
                    }
                }
            }

            // Category Tabs
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(tabs) { idx, label ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(label) }
                    )
                }
            }

            // Options Grid
            Box(modifier = Modifier.weight(1f)) {
                when (selectedTab) {
                    0 -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 104.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 8.dp)
                        ) {
                            items(CosmeticsCatalog.colors) { option ->
                                val selected = colorId == option.id
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) CyanPlasma else VoidOutline,
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clickable { colorId = option.id },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = VoidCard)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(option.primary)
                                                .border(2.dp, option.shadow, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (selected) {
                                                Icon(Icons.Filled.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(20.dp))
                                            }
                                        }
                                        Text(option.label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val (catalog, currentSelection, onSelect) = when (selectedTab) {
                            1 -> Triple(CosmeticsCatalog.hats, hatId) { id: String -> hatId = id }
                            2 -> Triple(CosmeticsCatalog.skins, skinId) { id: String -> skinId = id }
                            3 -> Triple(CosmeticsCatalog.pets, petId) { id: String -> petId = id }
                            4 -> Triple(CosmeticsCatalog.accessories, accessoryId) { id: String -> accessoryId = id }
                            else -> Triple(CosmeticsCatalog.nameplates, nameplateId) { id: String -> nameplateId = id }
                        }
                        CosmeticOptionGrid(
                            items = catalog,
                            playerLevel = profile.level.toInt(),
                            selectedId = currentSelection,
                            onSelect = onSelect
                        )
                    }
                }
            }

            Button(
                onClick = {
                    onSave(username, colorId, hatId, skinId, petId, accessoryId, nameplateId)
                },
                enabled = !isBusy && username.trim().length >= 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .height(52.dp)
                    .testTag("save_cosmetics_button"),
                colors = ButtonDefaults.buttonColors(containerColor = CyanPlasma, contentColor = VoidDeepSpace)
            ) {
                Text("Save Loadout", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun CosmeticOptionGrid(
    items: List<CosmeticItem>,
    playerLevel: Int,
    selectedId: String,
    onSelect: (String) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 148.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        items(items) { item ->
            val unlocked = playerLevel >= item.unlockLevel
            val selected = selectedId == item.id
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = when {
                            selected -> CyanPlasma
                            unlocked -> VoidOutline
                            else -> ImpostorCrimson.copy(alpha = 0.25f)
                        },
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable(enabled = unlocked) { onSelect(item.id) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = if (unlocked) VoidCard else VoidCard.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (unlocked) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (unlocked) "Unlocked" else "Unlocks at LVL ${item.unlockLevel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (unlocked) CyanPlasma else ReactorAmber
                        )
                    }
                    Spacer(modifier = Modifier.size(8.dp))
                    when {
                        selected -> Icon(Icons.Filled.Check, contentDescription = "Equipped", tint = CyanPlasma)
                        !unlocked -> Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = ReactorAmber)
                    }
                }
            }
        }
    }
}
