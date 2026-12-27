package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.formatCurrencyBrl
import com.example.data.model.ClientRecord
import com.example.data.model.CommercialProposal
import com.example.data.model.ExternalDbConfig
import com.example.data.model.RegistrationForm
import com.example.data.model.SubmissionPackage
import com.example.ui.components.FormStatusPill
import com.example.ui.components.ProposalStatusPill
import com.example.ui.components.SourcePill
import com.example.ui.theme.CeruleanAccent
import com.example.ui.theme.CeruleanSoft
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkyGlow
import com.example.ui.theme.VioletBadge
import com.example.ui.theme.VioletContainer

@Composable
fun DashboardScreen(
    userName: String,
    clients: List<ClientRecord>,
    proposals: List<CommercialProposal>,
    forms: List<RegistrationForm>,
    submissions: List<SubmissionPackage> = emptyList(),
    ocrCount: Int,
    integrations: List<ExternalDbConfig>,
    onOpenOcr: () -> Unit,
    onOpenClients: () -> Unit,
    onNewClient: () -> Unit,
    onOpenProposals: () -> Unit,
    onNewProposal: () -> Unit,
    onOpenForms: () -> Unit,
    onNewForm: () -> Unit,
    onOpenIntegrations: () -> Unit,
    onOpenSendSheet: () -> Unit = {},
    onOpenSalesSecretary: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val totalApproved = proposals
        .filter { it.status == "APROVADA" }
        .sumOf { it.totalValue }
    val totalPipeline = proposals
        .filter { it.status == "ENVIADA" || it.status == "RASCUNHO" }
        .sumOf { it.totalValue }
    val pendingForms = forms.count { it.status == "PENDENTE" || it.status == "EM_ANALISE" }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_ocr_banner_1798305302449)
    } else null

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 820.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Olá, ${userName.substringBefore(" ").ifBlank { "gestor" }}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Central de OCR, cadastros comerciais e integração externa.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Hero OCR Scanner Call-to-Action Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(NavyPrimary)
                        .clickable(onClick = onOpenOcr)
                        .testTag("dashboard_ocr_banner")
                ) {
                    AsyncImage(
                        model = R.drawable.img_ocr_banner_1798305302449,
                        contentDescription = "Scanner OCR de documentos",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isWide) 190.dp else 178.dp)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        NavyPrimary.copy(alpha = 0.94f),
                                        NavyPrimary.copy(alpha = 0.62f),
                                        NavyPrimary.copy(alpha = 0.35f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(20.dp)
                            .fillMaxWidth(if (isWide) 0.68f else 0.92f)
                    ) {
                        Surface(
                            color = SkyGlow.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "LEITURA OCR INTELIGENTE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = SkyGlow,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Digitalize RG, CNH, CPF ou CNPJ",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Preencha automaticamente clientes, fichas cadastrais e propostas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onOpenOcr,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CeruleanAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Outlined.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Escanear documento")
                        }
                    }
                }
            }

            // KPI Metrics Grid (2x2 on Compact, 4x1 on Wide)
            item {
                val kpis = listOf(
                    KpiData("Clientes", clients.size.toString(), "Cadastrados", Icons.Outlined.People, CeruleanSoft, NavyPrimary, onOpenClients),
                    KpiData("Propostas", proposals.size.toString(), formatCurrencyBrl(totalPipeline), Icons.Outlined.Description, VioletContainer, VioletBadge, onOpenProposals),
                    KpiData("Fichas", forms.size.toString(), "$pendingForms em andamento", Icons.Outlined.Assignment, EmeraldContainer, EmeraldSuccess, onOpenForms),
                    KpiData("Leituras OCR", ocrCount.toString(), formatCurrencyBrl(totalApproved) + " aprov.", Icons.Outlined.TrendingUp, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, onOpenOcr)
                )
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        kpis.forEach { kpi -> KpiCard(kpi, Modifier.weight(1f)) }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            KpiCard(kpis[0], Modifier.weight(1f))
                            KpiCard(kpis[1], Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            KpiCard(kpis[2], Modifier.weight(1f))
                            KpiCard(kpis[3], Modifier.weight(1f))
                        }
                    }
                }
            }

            // Secretaria de Vendas Module Card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenSalesSecretary)
                        .testTag("dashboard_sales_secretary_card")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.WorkOutline,
                                    contentDescription = "Secretaria de Vendas",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Secretaria de Vendas",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Cadastro • Proposta • Comissão • Contratos • WeboPay • Assinaturas",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = "Abrir Secretaria de Vendas",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Quick Actions
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Ações rápidas", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(12.dp))
                        if (isWide) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                QuickActionButton("Novo cliente", Icons.Outlined.Add, onNewClient, Modifier.weight(1f))
                                QuickActionButton("Nova proposta", Icons.Outlined.Description, onNewProposal, Modifier.weight(1f))
                                QuickActionButton("Nova ficha", Icons.Outlined.Assignment, onNewForm, Modifier.weight(1f))
                                QuickActionButton("Integrar DB", Icons.Outlined.CloudSync, onOpenIntegrations, Modifier.weight(1f))
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    QuickActionButton("Novo cliente", Icons.Outlined.Add, onNewClient, Modifier.weight(1f))
                                    QuickActionButton("Nova proposta", Icons.Outlined.Description, onNewProposal, Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    QuickActionButton("Nova ficha", Icons.Outlined.Assignment, onNewForm, Modifier.weight(1f))
                                    QuickActionButton("Integrar DB", Icons.Outlined.CloudSync, onOpenIntegrations, Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Direct Send to WebApp Card
            item {
                val pendingSent = submissions.count { it.status == "ENVIADO" || it.status == "EM_ANALISE" }
                Surface(
                    color = CeruleanSoft.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, CeruleanAccent.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenSendSheet)
                        .testTag("dashboard_send_webapp_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = NavyPrimary,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Enviar documentos para o WebApp",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary
                                )
                                Text(
                                    text = if (submissions.isEmpty()) {
                                        "Nenhum envio salvo ainda. Toque em Enviar para transmitir Proposta, Ficha e anexos."
                                    } else {
                                        "${submissions.size} envio(s) salvo(s) na nuvem • $pendingSent em análise"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                            Button(
                                onClick = onOpenSendSheet,
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.height(48.dp).testTag("dashboard_send_webapp_btn")
                            ) {
                                Text("Enviar")
                            }
                        }
                        if (submissions.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                submissions.take(3).forEach { sub ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = sub.clientName.ifBlank { sub.title.ifBlank { "Dossiê enviado" } },
                                                    style = MaterialTheme.typography.labelLarge,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${sub.attachmentCount} arquivo(s) • ${sub.status}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Surface(
                                                color = if (sub.status == "APROVADO") EmeraldContainer else CeruleanSoft,
                                                shape = RoundedCornerShape(999.dp)
                                            ) {
                                                Text(
                                                    text = when (sub.status) {
                                                        "ENVIADO" -> "Enviado"
                                                        "EM_ANALISE" -> "Em análise"
                                                        "APROVADO" -> "Aprovado"
                                                        "AJUSTES" -> "Ajustes"
                                                        else -> sub.status
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (sub.status == "APROVADO") EmeraldSuccess else NavyPrimary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // External DB Integration Status Banner
            item {
                val active = integrations.firstOrNull()
                Surface(
                    color = if (active != null) EmeraldContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.dp,
                        if (active != null) EmeraldSuccess.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenIntegrations)
                        .testTag("dashboard_integration_card")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            color = if (active != null) EmeraldSuccess else MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudSync,
                                    contentDescription = null,
                                    tint = if (active != null) Color.White else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = active?.name ?: "Integração com banco externo",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = active?.let {
                                    "${it.providerType} • ${it.lastSyncStatus.ifBlank { it.baseUrl }}"
                                } ?: "Conecte API REST, Supabase, Firebase ou Webhook para importar e sincronizar registros.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = "Abrir integrações",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Recent Records
            if (clients.isNotEmpty() || proposals.isNotEmpty() || forms.isNotEmpty()) {
                item {
                    Text(
                        text = "Atividade recente",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                items(clients.take(2), key = { "dash_c_${it.id}" }) { client ->
                    RecentRowCard(
                        title = client.name,
                        subtitle = client.documentNumber.ifBlank { client.email.ifBlank { client.personType } },
                        leadingIcon = Icons.Outlined.People,
                        onClick = onOpenClients,
                        trailing = { SourcePill(client.source) }
                    )
                }

                items(proposals.take(2), key = { "dash_p_${it.id}" }) { proposal ->
                    RecentRowCard(
                        title = proposal.title,
                        subtitle = "${proposal.clientName} • ${formatCurrencyBrl(proposal.totalValue)}",
                        leadingIcon = Icons.Outlined.Description,
                        onClick = onOpenProposals,
                        trailing = { ProposalStatusPill(proposal.status) }
                    )
                }

                items(forms.take(2), key = { "dash_f_${it.id}" }) { form ->
                    RecentRowCard(
                        title = form.fullNameOrCompany,
                        subtitle = "Ficha ${form.personType} • ${form.cpfOrCnpj.ifBlank { "Sem documento" }}",
                        leadingIcon = Icons.Outlined.Assignment,
                        onClick = onOpenForms,
                        trailing = { FormStatusPill(form.status) }
                    )
                }
            }
        }
    }
}

private data class KpiData(
    val title: String,
    val value: String,
    val caption: String,
    val icon: ImageVector,
    val badgeBg: Color,
    val badgeFg: Color,
    val onClick: () -> Unit
)

@Composable
private fun KpiCard(data: KpiData, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.clickable(onClick = data.onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = data.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = data.badgeBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = data.icon,
                            contentDescription = null,
                            tint = data.badgeFg,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = data.value,
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = data.caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        modifier = modifier
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun RecentRowCard(
    title: String,
    subtitle: String,
    leadingIcon: ImageVector,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(leadingIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            trailing()
        }
    }
}
