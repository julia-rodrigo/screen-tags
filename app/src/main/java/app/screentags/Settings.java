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

    static final int[] FONTS = {R.font.soft, R.font.handwritten, R.font.storybook, R.font.space};

    /** An index into FONTS. */
    int font() { return Math.floorMod(p.getInt("font", 0), FONTS.length); }
    void font(int f) { p.edit().putInt("font", f).commit(); }

    /** The light behind the words: 0 solid, 1 a little see-through, 2 very see-through. */
    int clear() { return Math.floorMod(p.getInt("clear", 1), 3); }
    void clear(int level) { p.edit().putInt("clear", level).commit(); }

    /** Highlight every word, not only the chosen ones. */
    boolean markAll() { return p.getBoolean("markAll", false); }
    void markAll(boolean all) { p.edit().putBoolean("markAll", all).commit(); }

    String finger() { return p.getString("finger", "trail"); }
    void finger(String f) { p.edit().putString("finger", f).commit(); }

    String motion() { return p.getString("motion", "normal"); }
    void motion(String m) { p.edit().putString("motion", m).commit(); }
}
