package com.justnews.app.data

/**
 * Removes tracking parameters (utm_*, fbclid, gclid ...) from article links, so the address that is stored,
 * shared or opened carries nothing that identifies the campaign or the person who followed it.
 */
object LinkCleaner {
    data class Cleaned(val url: String, val removed: Int)

    private val prefixes = listOf("utm_", "pk_", "mtm_", "matomo_", "piwik_", "hsa_", "itm_", "ga_", "oly_", "vero_")
    private val exact = setOf(
        "fbclid", "gclid", "dclid", "gbraid", "wbraid", "msclkid", "yclid", "twclid", "ttclid", "li_fat_id",
        "mc_cid", "mc_eid", "igshid", "igsh", "_hsenc", "_hsmi", "hsctatracking", "rb_clickid", "wickedid",
        "ocid", "ncid", "cmpid", "s_cid", "ito", "taid", "spm", "sr_share", "ref_src", "ref_url",
        "at_medium", "at_campaign", "at_custom1", "at_custom2", "at_custom3", "at_custom4", "at_campaign_type",
        "mkt_tok", "trk", "trkcampaign", "xtor", "__twitter_impression", "_ga", "_gl", "gaa", "soc_src", "soc_trk",
        "cid_tracking", "emc", "partner_id", "smid", "smtyp", "ftag", "feature_ref", "guccounter", "guce_referrer",
        "guce_referrer_sig", "outputtype_tracking",
    )

    fun clean(raw: String): Cleaned {
        var url = raw.trim()
        if (url.startsWith("//")) url = "https:$url"
        if (url.startsWith("http://")) url = "https://" + url.substring(7)
        val hash = url.indexOf('#')
        val fragment = if (hash >= 0) url.substring(hash) else ""
        val noFragment = if (hash >= 0) url.substring(0, hash) else url
        val q = noFragment.indexOf('?')
        if (q < 0) return Cleaned(url, 0)
        val base = noFragment.substring(0, q)
        val kept = ArrayList<String>()
        var removed = 0
        for (part in noFragment.substring(q + 1).split('&')) {
            if (part.isEmpty()) continue
            val key = part.substringBefore('=').lowercase()
            if (key in exact || prefixes.any { key.startsWith(it) }) removed++ else kept += part
        }
        if (removed == 0) return Cleaned(url, 0)
        val query = if (kept.isEmpty()) "" else "?" + kept.joinToString("&")
        return Cleaned(base + query + fragment, removed)
    }

    /** Stable 64-bit id for an article, from its cleaned link (FNV-1a). */
    fun idFor(key: String): Long {
        var h = -0x340d631b7bdddcdbL // 14695981039346656037 as a signed Long
        for (ch in key) {
            h = h xor ch.code.toLong()
            h *= 0x100000001b3L
        }
        return h
    }
}
