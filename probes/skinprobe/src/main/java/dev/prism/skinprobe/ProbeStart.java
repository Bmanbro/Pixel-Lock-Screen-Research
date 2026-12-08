package dev.prism.skinprobe;

/** Marks the isolated test package as launched without exposing user data. */
public class ProbeStart extends android.app.Activity {
    @Override public void onCreate(android.os.Bundle state) {
        super.onCreate(state);
        getSharedPreferences("probe",MODE_PRIVATE).edit().putBoolean("sensorTrial",getIntent().getBooleanExtra("sensorTrial",false)).apply();
        finish();
    }
}
