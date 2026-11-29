import java.io.File

// Gradle build-time generator & bilingual parity validator for glossary.csv and strings.xml
val generateGlossaryResources = tasks.register("generateGlossaryResources") {
    group = "bilingual"
    description = "Generates Android XML string resources and Kotlin GlossaryCatalog from glossary/glossary.csv"

    val csvFile = rootProject.file("glossary/glossary.csv")
    val uiResOutDir = rootProject.layout.projectDirectory.dir("core/ui/build/generated/glossary/res")
    val ktOutDir = rootProject.layout.projectDirectory.dir("core/model/build/generated/glossary/kotlin")

    inputs.file(csvFile)
    outputs.dir(uiResOutDir)
    outputs.dir(ktOutDir)

    doLast {
        require(csvFile.exists()) { "Missing glossary/glossary.csv" }
        val rows = parseCsvRows(csvFile.readText(Charsets.UTF_8))
        val seenKeys = mutableSetOf<String>()

        val enSb = StringBuilder()
        enSb.appendLine("""<?xml version="1.0" encoding="utf-8"?>""")
        enSb.appendLine("<!-- AUTO-GENERATED from glossary/glossary.csv. Do not edit directly. -->")
        enSb.appendLine("<resources>")

        val taSb = StringBuilder()
        taSb.appendLine("""<?xml version="1.0" encoding="utf-8"?>""")
        taSb.appendLine("<!-- AUTO-GENERATED from glossary/glossary.csv. Do not edit directly. -->")
        taSb.appendLine("<resources>")

        val ktSb = StringBuilder()
        ktSb.appendLine("package com.mpcs.audit.core.model.glossary")
        ktSb.appendLine()
        ktSb.appendLine("// AUTO-GENERATED from glossary/glossary.csv. Do not edit directly.")
        ktSb.appendLine("object GeneratedGlossary {")
        ktSb.appendLine("    val terms: List<GlossaryTerm> = listOf(")

        for ((lineNo, cols) in rows) {
            require(cols.size == 5) { "glossary.csv line $lineNo must have 5 columns, got ${cols.size}" }
            val key = cols[0].trim()
            val category = cols[1].trim()
            val en = cols[2].trim()
            val ta = cols[3].trim()
            val reviewedStr = cols[4].trim().lowercase()

            require(key.matches(Regex("[a-z0-9_]+"))) { "Invalid glossary key '$key' at line $lineNo" }
            require(seenKeys.add(key)) { "Duplicate glossary key '$key' at line $lineNo" }
            require(en.isNotEmpty() && ta.isNotEmpty()) { "Missing EN or TA text for glossary key '$key'" }
            require(reviewedStr == "true" || reviewedStr == "false") { "Invalid reviewed flag '$reviewedStr' for '$key'" }

            enSb.appendLine("""    <string name="glossary_$key">${escapeAndroidXml(en)}</string>""")
            taSb.appendLine("""    <string name="glossary_$key">${escapeAndroidXml(ta)}</string>""")

            ktSb.appendLine(
                """        GlossaryTerm(key = "${escapeKt(key)}", category = "${escapeKt(category)}", textEn = "${escapeKt(en)}", textTa = "${escapeKt(ta)}", reviewed = $reviewedStr),"""
            )
        }

        enSb.appendLine("</resources>")
        taSb.appendLine("</resources>")
        ktSb.appendLine("    )")
        ktSb.appendLine("    val byKey: Map<String, GlossaryTerm> = terms.associateBy { it.key }")
        ktSb.appendLine("}")

        val enXmlOut = uiResOutDir.file("values/glossary_strings.xml").asFile
        val taXmlOut = uiResOutDir.file("values-ta/glossary_strings.xml").asFile
        val ktOut = ktOutDir.file("com/mpcs/audit/core/model/glossary/GeneratedGlossary.kt").asFile
        enXmlOut.parentFile.mkdirs()
        taXmlOut.parentFile.mkdirs()
        ktOut.parentFile.mkdirs()
        enXmlOut.writeText(enSb.toString(), Charsets.UTF_8)
        taXmlOut.writeText(taSb.toString(), Charsets.UTF_8)
        ktOut.writeText(ktSb.toString(), Charsets.UTF_8)
    }
}

tasks.register("verifyBilingualResources") {
    group = "verification"
    description = "Fails build if values/ and values-ta/ string keys diverge or hardcoded Compose Text literals exist"
    dependsOn(generateGlossaryResources)

    doLast {
        val keyRegex = Regex("""<(?:string|plurals)\s+name="([^"]+)"""")
        rootProject.fileTree(rootProject.projectDir) {
            include("**/src/main/res/values/strings.xml")
            exclude("**/build/**")
        }.files.forEach { enFile ->
            val taFile = File(enFile.parentFile.parentFile, "values-ta/${enFile.name}")
            require(taFile.exists()) { "Missing Tamil translation file: ${taFile.relativeTo(rootProject.projectDir)}" }
            val enKeys = keyRegex.findAll(enFile.readText(Charsets.UTF_8)).map { it.groupValues[1] }.toSet()
            val taKeys = keyRegex.findAll(taFile.readText(Charsets.UTF_8)).map { it.groupValues[1] }.toSet()
            val missingInTa = enKeys - taKeys
            val extraInTa = taKeys - enKeys
            require(missingInTa.isEmpty()) {
                "Keys in ${enFile.relativeTo(rootProject.projectDir)} missing in values-ta: $missingInTa"
            }
            require(extraInTa.isEmpty()) {
                "Keys in ${taFile.relativeTo(rootProject.projectDir)} missing in values: $extraInTa"
            }
        }

        val hardcodedTextRegex = Regex("""\bText\(\s*(?:text\s*=\s*)?"([^"$][^"]*)"\s*[,)]""")
        val violations = mutableListOf<String>()
        rootProject.fileTree(rootProject.projectDir) {
            include("app/src/main/**/*.kt", "core/ui/src/main/**/*.kt", "feature/*/src/main/**/*.kt")
            exclude("**/build/**")
        }.files.forEach { ktFile ->
            ktFile.readLines(Charsets.UTF_8).forEachIndexed { idx, line ->
                val trimmed = line.trim()
                if (!trimmed.startsWith("//") && !trimmed.contains("@Suppress(\"HardcodedText\")")) {
                    val match = hardcodedTextRegex.find(line)
                    if (match != null) {
                        val literal = match.groupValues[1]
                        if (literal.any { it.isLetter() }) {
                            violations.add("${ktFile.relativeTo(rootProject.projectDir)}:${idx + 1} -> \"$literal\"")
                        }
                    }
                }
            }
        }
        require(violations.isEmpty()) {
            "Hardcoded UI Text literals found (use stringResource / glossary):\n" + violations.joinToString("\n")
        }
    }
}

fun parseCsvRows(content: String): List<Pair<Int, List<String>>> {
    val result = mutableListOf<Pair<Int, List<String>>>()
    content.lines().forEachIndexed { idx, rawLine ->
        val lineNo = idx + 1
        val line = rawLine.trim()
        if (line.isEmpty() || line.startsWith("#") || (lineNo == 1 && line.startsWith("key,"))) {
            return@forEachIndexed
        }
        val cols = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    cur.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    cols.add(cur.toString())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
            i++
        }
        cols.add(cur.toString())
        result.add(lineNo to cols)
    }
    return result
}

fun escapeAndroidXml(text: String): String {
    return text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("'", "\\'")
        .replace("\"", "\\\"")
}

fun escapeKt(text: String): String {
    return text
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("$", "\\$")
}
