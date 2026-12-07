package dev.prism.lockstudio;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.text.InputFilter;
import android.widget.*;
import java.util.Locale;
import java.util.function.IntConsumer;

final class ClockColors {
    static String hex(int c) { return String.format(Locale.ROOT, "%06X", c & 0xffffff); }
    static void show(Context c, String title, int initial, IntConsumer chosen) {
        LinearLayout body = Ui.column(c); body.setPadding(Ui.dp(c,20), Ui.dp(c,12), Ui.dp(c,20), 0);
        TextView swatch = Ui.text(c, "12:48", 40, initial); swatch.setGravity(android.view.Gravity.CENTER);
        swatch.setBackground(Ui.shape(Ui.BG, Ui.dp(c,16), 0)); Ui.add(body, swatch, 0);
        EditText hex = new EditText(c); hex.setSingleLine(); hex.setHint("RRGGBB"); hex.setContentDescription("Clock color hex");
        hex.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)}); hex.setText(ClockColors.hex(initial)); Ui.add(body, hex, 8);
        float[] hsv = new float[3]; Color.colorToHSV(initial, hsv);
        String[] names = {"Hue", "Saturation", "Brightness"};
        for (int i=0;i<3;i++) {
            final int channel=i; Ui.add(body, Ui.text(c,names[i],12,Ui.MUTED),6);
            SeekBar bar = new SeekBar(c); bar.setMax(i==0?360:100); bar.setProgress(Math.round(hsv[i]*(i==0?1:100)));
            bar.setContentDescription(names[i]); bar.setMinimumHeight(Ui.dp(c,40)); body.addView(bar);
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar b,int p,boolean user) { if(user) { hsv[channel]=p/(channel==0?1f:100f); int color=Color.HSVToColor(hsv); swatch.setTextColor(color); hex.setText(ClockColors.hex(color)); } }
                public void onStartTrackingTouch(SeekBar b){} public void onStopTrackingTouch(SeekBar b){}
            });
        }
        AlertDialog dialog = new AlertDialog.Builder(c).setTitle(title).setView(body).setNegativeButton("Cancel",null).setPositiveButton("Use color",null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = hex.getText().toString().trim().replace("#", "");
            if (!value.matches("[0-9a-fA-F]{6}")) { hex.setError("Enter six hexadecimal digits"); return; }
            chosen.accept(Color.parseColor("#"+value)); dialog.dismiss();
        })); dialog.show();
    }
}
