package app.screentags;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The quotes and the order they come in. The order is a shuffled bag: a quote leaves "left" when it
 * is shown, and the bag refills only once it is empty. So the order is random, yet every quote shows
 * once in each round.
 */
final class Quotes {
    private static final Object LOCK = new Object();
    private static final int KEEP_OLD = 25;
    static Random random = new Random();

    private final SharedPreferences prefs;
    private final Context context;

    Quotes(Context context) {
        this.context = context.getApplicationContext();
        prefs = this.context.getSharedPreferences("quotes", Context.MODE_PRIVATE);
    }

    interface Change { void on(JSONObject s) throws JSONException; }

    /** One quote to draw. marks: which words, counted from 0, are highlighted. */
    record Quote(int id, String text, java.util.Set<Integer> marks) {}

    /** quotes: [{id, text, hl: [word], old: [text]}], left: [id], now: id or 0, nextId, round. */
    JSONObject read() {
        synchronized (LOCK) {
            try {
                String saved = prefs.getString("state", null);
                if (saved != null) {
                    JSONObject s = new JSONObject(saved);
                    if (addNewStarters(s)) save(s);
                    return s;
                }
                JSONObject s = first();
                save(s);
                return s;
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private void change(Change c) {
        synchronized (LOCK) {
            try {
                JSONObject s = read();
                c.on(s);
                save(s);
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private void save(JSONObject s) {
        prefs.edit().putString("state", s.toString()).commit();
    }

    /**
     * An app update can bring more starting quotes. Version 1 had 28, did not count them and had no
     * highlights, so those are filled in for quotes that still have their first words.
     */
    private boolean addNewStarters(JSONObject s) throws JSONException {
        JSONArray start = starters();
        int had = s.optInt("starters", 28);
        if (s.has("starters") && had >= start.length()) return false;
        for (int i = 0; i < start.length(); i++) {
            JSONObject starter = start.getJSONObject(i), mine = withText(s, starter.getString("t"));
            if (mine != null && !mine.has("hl")) mine.put("hl", starter.getJSONArray("hl"));
            if (mine == null && i >= had) addTo(s, starter.getString("t"), starter.getJSONArray("hl"));
        }
        s.put("starters", Math.max(had, start.length()));
        return true;
    }

    private static JSONObject withText(JSONObject s, String text) throws JSONException {
        JSONArray all = s.getJSONArray("quotes");
        for (int i = 0; i < all.length(); i++) if (all.getJSONObject(i).getString("text").equals(text)) return all.getJSONObject(i);
        return null;
    }

    private JSONArray starters;

    private JSONArray starters() throws JSONException {
        if (starters == null) starters = loadStarters();
        return starters;
    }

    private JSONArray loadStarters() throws JSONException {
        try (InputStream in = context.getAssets().open("quotes.json")) {
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            byte[] part = new byte[8192];
            for (int n; (n = in.read(part)) > 0; ) all.write(part, 0, n);
            return new JSONArray(new String(all.toByteArray(), StandardCharsets.UTF_8));
        } catch (java.io.IOException noStartingQuotes) {
            // Built without private/assets/quotes.json: begin with an empty table.
            return new JSONArray();
        }
    }

    private JSONObject first() throws JSONException {
        JSONArray start = starters();
        JSONObject s = new JSONObject().put("quotes", new JSONArray()).put("left", new JSONArray())
                .put("now", 0).put("nextId", 1).put("round", 0).put("starters", start.length());
        for (int i = 0; i < start.length(); i++) {
            addTo(s, start.getJSONObject(i).getString("t"), start.getJSONObject(i).getJSONArray("hl"));
        }
        advance(s);
        return s;
    }

    private static void addTo(JSONObject s, String text, JSONArray marks) throws JSONException {
        int id = s.getInt("nextId");
        s.put("nextId", id + 1);
        s.getJSONArray("quotes").put(new JSONObject().put("id", id).put("text", text)
                .put("hl", marks).put("old", new JSONArray()));
        // A random place in the bag, so a new quote still comes up in this round.
        List<Integer> left = ints(s.getJSONArray("left"));
        left.add(random.nextInt(left.size() + 1), id);
        s.put("left", new JSONArray(left));
    }

    private static void advance(JSONObject s) throws JSONException {
        List<Integer> left = ints(s.getJSONArray("left"));
        int now = s.getInt("now");
        if (left.isEmpty()) {
            JSONArray all = s.getJSONArray("quotes");
            for (int i = 0; i < all.length(); i++) left.add(all.getJSONObject(i).getInt("id"));
            Collections.shuffle(left, random);
            // The last quote of a round does not open the next one.
            if (left.size() > 1 && left.get(0) == now) Collections.swap(left, 0, 1 + random.nextInt(left.size() - 1));
            s.put("round", s.getInt("round") + 1);
        }
        s.put("now", left.isEmpty() ? 0 : left.remove(0));
        s.put("left", new JSONArray(left));
    }

    void next() { change(Quotes::advance); }

    void add(String text, JSONArray marks) {
        change(s -> {
            addTo(s, text, marks);
            if (s.getInt("now") == 0) advance(s);
        });
    }

    void edit(int id, String text, JSONArray marks) {
        change(s -> {
            JSONObject q = find(s, id);
            if (q == null) return;
            q.put("hl", marks);
            if (q.getString("text").equals(text)) return;
            JSONArray old = new JSONArray().put(q.getString("text"));
            JSONArray before = q.getJSONArray("old");
            for (int i = 0; i < before.length() && old.length() < KEEP_OLD; i++) old.put(before.get(i));
            q.put("text", text).put("old", old);
        });
    }

    void remove(int id) {
        change(s -> {
            JSONArray keep = new JSONArray(), all = s.getJSONArray("quotes");
            for (int i = 0; i < all.length(); i++) if (all.getJSONObject(i).getInt("id") != id) keep.put(all.get(i));
            s.put("quotes", keep);
            takeFromBag(s, id);
            if (s.getInt("now") == id) advance(s);
        });
    }

    /** Changes the place in the table, not the random order. */
    void move(int id, int to) {
        change(s -> {
            JSONObject q = find(s, id);
            if (q == null) return;
            List<Object> list = new ArrayList<>();
            JSONArray all = s.getJSONArray("quotes");
            for (int i = 0; i < all.length(); i++) if (all.get(i) != q) list.add(all.get(i));
            list.add(Math.max(0, Math.min(to, list.size())), q);
            s.put("quotes", new JSONArray(list));
        });
    }

    void show(int id) {
        change(s -> {
            if (find(s, id) == null) return;
            takeFromBag(s, id);
            s.put("now", id);
        });
    }

    Quote now() {
        try {
            JSONObject s = read(), q = find(s, s.getInt("now"));
            if (q == null) return new Quote(0, "", java.util.Set.of());
            JSONArray marks = q.optJSONArray("hl");
            return new Quote(q.getInt("id"), q.getString("text"), new java.util.HashSet<>(ints(marks == null ? new JSONArray() : marks)));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void takeFromBag(JSONObject s, int id) throws JSONException {
        List<Integer> left = ints(s.getJSONArray("left"));
        left.remove(Integer.valueOf(id));
        s.put("left", new JSONArray(left));
    }

    private static JSONObject find(JSONObject s, int id) throws JSONException {
        JSONArray all = s.getJSONArray("quotes");
        for (int i = 0; i < all.length(); i++) if (all.getJSONObject(i).getInt("id") == id) return all.getJSONObject(i);
        return null;
    }

    private static List<Integer> ints(JSONArray a) throws JSONException {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) out.add(a.getInt(i));
        return out;
    }
}
