package com.mpcs.audit.core.engine

import java.io.File

/**
 * CLI generator invoked by Gradle `:core:engine:generatePostingRulesDoc` to regenerate `posting_rules.md`
 * directly from [PostingRuleTable] so documentation stays 100% synced with code.
 */
object PostingRulesDocGenerator {
    @JvmStatic
    fun main(args: Array<String>) {
        val outPath = args.firstOrNull() ?: "posting_rules.md"
        File(outPath).writeText(PostingRuleTable.generatePostingRulesMarkdown(), Charsets.UTF_8)
    }
}
