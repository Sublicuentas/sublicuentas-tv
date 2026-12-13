package com.sublicuentas.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Hace clickeable un elemento y le pone borde rojo cuando tiene foco (control remoto de TV). */
@Composable
fun Modifier.subliClick(shape: Shape = RoundedCornerShape(14.dp), onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    return this
        .clip(shape)
        .border(if (focused) BorderStroke(3.dp, Color.White) else BorderStroke(0.dp, Color.Transparent), shape)
        .clickable(interactionSource = src, indication = null, onClick = onClick)
}

@Composable
fun SectionTitle(text: String, count: Int? = null, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.Bottom) {
        Text(text, color = Subli.Text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        if (count != null && count > 0) {
            Spacer(Modifier.width(8.dp))
            Text("$count", color = Subli.Muted, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun Pill(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .subliClick(RoundedCornerShape(50)) { onClick() }
            .background(if (selected) Subli.Red else Subli.Card, RoundedCornerShape(50))
            .border(1.dp, if (selected) Subli.Red else Subli.Line, RoundedCornerShape(50))
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text(text, color = Subli.Text, fontSize = 14.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun RatingBadge(rating: Double, modifier: Modifier = Modifier) {
    if (rating <= 0.0) return
    Box(modifier.background(Color(0xCC000000), RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 3.dp)) {
        Text("★ ${"%.1f".format(rating)}", color = Subli.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

/** Póster vertical con título abajo. */
@Composable
fun PosterCard(title: String, image: String, rating: Double, width: Dp = 120.dp, progress: Float = 0f, onClick: () -> Unit) {
    Column(if (width == Dp.Unspecified) Modifier.fillMaxWidth() else Modifier.width(width)) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).subliClick(RoundedCornerShape(12.dp), onClick)) {
            RemoteImage(image, Modifier.fillMaxSize(), targetWidth = 300)
            RatingBadge(rating, Modifier.padding(6.dp))
            if (progress > 0f) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color(0x88FFFFFF)))
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp).background(Subli.Red))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(title, color = Subli.Text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Tarjeta del Top 10: número grande a la izquierda y póster encima. */
@Composable
fun RankCard(rank: Int, title: String, image: String, onClick: () -> Unit) {
    Column(Modifier.width(205.dp)) {
        Box(Modifier.fillMaxWidth().height(196.dp)) {
            Text(
                "$rank",
                color = Color(0xFFD8D8D8),
                fontSize = 150.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.BottomStart).offset(x = (-6).dp, y = 34.dp)
            )
            Box(
                Modifier.align(Alignment.TopEnd).width(130.dp).height(196.dp)
                    .subliClick(RoundedCornerShape(12.dp), onClick)
            ) { RemoteImage(image, Modifier.fillMaxSize(), targetWidth = 300) }
        }
        Spacer(Modifier.height(6.dp))
        Text(title, color = Subli.Muted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 75.dp))
    }
}

/** Círculo de perfil con emoji. */
@Composable
fun AvatarCircle(emoji: String, color: Long, size: Dp, selected: Boolean = false, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(CircleShape).background(Color(color))
            .border(if (selected) 4.dp else 0.dp, if (selected) Color.White else Color.Transparent, CircleShape),
        contentAlignment = Alignment.Center
    ) { Text(emoji, fontSize = (size.value * 0.45f).sp) }
}

@Composable
fun subliFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Subli.Red,
    unfocusedBorderColor = Subli.Line,
    focusedLabelColor = Subli.Red,
    unfocusedLabelColor = Subli.Muted,
    cursorColor = Subli.Red,
    focusedTextColor = Subli.Text,
    unfocusedTextColor = Subli.Text
)

/** Pide un PIN de 4 dígitos. onOk recibe el PIN escrito. */
@Composable
fun PinDialog(title: String, subtitle: String = "", error: String = "", onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Subli.Surface,
        title = { Text(title, color = Subli.Text, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (subtitle.isNotEmpty()) Text(subtitle, color = Subli.Muted, fontSize = 14.sp)
                OutlinedTextField(
                    value = pin,
                    onValueChange = { v -> pin = v.filter { it.isDigit() }.take(4) },
                    label = { Text("PIN de 4 números") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = subliFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (error.isNotEmpty()) Text(error, color = Subli.Red, fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton(onClick = { if (pin.length == 4) onOk(pin) }) { Text("Aceptar", color = Subli.Red, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Subli.Muted) } }
    )
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Subli.Muted, fontSize = 15.sp)
    }
}
