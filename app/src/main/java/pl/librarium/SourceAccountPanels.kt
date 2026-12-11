package pl.librarium

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Account secrets remain in memory, not in preferences or the work queue. */
@Composable
fun ZLibraryAccountPanel(
    connected: Boolean,
    busy: Boolean,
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

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PixelIcon16(
                kind = if (connected) PixelIconKind.SHIELD else PixelIconKind.LOCK,
                tint = if (connected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                secondaryTint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (connected) "Sesja Z-Library aktywna (do zamknięcia aplikacji)"
                else "Wyszukiwanie anonimowe lub autoryzacja własnym kontem",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PixelRpgButton(
                text = "Test API",
                onClick = onDiagnostics,
                icon = PixelIconKind.SPARK,
                primary = false,
                enabled = !busy
            )
            if (connected) {
                PixelRpgButton(
                    text = "Rozłącz sesję",
                    onClick = onDisconnect,
                    icon = PixelIconKind.CLOSE,
                    primary = false,
                    enabled = !busy
                )
            } else {
                PixelRpgButton(
                    text = if (showLogin) "Ukryj logowanie" else "Zaloguj / tokeny",
                    onClick = { showLogin = !showLogin },
                    icon = PixelIconKind.LOCK,
                    primary = false,
                    enabled = !busy
                )
            }
        }
        if (showLogin && !connected) {
            PixelPanelSurface(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                borderColor = MaterialTheme.colorScheme.outline
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Text(
                        text = "BRAMA DOSTĘPU EAPI / TOKENY SESJI",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Logowanie przez nieoficjalne EAPI może być odrzucane nawet przy poprawnych danych. " +
                            "Możesz użyć własnych tokenów remix_userid i remix_userkey. Nie przechowujemy ich na dysku.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PixelRpgTextField(
                        value = email,
                        onValueChange = { email = it.take(255) },
                        label = "E-mail konta",
                        modifier = Modifier.fillMaxWidth()
                    )
                    PixelRpgTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = "Hasło",
                        isPassword = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    PixelRpgButton(
                        text = "Połącz przez EAPI",
                        onClick = {
                            onLogin(email, password)
                            password = ""
                        },
                        icon = PixelIconKind.SCROLL,
                        primary = true,
                        enabled = !busy && email.contains("@") && password.isNotBlank()
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PixelRpgTextField(
                        value = userId,
                        onValueChange = { userId = it.take(32) },
                        label = "remix_userid",
                        modifier = Modifier.fillMaxWidth()
                    )
                    PixelRpgTextField(
                        value = userKey,
                        onValueChange = { userKey = it },
                        label = "remix_userkey",
                        isPassword = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    PixelRpgButton(
                        text = "Użyj własnych tokenów sesji",
                        onClick = {
                            onTokenSession(userId, userKey)
                            userKey = ""
                        },
                        icon = PixelIconKind.SHIELD,
                        primary = false,
                        enabled = !busy && userId.isNotBlank() && userKey.isNotBlank()
                    )
                }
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

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(
            text = "API członkowskie obsługuje wyłącznie pobieranie po identyfikatorze MD5. " +
                "Wyszukiwanie książek odbywa się w przeglądarce. Nie obchodzimy zabezpieczeń strony.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        PixelRpgTextField(
            value = md5,
            onValueChange = { md5 = it.trim().take(32) },
            label = "MD5 pliku (32 znaki)",
            modifier = Modifier.fillMaxWidth()
        )
        PixelRpgTextField(
            value = memberKey,
            onValueChange = { memberKey = it },
            label = "Klucz członkowski API",
            isPassword = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("epub", "pdf").forEach { format ->
                PixelRpgChip(
                    label = format.uppercase(),
                    selected = ext == format,
                    onClick = { ext = format },
                    leadingIcon = PixelIconKind.BOOK
                )
            }
        }
        Text(
            text = "Klucz nie jest zapisywany. Pobieraj wyłącznie pliki, do których masz prawa.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        PixelRpgButton(
            text = "Pobierz przez API członkowskie",
            onClick = {
                onDownload(md5, memberKey, ext)
                memberKey = ""
            },
            icon = PixelIconKind.DOWNLOADS,
            primary = true,
            enabled = !busy && md5.matches(Regex("(?i)[a-f0-9]{32}")) && memberKey.isNotBlank()
        )
    }
}
