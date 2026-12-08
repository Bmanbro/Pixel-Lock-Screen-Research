package dev.prism.lockstudio;

import android.graphics.Rect;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ControlSkinReaderTest {
    static final String PREFIX="com.android.systemui:id/";
    static class N implements ControlSkinReader.Node {
        String id,cls="android.view.View",text,description;boolean visible=true,longClick;
        Rect bounds=new Rect(0,0,480,1040);List<N> children=new ArrayList<>();
        N(String id,N... children){this.id=id;this.children.addAll(Arrays.asList(children));}
        N rect(int l,int t,int r,int b){bounds=new Rect(l,t,r,b);return this;}
        public String getViewIdResourceName(){return id;}public boolean isVisibleToUser(){return visible;}
        public void getBoundsInScreen(Rect out){out.set(bounds);}public boolean isLongClickable(){return longClick;}
        public CharSequence getClassName(){return cls;}
        public CharSequence getText(){if(text==null)throw new AssertionError("Read non-allowlisted text at "+id);return text;}
        public CharSequence getContentDescription(){if(description==null)throw new AssertionError("Read non-allowlisted label at "+id);return description;}
        public int getChildCount(){return children.size();}public N getChild(int i){return children.get(i);}
    }
    private N validLock(){return new N("element:lockscreen",new N(PREFIX+"device_entry_icon_view").rect(200,750,280,830));}
    @Test public void realBouncerAndShadeMarkersRejectEvenWhenUnderlyingControlsClaimVisible() {
        for(String blocker:new String[]{"element:BouncerContent",PREFIX+"pinEntry",PREFIX+"quick_settings_panel",PREFIX+"keyguard_pattern_view"}) {
            N root=new N(PREFIX+"scene_window_root",validLock(),new N(blocker));
            assertFalse(blocker,ControlSkinReader.read(root,480,1040).usable());
        }
    }
    @Test public void notificationAndPinTextAreNeverReadAndUnknownShortcutIsUntouched() {
        N date=new N(PREFIX+"date").rect(120,580,270,640);date.text="Mon, Dec 7";
        N weather=new N(PREFIX+"weather_text_view").rect(280,580,380,640);weather.text="58°F";weather.description="Clear with periodic clouds, 58°F";
        N unknown=new N(null).rect(16,960,64,1008);unknown.longClick=true;unknown.cls="android.widget.ImageView";unknown.description="Unrecognized action";
        N root=new N(PREFIX+"scene_window_root",new N(PREFIX+"notification_stack_scroller",new N("notification_private_text")),validLock());
        root.children.get(1).children.addAll(Arrays.asList(date,weather,unknown));
        ControlSkinState s=ControlSkinReader.read(root,480,1040);assertTrue(s.usable());assertEquals(3,s.items.size());
        assertEquals("weather:partly-cloudy",s.items.get(2).kind);
        root.children.add(new N(PREFIX+"pinEntry"));assertFalse(ControlSkinReader.read(root,480,1040).usable());
    }
    @Test public void weatherNeverInventsAnUnknownConditionOrTemperature() {
        assertEquals("partly-cloudy",ControlSkinReader.weatherKind("Clear with periodic clouds, 58°F","58°F"));
        assertEquals("rain",ControlSkinReader.weatherKind("Light rain, 5°C","5°C"));
        assertEquals("",ControlSkinReader.weatherKind("Unknown condition, 58°F","58°F"));
        assertEquals("",ControlSkinReader.weatherKind("Cloudy, 59°F","58°F"));
        assertEquals("",ControlSkinReader.weatherKind("Clear, 58°F","58°F"));
    }
    @Test public void fingerprintRequiresExactForegroundLabelAndUnlockedHidesAllArt() {
        N lock=validLock();N sensor=lock.children.get(0);
        N fg=new N(PREFIX+"device_entry_icon_fg").rect(220,770,260,810);sensor.children.add(fg);
        fg.description="Fingerprint sensor";
        assertEquals("fingerprint",ControlSkinReader.read(lock,480,1040).items.get(0).kind);
        fg.description="Device locked";
        assertEquals("sensor",ControlSkinReader.read(lock,480,1040).items.get(0).kind);
        fg.description="Unknown";
        assertEquals("sensor",ControlSkinReader.read(lock,480,1040).items.get(0).kind);
        fg.description="Unlocked";assertFalse(ControlSkinReader.read(lock,480,1040).usable());
    }
    @Test public void unknownSceneOutOfBoundsAndOversizedTreesFailClosed() {
        assertFalse(ControlSkinReader.read(new N("unknown",new N(PREFIX+"device_entry_icon_view")),480,1040).usable());
        N lock=validLock();lock.children.get(0).bounds.offset(1000,0);assertFalse(ControlSkinReader.read(lock,480,1040).usable());
        lock=validLock();for(int i=0;i<710;i++)lock.children.add(new N("unused"));assertFalse(ControlSkinReader.read(lock,480,1040).usable());
    }
}
