package com.example.theotokos;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.View;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import androidx.core.content.res.ResourcesCompat;
import androidx.preference.PreferenceManager;

public class TableLayoutHelper {

    public static TableLayout createTableLayout(Context context, String[] column1, String[] column2, String[] column3) {
        return createTableLayout(context, column1, column2, column3, true, true, true);
    }

    public static TableLayout createTableLayout(Context context, String[] column1, String[] column2, String[] column3, boolean showArabic, boolean showCoptic, boolean showCopticArabic) {
        TableLayout tableLayout = new TableLayout(context);
        tableLayout.setLayoutParams(new TableLayout.LayoutParams(TableLayout.LayoutParams.MATCH_PARENT, TableLayout.LayoutParams.WRAP_CONTENT));

        int rowCount = Math.max(column1.length, Math.max(column2.length, column3.length));

        SharedPreferences sharedPreferences = PreferenceManager.getDefaultSharedPreferences(context);
        int fontSize = SettingsFragment.getFontSize(sharedPreferences);

        for (int i = 0; i < rowCount; i++) {
            TableRow tableRow = new TableRow(context);
            tableRow.setLayoutParams(new TableRow.LayoutParams(TableRow.LayoutParams.MATCH_PARENT, TableRow.LayoutParams.WRAP_CONTENT));

            // Column 1 (Arabic)
            if (showArabic) {
                String value1 = i < column1.length ? column1[i] : "";
                TextView textView1 = new TextView(context);
                textView1.setText(value1);
                textView1.setTextColor(Color.BLACK);
                textView1.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize);
                textView1.setLayoutParams(new TableRow.LayoutParams(0, TableRow.LayoutParams.WRAP_CONTENT, 1f));
                textView1.setPadding(16, 8, 16, 10);
                tableRow.addView(textView1);
            }

            // Column 2 (Coptic)
            if (showCoptic) {
                String value2 = i < column2.length ? column2[i] : "";
                TextView textView2 = new TextView(context);
                textView2.setText(value2);
                textView2.setTextColor(Color.BLACK);
                textView2.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize);
                // Typeface typeface = ResourcesCompat.getFont(context, R.font.coptic_font);
                // textView2.setTypeface(typeface);
                textView2.setLayoutParams(new TableRow.LayoutParams(0, TableRow.LayoutParams.WRAP_CONTENT, 1f));
                textView2.setPadding(16, 8, 16, 10);
                tableRow.addView(textView2);
            }

            // Column 3 (Coptic-Arabic)
            if (showCopticArabic) {
                String value3 = i < column3.length ? column3[i] : "";
                TextView textView3 = new TextView(context);
                textView3.setText(value3);
                textView3.setTextColor(Color.BLACK);
                textView3.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize);
                textView3.setLayoutParams(new TableRow.LayoutParams(0, TableRow.LayoutParams.WRAP_CONTENT, 1f));
                textView3.setPadding(16, 8, 16, 10);
                tableRow.addView(textView3);
            }

            tableLayout.addView(tableRow);
        }

        return tableLayout;
    }
}