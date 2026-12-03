package com.prati.meugasto.ui.screens.coverage

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import com.prati.meugasto.BuildConfig
import com.prati.meugasto.domain.nfce.NfceCoverage
import com.prati.meugasto.domain.nfce.NfceCoverageStatus
import com.prati.meugasto.support.SupportContact
import com.prati.meugasto.ui.components.AppTopBar
import com.prati.meugasto.ui.theme.AppShapes
import com.prati.meugasto.ui.theme.AppSpacing

@Composable
fun NfceCoverageScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val states = NfceCoverage.states()
    val ready = states.filter { it.status == NfceCoverageStatus.READY }
    val experimental = states.filter { it.status == NfceCoverageStatus.EXPERIMENTAL }
    val pending = states.filter { it.status == NfceCoverageStatus.PENDING }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Cobertura da NFC-e",
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigateBack = onNavigateBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = AppSpacing.LG),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.LG)
        ) {
            item {
                Spacer(modifier = Modifier.height(AppSpacing.SM))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppShapes.Medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(AppSpacing.LG)) {
                        Text(
                            text = NfceCoverage.summary(),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(AppSpacing.SM))
                        Text(
                            text = "Cada estado tem o próprio portal da SEFAZ. O MeuGasto lê o portal do estado da nota; quando o portal muda, a leitura pode falhar até a atualização.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            item {
                coverageSection(
                    icon = Icons.Default.CheckCircle,
                    title = "Funciona hoje",
                    description = "Estados com leitura validada por nota real. Deve funcionar direto.",
                    states = ready
                )
            }

            item {
                coverageSection(
                    icon = Icons.Default.Science,
                    title = "Em teste",
                    description = "Portal já implementado, ainda sem validação em nota real. Pode pedir confirmação no navegador e pode falhar.",
                    states = experimental
                )
            }

            item {
                coverageSection(
                    icon = Icons.Default.ErrorOutline,
                    title = "Ainda não",
                    description = "Sem leitura automática nesta versão. O app avisa antes de você tentar, em vez de falhar sem explicação.",
                    states = pending
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppShapes.Medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(AppSpacing.LG)) {
                        Text(
                            text = "O que o app não faz",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(AppSpacing.SM))
                        Text(
                            text = "Não envia a nota para servidor nosso. Não guarda CPF nem nome do consumidor da nota. Não substitui o cupom fiscal como comprovante.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                TextButton(
                    onClick = {
                        val intent = Intent(
                            Intent.ACTION_SENDTO,
                            Uri.parse(SupportContact.mailtoUrl(BuildConfig.VERSION_NAME))
                        )
                        runCatching { context.startActivity(intent) }
                    }
                ) {
                    Text("Encontrou um problema? Fale com o suporte")
                }
                Spacer(modifier = Modifier.height(AppSpacing.SM))
                Text(
                    text = "Versão ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(AppSpacing.XL))
            }
        }
    }
}

@Composable
private fun coverageSection(
    icon: ImageVector,
    title: String,
    description: String,
    states: List<com.prati.meugasto.domain.nfce.NfceStateCoverage>
) {
    if (states.isEmpty()) return

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = AppShapes.Medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(AppSpacing.LG)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = AppSpacing.SM)
                )
            }
            Spacer(modifier = Modifier.height(AppSpacing.SM))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(AppSpacing.MD))
            Text(
                text = states.joinToString(", ") { it.name },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
