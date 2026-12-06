package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CyberViolet
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ImperialGoldBright
import com.example.ui.theme.ImperialObsidian
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianGoldGlass
import com.example.ui.theme.OnRoyalGold
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCrimson

@Composable
fun ZipDecoderScreen(
  state: ZipDecoderUiState,
  neonEdgeBrush: Brush,
  onPickLocalZip: (Uri, (String, String) -> Unit) -> Unit,
  onPasswordChange: (String) -> Unit,
  onToggleAutoSave: (Boolean) -> Unit,
  onReDecode: ((String, String) -> Unit) -> Unit,
  onSelectEntry: (Int) -> Unit,
  onSaveToDownloads: ((String, String) -> Unit) -> Unit,
  onWriteToSafUri: (Uri) -> Unit,
  onClear: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler { onBack() }
  val context = LocalContext.current
  var showPassword by remember { mutableStateOf(false) }
  val copiedMsg = stringResource(R.string.zip_decoder_copied)

  val safCreateLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("text/x-python"),
  ) { uri: Uri? ->
    if (uri != null) {
      onWriteToSafUri(uri)
    }
  }

  val launchSafSave: (String, String) -> Unit = { suggestedName, _ ->
    safCreateLauncher.launch(suggestedName.ifBlank { "main.py" })
  }

  val zipPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri: Uri? ->
    if (uri != null) {
      onPickLocalZip(uri, launchSafSave)
    }
  }

  Scaffold(
    modifier = Modifier
      .fillMaxSize()
      .testTag("zip_decoder_screen"),
    containerColor = ImperialObsidian,
    contentWindowInsets = WindowInsets.safeDrawing,
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(
              Color(0xFF0A0D18),
              Color(0xFF050811),
              Color(0xFF0A0703),
            ),
          ),
        )
        .padding(innerPadding),
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 760.dp)
          .align(Alignment.TopCenter)
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Top Header Bar
        Surface(
          color = ObsidianGoldGlass,
          shape = RoundedCornerShape(16.dp),
          shadowElevation = 10.dp,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.4.dp, neonEdgeBrush, RoundedCornerShape(16.dp)),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f),
            ) {
              IconButton(
                onClick = onBack,
                modifier = Modifier
                  .size(48.dp)
                  .testTag("zip_decoder_back_button"),
              ) {
                Icon(
                  imageVector = AppIcons.ArrowBack,
                  contentDescription = stringResource(R.string.cd_back),
                  tint = ChampagneGold,
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.zip_decoder_title),
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.3.sp,
                  ),
                  color = ChampagneGold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = stringResource(R.string.zip_decoder_subtitle),
                  style = MaterialTheme.typography.labelSmall,
                  color = ElectricCyan.copy(alpha = 0.88f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            Surface(
              color = RoyalGold.copy(alpha = 0.16f),
              shape = RoundedCornerShape(999.dp),
              border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.6f)),
            ) {
              Text(
                text = "main.py / maine.py",
                fontFamily = JetBrainsMonoFamily,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = ImperialGoldBright,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
              )
            }
          }
        }

        // Scrollable Body
        Column(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          // Archive Picker & Settings Card
          Surface(
            color = Color(0xFF0D1426),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.38f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Button(
                  onClick = {
                    zipPickerLauncher.launch(
                      arrayOf(
                        "application/zip",
                        "application/x-zip-compressed",
                        "application/octet-stream",
                        "*/*",
                      ),
                    )
                  },
                  enabled = !state.isDecoding && !state.isSaving,
                  shape = RoundedCornerShape(12.dp),
                  colors = ButtonDefaults.buttonColors(
                    containerColor = RoyalGold,
                    contentColor = OnRoyalGold,
                  ),
                  contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("zip_decoder_pick_button"),
                ) {
                  if (state.isDecoding) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(18.dp),
                      strokeWidth = 2.dp,
                      color = OnRoyalGold,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Decoding…", fontWeight = FontWeight.ExtraBold)
                  } else {
                    Icon(
                      imageVector = AppIcons.FolderOpen,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = stringResource(R.string.zip_decoder_pick_button),
                      fontWeight = FontWeight.ExtraBold,
                    )
                  }
                }

                if (state.sourceZipName.isNotBlank()) {
                  IconButton(
                    onClick = onClear,
                    enabled = !state.isDecoding && !state.isSaving,
                    modifier = Modifier
                      .size(48.dp)
                      .border(1.dp, SignalCrimson.copy(alpha = 0.45f), CircleShape)
                      .testTag("zip_decoder_clear_button"),
                  ) {
                    Icon(
                      imageVector = AppIcons.DeleteOutline,
                      contentDescription = "Clear selected ZIP",
                      tint = SignalCrimson,
                    )
                  }
                }
              }

              if (state.sourceZipName.isNotBlank()) {
                Surface(
                  color = ElectricCyan.copy(alpha = 0.10f),
                  shape = RoundedCornerShape(10.dp),
                  border = BorderStroke(0.9.dp, ElectricCyan.copy(alpha = 0.35f)),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = state.sourceZipName,
                      fontFamily = JetBrainsMonoFamily,
                      fontSize = 11.5.sp,
                      fontWeight = FontWeight.Bold,
                      color = ElectricCyan,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = formatByteSize(state.sourceSizeBytes),
                      fontFamily = JetBrainsMonoFamily,
                      fontSize = 10.5.sp,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }

              OutlinedTextField(
                value = state.passwordInput,
                onValueChange = onPasswordChange,
                singleLine = true,
                label = { Text(stringResource(R.string.zip_decoder_password_label)) },
                placeholder = { Text(stringResource(R.string.zip_decoder_password_hint)) },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                leadingIcon = {
                  Icon(
                    imageVector = AppIcons.Key,
                    contentDescription = null,
                    tint = if (state.needsPassword) SignalAmber else ElectricCyan,
                  )
                },
                trailingIcon = {
                  IconButton(
                    onClick = { showPassword = !showPassword },
                    modifier = Modifier.size(48.dp),
                  ) {
                    Icon(
                      imageVector = if (showPassword) AppIcons.VisibilityOff else AppIcons.Visibility,
                      contentDescription = if (showPassword) "Hide password" else "Show password",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                },
                colors = OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = if (state.needsPassword) SignalAmber else ElectricCyan,
                  unfocusedBorderColor = if (state.needsPassword) SignalAmber.copy(alpha = 0.7f) else Color(0xFF2B3B5E),
                  focusedTextColor = Color(0xFFF8FAFC),
                  unfocusedTextColor = Color(0xFFE2E8F0),
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("zip_decoder_password_input"),
              )

              if (state.sourceZipBytes.isNotEmpty() && (state.needsPassword || state.passwordInput.isNotBlank())) {
                OutlinedButton(
                  onClick = { onReDecode(launchSafSave) },
                  enabled = !state.isDecoding && !state.isSaving,
                  shape = RoundedCornerShape(12.dp),
                  border = BorderStroke(1.2.dp, ElectricCyan),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricCyan),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("zip_decoder_redecode_button"),
                ) {
                  Icon(
                    imageVector = AppIcons.LockOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = stringResource(R.string.zip_decoder_redecode_button),
                    fontWeight = FontWeight.Bold,
                  )
                }
              }

              // Auto-save switch row
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = stringResource(R.string.zip_decoder_autosave_title),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFF8FAFC),
                  )
                  Text(
                    text = stringResource(R.string.zip_decoder_autosave_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                  checked = state.autoSaveToDownloads,
                  onCheckedChange = onToggleAutoSave,
                  colors = SwitchDefaults.colors(
                    checkedThumbColor = OnRoyalGold,
                    checkedTrackColor = NeonEmerald,
                  ),
                  modifier = Modifier.testTag("zip_decoder_autosave_switch"),
                )
              }
            }
          }

          // Error Banner
          AnimatedVisibility(visible = !state.errorMessage.isNullOrBlank()) {
            Surface(
              color = SignalCrimson.copy(alpha = 0.15f),
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.1.dp, SignalCrimson.copy(alpha = 0.65f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("zip_decoder_error_banner"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = AppIcons.ErrorOutline,
                  contentDescription = null,
                  tint = SignalCrimson,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = state.errorMessage.orEmpty(),
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                  color = Color(0xFFFFD6DE),
                )
              }
            }
          }

          // Status / Saved Banner
          AnimatedVisibility(visible = !state.statusMessage.isNullOrBlank()) {
            val isSaved = !state.savedDownloadsPath.isNullOrBlank()
            val accent = if (isSaved) NeonEmerald else ElectricCyan
            Surface(
              color = accent.copy(alpha = 0.14f),
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.1.dp, accent.copy(alpha = 0.6f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("zip_decoder_status_banner"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = if (isSaved) AppIcons.VerifiedUser else AppIcons.AutoAwesome,
                  contentDescription = null,
                  tint = accent,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = state.statusMessage.orEmpty(),
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                  color = accent,
                )
              }
            }
          }

          // Decoded Entries Selector & Preview
          val selected = state.selectedEntry
          if (selected != null) {
            if (state.decodedEntries.size > 1) {
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  text = "Decoded Python Files (${state.decodedEntries.size})",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = ChampagneGold,
                )
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  state.decodedEntries.forEachIndexed { idx, entry ->
                    val isSel = idx == state.selectedIndex
                    Surface(
                      onClick = { onSelectEntry(idx) },
                      shape = RoundedCornerShape(999.dp),
                      color = if (isSel) RoyalGold.copy(alpha = 0.24f) else Color(0xFF10192D),
                      border = BorderStroke(
                        1.1.dp,
                        if (isSel) ImperialGoldBright else ElectricCyan.copy(alpha = 0.35f),
                      ),
                      modifier = Modifier.heightIn(min = 38.dp),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                      ) {
                        if (entry.isPrimaryTarget) {
                          Icon(
                            imageVector = AppIcons.Star,
                            contentDescription = null,
                            tint = ImperialGoldBright,
                            modifier = Modifier.size(13.dp),
                          )
                        }
                        Text(
                          text = entry.saveFileName,
                          fontFamily = JetBrainsMonoFamily,
                          fontSize = 11.sp,
                          fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.Medium,
                          color = if (isSel) ChampagneGold else Color(0xFFCBD5E1),
                        )
                      }
                    }
                  }
                }
              }
            }

            // Code Preview Card
            Surface(
              color = Color(0xFF070C17),
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.1.dp, RoyalGold.copy(alpha = 0.48f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("zip_decoder_preview_card"),
            ) {
              Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = selected.saveFileName,
                      fontFamily = JetBrainsMonoFamily,
                      fontSize = 13.sp,
                      fontWeight = FontWeight.ExtraBold,
                      color = ImperialGoldBright,
                    )
                    Text(
                      text = "${selected.archivePath} · ${selected.lineCount} lines · ${formatByteSize(selected.decodedBytes.size)}",
                      fontFamily = JetBrainsMonoFamily,
                      fontSize = 10.sp,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Surface(
                    color = CyberViolet.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(0.9.dp, CyberViolet.copy(alpha = 0.65f)),
                  ) {
                    Text(
                      text = selected.unlockLayer,
                      fontFamily = JetBrainsMonoFamily,
                      fontSize = 9.5.sp,
                      fontWeight = FontWeight.Bold,
                      color = Color(0xFFD8B4FE),
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                }

                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 340.dp)
                    .background(Color(0xFF04070E), RoundedCornerShape(10.dp))
                    .border(0.8.dp, Color(0xFF1E2A44), RoundedCornerShape(10.dp))
                    .padding(10.dp)
                    .verticalScroll(rememberScrollState()),
                ) {
                  SelectionContainer {
                    val previewText = remember(selected.decodedText) {
                      if (selected.decodedText.length > 24_000) {
                        selected.decodedText.take(24_000) +
                          "\n\n# … preview truncated (${selected.decodedText.length} chars total — full script saved to Downloads)"
                      } else {
                        selected.decodedText
                      }
                    }
                    Text(
                      text = previewText,
                      fontFamily = JetBrainsMonoFamily,
                      fontSize = 11.sp,
                      lineHeight = 16.sp,
                      color = Color(0xFFD8F3FF),
                    )
                  }
                }
              }
            }
          } else if (!state.isDecoding) {
            // Empty state instructions card
            Surface(
              color = Color(0xFF0B1120),
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.dp, Color(0xFF1F2D4B)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = AppIcons.FolderOpen,
                  contentDescription = null,
                  tint = RoyalGold.copy(alpha = 0.85f),
                  modifier = Modifier.size(34.dp),
                )
                Text(
                  text = "Select a local .zip archive to decode",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = ChampagneGold,
                )
                Text(
                  text = "Supports standard & nested ZIPs, password-protected ZIPs, A9XBD, ARAPP501, ARLOCK01, and PYLOCK01 scripts. Automatically finds main.py or maine.py and saves the decoded file to your Downloads folder.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        // Bottom Save & Copy Actions
        val selectedEntry = state.selectedEntry
        if (selectedEntry != null) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Button(
              onClick = { onSaveToDownloads(launchSafSave) },
              enabled = !state.isSaving && !state.isDecoding,
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = NeonEmerald,
                contentColor = Color(0xFF031A10),
              ),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
              modifier = Modifier
                .weight(1.35f)
                .heightIn(min = 48.dp)
                .testTag("zip_decoder_save_downloads_button"),
            ) {
              if (state.isSaving) {
                CircularProgressIndicator(
                  modifier = Modifier.size(16.dp),
                  strokeWidth = 2.dp,
                  color = Color(0xFF031A10),
                )
              } else {
                Icon(
                  imageVector = AppIcons.Download,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
              }
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = stringResource(R.string.zip_decoder_save_downloads),
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            OutlinedButton(
              onClick = { launchSafSave(selectedEntry.saveFileName, "text/x-python") },
              enabled = !state.isSaving && !state.isDecoding,
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.1.dp, ElectricCyan),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricCyan),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
              modifier = Modifier
                .weight(0.85f)
                .heightIn(min = 48.dp)
                .testTag("zip_decoder_save_as_button"),
            ) {
              Text(
                text = stringResource(R.string.zip_decoder_save_as),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
              )
            }

            OutlinedButton(
              onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText(selectedEntry.saveFileName, selectedEntry.decodedText))
                Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
              },
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.1.dp, RoyalGold.copy(alpha = 0.7f)),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = ChampagneGold),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("zip_decoder_copy_button"),
            ) {
              Icon(
                imageVector = AppIcons.ContentCopy,
                contentDescription = stringResource(R.string.zip_decoder_copy),
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }
  }
}

private fun formatByteSize(bytes: Int): String {
  if (bytes < 1024) return "$bytes B"
  val kb = bytes / 1024.0
  if (kb < 1024.0) return String.format("%.1f KB", kb)
  return String.format("%.2f MB", kb / 1024.0)
}
