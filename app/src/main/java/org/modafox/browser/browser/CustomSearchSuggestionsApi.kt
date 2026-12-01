package org.modafox.browser.browser

import android.content.SharedPreferences
import android.net.Uri

const val SearchSuggestionsApiKey = "search_suggestions_api"
const val SearchSuggestionsEnabledKey = "search_suggestions_enabled"
const val CustomSearchSuggestionsApiNameKey = "custom_search_suggestions_api_name"
const val CustomSearchSuggestionsApiUrlKey = "custom_search_suggestions_api_url"
const val IncognitoSearchSuggestionsApiKey = "incognito_search_suggestions_api"
const val IncognitoSearchSuggestionsEnabledKey = "incognito_search_suggestions_enabled"
const val IncognitoCustomSearchSuggestionsApiNameKey = "incognito_custom_search_suggestions_api_name"
const val IncognitoCustomSearchSuggestionsApiUrlKey = "incognito_custom_search_suggestions_api_url"
const val CustomSearchSuggestionsApiQueryPlaceholder = "{query}"

fun isSearchSuggestionsEnabled(prefs: SharedPreferences): Boolean {
    if (prefs.contains(SearchSuggestionsEnabledKey)) {
        return prefs.getBoolean(SearchSuggestionsEnabledKey, true)
    }
    return prefs.getString(SearchSuggestionsApiKey, null) != "off"
}

fun isIncognitoSearchSuggestionsEnabled(prefs: SharedPreferences): Boolean {
    if (prefs.contains(IncognitoSearchSuggestionsEnabledKey)) {
        return prefs.getBoolean(IncognitoSearchSuggestionsEnabledKey, true)
    }
    val legacy = prefs.getString(IncognitoSearchSuggestionsApiKey, SameAsNormalMode) ?: SameAsNormalMode
    return when (legacy) {
        "off" -> false
        SameAsNormalMode -> isSearchSuggestionsEnabled(prefs)
        else -> true
    }
}

fun searchSuggestionsApiFor(prefs: SharedPreferences, incognito: Boolean = false): String {
    migrateLegacyCustomEngines(prefs)
    val enabled = if (incognito) isIncognitoSearchSuggestionsEnabled(prefs) else isSearchSuggestionsEnabled(prefs)
    if (!enabled) return "off"
    return searchEngineFor(prefs, incognito)
}

fun isValidCustomSearchSuggestionsApiUrl(url: String): Boolean {
    if (!url.contains(CustomSearchSuggestionsApiQueryPlaceholder)) return false
    val uri = Uri.parse(url)
    val scheme = uri.scheme?.lowercase()
    return (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
}

fun suggestionsQueryUrlFor(prefs: SharedPreferences, api: String, encodedQuery: String): String? =
    customSearchEngineFor(prefs, api)?.takeIf { it.hasSuggestions }
        ?.suggestUrl?.replace(CustomSearchSuggestionsApiQueryPlaceholder, encodedQuery)
