package org.modafox.browser.passwords

import java.io.BufferedReader
import java.io.StringReader

object PasswordCsvCodec {

    const val MAX_IMPORT_BYTES = 5 * 1024 * 1024
    const val MAX_IMPORT_ROWS = 5_000

    private const val HEADER =
        "\"url\",\"username\",\"password\",\"httpRealm\",\"formActionOrigin\",\"guid\",\"timeCreated\",\"timeLastUsed\",\"timePasswordChanged\""

    fun exportCsv(logins: List<SavedLogin>): String {
        val sb = StringBuilder(logins.size * 96 + HEADER.length + 16)
        sb.append(HEADER).append('\n')
        for (login in logins) {
            sb.append(csvField(login.origin)).append(',')
            sb.append(csvField(login.username)).append(',')
            sb.append(csvField(login.password)).append(',')
            sb.append(csvField(login.httpRealm.orEmpty())).append(',')
            sb.append(csvField(login.formActionOrigin.orEmpty())).append(',')
            sb.append(csvField(login.id)).append(',')
            sb.append(csvField(login.timeCreated.toString())).append(',')
            sb.append(csvField(login.timeLastUsed.toString())).append(',')
            sb.append(csvField(login.timePasswordChanged.toString())).append('\n')
        }
        return sb.toString()
    }

    fun parseCsv(content: String): List<LoginDraft> {
        val rows = parseRows(content)
        if (rows.size < 2) return emptyList()
        val header = rows.first().map { it.trim().removePrefix("\uFEFF").lowercase() }
        val urlIdx = header.indexOfFirst { it in setOf("url", "origin", "login_uri", "website") }
        val userIdx = header.indexOfFirst { it in setOf("username", "login_username", "user", "email") }
        val passIdx = header.indexOfFirst { it in setOf("password", "login_password") }
        val realmIdx = header.indexOfFirst { it == "httprealm" }
        val actionIdx = header.indexOfFirst { it == "formactionorigin" }
        if (urlIdx < 0 || passIdx < 0) return emptyList()

        return buildList {
            for (i in 1 until rows.size) {
                val row = rows[i]
                val rawUrl = row.getOrNull(urlIdx)?.trim().orEmpty()
                val password = row.getOrNull(passIdx).orEmpty()
                if (rawUrl.isEmpty() || password.isEmpty()) continue
                val normalized = PasswordVaultStorage.normalizeOrigin(rawUrl) ?: continue
                val username = if (userIdx >= 0) row.getOrNull(userIdx)?.trim().orEmpty() else ""
                val realm = if (realmIdx >= 0) row.getOrNull(realmIdx)?.trim()?.takeIf { it.isNotEmpty() } else null
                val action = if (actionIdx >= 0) row.getOrNull(actionIdx)?.trim()?.takeIf { it.isNotEmpty() } else null
                add(
                    LoginDraft(
                        origin = normalized,
                        username = username,
                        password = password,
                        formActionOrigin = action ?: normalized,
                        httpRealm = realm
                    )
                )
            }
        }
    }

    private fun csvField(value: String): String =
        "\"" + value.replace("\"", "\"\"") + "\""

    private fun parseRows(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val reader = BufferedReader(StringReader(text))
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var ch = reader.read()
        while (ch != -1 && rows.size <= MAX_IMPORT_ROWS) {
            val c = ch.toChar()
            if (inQuotes) {
                if (c == '"') {
                    val next = reader.read()
                    if (next == '"'.code) {
                        field.append('"')
                    } else {
                        inQuotes = false
                        ch = next
                        continue
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                    }
                    '\r' -> {
                        val next = reader.read()
                        currentRow.add(field.toString())
                        field.setLength(0)
                        if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow)
                        currentRow = mutableListOf()
                        if (next != '\n'.code) {
                            ch = next
                            continue
                        }
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow)
                        currentRow = mutableListOf()
                    }
                    else -> field.append(c)
                }
            }
            ch = reader.read()
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            if (currentRow.any { it.isNotEmpty() }) rows.add(currentRow)
        }
        return rows
    }
}
