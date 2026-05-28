package com.example.theotokos.util;

import com.example.theotokos.model.Word;

import java.util.Calendar;
import java.util.Date;

/**
 * SuperMemo-2 (SM-2) algorithm implementation for spaced repetition.
 * Quality (q) values:
 * 5: perfect response
 * 4: correct response after a hesitation
 * 3: correct response recalled with serious difficulty
 * 2: incorrect response; where the correct one seemed easy to recall
 * 1: incorrect response; the correct one remembered
 * 0: complete blackout.
 */
public class Sm2Algorithm {

    public static void updateWordStats(Word word, int quality) {
        int n = word.getRepetitions();
        float ef = word.getEasinessFactor();
        int interval = word.getInterval();

        if (quality >= 3) {
            // Correct response
            if (n == 0) {
                interval = 1;
            } else if (n == 1) {
                interval = 6;
            } else {
                interval = Math.round(interval * ef);
            }
            n++;
        } else {
            // Incorrect response
            n = 0;
            interval = 1;
        }

        // Update easiness factor: EF' = f(EF, q)
        ef = ef + (0.1f - (5 - quality) * (0.08f + (5 - quality) * 0.02f));
        if (ef < 1.3f) ef = 1.3f;

        word.setRepetitions(n);
        word.setEasinessFactor(ef);
        word.setInterval(interval);

        // Set next review date
        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.DAY_OF_YEAR, interval);
        word.setNextReviewDate(calendar.getTimeInMillis());
    }
}
