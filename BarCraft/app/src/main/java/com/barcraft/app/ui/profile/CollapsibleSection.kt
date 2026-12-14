package com.barcraft.app.ui.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.barcraft.app.R
import com.barcraft.app.ui.components.SectionCard

/**
 * Bloque del perfil que empieza plegado (#191): solo se ve su cabecera (icono, título y resumen)
 * y al tocarla se despliega el contenido. Así la pestaña Perfil no es una lista tan larga.
 */
@Composable
fun CollapsibleSection(
    title: String,
    summary: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var expanded by rememberSaveable(title) { mutableStateOf(false) }
    val itemColors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    SectionCard(modifier, contentPadding = PaddingValues(vertical = 4.dp)) {
        Column {
            ListItem(
                headlineContent = { Text(title) },
                supportingContent = { Text(summary) },
                leadingContent = { Icon(icon, null) },
                trailingContent = {
                    Icon(
                        if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        stringResource(if (expanded) R.string.profile_section_collapse else R.string.profile_section_expand)
                    )
                },
                colors = itemColors,
                modifier = Modifier.toggleable(expanded, role = Role.Button) { expanded = it }
            )
            AnimatedVisibility(expanded) {
                Column {
                    HorizontalDivider()
                    content()
                }
            }
        }
    }
}
