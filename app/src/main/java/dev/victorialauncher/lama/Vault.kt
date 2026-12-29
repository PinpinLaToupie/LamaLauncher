// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.ui.common.AppIcon

/** The phone's own lock, asked for before the hidden apps are shown. No code of our own to forget. */
object Vault {
    fun unlock(context: Context, onFail: () -> Unit = {}, onOk: () -> Unit) {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        if (keyguard == null || !keyguard.isDeviceSecure) {
            Toast.makeText(context, "Mets un code sur le téléphone pour protéger ces applis", Toast.LENGTH_LONG).show()
            onOk()
            return
        }
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onOk()
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) = onFail()
        }
        val builder = BiometricPrompt.Builder(context)
            .setTitle("Applis masquées")
            .setSubtitle("Empreinte, visage ou code du téléphone")
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> @Suppress("DEPRECATION") builder.setDeviceCredentialAllowed(true)
            else -> {
                Toast.makeText(context, "Il faut Android 10 ou plus récent", Toast.LENGTH_LONG).show()
                onFail()
                return
            }
        }
        runCatching { builder.build().authenticate(CancellationSignal(), context.mainExecutor, callback) }
            .onFailure { onFail() }
    }
}

/** At the end of the list: the hidden apps, behind the phone's lock. */
@Composable
fun VaultRow(
    hidden: List<AppInfo>,
    displayName: (AppInfo) -> String,
    all: Map<String, AppInfo>,
    color: Color,
    onLaunch: (AppInfo) -> Unit,
    onHide: (AppInfo, Boolean) -> Unit,
) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { Vault.unlock(context) { open = true } }
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Lock, contentDescription = null, tint = color)
        Spacer(Modifier.width(16.dp))
        Text("Applis masquées", color = color, fontSize = 17.sp)
    }
    if (open) VaultSheet(hidden, displayName, all, onLaunch = { open = false; onLaunch(it) }, onHide = onHide) { open = false }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun VaultSheet(
    hidden: List<AppInfo>,
    displayName: (AppInfo) -> String,
    all: Map<String, AppInfo>,
    onLaunch: (AppInfo) -> Unit,
    onHide: (AppInfo, Boolean) -> Unit,
    onDismiss: () -> Unit,
) = PlainText {
    var picking by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<AppInfo?>(null) }
    val ink = MaterialTheme.colorScheme.onSurface
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Text(
            if (picking) "Masquer quelle appli ?" else "Applis masquées",
            fontSize = 26.sp, color = ink,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
        )
        if (picking) {
            AppPage(all.filterValues { it !in hidden }, displayName, null) { onHide(it, true); picking = false }
            return@ModalBottomSheet
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        ) {
            itemsIndexed(hidden, key = { _, app -> app.key }) { index, app ->
                Column(
                    Modifier
                        .popIn(index)
                        .combinedClickable(onClick = { onLaunch(app) }, onLongClick = { menuFor = app })
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AppIcon(app, 52)
                    Text(
                        displayName(app), color = ink, fontSize = 13.sp, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
                    )
                }
            }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Group({ LinkRow(Icons.Filled.Add, "Masquer une autre appli", "Elle disparaît de la liste et de la recherche") { picking = true } })
        }
    }
    menuFor?.let { app ->
        ActionSheet(expanded = true, onDismissRequest = { menuFor = null }, title = displayName(app), icon = { AppIcon(app, 44) }) {
            MenuRow(
                text = { Text("Ne plus la masquer") },
                leadingIcon = { Icon(Icons.Filled.Visibility, contentDescription = null) },
                onClick = { menuFor = null; onHide(app, false) },
            )
        }
    }
}
