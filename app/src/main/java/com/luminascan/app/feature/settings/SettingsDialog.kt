package com.luminascan.app.feature.settings

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.ScreenRotationAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.selection.toggleable
import com.luminascan.app.BuildConfig
import com.luminascan.app.R
import com.luminascan.app.common.AppPrefs
import com.luminascan.app.common.ImageStore
import com.luminascan.app.feature.export.ExportManager
import com.luminascan.app.ui.components.ActionRow
import com.luminascan.app.ui.components.GlassCard
import com.luminascan.app.ui.components.GlassIconButton
import com.luminascan.app.ui.components.GlassTag
import com.luminascan.app.ui.components.GradientButton
import com.luminascan.app.ui.components.consumeTaps
import com.luminascan.app.ui.theme.AccentBlue
import com.luminascan.app.ui.theme.AccentBlueBright
import com.luminascan.app.ui.theme.AccentCyan
import com.luminascan.app.ui.theme.AccentIndigo
import com.luminascan.app.ui.theme.AccentViolet
import com.luminascan.app.ui.theme.DialogScrim
import com.luminascan.app.ui.theme.GlassFillTop
import com.luminascan.app.ui.theme.Ink
import com.luminascan.app.ui.theme.InkSecondary
import com.luminascan.app.ui.theme.InkTertiary
import com.luminascan.app.ui.theme.Success

/**
 * 设置与关于弹窗，展示存储路径、AI 模型与开源许可。
 *
 * @author AI-Generated
 */
