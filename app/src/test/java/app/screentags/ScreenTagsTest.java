package app.screentags;

import static org.junit.Assert.*;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.text.StaticLayout;
import android.view.View;
import android.widget.FrameLayout;
import java.io.File;
import java.io.FileOutputStream;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w412dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ScreenTagsTest {
    private Context c;
    private Quotes quotes;

    @Before public void setUp() {
        c = RuntimeEnvironment.getApplication();
        Quotes.random = new Random(5);
        quotes = new Quotes(c);
        // The starting quotes are not in git, so bring the table to a known size either way.
        while (count() < 28) quotes.add("Quote number " + count(), new JSONArray());
        quotes.next();
        while (left() > 0) quotes.next();
    }

    private JSONArray all() { return quotes.read().optJSONArray("quotes"); }
    private int count() { return all().length(); }
    private int left() { return quotes.read().optJSONArray("left").length(); }
    private int now() { return quotes.read().optInt("now"); }

    @Test public void everyQuoteShowsOnceInEachRoundAndNeverTwiceInARow() {
        String lastOrder = "";
        for (int round = 0; round < 50; round++) {
            Set<Integer> seen = new HashSet<>();
            StringBuilder order = new StringBuilder();
            for (int i = 0; i < count(); i++) {
                int before = now();
                quotes.next();
                assertNotEquals(before, now());
                seen.add(now());
                order.append(now()).append(' ');
            }
            assertEquals(count(), seen.size());
            assertNotEquals(lastOrder, order.toString());
            lastOrder = order.toString();
        }
    }

    @Test public void aNewQuoteComesUpInTheSameRound() {
        quotes.next();
        quotes.add("  Kept exactly, \"typos\" an all\n", new JSONArray());
        int id = all().optJSONObject(count() - 1).optInt("id");
        assertEquals("  Kept exactly, \"typos\" an all\n", all().optJSONObject(count() - 1).optString("text"));
        boolean seen = false;
        while (left() > 0) { quotes.next(); seen |= now() == id; }
        assertTrue(seen);
    }

    @Test public void editKeepsTheOldWordsAndThePlace() {
        JSONObject q = all().optJSONObject(3);
        quotes.edit(q.optInt("id"), "New words", new JSONArray().put(1));
        JSONObject after = all().optJSONObject(3);
        assertEquals("New words", after.optString("text"));
        assertEquals(q.optString("text"), after.optJSONArray("old").optString(0));
    }

    @Test public void anUpdateFromVersion1KeepsEditsAndAddsOnlyNewStarters() throws Exception {
        while (count() > 28) quotes.remove(all().optJSONObject(count() - 1).optInt("id"));
        int id = all().optJSONObject(0).optInt("id");
        quotes.edit(id, "Mine", new JSONArray());
        JSONObject old = quotes.read();
        old.remove("starters");
        c.getSharedPreferences("quotes", 0).edit().putString("state", old.toString()).commit();
        int extra = 0;
        try (java.io.InputStream in = c.getAssets().open("quotes.json")) {
            extra = Math.max(0, new JSONArray(new String(in.readAllBytes(), "UTF-8")).length() - 28);
        } catch (java.io.IOException none) { }
        quotes = new Quotes(c);
        assertEquals(28 + extra, count());
        assertEquals("Mine", all().optJSONObject(0).optString("text"));
        while (count() > 28) quotes.remove(all().optJSONObject(28).optInt("id"));
        assertEquals("a deleted starter stays deleted", 28, new Quotes(c).read().optJSONArray("quotes").length());
    }

    @Test public void highlightsJoinNeighbouringWords() {
        Quotes.Quote q = new Quotes.Quote(1, "one two\n three  four", Set.of(1, 2));
        assertEquals("two\n three", q.text().substring(Marks.runs(q, false).get(0)[0], Marks.runs(q, false).get(0)[1]));
        assertEquals(1, Marks.runs(q, false).size());
        assertEquals(q.text().length(), Marks.runs(q, true).get(0)[1]);
    }

    @Test public void movingChangesOnlyTheTable() {
        quotes.next();
        String left = quotes.read().optString("left");
        int id = all().optJSONObject(5).optInt("id"), n = count();
        quotes.move(id, 0);
        assertEquals(id, all().optJSONObject(0).optInt("id"));
        quotes.move(id, 999);
        assertEquals(id, all().optJSONObject(n - 1).optInt("id"));
        assertEquals(n, count());
        assertEquals(left, quotes.read().optString("left"));
    }

    @Test public void removingAndPickingKeepTheRoundRight() {
        quotes.next();
        int gone = now();
        quotes.remove(gone);
        assertNotEquals(gone, now());
        int picked = quotes.read().optJSONArray("left").optInt(4);
        quotes.show(picked);
        assertEquals(picked, now());
        while (left() > 0) { quotes.next(); assertNotEquals(picked, now()); assertNotEquals(gone, now()); }
        while (count() > 0) quotes.remove(now());
        assertEquals("", quotes.now().text());
        quotes.next();
        quotes.add("Only one", new JSONArray());
        assertEquals("Only one", quotes.now().text());
        quotes.next();
        assertEquals("Only one", quotes.now().text());
    }

    @Test public void lockScreenChangesOnlyWhenTurnedOn() {
        WallpaperManager w = WallpaperManager.getInstance(c);
        Screens.update(c);
        assertNull(Shadows.shadowOf(w).getBitmap(WallpaperManager.FLAG_LOCK));
        new Settings(c).lockScreen(true);
        assertTrue(Screens.update(c));
        assertNotNull(Shadows.shadowOf(w).getBitmap(WallpaperManager.FLAG_LOCK));
        assertNull(Shadows.shadowOf(w).getBitmap(WallpaperManager.FLAG_SYSTEM));
    }

    @Test public void everyQuoteFitsWholeOnTheLockScreen() {
        for (int i = 0; i < count(); i++) {
            String text = all().optJSONObject(i).optString("text");
            for (int font = 0; font < Settings.FONTS.length; font++) {
                new Settings(c).font(font);
                StaticLayout l = LockPicture.fit(c, text, 1080, 2340);
                assertTrue(l.getHeight() <= 2340 * 0.361f);
                assertEquals(text.length(), l.getLineEnd(l.getLineCount() - 1));
                assertTrue("size " + l.getPaint().getTextSize(), l.getPaint().getTextSize() >= 36);
            }
        }
    }

    /** Pictures to look at, in app/build/pictures. */
    @Test public void drawPictures() throws Exception {
        JSONObject shortest = null, longest = null;
        for (int i = 0; i < count(); i++) {
            JSONObject q = all().optJSONObject(i);
            int n = q.optString("text").length();
            if (shortest == null || n < shortest.optString("text").length()) shortest = q;
            if (longest == null || n > longest.optString("text").length()) longest = q;
        }
        String shot = System.getenv("TEST_PHOTO");
        for (JSONObject q : new JSONObject[] {shortest, longest}) {
            String name = q == shortest ? "short" : "long";
            quotes.show(q.optInt("id"));
            save(LockPicture.draw(c, 1080, 2340, quotes.now()), "lock-" + name);
            if (shot != null) {
                java.nio.file.Files.copy(new File(shot).toPath(), LockPicture.photo(c).toPath());
                save(LockPicture.draw(c, 1080, 2340, quotes.now()), "photo-" + name);
                assertTrue(LockPicture.photo(c).delete());
            }
            for (int[] dp : new int[][] {{360, 270}, {360, 180}, {170, 180}}) {
                View v = QuoteWidget.views(c).apply(c, new FrameLayout(c));
                int w = dp[0] * 3, h = dp[1] * 3;
                for (int pass = 0; pass < 2; pass++) {
                    v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
                    v.layout(0, 0, w, h);
                }
                Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                v.draw(new Canvas(b));
                save(b, "widget-" + name + "-" + dp[0] + "x" + dp[1]);
            }
        }
    }

    private static void save(Bitmap b, String name) throws Exception {
        File dir = new File("build/pictures");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }
}
