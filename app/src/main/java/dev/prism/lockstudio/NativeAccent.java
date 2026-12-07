package dev.prism.lockstudio;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

final class NativeAccent {
    static final String KEY="theme_customization_overlay_packages";
    private static AccentPalette transaction(Context c) {
        SharedPreferences p=c.getSharedPreferences("native_accent_recovery",Context.MODE_PRIVATE);
        return new AccentPalette(new ClockReplacement.Store() {
            public String read(){return Settings.Secure.getString(c.getContentResolver(),KEY);}
            public void write(String value){if(!Settings.Secure.putString(c.getContentResolver(),KEY,value))throw new IllegalStateException("Android refused the accent setting.");}
            public String backup(){return p.getString("original",null);}
            public String applied(){return p.getString("applied",null);}
            public boolean pending(){return p.getBoolean("pending",false);}
            public void save(String original,String applied){
                if(!p.edit().putString("original",original).putString("applied",applied).putBoolean("pending",true).commit())
                    throw new IllegalStateException("Could not save theme recovery data.");
            }
            public void clear(){if(!p.edit().clear().commit())throw new IllegalStateException("Could not finish theme recovery.");}
        });
    }
    static void apply(Context c,int color) throws Exception {
        if(!NativeClock.supported() || !NativeClock.permitted(c))throw new IllegalStateException("This option needs the validated Pixel build and USB setup.");
        transaction(c).apply(color);
    }
    static boolean restore(Context c){return transaction(c).restore();}
}
