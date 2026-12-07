package dev.prism.lockstudio;

import android.content.Context;
import org.json.*;
import java.util.*;

final class StylePresets {
    private static final String PREFS="clock_styles";
    static String encode(SceneSettings s) throws JSONException {
        return new JSONObject().put("style",s.style).put("font",s.font).put("customFont",s.customFont)
            .put("color",s.clockColor()).put("endColor",s.endColor).put("gradient",s.gradient)
            .put("width",s.size).put("height",s.height).put("x",s.horizontal).put("y",s.position)
            .put("spacing",s.spacing).put("opacity",s.opacity).put("depth",s.depth).put("twentyFour",s.twentyFour).toString();
    }
    static void decode(String raw, SceneSettings s) throws JSONException {
        JSONObject j=new JSONObject(raw);
        s.style=Math.max(0,Math.min(2,j.getInt("style"))); s.font=Math.max(0,Math.min(FontCatalog.NAMES.length-1,j.getInt("font")));
        s.customFont=j.optString("customFont",""); s.customColor=true; s.color=j.getInt("color")|0xff000000;
        s.endColor=j.optInt("endColor",0xffbfa6ff)|0xff000000; s.gradient=j.optBoolean("gradient");
        s.size=ClockMath.clamp((float)j.getDouble("width"),.2f,1f); s.height=ClockMath.clamp((float)j.getDouble("height"),.06f,.60f);
        s.horizontal=ClockMath.clamp((float)j.getDouble("x"),0,1); s.position=ClockMath.clamp((float)j.getDouble("y"),.06f,.75f);
        s.spacing=ClockMath.clamp((float)j.getDouble("spacing"),-.02f,.12f); s.opacity=ClockMath.clamp((float)j.getDouble("opacity"),.15f,1f);
        s.depth=j.optBoolean("depth",true); s.twentyFour=j.optBoolean("twentyFour");
    }
    static List<String> names(Context c) { List<String> names=new ArrayList<>(c.getSharedPreferences(PREFS,0).getAll().keySet()); Collections.sort(names); return names; }
    static void save(Context c,String name,SceneSettings s) throws JSONException {
        if(!c.getSharedPreferences(PREFS,0).edit().putString(name,encode(s)).commit()) throw new IllegalStateException("Could not save style");
    }
    static void load(Context c,String name,SceneSettings s) throws JSONException { decode(c.getSharedPreferences(PREFS,0).getString(name,"{}"),s); }
    static void delete(Context c,String name) { c.getSharedPreferences(PREFS,0).edit().remove(name).apply(); }
    static void builtin(int index,SceneSettings s) {
        s.customFont="";s.customColor=true;s.opacity=1;s.spacing=.015f;s.size=.86f;s.horizontal=.5f;s.position=.19f;s.gradient=false;
        switch(index) {
            case 1: s.font=7;s.style=2;s.height=.17f;s.color=0xffffe1bf;s.position=.15f;break;
            case 2: s.font=5;s.style=1;s.height=.20f;s.color=0xff78f9dd;s.spacing=.035f;break;
            case 3: s.font=10;s.style=2;s.height=.12f;s.size=.58f;s.color=0xffffffff;s.position=.14f;break;
            default:s.font=3;s.style=0;s.height=.33f;s.color=0xffc5f3d8;s.endColor=0xffbddaff;s.gradient=true;break;
        }
    }
}
