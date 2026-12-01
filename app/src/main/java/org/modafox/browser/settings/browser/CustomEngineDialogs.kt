package org.modafox.browser.settings.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.modafox.browser.R
import org.modafox.browser.browser.CustomSearchEngine
import org.modafox.browser.browser.CustomSearchEngineQueryPlaceholder
import org.modafox.browser.browser.CustomSearchSuggestionsApiQueryPlaceholder
import org.modafox.browser.browser.isValidCustomSearchEngineUrl
import org.modafox.browser.browser.isValidCustomSearchSuggestionsApiUrl
import org.modafox.browser.browser.newCustomSearchEngineId
import org.modafox.browser.settings.common.SettingsPickerOptionBottomSpacing
import org.modafox.browser.settings.common.SettingsPickerOptionContentPadding
import org.modafox.browser.setup.SelectableCard
import org.modafox.browser.ui.ModaFoxDialog
import org.modafox.browser.ui.ModaFoxOutlinedTextField
import org.modafox.browser.ui.ModaFoxRadioButton
import org.modafox.browser.ui.theme.LocalModaFoxColors

@Composable
internal fun CustomEngineOptions(
    engines: List<CustomSearchEngine>,
    selected: String,
    onSelect: (String) -> Unit,
    onEdit: (CustomSearchEngine) -> Unit,
    onDelete: (CustomSearchEngine) -> Unit,
    onAdd: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    engines.forEach { engine ->
        val sel = selected == engine.key
        SelectableCard(
            selected = sel, onClick = { onSelect(engine.key) },
            cardBackground = colors.surfaceVariant, primary = colors.primary,
            contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
        ) {
            ModaFoxRadioButton(selected = sel)
            Column(Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)) {
                Text(engine.name, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    engine.description.ifBlank { engine.searchUrl },
                    color = colors.secondaryText, fontSize = 13.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            IconButton(onClick = { onEdit(engine) }) {
                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit), tint = colors.iconTint)
            }
            IconButton(onClick = { onDelete(engine) }) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = stringResource(R.string.action_delete), tint = colors.colorError)
            }
        }
    }
    SelectableCard(
        selected = false, onClick = onAdd,
        cardBackground = colors.surfaceVariant, primary = colors.primary,
        contentPadding = SettingsPickerOptionContentPadding, bottomSpacing = SettingsPickerOptionBottomSpacing
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
            Text(
                stringResource(R.string.custom_engine_add),
                color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium
            )
            Text(
                stringResource(R.string.engine_custom_desc),
                color = colors.secondaryText, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
internal fun CustomEngineEditorDialog(
    initial: CustomSearchEngine?,
    hideStatusBar: Boolean, hideSystemNavigation: Boolean,
    onSave: (CustomSearchEngine) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalModaFoxColors.current
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var searchUrl by remember { mutableStateOf(initial?.searchUrl.orEmpty()) }
    var suggestUrl by remember { mutableStateOf(initial?.suggestUrl.orEmpty()) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var searchUrlError by remember { mutableStateOf<String?>(null) }
    var suggestUrlError by remember { mutableStateOf<String?>(null) }
    val requiredMessage = stringResource(R.string.custom_search_engine_name_required)
    val searchUrlErrorMessage = stringResource(R.string.custom_search_engine_url_error, CustomSearchEngineQueryPlaceholder)
    val suggestUrlErrorMessage = stringResource(R.string.custom_search_suggestions_api_url_error, CustomSearchSuggestionsApiQueryPlaceholder)

    ModaFoxDialog(
        title = stringResource(R.string.custom_search_engine_dialog_title),
        hideStatusBar = hideStatusBar, hideSystemNavigation = hideSystemNavigation,
        onDismiss = onDismiss,
        footer = {
            Row(Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel), color = colors.primary, fontWeight = FontWeight.Medium)
                }
                TextButton(
                    onClick = {
                        val trimmedName = name.trim()
                        val trimmedSearchUrl = searchUrl.trim()
                        val trimmedSuggestUrl = suggestUrl.trim()
                        nameError = if (trimmedName.isBlank()) requiredMessage else null
                        searchUrlError = if (!isValidCustomSearchEngineUrl(trimmedSearchUrl)) searchUrlErrorMessage else null
                        suggestUrlError = if (trimmedSuggestUrl.isNotEmpty() && !isValidCustomSearchSuggestionsApiUrl(trimmedSuggestUrl)) {
                            suggestUrlErrorMessage
                        } else null
                        if (nameError == null && searchUrlError == null && suggestUrlError == null) {
                            onSave(
                                CustomSearchEngine(
                                    id = initial?.id ?: newCustomSearchEngineId(),
                                    name = trimmedName,
                                    searchUrl = trimmedSearchUrl,
                                    suggestUrl = trimmedSuggestUrl,
                                    description = description.trim()
                                )
                            )
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_save), color = colors.primary, fontWeight = FontWeight.Medium)
                }
            }
        }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            ModaFoxOutlinedTextField(
                value = name,
                onValueChange = { name = it; nameError = null },
                label = { Text(stringResource(R.string.custom_search_engine_name_hint)) },
                singleLine = true,
                isError = nameError != null,
                supportingText = nameError?.let { error ->
                    { Text(error, color = colors.colorError, fontSize = 12.sp) }
                },
                modifier = Modifier.fillMaxWidth()
            )
            ModaFoxOutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(R.string.custom_engine_optional_label, stringResource(R.string.custom_engine_description_hint))) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            )
            CustomEngineUrlField(
                value = searchUrl,
                onValueChange = { searchUrl = it; searchUrlError = null },
                label = stringResource(R.string.custom_search_engine_url_hint),
                error = searchUrlError,
                example = "https://search.brave.com/search?q=$CustomSearchEngineQueryPlaceholder"
            )
            CustomEngineUrlField(
                value = suggestUrl,
                onValueChange = { suggestUrl = it; suggestUrlError = null },
                label = stringResource(R.string.custom_engine_optional_label, stringResource(R.string.custom_search_suggestions_api_url_hint)),
                error = suggestUrlError,
                example = "https://search.brave.com/api/suggest?q=$CustomSearchSuggestionsApiQueryPlaceholder"
            )
            Text(
                stringResource(R.string.custom_search_engine_url_helper, CustomSearchEngineQueryPlaceholder),
                color = colors.secondaryText,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp)
            )
        }
    }
}

@Composable
private fun CustomEngineUrlField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    example: String
) {
    val colors = LocalModaFoxColors.current
    ModaFoxOutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        placeholder = { Text(example, color = colors.secondaryText, maxLines = 1) },
        supportingText = error?.let { message ->
            { Text(message, color = colors.colorError, fontSize = 12.sp) }
        },
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
    )
}
