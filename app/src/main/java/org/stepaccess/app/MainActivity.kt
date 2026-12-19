package org.stepaccess.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import kotlinx.coroutines.delay
import org.stepaccess.core.StepGenerator

private val stepWritePermission =
    HealthPermission.getWritePermission(StepsRecord::class)

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    StepAccessScreen { language ->
                        val locales = if (language.isEmpty()) {
                            LocaleListCompat.getEmptyLocaleList()
                        } else {
                            LocaleListCompat.forLanguageTags(language)
                        }
                        AppCompatDelegate.setApplicationLocales(locales)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepAccessScreen(onLanguageSelected: (String) -> Unit) {
    val context = LocalContext.current
    val generator = remember { StepGenerator() }
    var snapshot by remember { mutableStateOf(generator.snapshot()) }
    var selectedRate by remember { mutableIntStateOf(StepGenerator.DEFAULT_RATE) }
    var languageMenuExpanded by remember { mutableStateOf(false) }
    var sdkStatus by remember { mutableIntStateOf(HealthConnectClient.SDK_UNAVAILABLE) }
    var writePermissionGranted by remember { mutableStateOf(false) }
    var activityPermissionGranted by remember {
        mutableStateOf(
            context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var notificationPermissionGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 ||
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val runtimePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        activityPermissionGranted =
            results[Manifest.permission.ACTIVITY_RECOGNITION] == true ||
                context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED
        notificationPermissionGranted =
            Build.VERSION.SDK_INT < 33 ||
                results[Manifest.permission.POST_NOTIFICATIONS] == true ||
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
    }

    val healthPermissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        writePermissionGranted = stepWritePermission in granted
        if (writePermissionGranted) {
            val required = buildList {
                if (context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    add(Manifest.permission.ACTIVITY_RECOGNITION)
                }
                if (Build.VERSION.SDK_INT >= 33 &&
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            if (required.isNotEmpty()) {
                runtimePermissionLauncher.launch(required.toTypedArray())
            } else {
                activityPermissionGranted = true
                notificationPermissionGranted = true
            }
        }
    }

    LaunchedEffect(Unit) {
        sdkStatus = HealthConnectClient.getSdkStatus(context)
        if (sdkStatus == HealthConnectClient.SDK_AVAILABLE) {
            writePermissionGranted = stepWritePermission in
                HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions()
        }
    }

    LaunchedEffect(snapshot.isRunning) {
        while (snapshot.isRunning) {
            delay(250)
            snapshot = generator.snapshot()
        }
    }

    val canStart = sdkStatus == HealthConnectClient.SDK_AVAILABLE &&
        writePermissionGranted && activityPermissionGranted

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
            Box {
                OutlinedButton(onClick = { languageMenuExpanded = true }) {
                    Text(stringResource(R.string.language))
                }
                DropdownMenu(
                    expanded = languageMenuExpanded,
                    onDismissRequest = { languageMenuExpanded = false }
                ) {
                    listOf(
                        "" to R.string.system_language,
                        "en" to R.string.english,
                        "fr" to R.string.french,
                        "ar" to R.string.arabic
                    ).forEach { (tag, label) ->
                        DropdownMenuItem(
                            text = { Text(stringResource(label)) },
                            onClick = {
                                languageMenuExpanded = false
                                onLanguageSelected(tag)
                            }
                        )
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(snapshot.steps.toString(), fontSize = 48.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.generated_steps))
                Text(
                    stringResource(
                        R.string.active_time,
                        snapshot.activeDurationMillis / 60_000,
                        (snapshot.activeDurationMillis / 1_000) % 60
                    ),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    if (snapshot.isRunning) stringResource(R.string.status_running)
                    else stringResource(R.string.status_stopped),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.rate_title), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(60, 90, 110).forEach { rate ->
                    if (selectedRate == rate) {
                        Button(
                            enabled = !snapshot.isRunning,
                            onClick = {
                                selectedRate = rate
                                snapshot = generator.setRate(rate)
                            }
                        ) { Text(rate.toString()) }
                    } else {
                        OutlinedButton(
                            enabled = !snapshot.isRunning,
                            onClick = {
                                selectedRate = rate
                                snapshot = generator.setRate(rate)
                            }
                        ) { Text(rate.toString()) }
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

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.health_connect_title), style = MaterialTheme.typography.titleMedium)
            Text(
                when (sdkStatus) {
                    HealthConnectClient.SDK_AVAILABLE -> stringResource(R.string.health_available)
                    HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                        stringResource(R.string.health_update_required)
                    else -> stringResource(R.string.health_unavailable)
                },
                style = MaterialTheme.typography.bodyMedium
            )
            if (!writePermissionGranted || !activityPermissionGranted) {
                Button(
                    enabled = !snapshot.isRunning,
                    onClick = {
                        if (sdkStatus == HealthConnectClient.SDK_AVAILABLE) {
                            healthPermissionLauncher.launch(setOf(stepWritePermission))
                        } else {
                            val marketUri = Uri.parse(
                                "market://details?id=com.google.android.apps.healthdata"
                            )
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, marketUri))
                            }
                        }
                    }
                ) {
                    Text(
                        if (sdkStatus == HealthConnectClient.SDK_AVAILABLE) {
                            stringResource(R.string.connect_health)
                        } else {
                            stringResource(R.string.install_health_connect)
                        }
                    )
                }
            } else {
                Text(stringResource(R.string.write_permission_granted))
            }
            if (!activityPermissionGranted) {
                Text(stringResource(R.string.activity_permission_missing))
            }
            if (!notificationPermissionGranted) {
                Text(stringResource(R.string.notification_permission_missing))
            }
            Text(
                stringResource(R.string.generated_records_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                modifier = Modifier.weight(1f).height(56.dp),
                enabled = canStart || snapshot.isRunning,
                onClick = {
                    if (snapshot.isRunning) {
                        snapshot = generator.stop()
                        context.startService(
                            Intent(context, StepTrackingService::class.java).apply {
                                action = StepTrackingService.ACTION_STOP
                            }
                        )
                    } else {
                        val serviceIntent = Intent(context, StepTrackingService::class.java).apply {
                            action = StepTrackingService.ACTION_START
                            putExtra(StepTrackingService.EXTRA_RATE, selectedRate)
                        }
                        runCatching {
                            context.startForegroundService(serviceIntent)
                            snapshot = generator.start()
                        }.onFailure {
                            snapshot = generator.stop()
                        }
                    }
                }
            ) {
                Text(if (snapshot.isRunning) stringResource(R.string.stop) else stringResource(R.string.start))
            }
            OutlinedButton(
                modifier = Modifier.weight(1f).height(56.dp),
                enabled = !snapshot.isRunning,
                onClick = { snapshot = generator.reset() }
            ) {
                Text(stringResource(R.string.reset))
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
    }
}
