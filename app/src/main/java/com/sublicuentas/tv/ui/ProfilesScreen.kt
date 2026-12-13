package com.sublicuentas.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sublicuentas.tv.R
import com.sublicuentas.tv.data.AppState
import com.sublicuentas.tv.data.Profile
import java.util.UUID

val AVATARS = listOf(
    "😎", "😊", "🤩", "🥳", "🤠", "😺", "🐶", "🦁", "🐼", "🦊", "🐵", "🐯",
    "👑", "🚀", "⚽", "🏀", "🎮", "🎬", "🍿", "🎧", "🦸", "🧸", "👶", "👤"
)
val PROFILE_COLORS = listOf(0xFFD90A14, 0xFF8E0A10, 0xFF3A3A3A, 0xFF6E6E6E, 0xFF1F4E8C, 0xFF2E7D32, 0xFF6A1B9A, 0xFFE65100)

@Composable
fun BrandHeader(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.logo_s), null, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)))
        Spacer(Modifier.width(12.dp))
        Text("Sublicuentas TV", color = Subli.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
    }
}

/** ¿Quién está viendo? — círculos, Agregar perfil y modo Editar. */
@Composable
fun ProfilesScreen(state: AppState, onPicked: () -> Unit, onEdit: (Profile?) -> Unit, onAccounts: () -> Unit) {
    var editing by remember { mutableStateOf(false) }
    var pinFor by remember { mutableStateOf<Profile?>(null) }
    var pinError by remember { mutableStateOf("") }

    Box(Modifier.fillMaxSize().background(Subli.Bg)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth()) {
                BrandHeader(Modifier.align(Alignment.Center))
                Text(
                    if (editing) "Listo" else "✏️ Editar",
                    color = if (editing) Subli.Red else Subli.Muted,
                    fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterEnd).subliClick(RoundedCornerShape(50)) { editing = !editing }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            Spacer(Modifier.height(44.dp))
            Text(if (editing) "Editar perfiles" else "¿Quién está viendo?", color = Subli.Text, fontSize = 34.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                if (editing) "Tocá un perfil para cambiar nombre, avatar o PIN" else "Cada perfil tiene sus propios favoritos e historial",
                color = Subli.Muted, fontSize = 16.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(40.dp))

            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val cols = when {
                    maxWidth > 900.dp -> 5
                    maxWidth > 600.dp -> 4
                    else -> 2
                }
                val circle = if (cols >= 4) 140.dp else 132.dp
                val tiles: List<Profile?> = state.profiles.toList() + (if (state.canAddProfile) listOf(null) else emptyList())
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(28.dp)) {
                    tiles.chunked(cols).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Top) {
                            row.forEach { p ->
                                Column(
                                    Modifier.width(circle + 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (p == null) {
                                        Box(
                                            Modifier.size(circle).subliClick(CircleShape) { onEdit(null) }
                                                .border(BorderStroke(2.dp, Subli.Line), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) { Text("+", color = Subli.Text, fontSize = 64.sp, fontWeight = FontWeight.Light) }
                                        Spacer(Modifier.height(14.dp))
                                        Text("Agregar perfil", color = Subli.Muted, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                                    } else {
                                        Box(Modifier.size(circle).subliClick(CircleShape) {
                                            when {
                                                editing -> onEdit(p)
                                                p.pin.isNotEmpty() -> { pinError = ""; pinFor = p }
                                                else -> { state.selectProfile(p); onPicked() }
                                            }
                                        }) {
                                            AvatarCircle(p.avatar, p.color, circle, selected = state.store.lastProfileId == p.id && !editing)
                                            if (editing) {
                                                Box(Modifier.size(circle).clip(CircleShape).background(Color(0x99000000)), contentAlignment = Alignment.Center) {
                                                    Text("✏️", fontSize = 40.sp)
                                                }
                                            } else if (p.pin.isNotEmpty()) {
                                                Box(
                                                    Modifier.align(Alignment.BottomEnd).size(38.dp).clip(CircleShape).background(Subli.Surface),
                                                    contentAlignment = Alignment.Center
                                                ) { Text("🔒", fontSize = 18.sp) }
                                            }
                                        }
                                        Spacer(Modifier.height(14.dp))
                                        Text(p.name, color = Subli.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (p.kids) Text("Niños", color = Subli.Muted, fontSize = 13.sp)
                                    }
                                }
                            }
                            repeat(cols - row.size) { Spacer(Modifier.width(circle + 20.dp)) }
                        }
                    }
                }
            }

            Spacer(Modifier.height(44.dp))
            Box(
                Modifier.subliClick(RoundedCornerShape(50)) { onAccounts() }
                    .background(Subli.Card, RoundedCornerShape(50))
                    .border(1.dp, Subli.Line, RoundedCornerShape(50))
                    .padding(horizontal = 22.dp, vertical = 12.dp)
            ) {
                Text("⚙️  Cuenta: ${state.account?.name ?: "agregar"}", color = Subli.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(30.dp))
        }
    }

    pinFor?.let { p ->
        PinDialog(
            title = "PIN de ${p.name}",
            subtitle = "Este perfil está protegido",
            error = pinError,
            onDismiss = { pinFor = null },
            onOk = { pin ->
                if (pin == p.pin) { pinFor = null; state.selectProfile(p); onPicked() }
                else pinError = "PIN incorrecto"
            }
        )
    }
}

