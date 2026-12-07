package dev.prism.lockstudio;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.json.JSONObject;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class AccentPaletteTest {
    static final class Memory implements ClockReplacement.Store {
        String value,original,applied;boolean pending,failSave,failWrite;
        Memory(String value){this.value=value;}
        public String read(){return value;}
        public void write(String s){if(failWrite)throw new IllegalStateException("write failed");assertTrue(pending);value=s;}
        public String backup(){return original;}
        public String applied(){return applied;}
        public boolean pending(){return pending;}
        public void save(String a,String b){if(failSave)throw new IllegalStateException("backup failed");original=a;applied=b;pending=true;}
        public void clear(){pending=false;original=applied=null;}
    }
    @Test public void repeatedColorsPreserveOriginalAndUnknownFields() throws Exception {
        String raw="{ \"custom-choice\":42 }";Memory store=new Memory(raw);AccentPalette tx=new AccentPalette(store);
        tx.apply(0xff9b65d9);tx.apply(0xffabcdef);
        assertEquals(raw,store.original);assertEquals(42,new JSONObject(store.value).getInt("custom-choice"));
        assertEquals("ABCDEF",new JSONObject(store.value).getString("android.theme.customization.system_palette"));
        assertTrue(tx.restore());assertEquals(raw,store.value);assertFalse(store.pending);
    }
    @Test public void absentOriginalAndFailedWriteRemainRecoverable() throws Exception {
        Memory store=new Memory(null);AccentPalette tx=new AccentPalette(store);store.failWrite=true;
        assertThrows(Exception.class,()->tx.apply(0xff123456));assertTrue(store.pending);assertNull(store.original);
        store.failWrite=false;tx.restore();assertNull(store.value);assertFalse(store.pending);
        tx.apply(0xff123456);assertTrue(tx.restore());assertNull(store.value);
    }
    @Test public void laterAndroidChoiceIsNeverOverwritten() throws Exception {
        Memory store=new Memory("{}");AccentPalette tx=new AccentPalette(store);tx.apply(0xff123456);
        store.value="{\"new-theme\":true}";
        assertThrows(Exception.class,()->tx.apply(0xffabcdef));assertFalse(tx.restore());assertEquals("{\"new-theme\":true}",store.value);
    }
    @Test public void backupFailureCannotChangeAndroid() {
        Memory store=new Memory("{}");store.failSave=true;
        assertThrows(Exception.class,()->new AccentPalette(store).apply(0xff123456));assertEquals("{}",store.value);assertFalse(store.pending);
    }
    @Test public void failedSecondColorKeepsFirstChangeRestorable() throws Exception {
        Memory store=new Memory("{}");AccentPalette tx=new AccentPalette(store);tx.apply(0xff123456);
        store.failWrite=true;assertThrows(Exception.class,()->tx.apply(0xffabcdef));
        store.failWrite=false;assertTrue(tx.restore());assertEquals("{}",store.value);
    }
}
