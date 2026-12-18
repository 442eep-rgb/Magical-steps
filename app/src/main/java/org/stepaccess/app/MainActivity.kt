package org.stepaccess.app

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import kotlinx.coroutines.delay
import org.stepaccess.core.StepGenerator
import org.stepaccess.core.StepSnapshot

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    StepAccessScreen(
                        onLanguageSelected = { language ->
                            val locales = if (language.isEmpty()) {
                                LocaleListCompat.getEmptyLocaleList()
                            } else {
                                LocaleListCompat.forLanguageTags(language)
                            }
                            AppCompatDelegate.setApplicationLocales(locales)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StepAccessScreen(onLanguageSelected: (String) -> Unit) {
    val generator = remember { StepGenerator() }
    var snapshot by remember { mutableStateOf(generator.snapshot()) }
    var selectedRate by remember { mutableIntStateOf(StepGenerator.DEFAULT_RATE) }
    var languageMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(snapshot.isRunning) {
        while (snapshot.isRunning) {
            delay(250)
            snapshot = generator.snapshot()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            androidx.compose.material3.Box {
                OutlinedButton(onClick = { languageMenuExpanded = true }) {
                    Text(stringResource(R.string.language))
                }
                DropdownMenu(
                    expanded = languageMenuExpanded,
                    onDismissRequest = { languageMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.system_language)) },
                        onClick = {
                            languageMenuExpanded = false
                            onLanguageSelected("")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.english)) },
                        onClick = {
                            languageMenuExpanded = false
                            onLanguageSelected("en")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.french)) },
                        onClick = {
                            languageMenuExpanded = false
                            onLanguageSelected("fr")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.arabic)) },
                        onClick = {
                            languageMenuExpanded = false
                            onLanguageSelected("ar")
                        }
                    )
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = snapshot.steps.toString(),
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(stringResource(R.string.generated_steps))
                Text(
                    text = stringResource(
                        R.string.active_time,
                        snapshot.activeDurationMillis / 60_000,
                        (snapshot.activeDurationMillis / 1_000) % 60
                    ),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = if (snapshot.isRunning) {
                        stringResource(R.string.status_running)
                    } else {
                        stringResource(R.string.status_stopped)
                    },
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.rate_title), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(60, 90, 110).forEach { rate ->
                    if (selectedRate == rate) {
                        Button(onClick = {
                            selectedRate = rate
                            snapshot = generator.setRate(rate)
                        }) {
                            Text(rate.toString())
                        }
                    } else {
                        OutlinedButton(onClick = {
                            selectedRate = rate
                            snapshot = generator.setRate(rate)
                        }) {
                            Text(rate.toString())
                        }
                    }
                }
            }
            Text(stringResource(R.string.custom_rate, selectedRate))
            Slider(
                value = selectedRate.toFloat(),
                onValueChange = {
                    selectedRate = it.toInt()
                    snapshot = generator.setRate(selectedRate)
                },
                valueRange = StepGenerator.MIN_RATE.toFloat()..StepGenerator.MAX_RATE.toFloat(),
                enabled = !snapshot.isRunning
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                modifier = Modifier.weight(1f).height(56.dp),
                onClick = {
                    snapshot = if (snapshot.isRunning) generator.stop() else generator.start()
                }
            ) {
                Text(
                    if (snapshot.isRunning) stringResource(R.string.stop)
                    else stringResource(R.string.start)
                )
            }
            OutlinedButton(
                modifier = Modifier.weight(1f).height(56.dp),
                onClick = { snapshot = generator.reset() }
            ) {
                Text(stringResource(R.string.reset))
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.health_connect_notice),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
