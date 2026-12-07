package dev.prism.lockstudio;

import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.*;
import android.net.Uri;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.nio.file.Files;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class CustomizationTest {
    final Context c=InstrumentationRegistry.getInstrumentation().getTargetContext();
    @Test public void everyFontRendersAndExportsReviewSheet() throws Exception {
        Bitmap sheet=Bitmap.createBitmap(800,FontCatalog.NAMES.length*240,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(sheet);canvas.drawColor(0xff15232c);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(Color.WHITE);p.setTextSize(24);
        for(int i=0;i<FontCatalog.NAMES.length;i++) {
            p.setStyle(Paint.Style.FILL);canvas.drawText(FontCatalog.NAMES[i],20,i*240+30,p);
            Path glyph=ClockGlyphs.outline(FontCatalog.face(c,i,""),"6:89",.02f,new RectF(20,i*240+45,780,i*240+220));
            assertFalse(FontCatalog.NAMES[i]+" should have visible digits",glyph.isEmpty());
            RectF bounds=new RectF();glyph.computeBounds(bounds,true);assertTrue(bounds.width()>300);assertTrue(bounds.height()>100);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);canvas.drawPath(glyph,p);
        }
        PhotoStore.save(new File(c.getCacheDir(),"font-review.png"),sheet);sheet.recycle();
    }
    @Test public void tallSixHasNoInteriorContourSeam() {
        Typeface face=FontCatalog.face(c,0,"");
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setTypeface(face);p.setTextSize(400);
        Path raw=new Path();p.getTextPath("6",0,1,20,420,raw);
        Path normalized=new Path();assertTrue(normalized.op(raw,new Path(),Path.Op.UNION));
        Bitmap fillRaw=Bitmap.createBitmap(450,480,Bitmap.Config.ARGB_8888),fillClean=Bitmap.createBitmap(450,480,Bitmap.Config.ARGB_8888);
        p.setColor(Color.WHITE);new Canvas(fillRaw).drawPath(raw,p);new Canvas(fillClean).drawPath(normalized,p);
        int changed=0,ink=0;
        for(int y=0;y<480;y++)for(int x=0;x<450;x++){if(Color.alpha(fillRaw.getPixel(x,y))>200)ink++;if(Math.abs(Color.alpha(fillRaw.getPixel(x,y))-Color.alpha(fillClean.getPixel(x,y)))>80)changed++;}
        assertTrue("Preserve the glyph fill while removing overlapping stroke boundaries",changed<Math.max(40,ink/100));
        fillRaw.recycle();fillClean.recycle();
    }
    @Test public void customFontImportAcceptsFontAndRejectsInvalidWithoutReplacingLibrary() throws Exception {
        File dir=new File(c.getCacheDir(),"font-import-test");dir.mkdirs();
        Context isolated=new ContextWrapper(c){
            @Override public File getFilesDir(){return dir;}
            @Override public android.content.SharedPreferences getSharedPreferences(String name,int mode){return c.getSharedPreferences("test_"+name,mode);}
        };
        File source=new File(dir,"font.ttf");
        try(InputStream in=c.getAssets().open("fonts/bebas.ttf")){Files.copy(in,source.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
        String id=FontCatalog.importFont(isolated,Uri.fromFile(source));
        assertTrue(new File(FontCatalog.directory(isolated),id).isFile());
        assertNotNull(FontCatalog.face(isolated,0,id));
        File invalid=new File(dir,"invalid.ttf");Files.write(invalid.toPath(),"This is not a font".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertThrows(Exception.class,()->FontCatalog.importFont(isolated,Uri.fromFile(invalid)));
        assertEquals(1,FontCatalog.imported(isolated).size());
        for(File f:FontCatalog.directory(isolated).listFiles())f.delete();source.delete();invalid.delete();
        isolated.getSharedPreferences("font_labels",0).edit().clear().commit();
    }
    @Test public void fontAndCustomColorUiSurviveRecreation() {
        SceneSettings original=SceneSettings.load(c);
        try(androidx.test.core.app.ActivityScenario<MainActivity> activity=androidx.test.core.app.ActivityScenario.launch(MainActivity.class)) {
            androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withText(org.hamcrest.Matchers.startsWith("Font ·")))
                .perform(androidx.test.espresso.action.ViewActions.scrollTo(),androidx.test.espresso.action.ViewActions.click());
            androidx.test.espresso.Espresso.onData(org.hamcrest.Matchers.is("Orbitron")).perform(androidx.test.espresso.action.ViewActions.click());
            assertEquals(5,SceneSettings.load(c).font);
            androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withText("Custom color & hex"))
                .perform(androidx.test.espresso.action.ViewActions.scrollTo(),androidx.test.espresso.action.ViewActions.click());
            androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withContentDescription("Clock color hex"))
                .perform(androidx.test.espresso.action.ViewActions.replaceText("GGGGGG"),androidx.test.espresso.action.ViewActions.closeSoftKeyboard());
            androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withText("Use color")).perform(androidx.test.espresso.action.ViewActions.click());
            androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withContentDescription("Clock color hex"))
                .check(androidx.test.espresso.assertion.ViewAssertions.matches(androidx.test.espresso.matcher.ViewMatchers.hasErrorText("Enter six hexadecimal digits")))
                .perform(androidx.test.espresso.action.ViewActions.replaceText("9B65D9"),androidx.test.espresso.action.ViewActions.closeSoftKeyboard());
            androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withText("Use color")).perform(androidx.test.espresso.action.ViewActions.click());
            activity.recreate();assertEquals(0xff9b65d9,SceneSettings.load(c).clockColor());assertEquals(5,SceneSettings.load(c).font);
        } finally {original.save(c);}
    }
    @Test public void stylesPreserveIndependentDimensionsAndColors() throws Exception {
        SceneSettings s=new SceneSettings();s.size=.33f;s.height=.58f;s.position=.12f;s.horizontal=.8f;
        s.customColor=true;s.color=0xff123456;s.gradient=true;s.endColor=0xffaabbcc;s.opacity=.4f;s.spacing=.1f;s.customFont="font-id";
        SceneSettings loaded=new SceneSettings();StylePresets.decode(StylePresets.encode(s),loaded);
        assertEquals(s.size,loaded.size,.0001);assertEquals(s.height,loaded.height,.0001);assertEquals(s.color,loaded.clockColor());
        assertEquals(s.endColor,loaded.endColor);assertEquals(s.opacity,loaded.opacity,.0001);assertEquals(s.customFont,loaded.customFont);
    }
}
