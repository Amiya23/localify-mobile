package com.amiya.localify.data.local

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LikeEscapeTest {

    @Test
    fun plainTextIsUnchanged() {
        assertThat(LikeEscape.escapeLike("Tulus 1000 Tahun")).isEqualTo("Tulus 1000 Tahun")
    }

    @Test
    fun wildcardsAreEscaped() {
        assertThat(LikeEscape.escapeLike("%")).isEqualTo("\\%")
        assertThat(LikeEscape.escapeLike("_")).isEqualTo("\\_")
        assertThat(LikeEscape.escapeLike("100% pure_mix")).isEqualTo("100\\% pure\\_mix")
    }

    @Test
    fun escapeCharacterIsEscapedFirst() {
        // A literal backslash must not combine with the next character into an escape.
        assertThat(LikeEscape.escapeLike("a\\%")).isEqualTo("a\\\\\\%")
    }

    @Test
    fun apostropheIsLeftToBindingNotEscaped() {
        // Room binds the argument, so quotes need no escaping; only LIKE metacharacters do.
        assertThat(LikeEscape.escapeLike("Ain't")).isEqualTo("Ain't")
    }
}
