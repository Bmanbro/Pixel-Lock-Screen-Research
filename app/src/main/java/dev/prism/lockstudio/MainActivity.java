package dev.prism.lockstudio;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private SceneView scene;
    private SceneSettings settings;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private TextView status;
    private Button importButton;
    private boolean importing;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state); settings = SceneSettings.load(this);
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(Ui.BG);
        Ui.inset(this, scroll);
        LinearLayout body = Ui.column(this); body.setPadding(Ui.dp(this, 24), Ui.dp(this, 18), Ui.dp(this, 24), Ui.dp(this, 28));
        scroll.addView(body); setContentView(scroll);

        LinearLayout heading = Ui.row(this);
        TextView title = Ui.text(this, "Prism", 34, Ui.INK); title.setTypeface(Typeface.create("serif", Typeface.NORMAL));
        heading.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView badge = Ui.text(this, "STUDIO  /  01", 10, Ui.MINT); badge.setLetterSpacing(.14f); heading.addView(badge);
        body.addView(heading);
        Ui.add(body, Ui.text(this, "A little depth. A different kind of time.", 14, Ui.MUTED), 4);

        LinearLayout stage = Ui.column(this); stage.setGravity(Gravity.CENTER);
        stage.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 14));
        stage.setBackground(Ui.shape(0xff162326, Ui.dp(this, 24), 0xff293d40));
        scene = new SceneView(this, true);
        stage.addView(scene, new LinearLayout.LayoutParams(Ui.dp(this, 156), Ui.dp(this, 338)));
        TextView live = Ui.text(this, "LIVE PREVIEW  ·  LOCAL TIME", 10, Ui.MUTED); live.setLetterSpacing(.12f);
        Ui.add(stage, live, 12); live.setGravity(Gravity.CENTER); Ui.add(body, stage, 22);

        LinearLayout actions = Ui.row(this);
        Ui.weighted(actions, Ui.button(this, "Open preview", true,
            v -> startActivity(new Intent(this, PreviewActivity.class))), false);
        importButton = Ui.button(this, "Import photo", false, v -> {
            if (!importing) startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 10);
        });
        Ui.weighted(actions, importButton, true); Ui.add(body, actions, 16);
        status = Ui.text(this, "", 12, Ui.MUTED); Ui.add(body, status, 10);

        section(body, "01", "Clock finish");
        choice(body, new String[]{"Glass", "Outline", "Solid"}, settings.style, index -> { settings.style = index; changed(); });
        choice(body, new String[]{"Tall", "Round", "Editorial"}, settings.font, index -> { settings.font = index; changed(); });
        choice(body, new String[]{"Mint", "Ice", "Rose", "Amber"}, settings.tint, index -> { settings.tint = index; changed(); });
        slider(body, "Clock size", Math.round((settings.size - .45f) / .51f * 100), n -> { settings.size = .45f + n / 100f * .51f; changed(); });
        slider(body, "Vertical position", Math.round((settings.position - .12f) / .52f * 100), n -> { settings.position = .12f + n / 100f * .52f; changed(); });
        toggle(body, "24-hour time", settings.twentyFour, checked -> { settings.twentyFour = checked; changed(); });

        section(body, "02", "Photo & depth");
        toggle(body, "Subject in front of clock", settings.depth, checked -> { settings.depth = checked; changed(); });
        LinearLayout photoActions = Ui.row(this);
        Ui.weighted(photoActions, Ui.button(this, "Paint subject", false, v -> {
            if (importing) { Ui.toast(this, "Wait for the photo to finish importing."); return; }
            if (!PhotoStore.photoFile(this).isFile()) { Ui.toast(this, "Import a photo first, then paint the subject to bring it forward."); return; }
            startActivity(new Intent(this, MaskActivity.class));
        }), false);
        Ui.weighted(photoActions, Ui.button(this, "Sample scene", false, v -> {
            if (importing) return;
            new AlertDialog.Builder(this).setTitle("Return to the mountain scene?")
                .setMessage("This removes the imported copy and depth mask from Prism. Your original photo stays in your gallery.")
                .setNegativeButton("Cancel", null).setPositiveButton("Use sample", (d, which) -> {
                    try { PhotoStore.reset(this); refresh(); } catch (Exception e) { Ui.toast(this, "Could not reset the photo."); }
                }).show();
        }), true); Ui.add(body, photoActions, 8);
        Ui.add(body, Ui.text(this, "Paint over the subject to let it overlap the clock. Photos and masks stay on this device.", 12, Ui.MUTED), 10);

        section(body, "03", "Try it on your Pixel");
        Ui.add(body, Ui.text(this, "Preview is an app screen. Open it, then turn the screen off and on to try it above the lock screen. Back returns to Android’s lock screen; Unlock uses Android authentication.", 13, Ui.MUTED), 4);
        toggle(body, "Include clock in live wallpaper", settings.wallpaperClock, checked -> { settings.wallpaperClock = checked; changed(); });
        Ui.add(body, Ui.text(this, "Live wallpaper keeps Pixel’s system clock and shortcuts. Adding Prism’s clock may show two clocks. Wallpaper cannot provide these preview shortcut buttons or replace the system clock.", 12, Ui.MUTED), 4);
        Ui.add(body, Ui.button(this, "Preview live wallpaper", false, v -> {
            new AlertDialog.Builder(this).setTitle("Live wallpaper experiment")
                .setMessage("Android will open its wallpaper preview. You choose whether and where to apply it. To restore your wallpaper later, use Wallpaper & style and select your previous image. Clock depth affects only Prism’s clock.")
                .setNegativeButton("Cancel", null).setPositiveButton("Open Android preview", (d, which) -> {
                    try { startActivity(new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                        .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(this, PrismWallpaper.class))); }
                    catch (android.content.ActivityNotFoundException e) { Ui.toast(this, "This device has no live wallpaper picker."); }
                }).show();
        }), 14);
        Ui.add(body, Ui.button(this, "Open Wallpaper & style", false, v -> {
            try { startActivity(new Intent(Intent.ACTION_SET_WALLPAPER)); }
            catch (android.content.ActivityNotFoundException e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        }), 10);
    }
    private interface Index { void accept(int value); }
    private interface Checked { void accept(boolean value); }
    private void section(LinearLayout body, String number, String label) {
        TextView v = Ui.text(this, number + "   /   " + label, 16, Ui.INK);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); Ui.add(body, v, 26);
    }
    private void choice(LinearLayout body, String[] choices, int initial, Index selected) {
        LinearLayout row = Ui.row(this); Button[] buttons = new Button[choices.length];
        for (int i = 0; i < choices.length; i++) {
            final int index = i;
            buttons[i] = Ui.button(this, choices[i], i == initial, v -> {
                selected.accept(index);
                for (int j = 0; j < buttons.length; j++) {
                    buttons[j].setTextColor(j == index ? Ui.BG : Ui.INK);
                    buttons[j].setBackground(Ui.shape(j == index ? Ui.MINT : Ui.CARD, Ui.dp(this, 16), 0));
                    buttons[j].setSelected(j == index);
                }
            });
            buttons[i].setTextSize(12); buttons[i].setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            buttons[i].setSelected(i == initial); Ui.weighted(row, buttons[i], i == choices.length - 1);
        }
        Ui.add(body, row, 10);
    }
    private void slider(LinearLayout body, String label, int progress, Index changed) {
        Ui.add(body, Ui.text(this, label, 13, Ui.MUTED), 16);
        SeekBar bar = new SeekBar(this); bar.setContentDescription(label); bar.setMax(100); bar.setProgress(progress);
        bar.setMinimumHeight(Ui.dp(this, 48));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar b, int p, boolean user) { if (user) changed.accept(p); }
            @Override public void onStartTrackingTouch(SeekBar b) {}
            @Override public void onStopTrackingTouch(SeekBar b) {}
        }); Ui.add(body, bar, 0);
    }
    private void toggle(LinearLayout body, String label, boolean checked, Checked change) {
        Switch toggle = new Switch(this); toggle.setText(label); toggle.setTextSize(14); toggle.setTextColor(Ui.INK);
        toggle.setMinimumHeight(Ui.dp(this, 52)); toggle.setChecked(checked);
        toggle.setOnCheckedChangeListener((v, value) -> change.accept(value)); Ui.add(body, toggle, 8);
    }
    private void changed() { settings.save(this); scene.settings = settings; scene.invalidate(); }
    private void refresh() {
        if (scene == null) return; scene.reload(); settings = SceneSettings.load(this);
        status.setText(scene.renderer.hasPhoto()
            ? (scene.renderer.hasDepthMask() ? "Your photo  ·  Depth mask ready" : "Your photo  ·  Paint a subject to add depth")
            : "Alpine dusk  ·  Original layered artwork");
    }
    @Override protected void onResume() { super.onResume(); refresh(); }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == 10 && result == RESULT_OK && data != null && data.getData() != null) {
            importing = true; importButton.setEnabled(false); status.setText(R.string.importing_photo);
            android.net.Uri uri = data.getData();
            io.execute(() -> {
                boolean success;
                try { PhotoStore.importPhoto(getApplicationContext(), uri); success = true; }
                catch (Exception e) { success = false; }
                boolean done = success;
                runOnUiThread(() -> {
                    importing = false;
                    if (!isDestroyed()) { importButton.setEnabled(true); refresh(); if (!done) Ui.toast(this, "Could not open this image. Try another photo."); }
                });
            });
        }
    }
    @Override protected void onDestroy() { io.shutdown(); super.onDestroy(); }
}
