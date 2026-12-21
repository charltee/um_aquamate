package com.example.um_aquamate;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Database(entities = {Dispenser.class, IssueReport.class}, version = 1, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {

    public abstract AquaMateDao dao();

    /** Room must not run on the main thread, so all writes go through this executor. */
    public static final ExecutorService IO = Executors.newSingleThreadExecutor();

    private static volatile AppDatabase instance;

    public static AppDatabase get(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(context.getApplicationContext(),
                            AppDatabase.class, "um_aquamate.db").build();
                    IO.execute(() -> {
                        if (instance.dao().countDispensers() == 0) {
                            instance.dao().insertDispensers(seedDispensers());
                        }
                    });
                }
            }
        }
        return instance;
    }

    /** Initial UM campus dispensers. Coordinates are approximate: check each against the real location before the demo. */
    private static List<Dispenser> seedDispensers() {
        List<Dispenser> d = new ArrayList<>();
        d.add(new Dispenser("1", "FSKTM - Block A (Ground Floor)", "FSKTM", "Working", true, false, 4.6, 28, 3.1282, 101.6506));
        d.add(new Dispenser("2", "FSKTM - Block B (Level 1)", "FSKTM", "Working", true, true, 4.8, 19, 3.1285, 101.6510));
        d.add(new Dispenser("3", "Main Library (Perpustakaan Utama)", "LIBRARY", "Warning", true, false, 3.9, 42, 3.1209, 101.6538));
        d.add(new Dispenser("4", "KK8 (Kolej Kediaman Kinabalu) - Block B", "KK8", "Working", true, true, 4.5, 31, 3.1245, 101.6482));
        d.add(new Dispenser("5", "KK12 (Kolej Kediaman Raja Dr. Nazrin Shah)", "KK12", "Working", true, true, 4.7, 54, 3.1298, 101.6455));
        d.add(new Dispenser("6", "Faculty of Engineering - Block J", "FK", "Broken", false, false, 2.8, 15, 3.1180, 101.6525));
        d.add(new Dispenser("7", "Faculty of Science - Dewan Kuliah 1", "FS", "Working", true, false, 4.4, 22, 3.1221, 101.6552));
        return d;
    }
}
