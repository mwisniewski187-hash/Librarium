package pl.librarium

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Account secrets remain in memory, not in preferences or the work queue. */
@Composable
fun ZLibraryAccountPanel(
    connected: Boolean, busy: Boolean,
    onDiagnostics: () -> Unit,
    onLogin: (String, String) -> Unit,
    onTokenSession: (String, String) -> Unit,
    onDisconnect: () -> Unit
) {
    var showLogin by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var userId by remember { mutableStateOf("") }
    var userKey by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            if (connected) "Sesja Z-Library aktywna (do zamknięcia aplikacji)"
            else "Wyszukiwanie anonimowe lub autoryzacja własnym kontem",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            OutlinedButton(onClick = onDiagnostics, enabled = !busy) { Text("Test API", fontSize = 11.sp) }
            if (connected) {
                OutlinedButton(onClick = onDisconnect, enabled = !busy) {
                    Text("Rozłącz sesję", fontSize = 11.sp)
                }
            } else {
                OutlinedButton(onClick = { showLogin = !showLogin }, enabled = !busy) {
                    Text(if (showLogin) "Ukryj logowanie" else "Zaloguj / tokeny", fontSize = 11.sp)
                }
            }
        }
        if (showLogin && !connected) {
            Text("Logowanie przez nieoficjalne EAPI może być odrzucane nawet przy poprawnych danych. " +
                "Możesz użyć własnych tokenów remix_userid i remix_userkey. Nie przechowujemy ich na dysku.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(email, onValueChange = { email = it.take(255) },
                label = { Text("E-mail konta") }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(password, onValueChange = { password = it },
                visualTransformation = PasswordVisualTransformation(),
                label = { Text("Hasło") }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            Button(onClick = {
                onLogin(email, password)
                password = ""
            }, enabled = !busy && email.contains("@") && password.isNotBlank()) {
                Text("Połącz przez EAPI")
            }
            HorizontalDivider()
            OutlinedTextField(userId, onValueChange = { userId = it.take(32) },
                label = { Text("remix_userid") }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(userKey, onValueChange = { userKey = it },
                label = { Text("remix_userkey") }, visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedButton(onClick = {
                onTokenSession(userId, userKey)
                userKey = ""
            }, enabled = !busy && userId.isNotBlank() && userKey.isNotBlank()) {
                Text("Użyj własnych tokenów sesji")
            }
        }
    }
}

@Composable
fun AnnaMemberPanel(
    busy: Boolean,
    onDownload: (String, String, String) -> Unit
) {
    var md5 by remember { mutableStateOf("") }
    var memberKey by remember { mutableStateOf("") }
    var ext by remember { mutableStateOf("epub") }
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("API członkowskie obsługuje wyłącznie pobieranie po identyfikatorze MD5. " +
            "Wyszukiwanie książek odbywa się w przeglądarce. Nie obchodzimy zabezpieczeń strony.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = md5, onValueChange = { md5 = it.trim().take(32) },
            label = { Text("MD5 pliku (32 znaki)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = memberKey, onValueChange = { memberKey = it },
            label = { Text("Klucz członkowski API") },
            visualTransformation = PasswordVisualTransformation(), singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("epub", "pdf").forEach { format ->
                FilterChip(selected = ext == format, onClick = { ext = format },
                    label = { Text(format.uppercase()) })
            }
        }
        Text("Klucz nie jest zapisywany. Pobieraj wyłącznie pliki, do których masz prawa.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = {
            onDownload(md5, memberKey, ext)
            memberKey = ""
        }, enabled = !busy && md5.matches(Regex("(?i)[a-f0-9]{32}")) && memberKey.isNotBlank()) {
            Icon(Icons.Rounded.Download, null, Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
            Text("Pobierz przez API członkowskie")
        }
    }
}
