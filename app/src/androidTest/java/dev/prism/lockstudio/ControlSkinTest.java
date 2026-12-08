package dev.prism.lockstudio;

import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ControlSkinTest {
    private Context isolated() {
        Context base=InstrumentationRegistry.getInstrumentation().getTargetContext();
        return new ContextWrapper(base) {
            @Override public File getFilesDir(){File f=new File(base.getCacheDir(),"skin-empty-media");f.mkdirs();return f;}
            @Override public android.content.SharedPreferences getSharedPreferences(String name,int mode){return base.getSharedPreferences("test_skin_"+name,mode);}
        };
    }
    @Test public void opticalSensorAndUnrelatedPixelsStayTransparent() {
        Context c=isolated();ControlSkinArtwork art=new ControlSkinArtwork(c);
        ControlSkinState state=new ControlSkinState();state.lockscreen=true;
        Rect sensor=new Rect(180,700,300,820);state.items.add(new ControlSkinState.Item("sensor","",sensor));
        for(int finish=0;finish<3;finish++) {
            Bitmap b=Bitmap.createBitmap(480,1040,Bitmap.Config.ARGB_8888);SceneSettings s=new SceneSettings();s.style=finish;
            art.draw(new Canvas(b),480,1040,s,state);
            for(int y=700;y<820;y++)for(int x=180;x<300;x++) {
                float dx=x-240,dy=y-760;
                if(dx*dx+dy*dy<59*59)assertEquals("Optical sensor center must remain clear",0,Color.alpha(b.getPixel(x,y)));
            }
            assertEquals(0,Color.alpha(b.getPixel(10,10)));assertEquals(0,Color.alpha(b.getPixel(240,900)));
            boolean painted=false;for(int x=170;x<180;x++)painted|=Color.alpha(b.getPixel(x,760))>0;
            assertTrue("Decorative rim must render",painted);b.recycle();
        }
        art.release();
    }
    @Test public void stylesRenderWithinVerifiedControlRegionsAndExportReview() throws Exception {
        Context c=isolated();Bitmap sheet=Bitmap.createBitmap(1440,1040,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(sheet);
        ControlSkinArtwork art=new ControlSkinArtwork(c);SceneRenderer scene=new SceneRenderer();scene.load(c);
        for(int finish=0;finish<3;finish++) {
            SceneSettings s=new SceneSettings();s.style=finish;s.font=finish+6;s.customColor=true;s.color=0xff77e5e0;s.gradient=true;
            ControlSkinState state=new ControlSkinState();state.lockscreen=true;
            state.items.add(new ControlSkinState.Item("date","Mon, Dec 7",new Rect(150,590,280,638)));
            state.items.add(new ControlSkinState.Item("weather","58°F",new Rect(288,590,370,638)));
            state.items.add(new ControlSkinState.Item("weather:partly-cloudy","58°F",new Rect(288,650,370,698)));
            state.items.add(new ControlSkinState.Item("fingerprint","",new Rect(200,750,280,830)));
            state.items.add(new ControlSkinState.Item("music","",new Rect(16,960,64,1008)));
            state.items.add(new ControlSkinState.Item("wallet","",new Rect(416,960,464,1008)));
            int save=canvas.save();canvas.translate(finish*480,0);scene.draw(canvas,480,1040,s,java.time.ZonedDateTime.now(),true,false);
            art.draw(canvas,480,1040,s,state);canvas.restoreToCount(save);
        }
        PhotoStore.save(new File(c.getCacheDir(),"control-skin-review.png"),sheet);sheet.recycle();art.release();scene.release();
    }
    @Test public void changedPhotoInvalidatesCacheWithoutChangingUnrelatedStyles() throws Exception {
        Context c=isolated();SceneRenderer scene=new SceneRenderer();scene.load(c);assertFalse(scene.hasPhoto());
        Bitmap b=Bitmap.createBitmap(4,4,Bitmap.Config.ARGB_8888);b.eraseColor(Color.RED);
        try {
            PhotoStore.save(PhotoStore.photoFile(c),b);scene.loadIfChanged(c);assertTrue(scene.hasPhoto());
            PhotoStore.reset(c);scene.loadIfChanged(c);assertFalse(scene.hasPhoto());
        } finally {scene.release();b.recycle();PhotoStore.reset(c);}
    }
    @Test public void replacementPatchMatchesDimmedWallpaperAndStableSnapshots() {
        Context c=isolated();ControlSkinArtwork art=new ControlSkinArtwork(c);
        SceneSettings style=new SceneSettings();style.style=2;
        ControlSkinState a=new ControlSkinState(),b=new ControlSkinState();
        a.items.add(new ControlSkinState.Item("date","Mon",new Rect(100,400,300,450)));
        b.items.add(new ControlSkinState.Item("date","Mon",new Rect(100,400,300,450)));
        assertTrue(ControlSkinState.sameVisuals(a,b));
        b.items.set(0,new ControlSkinState.Item("date","Tue",new Rect(100,400,300,450)));
        assertFalse(ControlSkinState.sameVisuals(a,b));assertFalse(ControlSkinState.sameVisuals(a,null));
        Bitmap expected=Bitmap.createBitmap(480,1040,Bitmap.Config.ARGB_8888);
        Canvas background=new Canvas(expected);art.scene.draw(background,480,1040,style,java.time.ZonedDateTime.now(),false,false);
        background.drawColor(0x33000000);
        Bitmap actual=Bitmap.createBitmap(480,1040,Bitmap.Config.ARGB_8888);
        art.draw(new Canvas(actual),480,1040,style,a);
        assertEquals("Patch corner must match the underlying dimmed scene",expected.getPixel(101,401),actual.getPixel(101,401));
        assertEquals(0,Color.alpha(actual.getPixel(99,401)));
        Bitmap wake=Bitmap.createBitmap(480,1040,Bitmap.Config.ARGB_8888);Canvas curtain=new Canvas(wake);
        art.drawBackdrop(curtain,480,1040,style);art.draw(curtain,480,1040,style,a);
        assertEquals(expected.getPixel(99,401),wake.getPixel(99,401));
        assertEquals(expected.getPixel(101,401),wake.getPixel(101,401));
        assertEquals("Wake scene has no transparent islands",255,Color.alpha(wake.getPixel(10,10)));
        wake.recycle();
        expected.recycle();actual.recycle();art.release();
    }
}
