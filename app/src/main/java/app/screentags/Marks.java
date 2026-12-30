package app.screentags;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Where the highlighter goes. */
final class Marks {
    private static final int[] COLOURS = {0xFFFFD84D, 0xFFFFA9CB, 0xFFC9B8FF, 0xFF9CCBFF, 0xFFA6E3BE, 0xFFFFC078};
    private static final Pattern WORD = Pattern.compile("\\S+");

    private Marks() {}

    static int colour(int id) { return COLOURS[id % COLOURS.length]; }

    /** {start, end} of each run of highlighted words. */
    static List<int[]> runs(Quotes.Quote q, boolean all) {
        List<int[]> runs = new ArrayList<>();
        Matcher m = WORD.matcher(q.text());
        boolean joined = false;
        for (int i = 0; m.find(); i++) {
            boolean marked = all || q.marks().contains(i);
            if (marked && joined) runs.get(runs.size() - 1)[1] = m.end();
            else if (marked) runs.add(new int[] {m.start(), m.end()});
            joined = marked;
        }
        return runs;
    }
}
