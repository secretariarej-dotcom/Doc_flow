package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.formatCurrencyBrl
import com.example.data.model.AccessRequest
import com.example.data.model.ClientRecord
import com.example.data.model.CommercialProposal
import com.example.data.model.RegistrationForm
import com.example.data.model.TeamInvite
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CeruleanSoft
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeamScreen(
    invites: List<TeamInvite>,
    accessRequests: List<AccessRequest>,
    clients: List<ClientRecord>,
    proposals: List<CommercialProposal>,
    forms: List<RegistrationForm>,
    isMigrating: Boolean,
    onInviteBroker: (String, String, String, () -> Unit) -> Unit,
    onToggleInviteActive: (TeamInvite) -> Unit,
    onRemoveInvite: (TeamInvite) -> Unit,
    onApproveRequest: (AccessRequest) -> Unit,
    onRejectRequest: (AccessRequest) -> Unit,
    onMigrateLegacy: () -> Unit,
    modifier: Modifier = Modifier
) {
    var emailInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var roleInput by remember { mutableStateOf("BROKER") }
    var removeCandidate by remember { mutableStateOf<TeamInvite?>(null) }

    val pendingRequests = remember(accessRequests) {
        accessRequests.filter { it.status == "PENDING" }
    }

    val brokerStats = remember(proposals, forms, clients) {
        val keys = (proposals.map { it.createdByEmail.ifBlank { it.broker1 } } +
            forms.map { it.createdByEmail.ifBlank { it.brokerName } } +
            clients.map { it.createdByEmail })
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .distinct()
        keys.map { key ->
            val pList = proposals.filter { it.createdByEmail.ifBlank { it.broker1 }.trim().lowercase() == key }
            val fCount = forms.count { it.createdByEmail.ifBlank { it.brokerName }.trim().lowercase() == key }
            val cCount = clients.count { it.createdByEmail.trim().lowercase() == key }
            val displayLabel = pList.firstOrNull()?.createdByName?.ifBlank { null }
                ?: forms.firstOrNull { it.createdByEmail.trim().lowercase() == key }?.createdByName?.ifBlank { null }
                ?: key
            Triple(displayLabel, Triple(pList.size, fCount, cCount), pList.sumOf { it.totalValue })
        }.sortedByDescending { it.third }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = CeruleanSoft,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = NavyPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Column {
                    Text("Painel da Equipe", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Gestão de corretores, solicitações e produção R&J Imóveis",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // KPI row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TeamKpiCard("Corretores ativos", "${invites.count { it.active }}", Modifier.weight(1f))
                TeamKpiCard("Solicitações", "${pendingRequests.size}", Modifier.weight(1f))
                TeamKpiCard("Total propostas", "${proposals.size}", Modifier.weight(1f))
            }
        }

        // Pending Access Requests
        if (pendingRequests.isNotEmpty()) {
            item {
                Text(
                    "Solicitações pendentes (${pendingRequests.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(pendingRequests, key = { it.id.ifBlank { it.uid } }) { req ->
                Surface(
                    color = AmberContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column {
                            Text(
                                req.displayName.ifBlank { "Corretor(a)" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                req.email,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onApproveRequest(req) },
                                modifier = Modifier.weight(1f).testTag("approve_req_${req.uid}")
                            ) {
                                Icon(Icons.Outlined.Check, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Aprovar")
                            }
                            OutlinedButton(
                                onClick = { onRejectRequest(req) },
                                modifier = Modifier.weight(1f).testTag("reject_req_${req.uid}")
                            ) {
                                Icon(Icons.Outlined.Close, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Recusar")
                            }
                        }
                    }
                }
            }
        }

        // Add Broker Invite Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Liberar acesso para corretor(a)", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Nome completo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("invite_name_input")
                    )
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("E-mail Google do corretor") },
                        placeholder = { Text("corretor@gmail.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("invite_email_input")
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = roleInput == "BROKER",
                            onClick = { roleInput = "BROKER" },
                            label = { Text("Corretor(a)") }
                        )
                        FilterChip(
                            selected = roleInput == "ADMIN",
                            onClick = { roleInput = "ADMIN" },
                            label = { Text("Secretaria / Admin") }
                        )
                    }
                    Button(
                        onClick = {
                            onInviteBroker(emailInput, nameInput, roleInput) {
                                emailInput = ""
                                nameInput = ""
                                roleInput = "BROKER"
                            }
                        },
                        enabled = emailInput.contains("@"),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("invite_submit_btn")
                    ) {
                        Icon(Icons.Outlined.PersonAdd, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Adicionar à equipe")
                    }
                }
            }
        }

        // Broker Production Summary
        if (brokerStats.isNotEmpty()) {
            item {
                Text("Resumo de produção por corretor", style = MaterialTheme.typography.titleMedium)
            }
            items(brokerStats, key = { it.first + it.second.toString() }) { (brokerLabel, counts, totalVal) ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                brokerLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${counts.first} prop. • ${counts.second} fichas • ${counts.third} clientes",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            formatCurrencyBrl(totalVal),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMono,
                                color = EmeraldSuccess
                            )
                        )
                    }
                }
            }
        }

        // Invites List
        item {
            Text("Membros cadastrados (${invites.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (invites.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Nenhum corretor convidado ainda. Adicione o e-mail Google acima para liberar acesso.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(invites, key = { it.email.ifBlank { it.id } }) { invite ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    invite.displayName.ifBlank { invite.email },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                StatusPill(
                                    label = if (invite.active) "Ativo" else "Inativo",
                                    containerColor = if (invite.active) EmeraldContainer else CrimsonContainer,
                                    contentColor = if (invite.active) EmeraldSuccess else CrimsonError
                                )
                            }
                            Text(
                                invite.email,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = invite.active,
                            onCheckedChange = { onToggleInviteActive(invite) },
                            modifier = Modifier.testTag("toggle_invite_${invite.email}")
                        )
                        IconButton(onClick = { removeCandidate = invite }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Remover convite",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        // Legacy Migration Utility
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Importar registros anteriores", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Caso você tenha clientes, propostas ou fichas salvos antes do modo equipe, copie-os para o workspace compartilhado.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onMigrateLegacy,
                        enabled = !isMigrating,
                        modifier = Modifier.fillMaxWidth().testTag("migrate_legacy_btn")
                    ) {
                        if (isMigrating) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.CloudUpload, null, Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(if (isMigrating) "Migrando..." else "Migrar meus dados antigos")
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }

    removeCandidate?.let { target ->
        ConfirmDeleteDialog(
            title = "Remover membro?",
            message = "Deseja remover o acesso de ${target.email}?",
            onConfirm = {
                onRemoveInvite(target)
                removeCandidate = null
            },
            onDismiss = { removeCandidate = null }
        )
    }
}

@Composable
private fun TeamKpiCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold),
                color = NavyPrimary
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
