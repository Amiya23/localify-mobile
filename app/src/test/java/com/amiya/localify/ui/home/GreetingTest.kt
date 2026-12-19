package com.amiya.localify.ui.home

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * [Greeting] now returns an enum carrying a string-resource id (so the text is
 * localizable) instead of a hardcoded English String. These tests pin the
 * hour->greeting mapping, which is the part that had the reported bug.
 */
class GreetingTest {

    @Test fun morning_includes_11() {
        assertThat(Greeting.forHour(11)).isEqualTo(Greeting.MORNING)
    }

    @Test fun morning_boundaries() {
        assertThat(Greeting.forHour(5)).isEqualTo(Greeting.MORNING)
        assertThat(Greeting.forHour(11)).isEqualTo(Greeting.MORNING)
    }

    @Test fun afternoon_starts_at_12() {
        assertThat(Greeting.forHour(12)).isEqualTo(Greeting.AFTERNOON)
        assertThat(Greeting.forHour(17)).isEqualTo(Greeting.AFTERNOON)
    }

    @Test fun evening_from_18() {
        assertThat(Greeting.forHour(18)).isEqualTo(Greeting.EVENING)
        assertThat(Greeting.forHour(21)).isEqualTo(Greeting.EVENING)
    }

    @Test fun night_covers_rest() {
        assertThat(Greeting.forHour(22)).isEqualTo(Greeting.NIGHT)
        assertThat(Greeting.forHour(4)).isEqualTo(Greeting.NIGHT)
        assertThat(Greeting.forHour(0)).isEqualTo(Greeting.NIGHT)
    }

    @Test fun reported_bug_11_41_is_morning_not_evening() {
        // 11:41 must never be classified as evening.
        assertThat(Greeting.forHour(11)).isNotEqualTo(Greeting.EVENING)
        assertThat(Greeting.forHour(11)).isEqualTo(Greeting.MORNING)
    }

    @Test fun everyGreetingHasAResourceId() {
        // Guards against a future enum entry forgetting its localized text.
        Greeting.values().forEach { g ->
            assertThat(g.resId).isNotEqualTo(0)
        }
    }
}
