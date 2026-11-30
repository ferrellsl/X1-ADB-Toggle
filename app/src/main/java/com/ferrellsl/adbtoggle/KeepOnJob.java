package com.ferrellsl.adbtoggle;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** Turns Wireless debugging back on when "Keep on" is set and it has dropped. */
public class KeepOnJob extends JobService {
    @Override
    public boolean onStartJob(JobParameters params) {
        Adb.keepOnCheck(this);
        return false;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }
}
