package com.example.theotokos;
import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.*;
public class CopticReadingsWorker extends Worker{
 public CopticReadingsWorker(@NonNull Context c,@NonNull WorkerParameters p){super(c,p);}
 @NonNull public Result doWork(){CopticReadingsClient.refresh(getApplicationContext());return Result.success();}
}
