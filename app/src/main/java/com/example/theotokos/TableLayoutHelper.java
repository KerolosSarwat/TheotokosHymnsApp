package com.example.theotokos;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TableLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.preference.PreferenceManager;

import com.google.android.material.card.MaterialCardView;

public class TableLayoutHelper {
    public static TableLayout createTableLayout(Context context, String[] arabic, String[] coptic, String[] copticArabic) {
        return createTableLayout(context, arabic, coptic, copticArabic, true, true, true);
    }

    public static TableLayout createTableLayout(Context context, String[] arabic, String[] coptic,
                                                String[] copticArabic, boolean showArabic,
                                                boolean showCoptic, boolean showCopticArabic) {
        TableLayout container = new TableLayout(context);
        container.setLayoutParams(new TableLayout.LayoutParams(
                TableLayout.LayoutParams.MATCH_PARENT, TableLayout.LayoutParams.WRAP_CONTENT));

        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(context);
        int fontSize = SettingsFragment.getFontSize(preferences);

        if (showArabic) addLanguageCard(context, container, "النص العربي", arabic, fontSize, true);
        if (showCoptic) addLanguageCard(context, container, "النص القبطي", coptic, fontSize, false);
        if (showCopticArabic) addLanguageCard(context, container, "القبطي المعرب", copticArabic, fontSize, false);

        if (container.getChildCount() == 0) {
            TextView empty = new TextView(context);
            empty.setText("اختر لغة واحدة على الأقل من إعدادات العرض.");
            empty.setTextColor(ContextCompat.getColor(context, R.color.coptic_ink));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(context, 20), dp(context, 24), dp(context, 20), dp(context, 24));
            container.addView(empty);
        }
        return container;
    }

    private static void addLanguageCard(Context context, TableLayout container, String heading,
                                        String[] lines, int fontSize, boolean rtl) {
        MaterialCardView card = new MaterialCardView(context);
        TableLayout.LayoutParams cardParams = new TableLayout.LayoutParams(
                TableLayout.LayoutParams.MATCH_PARENT, TableLayout.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(0, dp(context, 6), 0, dp(context, 10));
        card.setLayoutParams(cardParams);
        card.setRadius(dp(context, 18));
        card.setCardElevation(dp(context, 1));
        card.setCardBackgroundColor(ContextCompat.getColor(context, R.color.white));
        card.setStrokeWidth(dp(context, 1));
        card.setStrokeColor(ContextCompat.getColor(context, R.color.nav_indicator_color));

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(context, 18), dp(context, 14), dp(context, 18), dp(context, 18));

        TextView title = new TextView(context);
        title.setText(heading);
        title.setTextColor(ContextCompat.getColor(context, R.color.coptic_navy));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setGravity(rtl ? Gravity.END : Gravity.CENTER);
        title.setPadding(0, 0, 0, dp(context, 10));
        content.addView(title);

        TextView body = new TextView(context);
        body.setText(joinLines(lines));
        body.setTextColor(ContextCompat.getColor(context, R.color.coptic_ink));
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize);
        body.setLineSpacing(dp(context, 5), 1.0f);
        body.setGravity(rtl ? Gravity.END : Gravity.CENTER);
        body.setTextDirection(rtl ? TextView.TEXT_DIRECTION_RTL : TextView.TEXT_DIRECTION_LTR);
        if (!rtl) {
            Typeface copticTypeface = ResourcesCompat.getFont(context, R.font.avva_shenouda);
            if (copticTypeface != null) body.setTypeface(copticTypeface);
        }
        content.addView(body);

        card.addView(content);
        container.addView(card);
    }

    private static String joinLines(String[] lines) {
        if (lines == null || lines.length == 0) return "";
        StringBuilder text = new StringBuilder();
        for (String line : lines) {
            if (text.length() > 0) text.append('\n');
            if (line != null) text.append(line.trim());
        }
        return text.toString().trim();
    }

    private static int dp(Context context, int value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }
}
