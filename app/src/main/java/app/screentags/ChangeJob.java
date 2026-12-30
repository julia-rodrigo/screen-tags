package app.screentags;

import android.app.job.JobParameters;
import android.app.job.JobService;

public class ChangeJob extends JobService {
    @Override public boolean onStartJob(JobParameters params) {
        new Thread(() -> {
            new Quotes(this).next();
            Screens.update(this);
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) { return false; }
}
