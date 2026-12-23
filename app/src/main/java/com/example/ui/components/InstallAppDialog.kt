package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.StoreSettings
import com.example.util.AppInstallShareHelper
import com.example.util.WhatsAppHelper

@Composable
fun InstallAppDialog(
    settings: StoreSettings,
    isAdmin: Boolean,
    onDismiss: () -> Unit,
    onOpenAdminStore: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val hasDownloadLink = AppInstallShareHelper.isValidHttpsUrl(settings.appDownloadUrl)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.ic_kundan_logo),
                    contentDescription = "Kundan Cafe & Bakery logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text("Install & Share App", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = settings.businessName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (hasDownloadLink) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Install Link Ready",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = settings.appDownloadUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Button(
                        onClick = {
                            AppInstallShareHelper.openInstallLink(context, settings.appDownloadUrl)
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_open_install_link")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Open install link", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Download / Install Link")
                    }

                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(settings.appDownloadUrl.trim()))
                            onNotify("Install link copied!")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy install link", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Copy Download Link")
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "No APK / Play Store link added yet",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (isAdmin) {
                                    "Add your hosted APK or Google Play link in Admin → Store Settings so customers can install directly from here."
                                } else {
                                    "Share ${settings.businessName} details with friends or message the owner on WhatsApp for the latest app link."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (isAdmin) {
                        Button(
                            onClick = {
                                onDismiss()
                                onOpenAdminStore()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dialog_configure_install_link")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = "Set install link", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Set App Link in Admin")
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        val shareText = AppInstallShareHelper.buildShareText(settings)
                        WhatsAppHelper.openOwnerWhatsApp(
                            context = context,
                            ownerPhone = settings.phone,
                            message = shareText,
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_share_whatsapp"),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.tertiary),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f))
                ) {
                    Icon(Icons.Rounded.Chat, contentDescription = "Send on WhatsApp", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Send via WhatsApp")
                }

                OutlinedButton(
                    onClick = {
                        AppInstallShareHelper.shareAppSystemSheet(context, settings)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_share_system")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share app", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share App Details")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
