package com.cuytv.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

@Composable
internal fun DnsSettings() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(CuyNetwork.mode(context)) }
    var open by remember { mutableStateOf(false) }
    var result by remember(mode) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text("Red", style = MaterialTheme.typography.titleMedium)
        CuyButton("DNS seguro · " + mode.title, { open = true }, primary = false, enabled = !busy)
        DropdownMenu(open, { open = false }) {
            DnsMode.entries.forEach { option ->
                DropdownMenuItem(text = { Text(option.title) }, onClick = {
                    CuyNetwork.select(context, option)
                    mode = option
                    open = false
                })
            }
        }
        Text(when(mode) {
            DnsMode.AUTO -> "Para dominios públicos usa Cloudflare por HTTPS y prueba Google si falla. Los nombres locales se consultan en el dispositivo."
            DnsMode.SYSTEM -> "Usa la configuración de red de Android."
            else -> "Envía las consultas de Cuy TV por HTTPS a " + mode.title + "."
        }, color = Muted)
        CuyButton(if (busy) "Comprobando…" else "Probar DNS", {
            busy = true
            scope.launch {
                try {
                    val count = withContext(Dispatchers.IO) { CuyNetwork.client(context).dns.lookup("api.github.com").size }
                    result = "Consulta correcta · api.github.com · $count direcciones"
                } catch (_: java.io.IOException) { result = "No se pudo resolver api.github.com. Revisa la red o cambia de proveedor." }
                finally { busy = false }
            }
        }, primary = false, enabled = !busy)
        if (result.isNotBlank()) Text(result)
    }
}