@Composable
fun SettingsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { AppPrefs(context) }
    var isAutoCropEnabled by remember { mutableStateOf(prefs.isAutoCropEnabled()) }
    var isLicenseExpanded by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = true
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(DialogScrim)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            val scrimInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                        onClick = onDismiss
                    )
            )
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeight * 0.94f)
                    .consumeTaps(),
                shape = RoundedCornerShape(32.dp),
                tintAlpha = 0.88f
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .size(width = 42.dp, height = 4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Ink.copy(alpha = 0.16f))
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .shadow(14.dp, RoundedCornerShape(16.dp), clip = false, ambientColor = Color(0x66246BFD))
                                .clip(RoundedCornerShape(16.dp))
                                .background(Brush.linearGradient(listOf(AccentBlue, AccentViolet, AccentIndigo))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_title),
                                style = MaterialTheme.typography.headlineMedium.copy(color = Ink),
                                maxLines = 1
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.settings_privacy),
                                style = MaterialTheme.typography.bodySmall.copy(color = Success),
                                maxLines = 1
                            )
                        }
                        GlassIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.common_close),
                            onClick = onDismiss,
                            size = 40.dp,
                            tintAlpha = 0.62f
                        )
                    }
                    Spacer(Modifier.height(20.dp))

                    SectionTitle(stringResource(R.string.settings_storage_title))
                    InnerPanel {
                        ActionRow(
                            icon = Icons.Rounded.Folder,
                            title = stringResource(R.string.settings_original_label),
                            subtitle = ImageStore.originalsDirLabel(context),
                            iconTint = AccentBlue
                        )
                        PanelDivider()
                        ActionRow(
                            icon = Icons.Rounded.PhotoLibrary,
                            title = stringResource(R.string.settings_processed_label),
                            subtitle = ImageStore.processedDirLabel(context),
                            iconTint = AccentViolet
                        )
                        PanelDivider()
                        ActionRow(
                            icon = Icons.Rounded.FileDownload,
                            title = stringResource(R.string.settings_export_label),
                            subtitle = ExportManager.EXPORT_FOLDER_LABEL + " · " +
                                stringResource(R.string.export_destination_hint),
                            iconTint = AccentCyan
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    SectionTitle(stringResource(R.string.settings_preferences_title))
                    InnerPanel {
                        ActionRow(
                            icon = Icons.Rounded.AutoAwesome,
                            title = stringResource(R.string.settings_auto_crop_title),
                            subtitle = stringResource(R.string.settings_auto_crop_desc),
                            iconTint = AccentBlue,
                            trailing = {
                                GlassSwitch(
                                    isChecked = isAutoCropEnabled,
                                    onCheckedChange = { isChecked ->
                                        isAutoCropEnabled = isChecked
                                        prefs.setAutoCropEnabled(isChecked)
                                    }
                                )
                            }
                        )
                        PanelDivider()
                        ActionRow(
                            icon = Icons.Rounded.ScreenRotationAlt,
                            title = stringResource(R.string.settings_pose_title),
                            subtitle = stringResource(R.string.settings_pose_desc),
                            iconTint = AccentCyan
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    SectionTitle(stringResource(R.string.settings_model_title))
                    InnerPanel {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(AccentCyan.copy(alpha = 0.2f), AccentBlue.copy(alpha = 0.16f))
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = AccentBlue,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = stringResource(R.string.settings_model_name),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = Ink,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Success)
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = stringResource(R.string.settings_model_desc),
                                    style = MaterialTheme.typography.bodySmall.copy(color = InkSecondary)
                                )
                                Spacer(Modifier.height(8.dp))
                                GlassTag(
                                    text = stringResource(R.string.settings_model_badge),
                                    icon = Icons.Rounded.Lock,
                                    tint = AccentBlue,
                                    tintAlpha = 0.58f
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    SectionTitle(stringResource(R.string.settings_license_title))
                    InnerPanel {
                        Column(modifier = Modifier.padding(14.dp)) {
                            LicenseRow(
                                icon = Icons.Rounded.Description,
                                text = stringResource(R.string.settings_license_app),
                                tint = AccentBlue
                            )
                            LicenseRow(
                                icon = Icons.Rounded.AutoAwesome,
                                text = stringResource(R.string.settings_license_model),
                                tint = AccentViolet
                            )
                            if (isLicenseExpanded) {
                                LicenseRow(
                                    icon = Icons.Rounded.Lock,
                                    text = stringResource(R.string.settings_license_ort),
                                    tint = AccentCyan
                                )
                                LicenseRow(
                                    icon = Icons.Rounded.Description,
                                    text = stringResource(R.string.settings_license_font),
                                    tint = AccentIndigo
                                )
                                LicenseRow(
                                    icon = Icons.Rounded.Description,
                                    text = stringResource(R.string.settings_license_compose),
                                    tint = AccentBlue
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(
                                    if (isLicenseExpanded) R.string.settings_license_less else R.string.settings_license_more
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = AccentBlue,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { isLicenseExpanded = !isLicenseExpanded }
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.labelMedium.copy(color = InkSecondary),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = stringResource(R.string.settings_build_note),
                        style = MaterialTheme.typography.bodySmall.copy(color = InkTertiary),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(16.dp))
                    GradientButton(
                        text = stringResource(R.string.common_done),
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            color = InkSecondary,
            fontWeight = FontWeight.Bold
        ),
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
    )
}

@Composable
private fun InnerPanel(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(GlassFillTop.copy(alpha = 0.48f))
            .border(1.dp, GlassFillTop.copy(alpha = 0.82f), RoundedCornerShape(22.dp))
    ) {
        content()
    }
}

@Composable
private fun PanelDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(1.dp)
            .background(Ink.copy(alpha = 0.07f))
    )
}

@Composable
private fun LicenseRow(icon: ImageVector, text: String, tint: Color) {
    Row(
        modifier = Modifier.padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(
                color = Ink,
                fontWeight = FontWeight.Medium
            ),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun GlassSwitch(isChecked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val thumbOffset by animateDpAsState(
        targetValue = if (isChecked) 25.dp else 3.dp,
        animationSpec = tween(durationMillis = 180),
        label = "glass_switch"
    )
    Box(
        modifier = Modifier
            .size(width = 52.dp, height = 30.dp)
            .clip(RoundedCornerShape(50))
            .background(
                if (isChecked) {
                    Brush.horizontalGradient(listOf(AccentBlue, AccentBlueBright))
                } else {
                    Brush.horizontalGradient(listOf(Ink.copy(alpha = 0.20f), Ink.copy(alpha = 0.12f)))
                }
            )
            .toggleable(
                value = isChecked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .align(Alignment.CenterStart)
                .size(24.dp)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}
