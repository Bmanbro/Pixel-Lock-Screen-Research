package dev.prism.lockstudio;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Uses fake storage: never writes the device's real clock settings. */
@RunWith(AndroidJUnit4.class)
public class ClockReplacementTest {
    static class Memory implements ClockReplacement.Store {
        String value, original, applied;
        boolean pending, failWrite, failSave;
        Memory(String value) { this.value = value; }
        public String read() { return value; }
        public void write(String v) {
            assertTrue("Backup precedes every Android write", pending);
            if (failWrite) throw new SecurityException("Permission revoked");
            value = v;
        }
        public String backup() { return original; }
        public String applied() { return applied; }
        public boolean pending() { return pending; }
        public void save(String o, String a) {
            if (failSave) throw new IllegalStateException("Disk full");
            original = o; applied = a; pending = true;
        }
        public void clear() { pending = false; original = null; applied = null; }
    }
    @Test public void preservesMetadataAndRestoresExactOriginalAcrossRecreation() throws Exception {
        String original = "{ \"clockId\":\"DEFAULT\",\"axes\":[{\"key\":\"wght\",\"value\":500}],\"seedColor\":-123,\"metadata\":{\"x\":5}}";
        Memory m = new Memory(original); new ClockReplacement(m).enable();
        JSONObject changed = new JSONObject(m.value);
        assertEquals(0, changed.getInt("seedColor"));
        assertEquals(500, changed.getJSONArray("axes").getJSONObject(0).getInt("value"));
        assertEquals(5, changed.getJSONObject("metadata").getInt("x"));
        new ClockReplacement(m).enable(); // Must not replace the original backup.
        new ClockReplacement(m).restore(); assertEquals(original, m.value); assertFalse(m.pending);
    }
    @Test public void missingSettingReturnsToMissing() throws Exception {
        Memory m = new Memory(null); new ClockReplacement(m).enable(); new ClockReplacement(m).restore(); assertNull(m.value);
    }
    @Test public void permissionFailureRetainsRecoveryAndAllowsRetry() throws Exception {
        Memory m = new Memory(null); ClockReplacement t = new ClockReplacement(m); t.enable();
        m.failWrite = true;
        assertThrows(SecurityException.class, t::restore); assertTrue(m.pending);
        m.failWrite = false; t.restore(); assertNull(m.value); assertFalse(m.pending);
    }
    @Test public void newerSystemPickerChoiceIsNotOverwritten() throws Exception {
        Memory m = new Memory(null); ClockReplacement t = new ClockReplacement(m); t.enable();
        String newer = "{\"clockId\":\"METRO\"}"; m.value = newer;
        assertThrows(IllegalStateException.class, t::enable);
        t.restore(); assertEquals(newer, m.value); assertFalse(m.pending);
    }
    @Test public void failedBackupAndUnsupportedOrMalformedClockNeverMutateAndroid() {
        Memory m = new Memory(null); m.failSave = true;
        assertThrows(IllegalStateException.class, () -> new ClockReplacement(m).enable()); assertNull(m.value);
        for (String value : new String[]{"{\"clockId\":\"METRO\"}", "broken"}) {
            Memory bad = new Memory(value);
            assertThrows(Exception.class, () -> new ClockReplacement(bad).enable());
            assertEquals(value, bad.value); assertFalse(bad.pending);
        }
    }
}
