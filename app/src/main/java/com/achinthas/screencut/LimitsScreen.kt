package com.achinthas.screencut

import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LimitsScreen(
    onOpenNewLimitClick: () -> Unit,
    onLimitClick: (AppLimitEntity) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val database = remember(context) { ApplicationDatabase.getDatabase(context) }
    val appLimitDao = remember(database) { database.appLimitDao() }

    val limits by appLimitDao.getAllLimits().collectAsState(initial = emptyList())
    val groupedLimits = remember(limits) { limits.groupBy { it.limitType } }

    // Default all sections to expanded
    val expandedSections = remember {
        mutableStateMapOf<LimitType, Boolean>().apply {
            LimitType.entries.forEach { put(it, true) }
        }
    }

    val limitTypes = listOf(
        LimitType.BLOCK_PERMANENT,
        LimitType.BLOCK_SCHEDULE,
        LimitType.USAGE_LIMIT,
        LimitType.VARIABLE_SESSION
    )

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Limits") })
        },
        floatingActionButtonPosition = FabPosition.End,
        floatingActionButton = {
            FloatingActionButton(onClick = onOpenNewLimitClick) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add limit"
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 4.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            limitTypes.forEach { type ->
                val typeLimits = groupedLimits[type].orEmpty()
                if (typeLimits.isNotEmpty()) {
                    val isExpanded = expandedSections[type] ?: true

                    item(key = "header_$type") {
                        ExpandableLimitHeader(
                            limitType = type,
                            count = typeLimits.size,
                            expanded = isExpanded,
                            onToggle = {
                                expandedSections[type] = !isExpanded
                            }
                        )
                    }

                    if (isExpanded) {
                        items(
                            items = typeLimits,
                            key = { it.id }
                        ) { limit ->
                            AppLimitItem(
                                limit = limit,

                                onClick = { onLimitClick(limit)  },
                                onToggleEnabled = { enabled ->
                                    scope.launch {
                                        appLimitDao.updateLimit(limit.copy(isEnabled = enabled))
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandableLimitHeader(
    limitType: LimitType,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "expand_arrow_rotation"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                LimitTypeBadge(limitType = limitType)

                Text(
                    text = "($count)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Icon(
                imageVector = Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse section" else "Expand section",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(arrowRotation)
            )
        }
    }
}

@Composable
private fun AppLimitItem(
    limit: AppLimitEntity,
    onClick: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit
) {
    val context = LocalContext.current

    val appInfo = remember(limit.packageName) {
        try {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(limit.packageName, 0)
            val name = pm.getApplicationLabel(info).toString()
            val icon = pm.getApplicationIcon(info)
            name to icon
        } catch (e: PackageManager.NameNotFoundException) {
            limit.packageName to null
        }
    }

    val appName = appInfo.first
    val appIcon = appInfo.second

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            AppLimitIcon(icon = appIcon)

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = appName,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyLarge
            )
        }

        Switch(
            checked = limit.isEnabled,
            onCheckedChange = onToggleEnabled
        )
    }
}

@Composable
private fun AppLimitIcon(
    icon: Drawable?
) {
    val bitmap = remember(icon) {
        icon?.toBitmap(width = 96, height = 96)?.asImageBitmap()
    }

    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "App icon",
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
private fun LimitTypeBadge(
    limitType: LimitType
) {
    val label = when (limitType) {
        LimitType.BLOCK_PERMANENT -> "Permanent block"

        LimitType.BLOCK_SCHEDULE -> "Scheduled block"

        LimitType.USAGE_LIMIT -> "Usage limit"

        LimitType.VARIABLE_SESSION ->  "Variable session"
    }

    Text(
        text = label,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
    )
}