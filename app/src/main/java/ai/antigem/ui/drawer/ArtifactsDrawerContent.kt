package ai.antigem.ui.drawer

import android.content.Context
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import ai.antigem.data.clipboard.SafeClipboard
import ai.antigem.data.daemon.IdeApiClient
import ai.antigem.domain.model.ArtifactSnapshot
import ai.antigem.theme.ClaudeTerracotta
import ai.antigem.theme.GeminiBlue
import ai.antigem.theme.QuotaGreen
import ai.antigem.ui.components.ArtifactDownloadHelper
import ai.antigem.ui.components.FullScreenImageDialog
import ai.antigem.ui.components.LiquidGlassSurface
import ai.antigem.ui.components.LocalFileLinkHandler
import ai.antigem.ui.components.LocalSnackbarHostState
import ai.antigem.ui.components.a11yMinTouchTarget
import ai.antigem.ui.components.rememberTalkBackOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import ai.antigem.i18n.L
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

@Composable
fun ArtifactsDrawerContent(
    artifacts: List<ArtifactSnapshot>,
    onClose: () -> Unit,
    onApproveOrProceed: ((ArtifactSnapshot) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = LocalSnackbarHostState.current
    val fileLinkHandler = LocalFileLinkHandler.current
    val talkBackOn = rememberTalkBackOn()

    var selectedImageForPreview by remember { mutableStateOf<ArtifactSnapshot?>(null) }
    var selectedDocForPreview by remember { mutableStateOf<ArtifactSnapshot?>(null) }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(ClaudeTerracotta.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Layers,
                    contentDescription = null,
                    tint = ClaudeTerracotta,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.semantics(mergeDescendants = true) { heading() }
                ) {
                    Text(
                        text = L.drawer.artifactsDrawer.artifacts,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ClaudeTerracotta.copy(alpha = 0.18f),
                        border = BorderStroke(0.8.dp, ClaudeTerracotta.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "${artifacts.size}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ClaudeTerracotta,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = L.drawer.artifactsDrawer.generatedFilesPlansMedia,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier.a11yMinTouchTarget(talkBackOn).size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = L.common.close,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        HorizontalDivider(
            thickness = 0.8.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        )

        // Artifacts List or Empty State
        if (artifacts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FolderOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = L.drawer.artifactsDrawer.noArtifactsGeneratedYet,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = L.drawer.artifactsDrawer.plansWalkthroughsAndGeneratedImagesWill,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(artifacts, key = { it.absoluteUri.ifBlank { it.name } }) { artifact ->
                    ArtifactCardItem(
                        artifact = artifact,
                        talkBackOn = talkBackOn,
                        onOpen = {
                            if (isImageArtifact(artifact)) {
                                selectedImageForPreview = artifact
                            } else {
                                selectedDocForPreview = artifact
                            }
                        },
                        onDownload = {
                            ArtifactDownloadHelper.downloadArtifact(
                                context = context,
                                artifact = artifact,
                                coroutineScope = coroutineScope,
                                snackbarHostState = snackbarHostState
                            )
                        }
                    )
                }
            }
        }
    }

    // Full-screen Image Viewer
    selectedImageForPreview?.let { imgArtifact ->
        FullScreenImageDialog(
            imageUrl = imgArtifact.absoluteUri.ifBlank { imgArtifact.name },
            title = imgArtifact.name,
            onDismiss = { selectedImageForPreview = null }
        )
    }

    // Liquid Glass Artifact Preview Bottom Sheet (Plans, Walkthroughs, Reports) with Approve / Proceed CTA
    selectedDocForPreview?.let { docArtifact ->
        ArtifactPreviewBottomSheet(
            artifact = docArtifact,
            onOpenInIde = {
                val uri = docArtifact.absoluteUri.ifBlank { docArtifact.name }
                selectedDocForPreview = null
                fileLinkHandler.onOpenFile(uri)
            },
            onApproveOrProceed = onApproveOrProceed?.let { approve ->
                {
                    selectedDocForPreview = null
                    approve(docArtifact)
                }
            },
            onDismiss = { selectedDocForPreview = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArtifactPreviewBottomSheet(
    artifact: ArtifactSnapshot,
    onOpenInIde: () -> Unit,
    onApproveOrProceed: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isPlan = artifact.name.contains("plan", ignoreCase = true) ||
        artifact.absoluteUri.contains("plan", ignoreCase = true) ||
        artifact.requestFeedback
    var content by remember(artifact.absoluteUri, artifact.name) { mutableStateOf<String?>(null) }
    var loading by remember(artifact.absoluteUri, artifact.name) { mutableStateOf(true) }

    LaunchedEffect(artifact.absoluteUri, artifact.name) {
        loading = true
        val cleanPath = artifact.absoluteUri.removePrefix("file://").ifBlank { artifact.name }
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val localFile = File(cleanPath)
                if (localFile.isFile && localFile.canRead() && localFile.length() <= 512_000L) {
                    localFile.readText()
                } else {
                    IdeApiClient.readFile(cleanPath)
                }
            }.getOrNull()
        }
        content = loaded?.takeIf { it.isNotBlank() } ?: artifact.summary.ifBlank { "Preview unavailable — open in IDE to view full file." }
        loading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                tint = MaterialTheme.colorScheme.surfaceContainerHigh,
                accentColor = if (isPlan) ClaudeTerracotta else GeminiBlue,
                useBackdropBlur = false
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = artifact.name.substringAfterLast('/').ifBlank { "Artifact" },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (artifact.summary.isNotBlank()) {
                            Text(
                                text = artifact.summary,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            content?.let {
                                SafeClipboard.copy(context, artifact.name.ifBlank { "Artifact" }, it)
                            }
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = L.common.copy, modifier = Modifier.size(17.dp))
                    }
                    IconButton(
                        onClick = onOpenInIde,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = L.common.open, modifier = Modifier.size(17.dp))
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 380.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            ) {
                if (loading) {
                    Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp, color = ClaudeTerracotta)
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        Text(
                            text = content.orEmpty(),
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onOpenInIde,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open in IDE", fontSize = 13.sp)
                }
                if (onApproveOrProceed != null && isPlan) {
                    Button(
                        onClick = onApproveOrProceed,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = QuotaGreen),
                        modifier = Modifier.weight(1.2f)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Approve & Proceed", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtifactCardItem(
    artifact: ArtifactSnapshot,
    talkBackOn: Boolean,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isImage = isImageArtifact(artifact)
    val isPlan = artifact.name.contains("plan", ignoreCase = true) || artifact.absoluteUri.contains("plan", ignoreCase = true)
    val isWalkthrough = artifact.name.contains("walkthrough", ignoreCase = true) || artifact.absoluteUri.contains("walkthrough", ignoreCase = true)

    val displayTitle = if (isPlan) {
        L.drawer.artifactsDrawer.implementationPlan
    } else if (isWalkthrough) {
        L.drawer.artifactsDrawer.walkthrough
    } else if (artifact.name.isNotBlank()) {
        val clean = artifact.name.substringAfterLast("/").replace("_", " ").replace("-", " ")
        clean.split(" ").filter { it.isNotBlank() }.joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
    } else {
        artifact.absoluteUri.substringAfterLast("/")
    }

    val subtitle = if (artifact.name.isNotBlank()) {
        artifact.name.substringAfterLast("/")
    } else {
        artifact.absoluteUri.substringAfterLast("/")
    }

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClickLabel = L.common.open) { onOpen() },
        shape = RoundedCornerShape(14.dp),
        tint = MaterialTheme.colorScheme.surfaceContainerHigh,
        accentColor = when {
            isPlan || artifact.requestFeedback -> ClaudeTerracotta
            isWalkthrough -> GeminiBlue
            else -> Color.Unspecified
        },
        useBackdropBlur = false
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Leading Thumbnail / Icon
                if (isImage) {
                    val rawUri = artifact.absoluteUri.ifBlank { artifact.name }
                    val resolvedModel = if (rawUri.startsWith("file://")) File(rawUri.removePrefix("file://")) else rawUri
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(resolvedModel)
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    val (icon, bgTint, iconTint) = when {
                        isPlan -> Triple(Icons.Outlined.AutoAwesome, ClaudeTerracotta.copy(alpha = 0.16f), ClaudeTerracotta)
                        isWalkthrough -> Triple(Icons.Outlined.Description, GeminiBlue.copy(alpha = 0.16f), GeminiBlue)
                        else -> Triple(Icons.AutoMirrored.Outlined.InsertDriveFile, ai.antigem.theme.AppColors.accentTeal.copy(alpha = 0.16f), ai.antigem.theme.AppColors.accentTeal)
                    }
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(bgTint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                // Title and Subtitle
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayTitle,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank() && subtitle != displayTitle) {
                        Text(
                            text = subtitle,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Download Button
                IconButton(
                    onClick = onDownload,
                    modifier = Modifier
                        .a11yMinTouchTarget(talkBackOn)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = L.drawer.artifactsDrawer.downloadNameToDownloads(displayTitle),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            // Summary box if present
            if (artifact.summary.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = artifact.summary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}

private fun isImageArtifact(artifact: ArtifactSnapshot): Boolean {
    val str = "${artifact.name} ${artifact.absoluteUri}".lowercase()
    return str.endsWith(".png") || str.endsWith(".jpg") || str.endsWith(".jpeg") ||
            str.endsWith(".webp") || str.endsWith(".gif") || str.endsWith(".bmp") ||
            str.contains(".png?") || str.contains(".jpg?") || str.contains(".jpeg?")
}
