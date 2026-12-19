package com.amiya.localify.ui.home

import androidx.annotation.StringRes
import com.amiya.localify.R
import java.time.LocalTime

/**
 * Time-of-day greeting. Returns a resource id so the text is localizable;
 * [forHour] stays pure (no Context) so it remains unit-testable.
 */
enum class Greeting(@StringRes val resId: Int) {
    MORNING(R.string.greeting_morning),
    AFTERNOON(R.string.greeting_afternoon),
    EVENING(R.string.greeting_evening),
    NIGHT(R.string.greeting_night);

    companion object {
        fun forHour(hour: Int): Greeting = when (hour) {
            in 5..11 -> MORNING
            in 12..17 -> AFTERNOON
            in 18..21 -> EVENING
            else -> NIGHT
        }

        fun current(): Greeting = forHour(LocalTime.now().hour)
    }
}
