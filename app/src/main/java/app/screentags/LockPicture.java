package app.screentags;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.text.LineBreaker;
import android.net.Uri;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** The lock screen picture: the person's photo or notebook paper, with the quote in black and highlighter. */
final class LockPicture {
    /** Between the date and the music player of a Samsung lock screen. */
    static final float TOP = 0.31f, BOTTOM = 0.67f;
    static final int INK = 0xFF111111;

    private LockPicture() {}

    static File photo(Context c) { return new File(c.getFilesDir(), "photo.jpg"); }

    /** Keeps a screen-sized copy, so the original can be moved or deleted. */
    static void keepPhoto(Context c, Uri uri, int w, int h) throws IOException {
        Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), uri), (d, info, src) -> {
            d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            float scale = Math.max((float) w / info.getSize().getWidth(), (float) h / info.getSize().getHeight());
            if (scale < 1) d.setTargetSize(Math.max(1, Math.round(info.getSize().getWidth() * scale)),
                    Math.max(1, Math.round(info.getSize().getHeight() * scale)));
        });
        File part = new File(c.getFilesDir(), "photo.part");
        try (FileOutputStream out = new FileOutputStream(part)) {
            b.compress(Bitmap.CompressFormat.JPEG, 93, out);
        }
        if (!part.renameTo(photo(c))) throw new IOException("photo not saved");
    }

    static Bitmap draw(Context c, int w, int h, Quotes.Quote quote) {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Bitmap photo = BitmapFactory.decodeFile(photo(c).getPath());
        boolean paper = photo == null;
        if (!paper) {
            float s = Math.max((float) w / photo.getWidth(), (float) h / photo.getHeight());
            float pw = photo.getWidth() * s, ph = photo.getHeight() * s;
            canvas.drawBitmap(photo, null, new RectF((w - pw) / 2, (h - ph) / 2, (w + pw) / 2, (h + ph) / 2),
                    new Paint(Paint.FILTER_BITMAP_FLAG));
            photo.recycle();
        } else {
            paper(canvas, w, h);
        }
        if (quote.text().isEmpty()) return out;

        Settings settings = new Settings(c);
        StaticLayout layout = fit(c, quote.text(), w, h);
        canvas.translate((w - layout.getWidth()) / 2f, h * TOP + (h * (BOTTOM - TOP) - layout.getHeight()) / 2f);
        TextPaint ink = layout.getPaint();
        // A soft light around the letters keeps black readable on a dark or busy picture.
        ink.setShadowLayer(w * 0.022f, 0, 0, new int[] {230, 160, 80}[settings.clear()] << 24 | 0xFFFFFF);
        layout.draw(canvas);
        layout.draw(canvas);
        ink.clearShadowLayer();
        highlight(canvas, layout, quote, settings, paper ? Marks.ON_LIGHT : Marks.ON_PICTURE);
        layout.draw(canvas);
        return out;
    }

    private static void highlight(Canvas canvas, StaticLayout l, Quotes.Quote quote, Settings settings, int colour) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(colour);
        float size = l.getPaint().getTextSize();
        for (int[] run : Marks.runs(quote, settings.markAll())) {
            for (int line = l.getLineForOffset(run[0]); line <= l.getLineForOffset(run[1] - 1); line++) {
                int from = Math.max(run[0], l.getLineStart(line)), to = Math.min(run[1], l.getLineVisibleEnd(line));
                if (from >= to) continue;
                float left = l.getPrimaryHorizontal(from);
                float right = left + l.getPaint().measureText(quote.text(), from, to);
                float base = l.getLineBaseline(line);
                canvas.drawRoundRect(left - size * 0.14f, base - size * 0.86f, right + size * 0.14f, base + size * 0.27f,
                        size * 0.16f, size * 0.16f, p);
            }
        }
    }

    /** The largest type, up to about 18sp, that holds the whole quote. */
    static StaticLayout fit(Context c, String text, int w, int h) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(INK);
        p.setTypeface(c.getResources().getFont(Settings.FONTS[new Settings(c).font()]));
        float size = w * 0.05f;
        while (true) {
            p.setTextSize(size);
            StaticLayout l = StaticLayout.Builder.obtain(text, 0, text.length(), p, Math.round(w * 0.86f))
                    .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0, 1.05f)
                    .setBreakStrategy(LineBreaker.BREAK_STRATEGY_HIGH_QUALITY).build();
            if (l.getHeight() <= h * (BOTTOM - TOP) || size < w * 0.012f) return l;
            size *= 0.96f;
        }
    }

    private static void paper(Canvas canvas, int w, int h) {
        canvas.drawColor(0xFFF4EDDD);
        Paint line = new Paint();
        line.setColor(0x337A8FC4);
        line.setStrokeWidth(w * 0.002f);
        for (float y = w * 0.1f; y < h; y += w * 0.085f) canvas.drawLine(0, y, w, y, line);
    }
}
