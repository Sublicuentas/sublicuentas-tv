package com.sublicuentas.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sublicuentas.tv.data.AppState

/** Cuentas IPTV guardadas + ingreso manual (usuario, contraseña y servidor opcional). */
@Composable
fun AccountScreen(state: AppState, canGoBack: Boolean, onBack: () -> Unit, onReady: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var server by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }

    Box(Modifier.fillMaxSize().background(Subli.Bg), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(Modifier.fillMaxWidth()) {
                if (canGoBack) Text("← Volver", color = Subli.Muted, fontSize = 15.sp,
                    modifier = Modifier.align(Alignment.CenterStart).subliClick { onBack() }.padding(8.dp))
            }
            BrandHeader(Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(6.dp))

            if (state.accounts.isNotEmpty()) {
                Text("Cuentas guardadas", color = Subli.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                state.accounts.forEach { a ->
                    val active = state.account?.id == a.id
                    Row(
                        Modifier.fillMaxWidth().background(Subli.Card, RoundedCornerShape(14.dp))
                            .border(1.dp, if (active) Subli.Red else Subli.Line, RoundedCornerShape(14.dp))
                            .subliClick(RoundedCornerShape(14.dp)) { state.selectAccount(a); onReady() }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text((if (active) "● " else "") + a.name, color = Subli.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text("Usuario: ${a.username}" + if (a.server.isNotBlank()) " · ${a.server}" else "", color = Subli.Muted, fontSize = 13.sp)
                        }
                        Text("Borrar", color = Subli.Muted, fontSize = 13.sp,
                            modifier = Modifier.subliClick { state.deleteAccount(a) }.padding(8.dp))
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            Text("Ingresar cuenta", color = Subli.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            OutlinedTextField(name, { name = it.take(30) }, label = { Text("Nombre de la cuenta (opcional)") }, singleLine = true,
                colors = subliFieldColors(), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(user, { user = it }, label = { Text("Usuario") }, singleLine = true,
                colors = subliFieldColors(), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(pass, { pass = it }, label = { Text("Contraseña") }, singleLine = true,
                visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = { Text(if (showPass) "🙈" else "👁️", modifier = Modifier.subliClick { showPass = !showPass }.padding(8.dp)) },
                colors = subliFieldColors(), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(server, { server = it }, label = { Text("Servidor (opcional) · ej. http://servidor.com:8080") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                colors = subliFieldColors(), modifier = Modifier.fillMaxWidth())
            Text("Si dejás el servidor vacío, la app busca sola el servidor de tu cuenta.", color = Subli.Muted, fontSize = 13.sp)
            if (msg.isNotEmpty()) Text(msg, color = Subli.Red, fontSize = 14.sp)

            Box(
                Modifier.fillMaxWidth().height(54.dp).subliClick(RoundedCornerShape(14.dp)) {
                    if (user.isBlank() || pass.isBlank()) { msg = "Escribí usuario y contraseña" }
                    else { state.addAccount(name, user, pass, server); onReady() }
                }.background(Subli.Red, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) { Text("Conectar y guardar", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(24.dp))
        }
    }
}
