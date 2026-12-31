package com.tuytcoi.tv

data class Kid(val id: Int, val name: String) {
    companion object {
        const val MAX = 5
        const val NAME_LENGTH = 14
        const val CODE_LENGTH = 4
        // Stands for the minutes the family sets aside for watching together. Real ids start at 1.
        const val TOGETHER = -1
        // The value of that limit while watching together still spends each child's own minutes.
        const val OWN_TIME = -1
    }
}

// Who is watching now. Kept in memory only: Home, a dark screen or a restart ends the turn.
object Viewer {
    private const val PARENT = 0
    var ids = emptySet<Int>()
        private set
    val parent get() = PARENT in ids

    fun watch(kids: Collection<Kid>) { ids = kids.map { it.id }.toSet() }
    fun watchAsParent() { ids = setOf(PARENT) }
    fun clear() { ids = emptySet() }
}
