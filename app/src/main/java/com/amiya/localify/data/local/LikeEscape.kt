package com.amiya.localify.data.local

/**
 * Escapes user text for a SQL `LIKE ... ESCAPE '\'` clause.
 *
 * Without this, `%` and `_` typed into search act as wildcards: searching "%" or "_"
 * matched every song. Every DAO query that feeds user text into LIKE must declare
 * `ESCAPE '\'` and receive its argument through [escapeLike].
 */
object LikeEscape {
    const val ESCAPE_CHAR = '\\'

    fun escapeLike(query: String): String = buildString(query.length) {
        for (c in query) {
            if (c == ESCAPE_CHAR || c == '%' || c == '_') append(ESCAPE_CHAR)
            append(c)
        }
    }
}
