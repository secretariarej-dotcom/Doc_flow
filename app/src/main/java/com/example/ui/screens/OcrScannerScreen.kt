package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.core.formatTimestampPtBr
import com.example.data.model.OcrExtractionDraft
import com.example.data.model.OcrScanRecord
import com.example.data.remote.MAX_OCR_PAGES
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.CeruleanAccent
import com.example.ui.theme.CeruleanSoft
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.VioletBadge
import com.example.ui.theme.VioletContainer
import com.example.viewmodel.OcrProcessState
import com.example.viewmodel.QueuedOcrPage
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OcrScannerScreen(
    ocrState: OcrProcessState,
    previewBitmaps: List<android.graphics.Bitmap>,
    queuedPages: List<QueuedOcrPage>,
    history: List<OcrScanRecord>,
    onAddUris: (List<Uri>) -> Unit,
    onRemoveQueuedPage: (String) -> Unit,
    onProcessQueue: () -> Unit,
    onDraftChange: ((OcrExtractionDraft) -> OcrExtractionDraft) -> Unit,
    onReset: () -> Unit,
    onCreateClientFromOcr: (OcrExtractionDraft) -> Unit,
    onCreateFormFromOcr: (OcrExtractionDraft) -> Unit,
    onCreateProposalFromOcr: (OcrExtractionDraft) -> Unit,
    onApplyAsSpouseProposal: (OcrExtractionDraft) -> Unit = {},
    onApplyAsBuyer2Form: (OcrExtractionDraft) -> Unit = {},
    onDeleteHistory: (String) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = tempCameraUri
        if (success && uri != null) {
            onAddUris(listOf(uri))
        }
    }

    fun launchCamera() {
        try {
            val dir = File(context.cacheDir, "ocr_captures").apply { mkdirs() }
            val file = File(dir, "ocr_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            tempCameraUri = uri
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            onNotify("Não foi possível abrir a câmera: ${e.localizedMessage ?: "erro desconhecido"}")
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchCamera()
        else onNotify("Permissão de câmera negada. Você ainda pode selecionar imagens ou PDFs.")
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(MAX_OCR_PAGES)
    ) { uris ->
        if (uris.isNotEmpty()) onAddUris(uris)
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onAddUris(uris)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 780.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text("Leitura OCR de Documentos", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Capture ou envie RG, CNH, CPF, CNPJ, comprovantes ou contratos para preencher cadastros automaticamente.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Capture Controls Card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (previewBitmaps.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(previewBitmaps) { bmp ->
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Página processada no OCR",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(if (isWide) 180.dp else 150.dp)
                                            .height(if (isWide) 200.dp else 160.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        Icons.Outlined.DocumentScanner,
                                        contentDescription = null,
                                        tint = CeruleanAccent,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        "Envie até $MAX_OCR_PAGES fotos ou PDFs juntos",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        "RG, CNH, Comprovante, Holerite, FGTS e Certidões",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (queuedPages.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                queuedPages.forEach { page ->
                                    InputChip(
                                        selected = true,
                                        onClick = { onRemoveQueuedPage(page.id) },
                                        label = { Text(page.label) },
                                        leadingIcon = {
                                            Icon(
                                                if (page.isPdf) Icons.Outlined.PictureAsPdf else Icons.Outlined.PhotoLibrary,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                Icons.Outlined.Close,
                                                contentDescription = "Remover ${page.label}",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) launchCamera()
                                    else permissionLauncher.launch(Manifest.permission.CAMERA)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CeruleanAccent,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ocr_camera_button")
                            ) {
                                Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Foto", maxLines = 1)
                            }

                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ocr_gallery_button")
                            ) {
                                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Galeria", maxLines = 1)
                            }

                            OutlinedButton(
                                onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf", "image/*")) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ocr_pdf_button")
                            ) {
                                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("PDF", maxLines = 1)
                            }
                        }

                        if (queuedPages.isNotEmpty()) {
                            Button(
                                onClick = onProcessQueue,
                                enabled = ocrState !is OcrProcessState.Processing,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("ocr_extract_queue_btn")
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Extrair dados (${queuedPages.size} item(ns))")
                            }
                        }

                        if (previewBitmaps.isNotEmpty() || queuedPages.isNotEmpty() || ocrState !is OcrProcessState.Idle) {
                            OutlinedButton(
                                onClick = onReset,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Limpar e ler novos documentos")
                            }
                        }
                    }
                }
            }

            // Processing / Error / Result
            when (ocrState) {
                is OcrProcessState.Idle -> Unit
                is OcrProcessState.Processing -> {
                    item {
                        Surface(
                            color = CeruleanSoft.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                                Column {
                                    Text("Extraindo dados com OCR...", style = MaterialTheme.typography.titleSmall, color = NavyPrimary)
                                    Text(
                                        "Identificando nome, CPF/CNPJ, endereço, contatos e texto completo.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NavyPrimary.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }
                }
                is OcrProcessState.Error -> {
                    item {
                        ErrorBanner(message = ocrState.message)
                    }
                }
                is OcrProcessState.Success -> {
                    val draft = ocrState.draft
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Dados extraídos (editáveis)", style = MaterialTheme.typography.titleMedium)
                                        if (draft.confidenceNote.isNotBlank()) {
                                            Text(
                                                draft.confidenceNote,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(draft.documentType, VioletContainer, VioletBadge)
                                        StatusPill(draft.personType, EmeraldContainer, EmeraldSuccess)
                                    }
                                }

                                if (draft.detectedDocs.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            "Checklist detectado automaticamente (${draft.detectedDocs.size}/8):",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = EmeraldSuccess
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            draft.detectedDocs.forEach { doc ->
                                                StatusPill(doc, EmeraldContainer, EmeraldSuccess)
                                            }
                                        }
                                    }
                                }

                                // 1-tap Handoff Buttons
                                if (isWide) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onCreateClientFromOcr(draft) },
                                            modifier = Modifier.weight(1f).testTag("ocr_apply_client")
                                        ) {
                                            Icon(Icons.Outlined.PersonAdd, null, Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Cadastrar cliente")
                                        }
                                        Button(
                                            onClick = { onCreateFormFromOcr(draft) },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                            modifier = Modifier.weight(1f).testTag("ocr_apply_form")
                                        ) {
                                            Icon(Icons.Outlined.Assignment, null, Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Ficha cadastral")
                                        }
                                        OutlinedButton(
                                            onClick = { onCreateProposalFromOcr(draft) },
                                            modifier = Modifier.weight(1f).testTag("ocr_apply_proposal")
                                        ) {
                                            Icon(Icons.Outlined.Description, null, Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Proposta")
                                        }
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onCreateClientFromOcr(draft) },
                                            modifier = Modifier.fillMaxWidth().testTag("ocr_apply_client")
                                        ) {
                                            Icon(Icons.Outlined.PersonAdd, null, Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Preencher Cadastro de Cliente")
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onCreateFormFromOcr(draft) },
                                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                                modifier = Modifier.weight(1f).testTag("ocr_apply_form")
                                            ) {
                                                Icon(Icons.Outlined.Assignment, null, Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Ficha")
                                            }
                                            OutlinedButton(
                                                onClick = { onCreateProposalFromOcr(draft) },
                                                modifier = Modifier.weight(1f).testTag("ocr_apply_proposal")
                                            ) {
                                                Icon(Icons.Outlined.Description, null, Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Proposta")
                                            }
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { onApplyAsSpouseProposal(draft) },
                                        modifier = Modifier.weight(1f).testTag("ocr_apply_spouse_proposal")
                                    ) {
                                        Text("Titular 02 / Cônjuge", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { onApplyAsBuyer2Form(draft) },
                                        modifier = Modifier.weight(1f).testTag("ocr_apply_buyer2_form")
                                    ) {
                                        Text("2º Comprador (Ficha)", maxLines = 1)
                                    }
                                }

                                // Editable extracted fields
                                OutlinedTextField(
                                    value = draft.fullName,
                                    onValueChange = { v -> onDraftChange { it.copy(fullName = v) } },
                                    label = { Text("Nome completo / Razão Social") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = draft.documentNumber,
                                        onValueChange = { v -> onDraftChange { it.copy(documentNumber = v) } },
                                        label = { Text("CPF / CNPJ") },
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = draft.rgOrStateReg,
                                        onValueChange = { v -> onDraftChange { it.copy(rgOrStateReg = v) } },
                                        label = { Text("RG / IE") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = draft.email,
                                        onValueChange = { v -> onDraftChange { it.copy(email = v) } },
                                        label = { Text("E-mail") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = draft.phone,
                                        onValueChange = { v -> onDraftChange { it.copy(phone = v) } },
                                        label = { Text("Telefone") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                }
                                OutlinedTextField(
                                    value = draft.street,
                                    onValueChange = { v -> onDraftChange { it.copy(street = v) } },
                                    label = { Text("Logradouro") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = draft.city,
                                        onValueChange = { v -> onDraftChange { it.copy(city = v) } },
                                        label = { Text("Cidade") },
                                        modifier = Modifier.weight(1.3f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = draft.state,
                                        onValueChange = { v -> onDraftChange { it.copy(state = v) } },
                                        label = { Text("UF") },
                                        modifier = Modifier.weight(0.6f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = draft.zipCode,
                                        onValueChange = { v -> onDraftChange { it.copy(zipCode = v) } },
                                        label = { Text("CEP") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = draft.rgIssuer,
                                        onValueChange = { v -> onDraftChange { it.copy(rgIssuer = v) } },
                                        label = { Text("Órgão exp.") },
                                        modifier = Modifier.weight(0.9f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = draft.rgIssueDate,
                                        onValueChange = { v -> onDraftChange { it.copy(rgIssueDate = v) } },
                                        label = { Text("Emissão RG") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = draft.birthOrFoundingDate,
                                        onValueChange = { v -> onDraftChange { it.copy(birthOrFoundingDate = v) } },
                                        label = { Text("Nasc.") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                }
                                OutlinedTextField(
                                    value = draft.fatherName,
                                    onValueChange = { v -> onDraftChange { it.copy(fatherName = v) } },
                                    label = { Text("Filiação — Nome do pai") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = draft.motherName,
                                    onValueChange = { v -> onDraftChange { it.copy(motherName = v) } },
                                    label = { Text("Filiação — Nome da mãe") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = draft.birthplace,
                                        onValueChange = { v -> onDraftChange { it.copy(birthplace = v) } },
                                        label = { Text("Naturalidade") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = draft.monthlyIncomeOrRevenue,
                                        onValueChange = { v -> onDraftChange { it.copy(monthlyIncomeOrRevenue = v) } },
                                        label = { Text("Renda / Faturamento") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = draft.companyName,
                                        onValueChange = { v -> onDraftChange { it.copy(companyName = v) } },
                                        label = { Text("Empresa") },
                                        modifier = Modifier.weight(1.2f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = draft.jobTitle,
                                        onValueChange = { v -> onDraftChange { it.copy(jobTitle = v) } },
                                        label = { Text("Cargo") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                }

                                // Raw OCR text
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Texto bruto reconhecido", style = MaterialTheme.typography.labelLarge)
                                    OutlinedButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Texto OCR", draft.rawText))
                                            onNotify("Texto OCR copiado!")
                                        }
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Copiar")
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = draft.rawText.ifBlank { "Sem texto adicional." },
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // History Section
            if (history.isNotEmpty()) {
                item {
                    Text(
                        "Histórico de leituras OCR (${history.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(history, key = { it.id }) { item ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(item.documentType, VioletContainer, VioletBadge)
                                    if (item.appliedTo.isNotBlank()) {
                                        StatusPill(
                                            when (item.appliedTo) {
                                                "CLIENT" -> "Cliente"
                                                "FORM" -> "Ficha 1º Comp."
                                                "FORM_BUYER_2" -> "Ficha 2º Comp."
                                                "PROPOSAL" -> "Proposta Tit. 01"
                                                "PROPOSAL_TITULAR_2" -> "Proposta Tit. 02"
                                                else -> item.appliedTo
                                            },
                                            EmeraldContainer,
                                            EmeraldSuccess
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    item.extractedName.ifBlank { "Documento lido" },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    listOfNotNull(
                                        item.extractedDocument.takeIf { it.isNotBlank() },
                                        formatTimestampPtBr(item.createdAt)
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("OCR", item.rawText))
                                    onNotify("Texto copiado!")
                                }
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copiar texto OCR")
                            }
                            IconButton(onClick = { onDeleteHistory(item.id) }) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Excluir leitura OCR",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
