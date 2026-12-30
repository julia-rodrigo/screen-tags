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

    /** Compact letters: narrower and closer, at the same height. The widget's are in styles.xml. */
    static final float NARROW = 0.88f, CLOSE = -0.04f;

    /** An index into FONTS. */
    int font() { return Math.floorMod(p.getInt("font", 3), FONTS.length); }
    void font(int f) { p.edit().putInt("font", f).commit(); }

    /** The light behind the words: 0 solid, 1 a little see-through, 2 very see-through. */
    int clear() { return Math.floorMod(p.getInt("clear", 2), 3); }
    void clear(int level) { p.edit().putInt("clear", level).commit(); }

    String finger() { return p.getString("finger", "trail"); }
    void finger(String f) { p.edit().putString("finger", f).commit(); }

    String motion() { return p.getString("motion", "normal"); }
    void motion(String m) { p.edit().putString("motion", m).commit(); }
}
