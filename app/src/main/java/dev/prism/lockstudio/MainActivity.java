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
    private Button importButton, fontButton;
    private boolean importing;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state); settings = SceneSettings.load(this);
        LinearLayout root = Ui.column(this); root.setBackgroundColor(Ui.BG); Ui.inset(this, root); setContentView(root);
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(Ui.BG);
        LinearLayout body = Ui.column(this); body.setPadding(Ui.dp(this, 24), Ui.dp(this, 18), Ui.dp(this, 24), Ui.dp(this, 28));
        root.addView(body);

        LinearLayout heading = Ui.row(this);
        TextView title = Ui.text(this, "Prism", 34, Ui.INK); title.setTypeface(Typeface.create("serif", Typeface.NORMAL));
        heading.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView badge = Ui.text(this, "STUDIO  /  02", 10, Ui.MINT); badge.setLetterSpacing(.14f); heading.addView(badge);
        body.addView(heading);
        Ui.add(body, Ui.text(this, "A little depth. A different kind of time.", 14, Ui.MUTED), 4);

        LinearLayout stage = Ui.column(this); stage.setGravity(Gravity.CENTER);
        stage.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        stage.setBackground(Ui.shape(0xff162326, Ui.dp(this, 24), 0xff293d40));
        scene = new SceneView(this, true);
        stage.addView(scene, new LinearLayout.LayoutParams(Ui.dp(this, 92), Ui.dp(this, 198)));
        TextView live = Ui.text(this, "LIVE PREVIEW  ·  LOCAL TIME", 10, Ui.MUTED); live.setLetterSpacing(.12f);
        Ui.add(stage, live, 6); live.setGravity(Gravity.CENTER); Ui.add(body, stage, 10);

        LinearLayout actions = Ui.row(this);
        Ui.weighted(actions, Ui.button(this, "Open preview", true,
            v -> startActivity(new Intent(this, PreviewActivity.class))), false);
        importButton = Ui.button(this, "Import photo", false, v -> {
            if (!importing) startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 10);
        });
        Ui.weighted(actions, importButton, true); Ui.add(body, actions, 8);
        status = Ui.text(this, "", 12, Ui.MUTED); Ui.add(body, status, 10);

        body = Ui.column(this); body.setPadding(Ui.dp(this,24),0,Ui.dp(this,24),Ui.dp(this,24));
        scroll.addView(body); root.addView(scroll, new LinearLayout.LayoutParams(-1,0,1));
        section(body, "01", "Clock finish");
        choice(body, new String[]{"Glass", "Outline", "Solid"}, settings.style, index -> { settings.style = index; changed(); });
        fontButton = Ui.button(this, "Font library", false, v -> chooseFont()); Ui.add(body, fontButton, 10);
        Ui.add(body, Ui.button(this, "Import TTF / OTF", false, v -> {
            if (!importing) startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 11);
        }), 8);
        LinearLayout palette = Ui.row(this);
        for (int color : new int[]{0xffc5f3d8,0xffd9eaff,0xffffc5d7,0xffffd49d,0xffe7dcff,0xff77e5e0}) {
            Button swatch = Ui.button(this, "", false, v -> {settings.customColor=true;settings.color=color;changed();});
            swatch.setContentDescription("Clock color " + ClockColors.hex(color)); swatch.setBackground(Ui.shape(color, Ui.dp(this,18), 0)); Ui.weighted(palette,swatch,false);
        }
        Ui.add(body,palette,12);
        Ui.add(body,Ui.button(this,"Custom color & hex",false,v -> ClockColors.show(this,"Clock color",settings.clockColor(),color -> {settings.customColor=true;settings.color=color;changed();})),8);
        toggle(body, "Two-color gradient", settings.gradient, checked -> {settings.gradient=checked;changed();});
        Ui.add(body,Ui.button(this,"Gradient end color",false,v -> ClockColors.show(this,"Gradient end color",settings.endColor,color -> {settings.endColor=color;changed();})),4);
        slider(body,"Clock width", percent(settings.size,.2f,1f),n -> {settings.size=.2f+n/100f*.8f;changed();});
        slider(body,"Clock height",percent(settings.height,.06f,.60f),n -> {settings.height=.06f+n/100f*.54f;changed();});
        slider(body,"Vertical position",percent(settings.position,.06f,.75f),n -> {settings.position=.06f+n/100f*.69f;changed();});
        slider(body,"Horizontal position",Math.round(settings.horizontal*100),n -> {settings.horizontal=n/100f;changed();});
        slider(body,"Digit spacing",percent(settings.spacing,-.02f,.12f),n -> {settings.spacing=-.02f+n/100f*.14f;changed();});
        slider(body,"Clock opacity",percent(settings.opacity,.15f,1f),n -> {settings.opacity=.15f+n/100f*.85f;changed();});
        toggle(body, "24-hour time", settings.twentyFour, checked -> { settings.twentyFour = checked; changed(); });

        LinearLayout styles = Ui.row(this);
        Ui.weighted(styles,Ui.button(this,"Style collection",false,v -> chooseStyle()),false);
        Ui.weighted(styles,Ui.button(this,"Save style",false,v -> saveStyle()),true);Ui.add(body,styles,12);
        Ui.add(body,Ui.button(this,"Match system accent",false,v -> new AlertDialog.Builder(this)
            .setTitle("Match Android to this clock color?")
            .setMessage("Android will generate matching colors for native controls, including fingerprint and shortcut backgrounds. This also changes system colors and other apps. Date/weather keeps Android’s contrast colors. Restore system accent returns your previous theme; restore before uninstalling Prism.")
            .setNegativeButton("Cancel",null).setPositiveButton("Apply system-wide",(d,w) -> {
                try {NativeAccent.apply(this,settings.clockColor());Ui.toast(this,"System accent applied. Android may use a lighter shade.");}
                catch(Exception e){Ui.toast(this,e.getMessage()==null?"Could not apply system accent.":e.getMessage());}
            }).show()),10);
        Ui.add(body,Ui.button(this,"Restore system accent",false,v -> {
            try {Ui.toast(this,NativeAccent.restore(this)?"Previous system accent restored.":"No Prism accent to restore; your current theme is kept.");}
            catch(RuntimeException e){Ui.toast(this,"Accent restore failed. Keep Prism installed and retry after USB setup.");}
        }),8);
        Ui.add(body,Ui.button(this,"Match lock screen controls",false,v -> new AlertDialog.Builder(this)
            .setTitle("Style native lock screen controls")
            .setMessage("Prism uses Accessibility access to place matching artwork over date, weather, fingerprint and recognized shortcuts. It reads their positions and labels only, never notifications, PIN input or app text. Nothing is saved or sent. Touches go directly to Android. Unknown icons stay native. Your photo briefly covers the wake animation, delaying other lock-screen information for about a second. Artwork hides during unlock. Works with Prism clock on this tested Pixel build.")
            .setNegativeButton("Cancel",null).setPositiveButton("Open accessibility settings",(d,w) -> {
                ControlSkinService.request(this,true);
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                Ui.toast(this,"Choose Prism control styling and turn it on.");
            }).show()),10);
        Ui.add(body,Ui.button(this,"Show original controls",false,v -> {ControlSkinService.request(this,false);Ui.toast(this,"Original Android controls shown.");}),8);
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
        Ui.add(body, Ui.text(this, "Auto-select a subject, tap a color region, or refine with zoom and undo. Photos and masks stay on this device.", 12, Ui.MUTED), 10);

        section(body, "03", "Your lock screen");
        Ui.add(body, Ui.text(this, "Apply Prism’s live wallpaper, then enable its clock. Android keeps your fingerprint, notifications, date and shortcuts. Restore the Pixel clock before uninstalling Prism or clearing its data.", 13, Ui.MUTED), 4);
        Ui.add(body, Ui.button(this, "Apply live wallpaper", true, v -> {
            try { startActivity(new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(this, PrismWallpaper.class))); }
            catch (android.content.ActivityNotFoundException e) { Ui.toast(this, "This device has no live wallpaper picker."); }
        }), 14);
        Ui.add(body, Ui.button(this, "Use Prism clock", true, v -> {
            try { NativeClock.enable(this); refresh(); Ui.toast(this, "Prism clock is live. Lock your phone to see it."); }
            catch (Exception e) { Ui.toast(this, e.getMessage() == null ? "Could not enable clock replacement." : e.getMessage()); }
        }), 10);
        Ui.add(body, Ui.button(this, "Restore Pixel clock", false, v -> {
            try { NativeClock.restore(this); refresh(); Ui.toast(this, "Pixel clock restored."); }
            catch (RuntimeException e) { Ui.toast(this, "Restore failed. Keep Prism installed and reconnect USB for recovery."); }
        }), 10);
        Ui.add(body, Ui.button(this, "Open Wallpaper & style", false, v -> {
            try { startActivity(new Intent(Intent.ACTION_SET_WALLPAPER)); }
            catch (android.content.ActivityNotFoundException e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
        }), 10);
    }
    private static int percent(float value,float low,float high) { return Math.round((value-low)/(high-low)*100); }
    private void chooseFont() {
        java.util.List<String> imports=FontCatalog.imported(this);
        java.util.List<String> labels=new java.util.ArrayList<>(java.util.Arrays.asList(FontCatalog.NAMES));
        for(String id:imports) labels.add(FontCatalog.label(this,id));
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,labels) {
            @Override public android.view.View getView(int position,android.view.View recycled,android.view.ViewGroup parent) {
                TextView v=(TextView)super.getView(position,recycled,parent);v.setTextSize(22);
                v.setText(getString(R.string.font_sample,labels.get(position)));v.setMinHeight(Ui.dp(MainActivity.this,64));
                v.setTypeface(FontCatalog.face(MainActivity.this,position<FontCatalog.NAMES.length?position:0,position<FontCatalog.NAMES.length?"":imports.get(position-FontCatalog.NAMES.length)));
                return v;
            }
        };
        new AlertDialog.Builder(this).setTitle("Choose a clock font").setAdapter(adapter,(d,which) -> {
            settings.font=which<FontCatalog.NAMES.length?which:0;
            settings.customFont=which<FontCatalog.NAMES.length?"":imports.get(which-FontCatalog.NAMES.length);
            changed();updateFontLabel();
        }).setNegativeButton("Cancel",null).show();
    }
    private void updateFontLabel() {
        if(fontButton!=null)fontButton.setText(getString(R.string.font_label,settings.customFont.isEmpty()?FontCatalog.NAMES[settings.font]:FontCatalog.label(this,settings.customFont)));
    }
    private void chooseStyle() {
        java.util.List<String> saved=StylePresets.names(this);
        java.util.List<String> names=new java.util.ArrayList<>(java.util.List.of("Alpine Glass","Editorial","Neon","Minimal"));names.addAll(saved);
        new AlertDialog.Builder(this).setTitle("Style collection").setItems(names.toArray(new String[0]),(d,which) -> {
            if(which<4) {StylePresets.builtin(which,settings);changed();recreate();return;}
            String name=saved.get(which-4);
            new AlertDialog.Builder(this).setTitle(name).setPositiveButton("Load",(a,b) -> {
                try {StylePresets.load(this,name,settings);changed();recreate();}catch(Exception e){Ui.toast(this,"Could not load this style.");}
            }).setNeutralButton("Delete",(a,b) -> StylePresets.delete(this,name)).setNegativeButton("Cancel",null).show();
        }).setNegativeButton("Cancel",null).show();
    }
    private void saveStyle() {
        EditText name=new EditText(this);name.setSingleLine();name.setHint("Style name");name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Save clock style").setView(name).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        d.setOnShowListener(v -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            String value=name.getText().toString().trim();if(value.isEmpty()){name.setError("Give this style a name");return;}
            try {StylePresets.save(this,value,settings);d.dismiss();Ui.toast(this,"Style saved.");}catch(Exception e){Ui.toast(this,"Could not save style.");}
        }));d.show();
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
        if (scene == null) return; NativeClock.reconcile(this); scene.reload(); settings = SceneSettings.load(this);updateFontLabel();
        status.setText(getString(R.string.scene_status, NativeClock.active(this) ? "PRISM CLOCK ACTIVE  ·  " : "", scene.renderer.hasPhoto()
            ? (scene.renderer.hasDepthMask() ? "Your photo  ·  Depth mask ready" : "Your photo  ·  Paint a subject to add depth")
            : "Alpine dusk  ·  Original layered artwork"));
    }
    @Override protected void onResume() { super.onResume(); refresh(); }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == 11 && result == RESULT_OK && data != null && data.getData() != null) {
            importing=true; importButton.setEnabled(false); android.net.Uri uri=data.getData();
            io.execute(() -> {
                String id=null,error=null;try{id=FontCatalog.importFont(getApplicationContext(),uri);}catch(Exception e){error=e.getMessage();}
                final String imported=id,message=error;
                runOnUiThread(() -> {importing=false;if(isDestroyed())return;importButton.setEnabled(true);
                    if(imported!=null){settings.customFont=imported;changed();updateFontLabel();Ui.toast(this,"Font added to your library.");}
                    else Ui.toast(this,message==null?"Could not import this font.":message);
                });
            });
        }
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
