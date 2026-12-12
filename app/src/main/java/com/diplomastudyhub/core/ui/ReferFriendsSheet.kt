package com.diplomastudyhub.core.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.theme.AmberScale
import com.diplomastudyhub.core.theme.CyanScale
import com.diplomastudyhub.core.theme.EmeraldScale
import com.diplomastudyhub.core.theme.IndigoScale
import com.diplomastudyhub.core.theme.LocalDesignGradients
import com.diplomastudyhub.core.util.ReferralShareManager
import com.diplomastudyhub.core.util.ReferralShareResult
import com.example.R
import kotlinx.coroutines.delay

/**
 * Compact, high-contrast referral card for Student Home, Student Profile, and Staff Profile.
 * Offers direct one-tap WhatsApp sharing, link copying, and opening the full multi-channel invite sheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReferFriendsCard(
    user: UserProfile,
    githubRepoSlug: String,
    branchLabel: String = "",
    onOpenFullSheet: () -> Unit,
    onFeedback: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val payload = remember(user.uid, user.displayName, user.courseName, githubRepoSlug, branchLabel) {
        ReferralShareManager.buildPayload(
            user = user,
            githubRepoSlug = githubRepoSlug,
            branchLabel = branchLabel,
        )
    }
    var recentlyCopied by remember { mutableStateOf(false) }

    LaunchedEffect(recentlyCopied) {
        if (recentlyCopied) {
            delay(2000L)
            recentlyCopied = false
        }
    }

    GlassSurfaceCard(
        shape = RoundedCornerShape(20.dp),
        contentPadding = 16.dp,
        modifier = modifier.testTag("refer_friends_card"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(EmeraldScale.S600, CyanScale.S500))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.CardGiftcard,
                        contentDescription = stringResource(R.string.cd_refer_friends),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.refer_friends_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.refer_friends_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    color = EmeraldScale.S500.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        text = payload.referralCode,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldScale.S600,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = {
                        val result = ReferralShareManager.shareViaWhatsApp(context, payload)
                        if (result == ReferralShareResult.FAILED) {
                            onFeedback("Unable to open WhatsApp right now.")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldScale.S600,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("refer_whatsapp_quick_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.refer_via_whatsapp),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        if (payload.shareUrl.isBlank()) {
                            onFeedback("Download link not configured yet — set GitHub Repo in Admin Settings.")
                            return@OutlinedButton
                        }
                        val res = ReferralShareManager.copyToClipboard(context, "Diploma Study Hub Download Link", payload.shareUrl)
                        if (res == ReferralShareResult.COPIED) {
                            recentlyCopied = true
                            onFeedback("Direct APK download link copied!")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("refer_copy_quick_button"),
                ) {
                    AnimatedContent(
                        targetState = recentlyCopied,
                        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) },
                        label = "copy_icon_anim",
                    ) { copied ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(if (copied) stringResource(R.string.refer_copied) else stringResource(R.string.refer_copy_link))
                        }
                    }
                }

                OutlinedButton(
                    onClick = onOpenFullSheet,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("refer_more_options_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.refer_more_apps))
                }
            }
        }
    }
}

/**
 * Full multi-channel Refer to Friends dialog with personal invite code, shareable download link,
 * WhatsApp, Telegram, SMS, Copy Link, and Android system Share Sheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReferFriendsDialog(
    user: UserProfile,
    githubRepoSlug: String,
    branchLabel: String = "",
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val gradients = LocalDesignGradients.current
    val payload = remember(user.uid, user.displayName, user.courseName, githubRepoSlug, branchLabel) {
        ReferralShareManager.buildPayload(
            user = user,
            githubRepoSlug = githubRepoSlug,
            branchLabel = branchLabel,
        )
    }
    var linkCopied by remember { mutableStateOf(false) }
    var codeCopied by remember { mutableStateOf(false) }

    LaunchedEffect(linkCopied) {
        if (linkCopied) {
            delay(2000L)
            linkCopied = false
        }
    }
    LaunchedEffect(codeCopied) {
        if (codeCopied) {
            delay(2000L)
            codeCopied = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, gradients.cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 520.dp)
                .testTag("refer_friends_dialog"),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Gradient header banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(EmeraldScale.S600, IndigoScale.S600)))
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CardGiftcard,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.refer_friends_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("refer_dialog_close_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close",
                                    tint = Color.White,
                                )
                            }
                        }
                        Text(
                            text = "Share Diploma Study Hub with classmates and polytechnic groups so everyone gets verified notes & question papers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Personal invite code pill
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(1.dp, gradients.cardBorder, RoundedCornerShape(14.dp))
                            .clickable {
                                if (ReferralShareManager.copyToClipboard(context, "Invite Code", payload.referralCode) == ReferralShareResult.COPIED) {
                                    codeCopied = true
                                    onFeedback("Invite code ${payload.referralCode} copied!")
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("refer_code_copy_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "YOUR INVITE CODE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = payload.referralCode,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (codeCopied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                contentDescription = "Copy invite code",
                                tint = if (codeCopied) EmeraldScale.S600 else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (codeCopied) "Copied" else "Copy",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (codeCopied) EmeraldScale.S600 else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    // Download share link box
                    if (payload.shareUrl.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                .border(1.dp, gradients.cardBorder, RoundedCornerShape(14.dp))
                                .clickable {
                                    if (ReferralShareManager.copyToClipboard(context, "Diploma Study Hub Link", payload.shareUrl) == ReferralShareResult.COPIED) {
                                        linkCopied = true
                                        onFeedback("Download link copied!")
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("refer_link_copy_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "DIRECT APK DOWNLOAD LINK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = payload.shareUrl,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Surface(
                                color = if (linkCopied) EmeraldScale.S500.copy(alpha = 0.15f) else MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = if (linkCopied) "Copied!" else "Copy Link",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (linkCopied) EmeraldScale.S600 else MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    // Share channel grid
                    Text(
                        text = "Share Directly Via",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ShareChannelPill(
                            label = "WhatsApp",
                            icon = Icons.AutoMirrored.Filled.Chat,
                            containerColor = EmeraldScale.S600,
                            contentColor = Color.White,
                            onClick = {
                                ReferralShareManager.shareViaWhatsApp(context, payload)
                            },
                            modifier = Modifier.testTag("refer_dialog_whatsapp_button"),
                        )
                        ShareChannelPill(
                            label = "Telegram",
                            icon = Icons.AutoMirrored.Filled.Send,
                            containerColor = CyanScale.S600,
                            contentColor = Color.White,
                            onClick = {
                                ReferralShareManager.shareViaTelegram(context, payload)
                            },
                            modifier = Modifier.testTag("refer_dialog_telegram_button"),
                        )
                        ShareChannelPill(
                            label = "SMS",
                            icon = Icons.Filled.Sms,
                            containerColor = AmberScale.S600,
                            contentColor = Color.White,
                            onClick = {
                                ReferralShareManager.shareViaSms(context, payload)
                            },
                            modifier = Modifier.testTag("refer_dialog_sms_button"),
                        )
                        ShareChannelPill(
                            label = if (linkCopied) "Copied!" else "Copy Link",
                            icon = if (linkCopied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClick = {
                                if (payload.shareUrl.isBlank()) {
                                    onFeedback("Download link not configured yet — set GitHub Repo in Admin Settings.")
                                    return@ShareChannelPill
                                }
                                if (ReferralShareManager.copyToClipboard(context, "Diploma Study Hub Download Link", payload.shareUrl) == ReferralShareResult.COPIED) {
                                    linkCopied = true
                                    onFeedback("Direct APK download link copied!")
                                }
                            },
                            modifier = Modifier.testTag("refer_dialog_copy_button"),
                        )
                    }

                    GradientButton(
                        text = "Share via Other Apps",
                        icon = Icons.Filled.Share,
                        onClick = {
                            ReferralShareManager.shareViaSystemChooser(context, payload)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("refer_dialog_system_share_button"),
                    )
                }
            }
        }
    }
}

@Composable
private fun ShareChannelPill(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
            )
        }
    }
}
