package app.screentags;

import android.content.Context;
import android.content.SharedPreferences;

final class Settings {
    private final SharedPreferences p;

    Settings(Context c) { p = c.getSharedPreferences("settings", Context.MODE_PRIVATE); }

    boolean lockScreen() { return p.getBoolean("lock", false); }
    void lockScreen(boolean on) { p.edit().putBoolean("lock", on).commit(); }

    /** Minutes between quotes. 0: only when tapped. */
    int minutes() { return p.getInt("minutes", 60); }
    void minutes(int m) { p.edit().putInt("minutes", m).commit(); }

    String motion() { return p.getString("motion", "normal"); }
    void motion(String m) { p.edit().putString("motion", m).commit(); }
}
