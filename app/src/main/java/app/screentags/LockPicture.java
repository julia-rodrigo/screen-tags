package app.screentags;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.text.LineBreaker;
import android.net.Uri;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Random;

/** The lock screen picture: the person's photo or a starry sky, with the quote below the clock. */
final class LockPicture {
    /** The clock and its widgets sit above, the fingerprint spot and shortcuts below. */
    static final float TOP = 0.40f, BOTTOM = 0.80f;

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

    static Bitmap draw(Context c, int w, int h, String text) {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Bitmap photo = BitmapFactory.decodeFile(photo(c).getPath());
        if (photo != null) {
            float s = Math.max((float) w / photo.getWidth(), (float) h / photo.getHeight());
            float pw = photo.getWidth() * s, ph = photo.getHeight() * s;
            canvas.drawBitmap(photo, null, new RectF((w - pw) / 2, (h - ph) / 2, (w + pw) / 2, (h + ph) / 2),
                    new Paint(Paint.FILTER_BITMAP_FLAG));
            photo.recycle();
        } else {
            sky(canvas, w, h);
        }
        if (text.isEmpty()) return out;

        StaticLayout layout = fit(text, w, h);
        float top = h * TOP + (h * (BOTTOM - TOP) - layout.getHeight()) / 2f;
        if (photo != null) shade(canvas, w, top - w * 0.12f, top + layout.getHeight() + w * 0.12f);
        canvas.save();
        canvas.translate((w - layout.getWidth()) / 2f, top);
        layout.draw(canvas);
        canvas.restore();
        return out;
    }

    /** The largest type, up to about 24sp, that holds the whole quote. */
    static StaticLayout fit(String text, int w, int h) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFF6F1E7);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setShadowLayer(w * 0.012f, 0, w * 0.002f, 0xCC000000);
        float size = w * 0.066f;
        while (true) {
            p.setTextSize(size);
            StaticLayout l = StaticLayout.Builder.obtain(text, 0, text.length(), p, Math.round(w * 0.84f))
                    .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0, 1.12f)
                    .setBreakStrategy(LineBreaker.BREAK_STRATEGY_HIGH_QUALITY).build();
            if (l.getHeight() <= h * (BOTTOM - TOP) || size < w * 0.012f) return l;
            size *= 0.96f;
        }
    }

    /** Darkens a photo softly behind the words. */
    private static void shade(Canvas canvas, int w, float top, float bottom) {
        Paint p = new Paint();
        p.setShader(new LinearGradient(0, top, 0, bottom,
                new int[] {0x000F1115, 0x990F1115, 0x990F1115, 0x000F1115}, new float[] {0, 0.2f, 0.8f, 1}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, top, w, bottom, p);
    }

    private static void sky(Canvas canvas, int w, int h) {
        canvas.drawColor(0xFF0F1115);
        Random r = new Random(7);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 170; i++) {
            p.setColor(Color.argb(30 + r.nextInt(130), 255, 255, 255));
            canvas.drawCircle(r.nextFloat() * w, r.nextFloat() * h, w * (0.001f + r.nextFloat() * 0.002f), p);
        }
    }
}
