package app.screentags;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

public class QuoteWidget extends AppWidgetProvider {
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
        String text = new Quotes(c).nowText();
        v.setTextViewText(R.id.quote, text.isEmpty() ? "Tap to add your first quote" : text);
        v.setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        v.setOnClickPendingIntent(R.id.next, PendingIntent.getBroadcast(c, 1,
                new Intent(c, QuoteWidget.class).setAction(NEXT), PendingIntent.FLAG_IMMUTABLE));
        return v;
    }
}
