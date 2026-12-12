package com.xyoye.common_component.metadata

import com.xyoye.common_component.playback.handoff.SeriesVersionSpec

data class ParsedMediaName(
    val title: String,
    val year: Int?,
    val kind: String?,
    val season: Int?,
    val episodes: List<Int>,
    val absoluteEpisode: Int?,
    val explicitId: Long?,
    val extra: Boolean
)

object MediaNameParser {
    const val RULE_VERSION = 3
    private val episode = Regex("(?i)\\bS(\\d{1,2})\\s*E(\\d{1,3})(?:\\s*-?\\s*E(\\d{1,3}))?")
    private val episodeX = Regex("(?i)\\b(\\d{1,2})x(\\d{1,3})(?:-(\\d{1,3}))?")
    private val id = Regex("(?i)[\\[{]tmdb(?:[-:= ](movie|tv))?[-:= ](\\d+)[\\]}]")
    private val year = Regex("(?:[ (\\[])(19\\d{2}|20\\d{2})(?=[ )\\]]|$)")
    private val tags =
        Regex(
            "(?i)\\b(?:2160p|1080[pi]|720p|480p|4k|x26[45]|h[ .]?26[45]|hevc|avc|av1|webrip|web[ .-]?dl|bluray|bdrip|aac|dts|flac|10bit|8bit)\\b"
        )
    private val resolutionTag = Regex("\\b(?:[1-9]\\d{2,3}[pi]|4k|8k)\\b")
    private val codecTag = Regex("\\b(?:[hx][ .-]?26[45]|hevc|avc|av1|vp9)\\b")

    internal fun versionSpec(fileName: String): SeriesVersionSpec? {
        val name = fileName.lowercase().replace('_', ' ')
        val resolution =
            resolutionTag
                .findAll(name)
                .map {
                    when (val value = it.value) {
                        "4k" -> "2160p"
                        "8k" -> "4320p"
                        else -> value
                    }
                }.distinct()
                .singleOrNull() ?: return null
        val codec =
            codecTag
                .findAll(name)
                .map {
                    when (val value = it.value) {
                        "hevc" -> "h265"
                        "avc" -> "h264"
                        "av1", "vp9" -> value
                        else -> "h${value.takeLast(3)}"
                    }
                }.distinct()
                .singleOrNull()
        return SeriesVersionSpec(resolution, codec, name.substringAfterLast('.', "").takeIf { it.isNotBlank() })
    }

    fun parse(
        fileName: String,
        parent: String = ""
    ): ParsedMediaName {
        var text = fileName.replace(Regex("(?i)\\.(mkv|mp4|avi|mov|wmv|ts|m2ts|webm)$"), "")
        val idMatch = id.find(text)
        text = text.replace('.', ' ').replace('_', ' ')
        val seasonMatch = episode.find(text) ?: episodeX.find(text)
        val absolute = Regex("\\s-\\s(\\d{1,3})(?:v\\d)?(?=\\s|$)").find(text)
        val extra = Regex("(?i)\\b(NCOP|NCED|PV|trailer|sample)\\b").containsMatchIn(text)
        val special = Regex("(?i)\\b(OVA|OAD|SP|special)\\b").containsMatchIn(text)
        if (seasonMatch != null || absolute != null) text = text.replace(Regex("^\\[[^]]+]\\s*"), "")
        text = id.replace(text, " ")
        text = episode.replace(text, " ")
        text = episodeX.replace(text, " ")
        text = text.replace(Regex("\\s-\\s\\d{1,3}(?:v\\d)?(?=\\s|$)"), " ")
        text = text.replace('.', ' ').replace('_', ' ')
        val yearMatch = year.find(text)
        val parsedYear = yearMatch?.groupValues?.get(1)?.toIntOrNull()
        if (yearMatch != null) text = text.replaceRange(yearMatch.range, " ")
        text = tags.replace(text, " ").replace(Regex("[\\[(]\\s*[\\])]"), " ")
        text =
            text
                .replace(Regex("(?i)\\b(OVA|OAD|SP|special|NCOP|NCED)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim(' ', '-', '[', ']', '(', ')')
        if (text.isBlank()) text = parent.substringAfterLast('/').replace('.', ' ')
        val first = seasonMatch?.groupValues?.get(2)?.toIntOrNull()
        val last = seasonMatch?.groupValues?.get(3)?.toIntOrNull() ?: first
        val episodes = if (first != null && last != null && last >= first && last - first < 30) (first..last).toList() else emptyList()
        val explicitKind =
            idMatch
                ?.groupValues
                ?.get(1)
                ?.lowercase()
                ?.takeIf { it.isNotBlank() }
        return ParsedMediaName(
            text,
            parsedYear,
            explicitKind ?: if (seasonMatch != null || absolute != null || special) "tv" else null,
            seasonMatch?.groupValues?.get(1)?.toIntOrNull(),
            episodes,
            absolute?.groupValues?.get(1)?.toIntOrNull(),
            idMatch?.groupValues?.get(2)?.toLongOrNull(),
            extra
        )
    }
}
