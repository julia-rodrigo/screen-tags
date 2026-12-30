package app.screentags;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.view.View;
import android.widget.RemoteViews;

public class QuoteWidget extends AppWidgetProvider {
    /** In the order of Settings.FONTS. */
    private static final int[] QUOTES = {R.id.quote_soft, R.id.quote_handwritten, R.id.quote_storybook, R.id.quote_space};
    static final String NEXT = "app.screentags.NEXT";

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        Screens.scheduleIfMissing(c);
        update(c);
    }

    @Override public void onReceive(Context c, Intent intent) {
        if (!NEXT.equals(intent.getAction())) {
            super.onReceive(c, intent);
            return;
        }
        PendingResult result = goAsync();
        new Thread(() -> {
            try {
                new Quotes(c).next();
                Screens.update(c);
            } finally {
                if (result != null) result.finish();
            }
        }).start();
    }

    static void update(Context c) {
        AppWidgetManager.getInstance(c).updateAppWidget(new ComponentName(c, QuoteWidget.class), views(c));
    }

    static RemoteViews views(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        Quotes.Quote quote = new Quotes(c).now();
        Settings settings = new Settings(c);
        SpannableString words = new SpannableString(quote.text().isEmpty() ? "Tap to add your first quote" : quote.text());
        for (int[] run : Marks.runs(quote, settings.markAll())) {
            words.setSpan(new BackgroundColorSpan(Marks.colour(quote.id())), run[0], run[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        // One text view for each font: a widget cannot change the font of a view.
        for (int i = 0; i < QUOTES.length; i++) {
            v.setViewVisibility(QUOTES[i], i == settings.font() ? View.VISIBLE : View.GONE);
            v.setTextViewText(QUOTES[i], words);
        }
        v.setInt(R.id.light, "setImageAlpha", new int[] {240, 175, 95}[settings.clear()]);
        v.setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        v.setOnClickPendingIntent(R.id.next, PendingIntent.getBroadcast(c, 1,
                new Intent(c, QuoteWidget.class).setAction(NEXT), PendingIntent.FLAG_IMMUTABLE));
        return v;
    }
}
