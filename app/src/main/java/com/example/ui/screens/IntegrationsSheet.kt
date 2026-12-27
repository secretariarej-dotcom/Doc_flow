package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.formatTimestampPtBr
import com.example.data.model.ExternalDbConfig
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.CeruleanSoft
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyPrimary
import com.example.viewmodel.SyncFeedback

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntegrationsSheet(
    integrations: List<ExternalDbConfig>,
    syncFeedback: SyncFeedback,
    getLocalApiKey: (String) -> String,
    onSaveConfig: (ExternalDbConfig, String) -> Unit,
    onDeleteConfig: (String) -> Unit,
    onTestConnection: (ExternalDbConfig, String) -> Unit,
    onPushAll: (ExternalDbConfig) -> Unit,
    onPullClients: (ExternalDbConfig) -> Unit,
    onBuildExportJson: () -> String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editing by remember(integrations) {
        mutableStateOf(integrations.firstOrNull() ?: ExternalDbConfig())
    }
    var name by remember(editing) { mutableStateOf(editing.name) }
    var providerType by remember(editing) { mutableStateOf(editing.providerType) }
    var baseUrl by remember(editing) { mutableStateOf(editing.baseUrl) }
    var authHeader by remember(editing) { mutableStateOf(editing.authHeaderName.ifBlank { "Authorization" }) }
    var apiKey by remember(editing) { mutableStateOf(if (editing.id.isNotBlank()) getLocalApiKey(editing.id) else "") }
    var clientsEp by remember(editing) { mutableStateOf(editing.clientsEndpoint.ifBlank { "/clients" }) }
    var proposalsEp by remember(editing) { mutableStateOf(editing.proposalsEndpoint.ifBlank { "/proposals" }) }
    var formsEp by remember(editing) { mutableStateOf(editing.formsEndpoint.ifBlank { "/registration_forms" }) }
    var autoSync by remember(editing) { mutableStateOf(editing.autoSyncEnabled) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Integração com Banco Externo", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Conecte outro aplicativo via API REST, Supabase, Firebase REST ou Webhook. As chaves de API ficam armazenadas apenas neste dispositivo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Sync Status Feedback Banner
            if (syncFeedback.isBusy || syncFeedback.message.isNotBlank()) {
                Surface(
                    color = when {
                        syncFeedback.isBusy -> CeruleanSoft
                        syncFeedback.isError -> CrimsonContainer
                        else -> EmeraldContainer
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (syncFeedback.isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        }
                        Text(
                            syncFeedback.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                syncFeedback.isBusy -> NavyPrimary
                                syncFeedback.isError -> CrimsonError
                                else -> EmeraldSuccess
                            }
                        )
                    }
                }
            }

            // Saved integrations switcher
            if (integrations.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(integrations, key = { it.id }) { cfg ->
                        FilterChip(
                            selected = editing.id == cfg.id,
                            onClick = { editing = cfg },
                            label = { Text(cfg.name) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = editing.id.isBlank(),
                            onClick = { editing = ExternalDbConfig(name = "Nova Conexão") },
                            label = { Text("+ Nova") }
                        )
                    }
                }
            }

            // Quick Actions for existing connection
            if (editing.id.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(editing.providerType, CeruleanSoft, NavyPrimary)
                            Text(
                                editing.lastSyncAt?.let { "Últ. sync: ${formatTimestampPtBr(it)}" } ?: "Sem sync ainda",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    onTestConnection(
                                        editing.copy(
                                            name = name.trim(),
                                            providerType = providerType,
                                            baseUrl = baseUrl.trim(),
                                            authHeaderName = authHeader.trim(),
                                            clientsEndpoint = clientsEp.trim(),
                                            proposalsEndpoint = proposalsEp.trim(),
                                            formsEndpoint = formsEp.trim()
                                        ),
                                        apiKey
                                    )
                                },
                                enabled = !syncFeedback.isBusy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.NetworkCheck, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Testar", maxLines = 1)
                            }
                            Button(
                                onClick = { onPushAll(editing) },
                                enabled = !syncFeedback.isBusy,
                                modifier = Modifier.weight(1f).testTag("push_external_db_button")
                            ) {
                                Icon(Icons.Outlined.CloudUpload, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Enviar", maxLines = 1)
                            }
                            Button(
                                onClick = { onPullClients(editing) },
                                enabled = !syncFeedback.isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                modifier = Modifier.weight(1f).testTag("pull_external_db_button")
                            ) {
                                Icon(Icons.Outlined.CloudDownload, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Importar", maxLines = 1)
                            }
                        }
                    }
                }
            }

            SectionHeader("Configuração do Conector")
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nome da integração *") },
                placeholder = { Text("Ex: ERP Matriz / App Vendas") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val providers = listOf(
                    "REST_API" to "REST API",
                    "SUPABASE" to "Supabase",
                    "FIREBASE_REST" to "Firebase REST",
                    "WEBHOOK" to "Webhook"
                )
                items(providers) { (key, label) ->
                    FilterChip(
                        selected = providerType == key,
                        onClick = { providerType = key },
                        label = { Text(label) }
                    )
                }
            }

            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = { Text("URL Base (https://...) *") },
                placeholder = { Text("https://api.seusistema.com.br/v1") },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("integration_url_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = authHeader,
                    onValueChange = { authHeader = it },
                    label = { Text("Header Auth") },
                    singleLine = true,
                    modifier = Modifier.weight(0.9f)
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Token / API Key (local)") },
                    leadingIcon = { Icon(Icons.Outlined.Lock, null, Modifier.size(18.dp)) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.weight(1.3f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = clientsEp,
                    onValueChange = { clientsEp = it },
                    label = { Text("Clientes") },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = proposalsEp,
                    onValueChange = { proposalsEp = it },
                    label = { Text("Propostas") },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = formsEp,
                    onValueChange = { formsEp = it },
                    label = { Text("Fichas") },
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sincronização automática preferida", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Sinaliza que este conector é o destino principal de sincronização.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = autoSync, onCheckedChange = { autoSync = it })
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (editing.id.isNotBlank()) {
                    IconButton(onClick = { onDeleteConfig(editing.id) }) {
                        Icon(Icons.Outlined.DeleteOutline, "Remover integração", tint = MaterialTheme.colorScheme.error)
                    }
                }
                Button(
                    onClick = {
                        onSaveConfig(
                            editing.copy(
                                name = name.trim().ifBlank { "Banco Externo" },
                                providerType = providerType,
                                baseUrl = baseUrl.trim(),
                                authHeaderName = authHeader.trim().ifBlank { "Authorization" },
                                clientsEndpoint = clientsEp.trim().ifBlank { "/clients" },
                                proposalsEndpoint = proposalsEp.trim().ifBlank { "/proposals" },
                                formsEndpoint = formsEp.trim().ifBlank { "/registration_forms" },
                                autoSyncEnabled = autoSync
                            ),
                            apiKey
                        )
                    },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("save_integration_button")
                ) {
                    Icon(Icons.Outlined.Save, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Salvar conector")
                }
            }

            HorizontalDivider()

            // Direct JSON Export fallback for any ERP / app
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Exportar pacote JSON", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Compartilhe todos os clientes, propostas e fichas para importar em qualquer outro aplicativo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = {
                        val json = onBuildExportJson()
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_SUBJECT, "Exportação DocFlow JSON")
                            putExtra(Intent.EXTRA_TEXT, json)
                        }
                        context.startActivity(Intent.createChooser(intent, "Exportar JSON DocFlow"))
                    }) {
                        Icon(Icons.Outlined.Share, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("JSON")
                    }
                }
            }
        }
    }
}
