package ai.antigem.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.antigem.data.remote.SlashCommandItem
import ai.antigem.theme.QuotaGreen
import ai.antigem.ui.components.AgyAccent
import ai.antigem.ui.components.LiquidGlassSurface
import ai.antigem.ui.components.pressSpringScale
import ai.antigem.ui.components.rememberReducedMotion
import ai.antigem.theme.ClaudeTerracotta
import ai.antigem.i18n.L

private data class SlashGroup(val title: String, val icon: ImageVector, val color: Color)

private fun groupOf(type: String): SlashGroup = when (type) {
    "app" -> SlashGroup(L.chat.slashCommandOverlay.opensInTheApp, Icons.AutoMirrored.Outlined.OpenInNew, AgyAccent)
    "command" -> SlashGroup(L.chat.slashCommandOverlay.commands, Icons.Outlined.Terminal, ClaudeTerracotta)
    "custom" -> SlashGroup(L.chat.slashCommandOverlay.customCommands, Icons.Outlined.AutoAwesome, ClaudeTerracotta)
    "plugin" -> SlashGroup(L.chat.slashCommandOverlay.customAntigemPlugins, Icons.Outlined.Extension, AgyAccent)
    else -> SlashGroup(L.chat.slashCommandOverlay.skillsPlugins, Icons.Outlined.Extension, QuotaGreen)
}

/**
 * The `/` command picker above the input: commands grouped by kind, each with its argument hint and description.
 * [runsOnTap] tells whether a tap runs the command right away (shown as "runs") or puts it in the input.
 */
@Composable
fun SlashCommandOverlay(
    items: List<SlashCommandItem>,
    query: String,
    runsOnTap: (SlashCommandItem) -> Boolean,
    onPick: (SlashCommandItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    var selectedFilter by remember { mutableStateOf<String?>(null) }
    val order = remember { listOf("command", "app", "custom", "plugin") }
    // the agent can list one name twice (e.g. a skill in both ~/.claude and the project); a repeated row key crashes the LazyColumn
    val distinctItems = remember(items) { items.distinctBy { it.type to it.command } }
    val availableTypes = remember(distinctItems) {
        distinctItems.map { if (it.type in order) it.type else "skill" }.distinct()
    }
    val effectiveFilter = selectedFilter?.takeIf { it in availableTypes }
    val grouped = remember(distinctItems, effectiveFilter) {
        distinctItems
            .groupBy { if (it.type in order) it.type else "skill" }
            .filterKeys { effectiveFilter == null || it == effectiveFilter }
            .toList()
            .sortedBy { (type, _) -> order.indexOf(type).let { if (it < 0) order.size else it } }
    }

    LiquidGlassSurface(
        modifier = modifier.fillMaxWidth().semantics { paneTitle = L.chat.slashCommandOverlay.commands },
        shape = RoundedCornerShape(20.dp),
        tint = MaterialTheme.colorScheme.surface,
        accentColor = ClaudeTerracotta,
        shadowElevation = 10.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Desktop-style Command Palette header with live /query pill & quick category tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ClaudeTerracotta.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (query.isBlank()) "/ Command Palette" else "/$query",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        color = ClaudeTerracotta,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                if (availableTypes.size > 1) {
                    Row(
                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PaletteFilterChip("All", effectiveFilter == null) { selectedFilter = null }
                        if ("command" in availableTypes) {
                            PaletteFilterChip("Commands", effectiveFilter == "command") { selectedFilter = "command" }
                        }
                        if ("skill" in availableTypes) {
                            PaletteFilterChip("Skills", effectiveFilter == "skill") { selectedFilter = "skill" }
                        }
                        if ("app" in availableTypes) {
                            PaletteFilterChip("App", effectiveFilter == "app") { selectedFilter = "app" }
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Text(
                    text = "${distinctItems.size}",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                )
            }
            HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                grouped.forEach { (type, list) ->
                    val group = groupOf(type)
                    item(key = "h_$type") {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                // one heading for TalkBack, with the title as written (the uppercase one can get spelled out)
                                .clearAndSetSemantics { heading(); contentDescription = "${group.title}, ${list.size}" }
                                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                group.title.uppercase(),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                modifier = Modifier.weight(1f)
                            )
                            Text("${list.size}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                        }
                    }
                    items(list, key = { "${it.type}_${it.command}" }) { item ->
                        SlashRow(item, group, query, runsOnTap(item), reducedMotion) { onPick(item) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaletteFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) ClaudeTerracotta.copy(alpha = 0.16f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
        border = if (selected) BorderStroke(0.6.dp, ClaudeTerracotta.copy(alpha = 0.38f)) else null
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) ClaudeTerracotta else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun SlashRow(
    item: SlashCommandItem,
    group: SlashGroup,
    query: String,
    runs: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .pressSpringScale(interactionSource, reducedMotion, pressedScale = 0.985f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(group.color.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            // Custom AntiGem plugins carry their icon file in path
            if (item.type == "plugin" && item.path.isNotBlank()) ai.antigem.ui.settings.PluginIcon(item.path, 30.dp)
            else Icon(if (item.type == "skill" && item.pluginName == null) Icons.Outlined.AutoAwesome else group.icon, null, tint = group.color, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                buildAnnotatedString {
                    val name = item.command
                    val i = if (query.isBlank()) -1 else name.indexOf(query, ignoreCase = true)
                    if (i < 0) append(name) else {
                        append(name.substring(0, i))
                        withStyle(SpanStyle(color = group.color)) { append(name.substring(i, i + query.length)) }
                        append(name.substring(i + query.length))
                    }
                    if (item.argumentHint.isNotBlank()) {
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f), fontWeight = FontWeight.Normal)) {
                            append(" ${item.argumentHint}")
                        }
                    }
                },
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.description.isNotBlank()) {
                Text(
                    item.description,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        val tag = item.pluginName ?: when {
            item.type == "app" -> "opens"
            runs -> "runs"
            else -> null
        }
        tag?.let {
            Spacer(Modifier.width(8.dp))
            Surface(shape = RoundedCornerShape(6.dp), color = group.color.copy(alpha = 0.12f)) {
                Text(
                    it,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = group.color,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}
