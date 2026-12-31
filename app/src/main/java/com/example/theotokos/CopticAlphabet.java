package com.example.theotokos;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.GridLayout;
import android.widget.TextView;

/** The 32-letter Coptic alphabet grid; tapping a letter opens tracing practice. */
final class CopticAlphabet {
    // capital, small, Arabic name, pronunciation hint (empty when not provided by the design)
    private static final String[][] LETTERS = {
            {"Ⲁ", "ⲁ", "ألفا", "يُنطق: أ / ا"},
            {"Ⲃ", "ⲃ", "فيتا", "يُنطق: ف / ب"},
            {"Ⲅ", "ⲅ", "غما", "يُنطق: ج / غ / ن"},
            {"Ⲇ", "ⲇ", "دلدا", "يُنطق: د / ذ"},
            {"Ⲉ", "ⲉ", "إي", "يُنطق: ي خفيفة"},
            {"Ⲋ", "ⲋ", "سو", ""},
            {"Ⲍ", "ⲍ", "زيتا", ""},
            {"Ⲏ", "ⲏ", "إيتا", ""},
            {"Ⲑ", "ⲑ", "ثيتا", "يُنطق: ث / ت"},
            {"Ⲓ", "ⲓ", "يوتا", ""},
            {"Ⲕ", "ⲕ", "كبا", ""},
            {"Ⲗ", "ⲗ", "لولا", ""},
            {"Ⲙ", "ⲙ", "مي", ""},
            {"Ⲛ", "ⲛ", "ني", ""},
            {"Ⲝ", "ⲝ", "إكسي", ""},
            {"Ⲟ", "ⲟ", "أو", ""},
            {"Ⲡ", "ⲡ", "بي", ""},
            {"Ⲣ", "ⲣ", "رو", ""},
            {"Ⲥ", "ⲥ", "سيما", ""},
            {"Ⲧ", "ⲧ", "تاف", ""},
            {"Ⲩ", "ⲩ", "إبسلون", ""},
            {"Ⲫ", "ⲫ", "في", ""},
            {"Ⲭ", "ⲭ", "كي", ""},
            {"Ⲯ", "ⲯ", "إبسي", ""},
            {"Ⲱ", "ⲱ", "أوأو", ""},
            {"Ϣ", "ϣ", "شاي", ""},
            {"Ϥ", "ϥ", "فاي", ""},
            {"Ϧ", "ϧ", "خاي", ""},
            {"Ϩ", "ϩ", "هوري", ""},
            {"Ϫ", "ϫ", "جنجا", ""},
            {"Ϭ", "ϭ", "تشيما", ""},
            {"Ϯ", "ϯ", "تي", ""}
    };

    static void fill(GridLayout grid) {
        Context context = grid.getContext();
        int margin = (int) (4 * context.getResources().getDisplayMetrics().density);
        for (String[] letter : LETTERS) {
            View card = LayoutInflater.from(context).inflate(R.layout.item_alphabet_letter, grid, false);
            ((TextView) card.findViewById(R.id.letterGlyphs)).setText(letter[0] + " " + letter[1]);
            ((TextView) card.findViewById(R.id.letterName)).setText(letter[2]);
            TextView sound = card.findViewById(R.id.letterSound);
            sound.setText(letter[3]);
            sound.setVisibility(letter[3].isEmpty() ? View.GONE : View.VISIBLE);
            card.setOnClickListener(v -> {
                Coptic data = new Coptic();
                data.setBigLetter(letter[0]);
                data.setSmallLetter(letter[1]);
                data.setLetterName(letter[2]);
                context.startActivity(new Intent(context, CopticLetterActivity.class)
                        .putExtra("coptic", data));
            });
            GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED, GridLayout.FILL),
                    GridLayout.spec(GridLayout.UNDEFINED, 1f));
            params.width = 0;
            params.setMargins(margin, margin, margin, margin);
            grid.addView(card, params);
        }
    }

    private CopticAlphabet() {}
}
