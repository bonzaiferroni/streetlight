package streetlight.model.music.analysis

/** The part a section plays in a song. */
enum class SectionRole { Intro, Verse, Chorus, Bridge, Instrumental, Outro }

/**
 * The role of each section of a song by its place, given the [groups] of sections that play one another again and the
 * [bars] of each. The first and last are the intro and outro, joined by the sections beside them whose group is heard
 * at the edges alone. A short section that always comes just before the same repeated section is a bridge into a
 * chorus. Of the repeated groups left, the first is the verse and the next the chorus. The intro's group in the middle
 * is an instrumental, and any other section a bridge when short and an instrumental when long.
 */
internal fun rolesOf(groups: List<Int>, bars: List<Int>): List<SectionRole> {
    val count = groups.size
    if (count == 1) return listOf(SectionRole.Verse)
    val isShort = bars.map { it <= SHORT_BARS }
    val repeats = groups.groupingBy { it }.eachCount()
    val roles = arrayOfNulls<SectionRole>(count)

    if (count >= EDGED_SECTIONS) {
        roles[0] = SectionRole.Intro
        roles[count - 1] = SectionRole.Outro
        val edges = groups.toSet().filter { group ->
            groups.indices.all { groups[it] != group || it < 2 || it >= count - 2 }
        }
        var intro = 1
        while (intro < count - 2 && groups[intro] in edges) roles[intro++] = SectionRole.Intro
        var outro = count - 2
        while (outro > intro && groups[outro] in edges) roles[outro--] = SectionRole.Outro
    } else {
        val inner = groups.subList(1, count - 1)
        if (isShort.first() || groups.first() !in inner) roles[0] = SectionRole.Intro
        val isEdge = isShort.last() || groups.last() == groups.first() || groups.last() !in inner
        if (count > 2 && isEdge) roles[count - 1] = SectionRole.Outro
    }

    groups.indices.filter { roles[it] == null }.map { groups[it] }.distinct().forEach { group ->
        val leads = groups.indices.filter { groups[it] == group && roles[it] == null }
        val next = leads.map { groups.getOrNull(it + 1) }.distinct().singleOrNull() ?: return@forEach
        if (next == group || repeats.getValue(next) < 2 || !leads.all { isShort[it] }) return@forEach
        leads.forEach { roles[it] = SectionRole.Bridge }
        groups.indices.filter { groups[it] == next && roles[it] == null }.forEach { roles[it] = SectionRole.Chorus }
    }

    val taken = mutableMapOf<Int, SectionRole>()
    groups.indices.forEach { index -> roles[index]?.takeIf { it in TAKEN_ROLES }?.let { taken[groups[index]] = it } }
    val repeated = groups.indices.filter { roles[it] == null && repeats.getValue(groups[it]) >= 2 }
        .map { groups[it] }.distinct()
    listOf(SectionRole.Verse, SectionRole.Chorus).forEach { role ->
        if (role in taken.values) return@forEach
        repeated.firstOrNull { it !in taken }?.let { taken[it] = role }
    }

    return groups.indices.map { index ->
        roles[index] ?: taken[groups[index]] ?: when {
            roles[0] == SectionRole.Intro && groups[index] == groups[0] -> SectionRole.Instrumental
            isShort[index] -> SectionRole.Bridge
            else -> SectionRole.Instrumental
        }
    }
}

// the roles a whole group takes on once one of its sections has it
private val TAKEN_ROLES = setOf(SectionRole.Verse, SectionRole.Chorus, SectionRole.Bridge)

// a song of this many sections or more opens on an intro and closes on an outro, whatever their length
private const val EDGED_SECTIONS = 4
private const val SHORT_BARS = 8
