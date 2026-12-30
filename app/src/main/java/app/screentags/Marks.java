package app.screentags;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Where the highlighter goes. */
final class Marks {
    /** Neutral and see-through: warm grey on something light, cream on a picture. */
    static final int ON_LIGHT = 0x48857C6C, ON_PICTURE = 0x70FFF8E8;
    private static final Pattern WORD = Pattern.compile("\\S+");

    private Marks() {}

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
