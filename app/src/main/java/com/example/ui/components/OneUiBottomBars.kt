package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.GalleryTab

@Composable
fun OneUiNavigationBar(
    activeTab: GalleryTab,
    onSelectTab: (GalleryTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.8.dp)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
        )
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.96f),
            tonalElevation = 0.dp
        ) {
            NavigationBarItem(
                selected = activeTab == GalleryTab.PICTURES,
                onClick = { onSelectTab(GalleryTab.PICTURES) },
                modifier = Modifier.testTag("nav_tab_pictures"),
                icon = {
                    Icon(
                        imageVector = if (activeTab == GalleryTab.PICTURES) {
                            Icons.Rounded.PhotoLibrary
                        } else {
                            Icons.Outlined.PhotoLibrary
                        },
                        contentDescription = stringResource(R.string.tab_pictures)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.tab_pictures),
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
            NavigationBarItem(
                selected = activeTab == GalleryTab.ALBUMS,
                onClick = { onSelectTab(GalleryTab.ALBUMS) },
                modifier = Modifier.testTag("nav_tab_albums"),
                icon = {
                    Icon(
                        imageVector = if (activeTab == GalleryTab.ALBUMS) {
                            Icons.Rounded.Collections
                        } else {
                            Icons.Outlined.Collections
                        },
                        contentDescription = stringResource(R.string.tab_albums)
                    )
                },
                label = {
                    Text(
                        text = stringResource(R.string.tab_albums),
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
fun OneUiNavigationRail(
    activeTab: GalleryTab,
    onSelectTab: (GalleryTab) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationRail(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        NavigationRailItem(
            selected = activeTab == GalleryTab.PICTURES,
            onClick = { onSelectTab(GalleryTab.PICTURES) },
            modifier = Modifier.testTag("rail_tab_pictures"),
            icon = {
                Icon(
                    imageVector = if (activeTab == GalleryTab.PICTURES) {
                        Icons.Rounded.PhotoLibrary
                    } else {
                        Icons.Outlined.PhotoLibrary
                    },
                    contentDescription = stringResource(R.string.tab_pictures)
                )
            },
            label = {
                Text(
                    text = stringResource(R.string.tab_pictures),
                    style = MaterialTheme.typography.labelMedium
                )
            },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
        Spacer(modifier = Modifier.height(12.dp))
        NavigationRailItem(
            selected = activeTab == GalleryTab.ALBUMS,
            onClick = { onSelectTab(GalleryTab.ALBUMS) },
            modifier = Modifier.testTag("rail_tab_albums"),
            icon = {
                Icon(
                    imageVector = if (activeTab == GalleryTab.ALBUMS) {
                        Icons.Rounded.Collections
                    } else {
                        Icons.Outlined.Collections
                    },
                    contentDescription = stringResource(R.string.tab_albums)
                )
            },
            label = {
                Text(
                    text = stringResource(R.string.tab_albums),
                    style = MaterialTheme.typography.labelMedium
                )
            },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}

@Composable
fun OneUiSelectionActionBar(
    onShareClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.98f)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.8.dp)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SelectionActionButton(
                    icon = Icons.Outlined.Share,
                    label = stringResource(R.string.action_share),
                    tint = MaterialTheme.colorScheme.onBackground,
                    onClick = onShareClick,
                    testTag = "multi_share_button"
                )
                SelectionActionButton(
                    icon = Icons.Outlined.DeleteOutline,
                    label = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.error,
                    onClick = onDeleteClick,
                    testTag = "multi_delete_button"
                )
            }
        }
    }
}

@Composable
private fun SelectionActionButton(
    icon: ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 24.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tint
        )
    }
}
