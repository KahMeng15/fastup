package com.fastup.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fastup.model.UploadFormat
import com.fastup.model.ServerConnectionState
import com.fastup.ui.dashboard.ServerFolderDialog
import com.fastup.ui.theme.*
import com.fastup.ui.viewmodel.MainViewModel
import com.fastup.util.QrCodeUtil

@Composable
fun SettingsScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val isUploadPaused by viewModel.isUploadPaused.collectAsState()
    val isUploading by viewModel.isUploading.collectAsState()
    val localFolders by viewModel.localFolders.collectAsState()
    val photographerName by viewModel.photographerName.collectAsState()
    val targetFolder by viewModel.currentSessionId.collectAsState()
    val currentViewerMode by viewModel.liveViewerMode.collectAsState()
    val photos by viewModel.photos.collectAsState()
    val failedCount = remember(photos) { photos.count { it.status == com.fastup.model.UploadStatus.FAILED } }

    var selectedViewerMode by remember(currentViewerMode) { mutableStateOf(currentViewerMode) }
    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var folderDropdownExpanded by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showPairDialog by remember { mutableStateOf(false) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var showLogsDialog by remember { mutableStateOf(false) }
    var logRetentionDays by remember { mutableStateOf(com.fastup.util.AppLogger.getRetentionDays(context)) }
    var autoReconnectStuckBuffer by remember {
        mutableStateOf(
            context.getSharedPreferences("fastup_settings", android.content.Context.MODE_PRIVATE)
                .getBoolean("auto_reconnect_stuck_buffer", true)
        )
    }
    var pairOtpCode by remember { mutableStateOf("") }
    var isPairing by remember { mutableStateOf(false) }
    var pairErrorMessage by remember { mutableStateOf<String?>(null) }
    val serverState by viewModel.serverConnectionState.collectAsState()
    val isTestingOtpConnection by viewModel.isTestingOtpConnection.collectAsState()
    val otpDialogServerPing by viewModel.otpDialogServerPing.collectAsState()
    var pairServerUrl by remember(viewModel.serverUrl) { mutableStateOf(viewModel.serverUrl) }

    LaunchedEffect(showPairDialog) {
        if (showPairDialog) {
            pairServerUrl = viewModel.serverUrl
            pairErrorMessage = null
            pairOtpCode = ""
            viewModel.testServerReachability(viewModel.serverUrl)
        }
    }

    var urlInput by remember { mutableStateOf(viewModel.serverUrl) }
    var selectedCameraFormat by remember { mutableStateOf(viewModel.cameraCaptureFormat) }
    var selectedFormat by remember { mutableStateOf(viewModel.uploadFormat) }
    var autoUpload by remember { mutableStateOf(viewModel.autoUpload) }
    var wifiOnly by remember { mutableStateOf(viewModel.wifiOnly) }
    val netSim by viewModel.networkSimulation.collectAsState()

    var showCameraGuide by remember { mutableStateOf(false) }
    var showBatteryGuide by remember { mutableStateOf(false) }
    var showBackgroundGuide by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshLocalFolders()
    }

    LaunchedEffect(localFolders) {
        if (selectedFolderId == null || localFolders.none { it.id == selectedFolderId }) {
            selectedFolderId = localFolders.firstOrNull()?.id
        }
    }

    val selectedFolder = localFolders.find { it.id == selectedFolderId } ?: localFolders.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate900)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Settings",
            color = Slate100,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )

        // Photographer Pairing Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (photographerName != null) Emerald500.copy(alpha = 0.12f) else Slate800
            ),
            shape = RoundedCornerShape(16.dp),
            border = if (photographerName != null) androidx.compose.foundation.BorderStroke(1.dp, Emerald500.copy(alpha = 0.4f)) else null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VpnKey,
                            contentDescription = null,
                            tint = if (photographerName != null) Emerald500 else Blue500,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (photographerName != null) "HelloMyPhotos" else "Pair with HelloMyPhotos",
                            color = Slate100,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            maxLines = 1
                        )
                    }

                    if (photographerName != null) {
                        val (statusText, statusBg, statusColor) = when (serverState) {
                            ServerConnectionState.CONNECTED -> Triple("Online", Emerald500.copy(alpha = 0.18f), Emerald500)
                            ServerConnectionState.CONNECTING -> Triple("Connecting", Blue500.copy(alpha = 0.18f), Blue500)
                            ServerConnectionState.BACKEND_DOWN -> Triple("Backend Down", Rose500.copy(alpha = 0.18f), Rose500)
                            ServerConnectionState.ERROR -> Triple("Session Expired", Amber500.copy(alpha = 0.18f), Amber500)
                            else -> Triple("Offline", Slate600.copy(alpha = 0.35f), Slate400)
                        }

                        Surface(
                            color = statusBg,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "● $statusText",
                                color = statusColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                if (photographerName != null) {
                    Text(
                        text = "Photographer: $photographerName\nTarget Session: ${viewModel.sessionId}",
                        color = Slate300,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )

                    OutlinedButton(
                        onClick = {
                            viewModel.disconnectPhotographer()
                            Toast.makeText(context, "Photographer session disconnected", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Rose500),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Disconnect / Switch Photographer")
                    }
                } else {
                    Text(
                        text = "Enter a 6-digit OTP code generated from HelloMyPhotos admin to connect without needing master API keys.",
                        color = Slate400,
                        fontSize = 13.sp
                    )

                    Button(
                        onClick = {
                            pairOtpCode = ""
                            showPairDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Blue500),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Enter 6-Digit Code")
                    }
                }
            }
        }

        // Target Server Folder Card (Staging Destination)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Slate700)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Staging Destination",
                        color = Slate100,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    )
                    IconButton(onClick = { showFolderDialog = true }) {
                        Icon(Icons.Default.FolderOpen, contentDescription = "Browse folders", tint = Blue500)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Slate900, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Folder, contentDescription = null, tint = Amber500, modifier = Modifier.size(24.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Target Folder on Server:",
                            color = Slate400,
                            fontSize = 11.sp
                        )
                        Text(
                            text = targetFolder,
                            color = Slate100,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp
                        )
                    }
                }

                Button(
                    onClick = { showFolderDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Blue600),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Select / Create Server Folder")
                }
            }
        }

        // Folder Selection Modal Dialog
        if (showFolderDialog) {
            ServerFolderDialog(
                viewModel = viewModel,
                onDismiss = { showFolderDialog = false }
            )
        }

        // Live Viewer / Preview Mode Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Slate700)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Dashboard Live Viewer Mode",
                    color = Slate100,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )
                Text(
                    text = "Choose how photos and camera preview appear on your Dashboard screen.",
                    color = Slate400,
                    fontSize = 12.sp
                )

                com.fastup.model.LiveViewerMode.values().forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedViewerMode == mode,
                            onClick = {
                                selectedViewerMode = mode
                                viewModel.setLiveViewerMode(mode)
                            },
                            colors = RadioButtonDefaults.colors(selectedColor = Blue500)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(text = mode.label, color = Slate100, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(text = mode.description, color = Slate400, fontSize = 11.5.sp)
                        }
                    }
                }
            }
        }

        // Upload Queue Control Card (Force Stop / Start)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Upload Queue Control",
                        color = Slate100,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    )
                    Surface(
                        color = if (isUploadPaused) Amber500.copy(alpha = 0.2f) else Emerald500.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (isUploadPaused) "PAUSED / STOPPED" else if (isUploading) "UPLOADING" else "ACTIVE",
                            color = if (isUploadPaused) Amber500 else Emerald500,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = if (isUploadPaused)
                        "Upload queue is currently stopped. In-flight transfers are halted and new captures will be held until you resume."
                    else
                        "Upload queue is actively running and processing captured photos in the background.",
                    color = Slate400,
                    fontSize = 12.sp
                )

                if (isUploadPaused) {
                    Button(
                        onClick = {
                            viewModel.startUpload()
                            Toast.makeText(context, "Upload queue started!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald500),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Start / Resume Upload", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = {
                            viewModel.forceStopUpload()
                            Toast.makeText(context, "Upload queue force stopped", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Rose500),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Force Stop Upload", fontWeight = FontWeight.Bold)
                    }
                }

                // Retry Failed Uploads Button
                OutlinedButton(
                    onClick = {
                        viewModel.retryFailed()
                        Toast.makeText(context, "Retrying $failedCount failed upload(s)...", Toast.LENGTH_SHORT).show()
                    },
                    enabled = failedCount > 0,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (failedCount > 0) Rose500.copy(alpha = 0.15f) else Color.Transparent,
                        contentColor = if (failedCount > 0) Rose500 else Slate400,
                        disabledContentColor = Slate600
                    ),
                    border = BorderStroke(1.dp, if (failedCount > 0) Rose500 else Slate700),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (failedCount > 0) "Retry All Failed Uploads ($failedCount)" else "No Failed Uploads",
                        fontWeight = FontWeight.Bold
                    )
                }

                // Force Upload Pending Photos Button
                val pendingCount = remember(photos) { photos.count { it.status == com.fastup.model.UploadStatus.PENDING || it.status == com.fastup.model.UploadStatus.UPLOADING } }
                Button(
                    onClick = {
                        val count = viewModel.forceUploadPending()
                        Toast.makeText(context, "Force uploading $count pending photo(s)...", Toast.LENGTH_SHORT).show()
                    },
                    enabled = pendingCount > 0,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Amber500,
                        contentColor = Slate900,
                        disabledContainerColor = Slate800,
                        disabledContentColor = Slate600
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudUpload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (pendingCount > 0) "Force Upload Pending ($pendingCount)" else "No Photos Pending",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Sony Camera Tethering Guide Card (Collapsible)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Slate800.copy(alpha = 0.85f)),
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Blue500.copy(alpha = 0.4f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = Blue400,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Sony Camera Tethering Setup",
                            color = Slate100,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                    IconButton(onClick = { showCameraGuide = !showCameraGuide }) {
                        Icon(
                            imageVector = if (showCameraGuide) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (showCameraGuide) "Collapse" else "Expand",
                            tint = Slate400
                        )
                    }
                }

                AnimatedVisibility(visible = showCameraGuide) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "For instant transfer (~200ms) with zero camera buffer delay:",
                            color = Slate300,
                            fontSize = 13.sp
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Slate900.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "1. Camera Quality: RAW + JPEG (SD card keeps full RAW)",
                                color = Slate200,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "2. PC Remote Settings:\n   • Still Img. Save Dest. → PC+Camera\n   • RAW+J PC Save Img → JPEG Only",
                                color = Slate200,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "3. FastUp Setting: Use \"JPEG only\" below",
                                color = Blue400,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Camera USB Transfer Format Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Camera USB Transfer Format",
                    color = Slate100,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )
                Text(
                    text = "Matches your camera's \"RAW+J PC Save Img\" setting. Use \"JPEG only\" for fast transfers without buffer lag.",
                    color = Slate400,
                    fontSize = 12.sp
                )

                com.fastup.model.CameraCaptureFormat.values().forEach { format ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedCameraFormat == format,
                            onClick = {
                                selectedCameraFormat = format
                                viewModel.cameraCaptureFormat = format
                            },
                            colors = RadioButtonDefaults.colors(selectedColor = Blue500)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = format.label, color = Slate100, fontSize = 15.sp)
                    }
                }
            }
        }

        // Upload Format Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Upload Format",
                    color = Slate100,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )
                Text(
                    text = "Choose which file format gets uploaded to the staging server",
                    color = Slate400,
                    fontSize = 12.sp
                )

                UploadFormat.values().forEach { format ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedFormat == format,
                            onClick = {
                                selectedFormat = format
                                viewModel.uploadFormat = format
                            },
                            colors = RadioButtonDefaults.colors(selectedColor = Blue500)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = format.label, color = Slate100, fontSize = 15.sp)
                    }
                }
            }
        }

        // Server URL Configuration Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Gallery Server (Frontend Port 8000)",
                    color = Slate100,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )
                Text(
                    text = "Point to your computer's IP on port 8000. The frontend proxies all API calls to the backend automatically.",
                    color = Slate400,
                    fontSize = 12.sp
                )

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it
                        viewModel.serverUrl = it
                    },
                    label = { Text("Server URL (e.g. http://10.0.0.43:8000)", color = Slate400) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Slate100,
                        unfocusedTextColor = Slate100,
                        focusedBorderColor = Blue500,
                        unfocusedBorderColor = Slate600
                    ),
                    singleLine = true
                )
            }
        }

        // Network & Automation Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Automation & Network",
                    color = Slate100,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Upload Captures", color = Slate100, fontSize = 15.sp)
                        Text("Queue photos automatically upon capture", color = Slate400, fontSize = 12.sp)
                    }
                    Switch(
                        checked = autoUpload,
                        onCheckedChange = {
                            autoUpload = it
                            viewModel.autoUpload = it
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = Blue500)
                    )
                }

                HorizontalDivider(color = Slate700, thickness = 1.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Wi-Fi Only Mode", color = Slate100, fontSize = 15.sp)
                        Text("Pause uploads when using Cellular data", color = Slate400, fontSize = 12.sp)
                    }
                    Switch(
                        checked = wifiOnly,
                        onCheckedChange = {
                            wifiOnly = it
                            viewModel.wifiOnly = it
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = Blue500)
                    )
                }
            }
        }

        // Network Simulation & Resilience Testing Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Network Simulation",
                                color = Slate100,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp
                            )
                            if (netSim.enabled) {
                                Box(
                                    modifier = Modifier
                                        .background(Amber500.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("TESTING", color = Amber400, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Text(
                            text = "Simulate poor networks, packet loss & speed limits",
                            color = Slate400,
                            fontSize = 12.sp
                        )
                    }
                    Switch(
                        checked = netSim.enabled,
                        onCheckedChange = {
                            viewModel.updateNetworkSimulation(netSim.copy(enabled = it))
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Amber500,
                            checkedTrackColor = Amber500.copy(alpha = 0.35f)
                        )
                    )
                }

                if (netSim.enabled) {
                    // Active Simulation Summary Banner
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Amber500.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = Amber400,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Active: ${netSim.latencyMs}ms delay • ${netSim.dropRatePercent}% drop • ${if (netSim.throttleKbps > 0) "${netSim.throttleKbps} KB/s" else "Unlimited"}",
                            color = Amber400,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Presets
                    Text("Presets", color = Slate300, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val presets = listOf(
                            "Crowded Wi-Fi" to com.fastup.model.NetworkSimulationConfig.CROWDED_WIFI,
                            "3G Remote" to com.fastup.model.NetworkSimulationConfig.HIGH_LATENCY_3G,
                            "2G / Edge" to com.fastup.model.NetworkSimulationConfig.VERY_SLOW_2G
                        )
                        presets.forEach { (name, cfg) ->
                            val isSelected = netSim.profile == cfg.profile
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.updateNetworkSimulation(cfg) },
                                label = { Text(name, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Blue600,
                                    selectedLabelColor = Color.White,
                                    containerColor = Slate900,
                                    labelColor = Slate300
                                ),
                                border = BorderStroke(1.dp, if (isSelected) Blue500 else Slate700)
                            )
                        }
                    }

                    HorizontalDivider(color = Slate700, thickness = 1.dp)

                    // Sliders
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Artificial Delay / Latency", color = Slate300, fontSize = 13.sp)
                            Text("${netSim.latencyMs} ms", color = Blue400, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = netSim.latencyMs.toFloat(),
                            onValueChange = {
                                viewModel.updateNetworkSimulation(netSim.copy(profile = "CUSTOM", latencyMs = it.toLong()))
                            },
                            valueRange = 0f..2500f,
                            steps = 24,
                            colors = SliderDefaults.colors(thumbColor = Blue500, activeTrackColor = Blue500)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Simulated Packet Loss (Drop Rate)", color = Slate300, fontSize = 13.sp)
                            Text("${netSim.dropRatePercent}%", color = if (netSim.dropRatePercent > 0) Rose500 else Slate400, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = netSim.dropRatePercent.toFloat(),
                            onValueChange = {
                                viewModel.updateNetworkSimulation(netSim.copy(profile = "CUSTOM", dropRatePercent = it.toInt()))
                            },
                            valueRange = 0f..50f,
                            steps = 9,
                            colors = SliderDefaults.colors(thumbColor = Rose500, activeTrackColor = Rose500)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Bandwidth Speed Cap", color = Slate300, fontSize = 13.sp)
                            Text(
                                if (netSim.throttleKbps == 0L) "Unlimited" else "${netSim.throttleKbps} KB/s",
                                color = Emerald400,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = (netSim.throttleKbps.toFloat() / 50f).coerceIn(0f, 40f),
                            onValueChange = {
                                val kbps = (it.toLong() * 50L)
                                viewModel.updateNetworkSimulation(netSim.copy(profile = "CUSTOM", throttleKbps = kbps))
                            },
                            valueRange = 0f..40f,
                            steps = 39,
                            colors = SliderDefaults.colors(thumbColor = Emerald500, activeTrackColor = Emerald500)
                        )
                    }

                    Text(
                        text = "💡 FastUp automatically retries transient drops with jittered exponential backoff. Partially-written files are discarded atomically on the server.",
                        color = Slate400,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            }
        }

        // Local Storage Management Card (Clear Local Storage)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Local Storage Management",
                        color = Slate100,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    )
                    IconButton(
                        onClick = { viewModel.refreshLocalFolders() },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            tint = Slate400,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Text(
                    text = "Select a local folder on your phone to inspect space used and delete captures to free up storage.",
                    color = Slate400,
                    fontSize = 12.sp
                )

                if (localFolders.isEmpty()) {
                    Text(
                        text = "No local captures found in phone storage.",
                        color = Slate400,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                } else {
                    // Folder Selector Dropdown Box
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedCard(
                            onClick = { folderDropdownExpanded = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.outlinedCardColors(containerColor = Slate900),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = null,
                                        tint = Amber500,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column {
                                        Text(
                                            text = selectedFolder?.displayName ?: "Select folder",
                                            color = Slate100,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp
                                        )
                                        if (selectedFolder != null) {
                                            Text(
                                                text = "${selectedFolder.fileCount} photos • ${formatStorageBytes(selectedFolder.totalSizeBytes)}",
                                                color = Slate400,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "Dropdown",
                                    tint = Slate400
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = folderDropdownExpanded,
                            onDismissRequest = { folderDropdownExpanded = false },
                            modifier = Modifier.background(Slate800)
                        ) {
                            localFolders.forEach { folder ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(folder.displayName, color = Slate100, fontWeight = FontWeight.Medium)
                                            Text(
                                                "${folder.fileCount} photos • ${formatStorageBytes(folder.totalSizeBytes)}",
                                                color = Slate400,
                                                fontSize = 11.sp
                                            )
                                        }
                                    },
                                    onClick = {
                                        selectedFolderId = folder.id
                                        folderDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Button to Clear Selected Folder
                    Button(
                        onClick = { showClearDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Rose500),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Clear Local Storage (${selectedFolder?.fileCount ?: 0} photos)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Phone Battery Saver & USB Power Management Card (Collapsible, Minimized by Default, at Bottom)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showBatteryGuide = !showBatteryGuide },
            colors = CardDefaults.cardColors(containerColor = Slate800),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Slate700)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.BatteryChargingFull,
                            contentDescription = null,
                            tint = Emerald500,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Phone Battery & USB Power",
                                color = Slate100,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            if (!showBatteryGuide) {
                                Text(
                                    text = "Sony USB power supply guide (tap to expand)",
                                    color = Slate400,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                    IconButton(onClick = { showBatteryGuide = !showBatteryGuide }) {
                        Icon(
                            imageVector = if (showBatteryGuide) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (showBatteryGuide) "Collapse" else "Expand",
                            tint = Slate400
                        )
                    }
                }

                AnimatedVisibility(visible = showBatteryGuide) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Prevent the Sony camera from draining phone battery over the USB-C cable:",
                            color = Slate300,
                            fontSize = 13.sp
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Slate900.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .offset(y = 6.dp)
                                        .background(Emerald500, CircleShape)
                                )
                                Text(
                                    text = "Step 1: On your camera, press MENU.",
                                    color = Slate200,
                                    fontSize = 12.sp
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .offset(y = 6.dp)
                                        .background(Emerald500, CircleShape)
                                )
                                Text(
                                    text = "Step 2: Go to Setup (yellow briefcase 💼) → Page 4/5.",
                                    color = Slate200,
                                    fontSize = 12.sp
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .offset(y = 6.dp)
                                        .background(Emerald500, CircleShape)
                                )
                                Text(
                                    text = "Step 3: Set [USB Power Supply] to \"Off\".",
                                    color = Emerald400,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Text(
                            text = "💡 With this setting Off, the camera runs exclusively on its own internal battery and will not draw charging current from your phone, preserving your phone's battery life throughout full event shoots.",
                            color = Slate400,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }

        // Screen-Off & Background Shooting Guide Card (Collapsible, Minimized by Default)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showBackgroundGuide = !showBackgroundGuide },
            colors = CardDefaults.cardColors(containerColor = Slate800),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Slate700)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ScreenLockPortrait,
                            contentDescription = null,
                            tint = Blue400,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Screen-Off & Background Shooting",
                                color = Slate100,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            if (!showBackgroundGuide) {
                                Text(
                                    text = "Background tether & sleep guide (tap to expand)",
                                    color = Slate400,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                    IconButton(onClick = { showBackgroundGuide = !showBackgroundGuide }) {
                        Icon(
                            imageVector = if (showBackgroundGuide) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (showBackgroundGuide) "Collapse" else "Expand",
                            tint = Slate400
                        )
                    }
                }

                AnimatedVisibility(visible = showBackgroundGuide) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "FastUp runs a continuous Foreground Service and holds a CPU WakeLock so photo tethering and auto-upload continue seamlessly while your phone's screen is off or in your pocket.",
                            color = Slate300,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Slate900.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .offset(y = 6.dp)
                                        .background(Blue400, CircleShape)
                                )
                                Text(
                                    text = "Step 1: Set App Battery to \"Unrestricted\" in Phone Settings → Apps → FastUp → Battery (prevents Android / One UI from sleeping the tethering service).",
                                    color = Slate200,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .offset(y = 6.dp)
                                        .background(Blue400, CircleShape)
                                )
                                Text(
                                    text = "Step 2: Allow Background Mobile Data under Apps → FastUp → Mobile Data (ensures uploads continue over cellular when screen is locked).",
                                    color = Slate200,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .offset(y = 6.dp)
                                        .background(Blue400, CircleShape)
                                )
                                Text(
                                    text = "Step 3: Keep USB connected — once tethered, you can turn off the screen. Photos transfer & upload in the background.",
                                    color = Blue400,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 16.sp
                                )
                            }
                        }

                        Button(
                            onClick = {
                                try {
                                    val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                    context.startActivity(intent)
                                } catch (_: Exception) {}
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Slate700),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp), tint = Slate200)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open App System Settings", color = Slate200, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Text(
                            text = "💡 Tip: If the USB cable is disconnected while the screen is off, Android security will require unlocking your phone once upon reconnect to grant USB access.",
                            color = Slate400,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }

        // Technical Logs Section
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = Blue400,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Diagnostics & Logs",
                            color = Slate100,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = "Inspect real-time technical events: server connections, upload initiation, progress, completion status, camera events, and network errors.",
                    color = Slate400,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Auto-Reconnect on Stuck Buffer",
                            color = Slate200,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Reset USB camera session if RAM retirement (0xC202) stalls for 12s",
                            color = Slate400,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                    Switch(
                        checked = autoReconnectStuckBuffer,
                        onCheckedChange = { enabled ->
                            autoReconnectStuckBuffer = enabled
                            context.getSharedPreferences("fastup_settings", android.content.Context.MODE_PRIVATE)
                                .edit()
                                .putBoolean("auto_reconnect_stuck_buffer", enabled)
                                .apply()
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Slate100,
                            checkedTrackColor = Blue500,
                            uncheckedThumbColor = Slate400,
                            uncheckedTrackColor = Slate700
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Log Retention",
                        color = Slate300,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(3, 7, 14, 30).forEach { days ->
                            val selected = logRetentionDays == days
                            Box(
                                modifier = Modifier
                                    .background(
                                        color = if (selected) Blue500.copy(alpha = 0.25f) else Slate700,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .clickable {
                                        logRetentionDays = days
                                        com.fastup.util.AppLogger.setRetentionDays(context, days)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "${days}d",
                                    color = if (selected) Blue400 else Slate300,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = { showLogsDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Slate700),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = Slate200
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "View Logs",
                        color = Slate200,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Confirmation Dialog for Clearing Local Storage
        if (showClearDialog && selectedFolder != null) {
            AlertDialog(
                onDismissRequest = { showClearDialog = false },
                title = {
                    Text(text = "Clear Local Photos?", color = Slate100, fontWeight = FontWeight.Bold)
                },
                text = {
                    Text(
                        text = "Are you sure you want to permanently delete ${selectedFolder.fileCount} photo(s) (${formatStorageBytes(selectedFolder.totalSizeBytes)}) from '${selectedFolder.displayName}'?\n\nThis will free up phone storage and remove them from the upload queue.",
                        color = Slate300,
                        fontSize = 14.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val folderToDelete = selectedFolder.id
                            val folderName = selectedFolder.displayName
                            showClearDialog = false
                            viewModel.clearLocalStorage(folderToDelete) { success ->
                                if (success) {
                                    Toast.makeText(context, "Cleared $folderName from storage!", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Failed to clear local storage", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Rose500)
                    ) {
                        Text("Delete Permanently")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showClearDialog = false }) {
                        Text("Cancel", color = Slate400)
                    }
                },
                containerColor = Slate800,
                shape = RoundedCornerShape(16.dp)
            )
        }

        // Pair via 6-Digit OTP Dialog
        if (showPairDialog) {
            AlertDialog(
                onDismissRequest = { if (!isPairing) showPairDialog = false },
                title = {
                    Text("Pair via 6-Digit Code", color = Slate100, fontWeight = FontWeight.Bold)
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "Enter the 6-digit OTP code generated in HelloMyPhotos Settings:",
                            color = Slate300,
                            fontSize = 13.sp
                        )

                        OutlinedTextField(
                            value = pairServerUrl,
                            onValueChange = {
                                pairServerUrl = it
                                pairErrorMessage = null
                                viewModel.testServerReachability(it)
                            },
                            label = { Text("Server URL") },
                            placeholder = { Text("http://192.168.1.50:8000") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = { viewModel.testServerReachability(pairServerUrl) }
                                ) {
                                    if (isTestingOtpConnection) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Blue400, strokeWidth = 2.dp)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Test connection",
                                            tint = Blue400,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Blue500,
                                unfocusedBorderColor = Slate600,
                                focusedTextColor = Slate100,
                                unfocusedTextColor = Slate100
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        val (probeText, probeBg, probeColor) = when {
                            isTestingOtpConnection -> Triple("Testing connection...", Blue500.copy(alpha = 0.15f), Blue400)
                            otpDialogServerPing?.isSuccess == true -> Triple("● Server Reachable & Ready", Emerald500.copy(alpha = 0.15f), Emerald500)
                            otpDialogServerPing?.isFailure == true -> Triple("● Server Unreachable (Check IP/Wi-Fi)", Rose500.copy(alpha = 0.15f), Rose500)
                            else -> Triple("Testing connection...", Slate600.copy(alpha = 0.2f), Slate400)
                        }

                        Surface(
                            color = probeBg,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isTestingOtpConnection) {
                                    CircularProgressIndicator(modifier = Modifier.size(12.dp), color = probeColor, strokeWidth = 1.5.dp)
                                }
                                Text(
                                    text = probeText,
                                    color = probeColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        if (pairErrorMessage != null) {
                            Surface(
                                color = Rose500.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Rose500.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = Rose500,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = pairErrorMessage!!,
                                        color = Rose500,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = pairOtpCode,
                            onValueChange = {
                                pairErrorMessage = null
                                if (it.length <= 6) pairOtpCode = it.filter { ch -> ch.isDigit() }
                            },
                            label = { Text("6-Digit OTP Code") },
                            placeholder = { Text("123456") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Blue500,
                                unfocusedBorderColor = Slate600,
                                focusedTextColor = Slate100,
                                unfocusedTextColor = Slate100
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (pairOtpCode.length != 6) {
                                pairErrorMessage = "Please enter a 6-digit OTP code."
                                return@Button
                            }
                            isPairing = true
                            pairErrorMessage = null
                            val cleanTargetUrl = pairServerUrl.trim().trimEnd('/')
                            viewModel.serverUrl = cleanTargetUrl
                            urlInput = cleanTargetUrl
                            viewModel.pairWithOtp(cleanTargetUrl, pairOtpCode.trim()) { res ->
                                isPairing = false
                                res.onSuccess { pName ->
                                    showPairDialog = false
                                    pairErrorMessage = null
                                    pairOtpCode = ""
                                    selectedFormat = viewModel.uploadFormat
                                    autoUpload = viewModel.autoUpload
                                    wifiOnly = viewModel.wifiOnly
                                    Toast.makeText(context, "Connected as $pName!", Toast.LENGTH_LONG).show()
                                }.onFailure { err ->
                                    val msg = err.message ?: "Pairing failed"
                                    pairErrorMessage = msg
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Blue500),
                        enabled = !isPairing && pairOtpCode.length == 6
                    ) {
                        if (isPairing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Slate100, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Connecting...")
                        } else {
                            Text("Connect")
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showPairDialog = false },
                        enabled = !isPairing
                    ) {
                        Text("Cancel", color = Slate400)
                    }
                },
                containerColor = Slate800,
                shape = RoundedCornerShape(16.dp)
            )
        }

        // Technical Logs Modal Dialog
        if (showLogsDialog) {
            LogViewerDialog(
                onDismiss = { showLogsDialog = false }
            )
        }
    }
}

private fun formatStorageBytes(bytes: Long): String {
    return when {
        bytes >= 1024L * 1024L * 1024L -> String.format("%.2f GB", bytes.toDouble() / (1024 * 1024 * 1024))
        bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes.toDouble() / (1024 * 1024))
        bytes >= 1024L -> String.format("%.0f KB", bytes.toDouble() / 1024)
        else -> "$bytes B"
    }
}