/** Crear o editar un perfil: nombre, avatar, color, Niños y PIN. */
@Composable
fun ProfileEditScreen(state: AppState, original: Profile?, onDone: () -> Unit) {
    val base = original ?: Profile(UUID.randomUUID().toString(), "", AVATARS[state.profiles.size % AVATARS.size], PROFILE_COLORS[state.profiles.size % PROFILE_COLORS.size])
    var name by remember { mutableStateOf(base.name) }
    var avatar by remember { mutableStateOf(base.avatar) }
    var color by remember { mutableStateOf(base.color) }
    var kids by remember { mutableStateOf(base.kids) }
    var pin by remember { mutableStateOf(base.pin) }
    var askPin by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(Subli.Bg).statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.fillMaxWidth()) {
            Text("← Volver", color = Subli.Muted, fontSize = 15.sp, modifier = Modifier.align(Alignment.CenterStart).subliClick { onDone() }.padding(8.dp))
            Text(if (original == null) "Nuevo perfil" else "Editar perfil", color = Subli.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
        }
        Spacer(Modifier.height(24.dp))
        AvatarCircle(avatar, color, 120.dp)
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = name, onValueChange = { name = it.take(18) }, singleLine = true,
            label = { Text("Nombre del perfil") }, colors = subliFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(22.dp))
        Text("Avatar", color = Subli.Muted, fontSize = 14.sp, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        AVATARS.chunked(6).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { e ->
                    Box(
                        Modifier.size(50.dp).subliClick(CircleShape) { avatar = e }
                            .background(if (e == avatar) Subli.RedDark else Subli.Card, CircleShape),
                        contentAlignment = Alignment.Center
                    ) { Text(e, fontSize = 24.sp) }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text("Color", color = Subli.Muted, fontSize = 14.sp, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            PROFILE_COLORS.forEach { c ->
                Box(
                    Modifier.size(36.dp).subliClick(CircleShape) { color = c }.background(Color(c), CircleShape)
                        .border(if (c == color) 3.dp else 0.dp, if (c == color) Color.White else Color.Transparent, CircleShape)
                )
            }
        }

        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth().background(Subli.Card, RoundedCornerShape(14.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Perfil para niños", color = Subli.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("Solo muestra categorías infantiles", color = Subli.Muted, fontSize = 13.sp)
            }
            Switch(checked = kids, onCheckedChange = { kids = it },
                colors = SwitchDefaults.colors(checkedTrackColor = Subli.Red, checkedThumbColor = Color.White))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().background(Subli.Card, RoundedCornerShape(14.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("PIN de acceso", color = Subli.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(if (pin.isEmpty()) "Sin PIN: cualquiera puede entrar" else "Protegido con PIN 🔒", color = Subli.Muted, fontSize = 13.sp)
            }
            Text(
                if (pin.isEmpty()) "Poner PIN" else "Quitar", color = Subli.Red, fontWeight = FontWeight.Bold,
                modifier = Modifier.subliClick { if (pin.isEmpty()) askPin = true else pin = "" }.padding(8.dp)
            )
        }

        Spacer(Modifier.height(26.dp))
        Box(
            Modifier.fillMaxWidth().height(54.dp).subliClick(RoundedCornerShape(14.dp)) {
                state.saveProfile(base.copy(name = name.trim().ifBlank { "Perfil" }, avatar = avatar, color = color, kids = kids, pin = pin))
                onDone()
            }.background(Subli.Red, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) { Text("Guardar", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold) }

        if (original != null && state.profiles.size > 1) {
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier.fillMaxWidth().height(50.dp).subliClick(RoundedCornerShape(14.dp)) { confirmDelete = true }
                    .border(1.dp, Subli.Line, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) { Text("Eliminar perfil", color = Subli.Muted, fontSize = 15.sp) }
        }
        Spacer(Modifier.height(30.dp))
    }

    if (askPin) {
        PinDialog("Poner PIN", "Se pedirá al entrar a este perfil", onDismiss = { askPin = false }) { p -> pin = p; askPin = false }
    }
    if (confirmDelete && original != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Subli.Surface,
            title = { Text("¿Eliminar ${original.name}?", color = Subli.Text) },
            text = { Text("Se borran sus favoritos e historial en este equipo.", color = Subli.Muted) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { state.deleteProfile(original); confirmDelete = false; onDone() }) { Text("Eliminar", color = Subli.Red) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmDelete = false }) { Text("Cancelar", color = Subli.Muted) } }
        )
    }
}
