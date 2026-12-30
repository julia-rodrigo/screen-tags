package app.screentags;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Paint;
import android.os.Bundle;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

public class QuoteWidget extends AppWidgetProvider {
    /** In the order of Settings.FONTS. */
    private static final int[] QUOTES = {R.id.quote_soft, R.id.quote_handwritten, R.id.quote_storybook, R.id.quote_space};
    private static final int[] BOXES = {R.drawable.box_solid, R.drawable.box_light, R.drawable.box_clear};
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

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle options) {
        m.updateAppWidget(id, views(c, options));
    }

    static void update(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : m.getAppWidgetIds(new ComponentName(c, QuoteWidget.class))) {
            m.updateAppWidget(id, views(c, m.getAppWidgetOptions(id)));
        }
    }

    private static RemoteViews views(Context c, Bundle options) {
        // Upright, a widget is as wide as its least width and as high as its greatest height.
        return views(c, options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT));
    }

    /** The box is only as big as the words need. Sizes in dp, 0 when the launcher has not said yet. */
    static RemoteViews views(Context c, int width, int height) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        Settings settings = new Settings(c);
        String quote = new Quotes(c).nowText(), text = quote.isEmpty() ? "Tap to add your first quote" : quote;
        float size = textSize(c, text, width > 0 ? width : 300, height > 0 ? height : 150);
        // One text view for each font: a widget cannot change the font of a view.
        for (int i = 0; i < QUOTES.length; i++) {
            v.setViewVisibility(QUOTES[i], i == settings.font() ? View.VISIBLE : View.GONE);
            v.setTextViewText(QUOTES[i], text);
            v.setTextViewTextSize(QUOTES[i], TypedValue.COMPLEX_UNIT_PX, size);
        }
        v.setInt(R.id.box, "setBackgroundResource", BOXES[settings.clear()]);
        v.setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        v.setOnClickPendingIntent(R.id.next, PendingIntent.getBroadcast(c, 1,
                new Intent(c, QuoteWidget.class).setAction(NEXT), PendingIntent.FLAG_IMMUTABLE));
        return v;
    }

    /** In pixels: 18sp, or the largest that lets the whole quote fit. */
    private static float textSize(Context c, String text, int width, int height) {
        DisplayMetrics d = c.getResources().getDisplayMetrics();
        // The layout has 28dp beside the words and 40dp above and below. 4% spare, as phones measure a little differently.
        int w = Math.round((width - 28) * d.density * 0.96f);
        float h = (height - 40) * d.density * 0.96f;
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(c.getResources().getFont(Settings.FONTS[new Settings(c).font()]));
        p.setTextScaleX(Settings.NARROW);
        p.setLetterSpacing(Settings.CLOSE);
        float size = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 18, d), least = 7 * d.density;
        for (; size > least; size *= 0.97f) {
            p.setTextSize(size);
            if (StaticLayout.Builder.obtain(text, 0, text.length(), p, Math.max(1, w)).build().getHeight() <= h) break;
        }
        return size;
    }
}
