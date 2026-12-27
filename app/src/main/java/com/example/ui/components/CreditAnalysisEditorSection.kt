package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.formatCurrencyBrl
import com.example.data.model.CreditAnalysisData
import com.example.ui.theme.JetBrainsMono
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreditAnalysisEditorSection(
    credit: CreditAnalysisData,
    onChange: (CreditAnalysisData) -> Unit,
    modifier: Modifier = Modifier
) {
    fun parseBrl(raw: String): Double {
        val cleaned = raw.replace(Regex("[^0-9.,]"), "")
        val normalized = if (cleaned.contains(",")) cleaned.replace(".", "").replace(",", ".") else cleaned
        return normalized.toDoubleOrNull() ?: 0.0
    }

    fun recalcSaleValue(next: CreditAnalysisData): CreditAnalysisData {
        val total = parseBrl(next.downPayment) +
            (if (next.willUseFgts.equals("Não", true)) 0.0 else parseBrl(next.fgtsAmount)) +
            parseBrl(next.financingAmount)
        return if (total > 0.0) {
            next.copy(saleValue = String.format(Locale("pt", "BR"), "%.2f", total))
        } else {
            next
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionHeader("03 — Dados para Análise de Crédito")

        YesNoChipRow(
            label = "Já utilizou recursos do FGTS para aquisição de imóvel?",
            value = credit.usedFgtsBefore,
            onSelect = { onChange(credit.copy(usedFgtsBefore = it)) }
        )
        YesNoChipRow(
            label = "Já foi beneficiado com subsídio do FGTS para aquisição de imóvel?",
            value = credit.receivedFgtsSubsidy,
            onSelect = { onChange(credit.copy(receivedFgtsSubsidy = it)) }
        )
        YesNoChipRow(
            label = "É proprietário de imóvel ou fração?",
            value = credit.ownsPropertyOrFraction,
            onSelect = { onChange(credit.copy(ownsPropertyOrFraction = it)) }
        )

        if (credit.ownsPropertyOrFraction.equals("Sim", ignoreCase = true)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = credit.fraction1Percent,
                    onValueChange = { onChange(credit.copy(fraction1Percent = it)) },
                    label = { Text("Fração 1 (%)") },
                    singleLine = true,
                    modifier = Modifier.weight(0.5f)
                )
                OutlinedTextField(
                    value = credit.fraction1Address,
                    onValueChange = { onChange(credit.copy(fraction1Address = it)) },
                    label = { Text("Endereço imóvel / fração 1") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = credit.fraction2Percent,
                    onValueChange = { onChange(credit.copy(fraction2Percent = it)) },
                    label = { Text("Fração 2 (%)") },
                    singleLine = true,
                    modifier = Modifier.weight(0.5f)
                )
                OutlinedTextField(
                    value = credit.fraction2Address,
                    onValueChange = { onChange(credit.copy(fraction2Address = it)) },
                    label = { Text("Endereço imóvel / fração 2") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
            }
        }

        OutlinedTextField(
            value = credit.otherAssets,
            onValueChange = { onChange(credit.copy(otherAssets = it)) },
            label = { Text("Outros bens (aplicações, investimentos, ações, empresas)") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )

        SectionHeader("Imóvel Objeto da Aquisição")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = credit.propertyAddress,
                onValueChange = { onChange(credit.copy(propertyAddress = it)) },
                label = { Text("Endereço do imóvel") },
                singleLine = true,
                modifier = Modifier.weight(1.6f).testTag("credit_property_address")
            )
            OutlinedTextField(
                value = credit.propertyComplement,
                onValueChange = { onChange(credit.copy(propertyComplement = it)) },
                label = { Text("Complemento") },
                singleLine = true,
                modifier = Modifier.weight(0.9f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = credit.propertyNeighborhood,
                onValueChange = { onChange(credit.copy(propertyNeighborhood = it)) },
                label = { Text("Bairro") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = credit.propertyCity,
                onValueChange = { onChange(credit.copy(propertyCity = it)) },
                label = { Text("Município") },
                singleLine = true,
                modifier = Modifier.weight(1.05f)
            )
            OutlinedTextField(
                value = credit.propertyState,
                onValueChange = { onChange(credit.copy(propertyState = it.uppercase().take(2))) },
                label = { Text("UF") },
                singleLine = true,
                modifier = Modifier.weight(0.5f)
            )
            OutlinedTextField(
                value = credit.parkingSpaces,
                onValueChange = { onChange(credit.copy(parkingSpaces = it.filter(Char::isDigit).take(2))) },
                label = { Text("Vagas") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.55f)
            )
        }

        SectionHeader("04 — Valores da Operação")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = credit.downPayment,
                onValueChange = { onChange(recalcSaleValue(credit.copy(downPayment = it))) },
                label = { Text("2 - Entrada (R$)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("credit_down_payment")
            )
            OutlinedTextField(
                value = credit.financingAmount,
                onValueChange = { onChange(recalcSaleValue(credit.copy(financingAmount = it))) },
                label = { Text("5 - Financiamento (R$)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("credit_financing_amount")
            )
        }
        YesNoChipRow(
            label = "3 - Utilizará FGTS?",
            value = credit.willUseFgts,
            onSelect = { opt ->
                val updated = if (opt == "Não") credit.copy(willUseFgts = opt, fgtsAmount = "") else credit.copy(willUseFgts = opt)
                onChange(recalcSaleValue(updated))
            }
        )
        if (!credit.willUseFgts.equals("Não", ignoreCase = true)) {
            OutlinedTextField(
                value = credit.fgtsAmount,
                onValueChange = { onChange(recalcSaleValue(credit.copy(fgtsAmount = it))) },
                label = { Text("4 - Valor do FGTS a utilizar (R$)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("credit_fgts_amount")
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "1 - VALOR DE VENDA (2 + 4 + 5)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                val computed = parseBrl(credit.saleValue)
                Text(
                    if (computed > 0.0) formatCurrencyBrl(computed) else "R$ 0,00",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = credit.termYears,
                onValueChange = { onChange(credit.copy(termYears = it.filter(Char::isDigit).take(2))) },
                label = { Text("Prazo (anos)") },
                placeholder = { Text("Ex.: 30") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(0.8f)
            )
            Column(modifier = Modifier.weight(1.4f)) {
                Text("Amortização", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Tabela Price", "SAC").forEach { opt ->
                        FilterChip(
                            selected = credit.amortizationSystem.equals(opt, ignoreCase = true),
                            onClick = { onChange(credit.copy(amortizationSystem = opt)) },
                            label = { Text(opt) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun YesNoChipRow(
    label: String,
    value: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Sim", "Não").forEach { opt ->
                FilterChip(
                    selected = value.equals(opt, ignoreCase = true),
                    onClick = { onSelect(opt) },
                    label = { Text(opt) }
                )
            }
        }
    }
}
