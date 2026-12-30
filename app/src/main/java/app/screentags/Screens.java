package app.screentags;

import android.app.WallpaperManager;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.util.Log;
import android.view.Display;

/** Puts the current quote on the home screen widget and, if turned on, the lock screen. */
final class Screens {
    private static final int JOB = 1;

    private Screens() {}

    /** Slow (draws and stores a full screen picture): never call on the main thread. */
    static synchronized boolean update(Context c) {
        QuoteWidget.update(c);
        if (!new Settings(c).lockScreen()) return true;
        try {
            Point size = size(c);
            Bitmap picture = LockPicture.draw(c, size.x, size.y, new Quotes(c).nowText());
            WallpaperManager.getInstance(c).setBitmap(picture, null, true, WallpaperManager.FLAG_LOCK);
            picture.recycle();
            return true;
        } catch (Exception e) {
            Log.e("ScreenTags", "Lock screen not changed", e);
            return false;
        }
    }

    static Point size(Context c) {
        Point p = new Point();
        c.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY).getRealSize(p);
        return new Point(Math.min(p.x, p.y), Math.max(p.x, p.y));
    }

    /** Starts the timer again from now. */
    static void schedule(Context c) {
        JobScheduler jobs = c.getSystemService(JobScheduler.class);
        int minutes = new Settings(c).minutes();
        if (minutes == 0) {
            jobs.cancel(JOB);
            return;
        }
        jobs.schedule(new JobInfo.Builder(JOB, new ComponentName(c, ChangeJob.class))
                .setPeriodic(minutes * 60_000L).setPersisted(true).build());
    }

    static void scheduleIfMissing(Context c) {
        if (c.getSystemService(JobScheduler.class).getPendingJob(JOB) == null) schedule(c);
    }
}
