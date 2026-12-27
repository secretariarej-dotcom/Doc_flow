package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BrazilMasks
import com.example.core.formatCurrencyBrl
import com.example.data.model.ProposalItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun PaymentFlowGeneratorDialog(
    initialBaseDate: String,
    onDismiss: () -> Unit,
    onGenerate: (List<ProposalItem>, String) -> Unit
) {
    val defaultDate = remember(initialBaseDate) {
        if (initialBaseDate.length == 10) initialBaseDate
        else SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Calendar.getInstance().time)
    }

    var atoValue by remember { mutableStateOf("") }
    var atoDate by remember { mutableStateOf(defaultDate) }

    var monthlyQty by remember { mutableStateOf("36") }
    var monthlyValue by remember { mutableStateOf("") }
    var monthlyFirstDate by remember { mutableStateOf(addMonthsToDate(defaultDate, 1)) }

    var interQty by remember { mutableStateOf("") }
    var interValue by remember { mutableStateOf("") }
    var interIntervalMonths by remember { mutableStateOf("6") }
    var interFirstDate by remember { mutableStateOf(addMonthsToDate(defaultDate, 6)) }

    var keysValue by remember { mutableStateOf("") }
    var keysDate by remember { mutableStateOf(addMonthsToDate(defaultDate, 36)) }

    var financingValue by remember { mutableStateOf("") }
    var fgtsValue by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Gerador de fluxo de pagamento",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Preencha apenas as condições desejadas. As linhas da tabela de fluxo serão geradas automaticamente com datas sequenciais.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Ato / Sinal", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = atoValue,
                        onValueChange = { atoValue = it },
                        label = { Text("Valor (R$)") },
                        placeholder = { Text("5000,00") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("flow_ato_value")
                    )
                    OutlinedTextField(
                        value = atoDate,
                        onValueChange = { atoDate = BrazilMasks.maskDate(it) },
                        label = { Text("Data") },
                        placeholder = { Text("dd/mm/aaaa") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("flow_ato_date")
                    )
                }

                HorizontalDivider()
                Text("Parcelas Mensais", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = monthlyQty,
                        onValueChange = { monthlyQty = it.filter(Char::isDigit).take(3) },
                        label = { Text("Qtd") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.55f).testTag("flow_monthly_qty")
                    )
                    OutlinedTextField(
                        value = monthlyValue,
                        onValueChange = { monthlyValue = it },
                        label = { Text("Valor unit. (R$)") },
                        placeholder = { Text("1200,00") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("flow_monthly_value")
                    )
                }
                OutlinedTextField(
                    value = monthlyFirstDate,
                    onValueChange = { monthlyFirstDate = BrazilMasks.maskDate(it) },
                    label = { Text("1º vencimento das mensais") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("flow_monthly_date")
                )

                HorizontalDivider()
                Text("Intermediárias / Semestrais (opcional)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = interQty,
                        onValueChange = { interQty = it.filter(Char::isDigit).take(2) },
                        label = { Text("Qtd") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.5f)
                    )
                    OutlinedTextField(
                        value = interValue,
                        onValueChange = { interValue = it },
                        label = { Text("Valor (R$)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = interIntervalMonths,
                        onValueChange = { interIntervalMonths = it.filter(Char::isDigit).take(2) },
                        label = { Text("A cada (m)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.65f)
                    )
                }
                OutlinedTextField(
                    value = interFirstDate,
                    onValueChange = { interFirstDate = BrazilMasks.maskDate(it) },
                    label = { Text("1º vencimento intermediárias") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()
                Text("Chaves, Financiamento e FGTS (opcional)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = keysValue,
                        onValueChange = { keysValue = it },
                        label = { Text("Chaves (R$)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = keysDate,
                        onValueChange = { keysDate = BrazilMasks.maskDate(it) },
                        label = { Text("Data chaves") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = financingValue,
                        onValueChange = { financingValue = it },
                        label = { Text("Financiamento (R$)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("flow_financing_value")
                    )
                    OutlinedTextField(
                        value = fgtsValue,
                        onValueChange = { fgtsValue = it },
                        label = { Text("FGTS (R$)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("flow_fgts_value")
                    )
                }

                val previewTotal = remember(atoValue, monthlyQty, monthlyValue, interQty, interValue, keysValue, financingValue, fgtsValue) {
                    parseBrlAmount(atoValue) +
                        (monthlyQty.toIntOrNull() ?: 0) * parseBrlAmount(monthlyValue) +
                        (interQty.toIntOrNull() ?: 0) * parseBrlAmount(interValue) +
                        parseBrlAmount(keysValue) +
                        parseBrlAmount(financingValue) +
                        parseBrlAmount(fgtsValue)
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "Total estimado: ${formatCurrencyBrl(previewTotal)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val items = mutableListOf<ProposalItem>()
                    val summaryParts = mutableListOf<String>()

                    val ato = parseBrlAmount(atoValue)
                    if (ato > 0.0) {
                        items.add(ProposalItem("Ato / Sinal", 1.0, ato, atoDate.trim()))
                        summaryParts.add("Ato")
                    }

                    val mQty = (monthlyQty.toIntOrNull() ?: 0).coerceAtLeast(0)
                    val mVal = parseBrlAmount(monthlyValue)
                    if (mQty > 0 && mVal > 0.0) {
                        val lastDate = addMonthsToDate(monthlyFirstDate, mQty - 1)
                        val label = if (mQty == 1) "Parcela Mensal" else "Mensais (${monthlyFirstDate} a $lastDate)"
                        items.add(ProposalItem(label, mQty.toDouble(), mVal, monthlyFirstDate.trim()))
                        summaryParts.add("${mQty}x Mensais")
                    }

                    val iQty = (interQty.toIntOrNull() ?: 0).coerceAtLeast(0)
                    val iVal = parseBrlAmount(interValue)
                    val iStep = (interIntervalMonths.toIntOrNull() ?: 6).coerceAtLeast(1)
                    if (iQty > 0 && iVal > 0.0) {
                        val stepLabel = when (iStep) {
                            6 -> "Semestrais"
                            12 -> "Anuais"
                            3 -> "Trimestrais"
                            else -> "Intermediárias (${iStep}m)"
                        }
                        items.add(ProposalItem(stepLabel, iQty.toDouble(), iVal, interFirstDate.trim()))
                        summaryParts.add("${iQty}x $stepLabel")
                    }

                    val keys = parseBrlAmount(keysValue)
                    if (keys > 0.0) {
                        items.add(ProposalItem("Chaves / Única", 1.0, keys, keysDate.trim()))
                        summaryParts.add("Chaves")
                    }

                    val fin = parseBrlAmount(financingValue)
                    if (fin > 0.0) {
                        items.add(ProposalItem("Financiamento Bancário", 1.0, fin, "Na contratação"))
                        summaryParts.add("Financiamento")
                    }

                    val fgts = parseBrlAmount(fgtsValue)
                    if (fgts > 0.0) {
                        items.add(ProposalItem("FGTS", 1.0, fgts, "Na contratação"))
                        summaryParts.add("FGTS")
                    }

                    if (items.isNotEmpty()) {
                        onGenerate(items, summaryParts.joinToString(" + "))
                    }
                },
                modifier = Modifier.testTag("flow_generate_btn")
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Gerar fluxo")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

private fun parseBrlAmount(raw: String): Double {
    val clean = raw.trim().replace("R$", "").replace(" ", "")
    if (clean.isBlank()) return 0.0
    val normalized = if (clean.contains(",") && clean.contains(".")) {
        clean.replace(".", "").replace(",", ".")
    } else if (clean.contains(",")) {
        clean.replace(",", ".")
    } else {
        clean
    }
    return normalized.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
}

private fun addMonthsToDate(dateStr: String, monthsToAdd: Int): String {
    val fmt = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply { isLenient = false }
    val cal = Calendar.getInstance()
    runCatching {
        val parsed = fmt.parse(dateStr.trim())
        if (parsed != null) cal.time = parsed
    }
    cal.add(Calendar.MONTH, monthsToAdd)
    return fmt.format(cal.time)
}
