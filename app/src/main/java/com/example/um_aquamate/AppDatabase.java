package com.example.um_aquamate;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Database(entities = {Dispenser.class, IssueReport.class}, version = 3, exportSchema = false)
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
                            AppDatabase.class, "um_aquamate.db")
                            // Still in development: a schema change wipes and reseeds the local data.
                            .fallbackToDestructiveMigration(true)
                            .build();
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

    /**
     * Working dispensers reported by UM students in our survey (Nov-Dec 2026), duplicates merged.
     * Positions come from OpenStreetMap building data; ones marked approximate still need checking on site.
     * Floors: "0" = ground floor, "1,3" = 1st and 3rd floor, "all" = every floor, "" = not a building floor.
     */
    private static List<Dispenser> seedDispensers() {
        List<Dispenser> d = new ArrayList<>();
        d.add(new Dispenser("1", "FSKTM Block A", "FSKTM A", "1,2,3", "L1 main lobby; L2 waiting area near the women's prayer room; L3", 3.1282419, 101.6506831, false));
        d.add(new Dispenser("2", "FSKTM Block B", "FSKTM B", "1,2,3", "L1 near MM6; L2 undergraduate student lounge pantry; L3 between the lift lobby and Makmal Strousoup 1", 3.1284452, 101.6501736, false));
        d.add(new Dispenser("3", "KK7 Block A", "KK7 A", "1,3", "", 3.1264811, 101.6500578, false));
        d.add(new Dispenser("4", "KK7 Block B", "KK7 B", "1,3,4", "Position approximate", 3.1262029, 101.6506193, true));
        d.add(new Dispenser("5", "KK7 Block C", "KK7 C", "1,3", "", 3.1263876, 101.6507644, false));
        d.add(new Dispenser("6", "KK7 Block D", "KK7 D", "1,3", "", 3.1259386, 101.6508160, false));
        d.add(new Dispenser("7", "KK7 Dewan Nukleus", "KK7 DN", "2", "Position approximate", 3.1260500, 101.6503500, true));
        d.add(new Dispenser("8", "KK7 Bilik Seri Jati", "KK7 SJ", "", "Bangunan Seri Jati", 3.1262750, 101.6499931, false));
        d.add(new Dispenser("9", "KK5 Block A (Azalea)", "KK5 A", "2,3", "", 3.1278074, 101.6584118, false));
        d.add(new Dispenser("10", "KK5 Block D (Dahlia)", "KK5 D", "2", "", 3.1268786, 101.6585117, false));
        d.add(new Dispenser("11", "KK12 Block D", "KK12 D", "all", "Both wings", 3.1249019, 101.6608218, false));
        d.add(new Dispenser("12", "KK12 Block A", "KK12 A", "1", "Between the two wings", 3.1264527, 101.6609082, false));
        d.add(new Dispenser("13", "KK11 Block D", "KK11 D", "all", "", 3.1299492, 101.6608823, false));
        d.add(new Dispenser("14", "KK11 Bus Stop", "KK11 Bus", "", "Outdoors at the bus stop", 3.1290763, 101.6602473, false));
        d.add(new Dispenser("15", "KK8 Block D", "KK8 D", "2", "", 3.1294235, 101.6490344, false));
        d.add(new Dispenser("16", "KK8 Surau", "KK8 Surau", "", "", 3.1301583, 101.6489967, false));
        d.add(new Dispenser("17", "KK10 Block A", "KK10 A", "2", "", 3.1314440, 101.6510830, false));
        d.add(new Dispenser("18", "KK10 Block B", "KK10 B", "1,3", "", 3.1317373, 101.6515098, false));
        d.add(new Dispenser("19", "KK10 Block D", "KK10 D", "7", "", 3.1315263, 101.6505050, false));
        d.add(new Dispenser("20", "KK13 Girls' Blocks", "KK13", "all", "One on each floor; position approximate", 3.1203465, 101.6402973, true));
        d.add(new Dispenser("21", "KK9 Girls' Blocks (Sri Seroja, Sri Melor, Sri Cempaka)", "KK9", "2,4", "Position approximate", 3.1214042, 101.6459540, true));
        d.add(new Dispenser("22", "Institute of Mathematical Sciences (ISM)", "ISM", "0,1,2", "L1 near the toilet", 3.1240181, 101.6543248, false));
        d.add(new Dispenser("23", "Faculty of Science, Blok iSains", "iSains", "", "", 3.1226537, 101.6540353, false));
        d.add(new Dispenser("24", "Faculty of Science, Dataran Sains", "Dataran Sains", "", "Temporarily moved to the back because of construction", 3.1220400, 101.6538655, true));
        d.add(new Dispenser("25", "Faculty of Science Lecture Hall Complex", "FS KDK", "0,1", "", 3.1252394, 101.6541491, false));
        d.add(new Dispenser("26", "Faculty of Science Chemistry Lab Building", "FS Kimia", "1", "", 3.1261684, 101.6540133, false));
        d.add(new Dispenser("27", "B04, Institute of Biological Sciences (Microbiology & Molecular Genetics)", "IBS", "0", "", 3.1220837, 101.6588070, false));
        d.add(new Dispenser("28", "Faculty of Engineering Block D", "FK D", "0", "Position approximate", 3.1174744, 101.6551023, true));
        d.add(new Dispenser("29", "Faculty of Engineering Block G", "FK G", "0", "Position approximate", 3.1176800, 101.6548500, true));
        d.add(new Dispenser("30", "Faculty of Engineering Block E", "FK E", "0", "Position approximate", 3.1172600, 101.6553600, true));
        d.add(new Dispenser("31", "Faculty of Engineering Block Y (Electrical)", "FK Y", "3", "Reported as the most reliable one at FK", 3.1161897, 101.6559194, false));
        d.add(new Dispenser("32", "Faculty of Education, Menara G", "FoE", "0", "", 3.1202710, 101.6530963, false));
        d.add(new Dispenser("33", "Faculty of Creative Arts, Experimental Theatre", "FSK", "2,3", "", 3.1210612, 101.6569511, false));
        d.add(new Dispenser("34", "Faculty of Languages and Linguistics (FBL)", "FBL", "1", "Near the entrance", 3.1224291, 101.6509195, false));
        d.add(new Dispenser("35", "Main Library (Perpustakaan Utama)", "Library", "all", "Every floor; L2 and L3 confirmed by two students", 3.1203572, 101.6540619, false));
        d.add(new Dispenser("36", "Faculty of Arts and Social Sciences (FASS)", "FASS", "1", "", 3.1210881, 101.6518503, false));
        d.add(new Dispenser("37", "Faculty of Built Environment", "FAB", "2", "", 3.1163264, 101.6552015, false));
        d.add(new Dispenser("38", "Academy of Islamic Studies, Musolla Al-Jami'ah", "API", "1", "", 3.1328625, 101.6573228, false));
        d.add(new Dispenser("39", "Sports Centre (Pusat Sukan)", "Sukan", "1", "", 3.1301553, 101.6592693, false));
        d.add(new Dispenser("40", "Asia-Europe Institute", "AEI", "1", "Near the toilet", 3.1253603, 101.6592671, false));
        d.add(new Dispenser("41", "Institute for Advanced Studies (IAS) Gazebo", "IAS", "", "Gazebo in front of IAS", 3.1245726, 101.6594666, false));
        d.add(new Dispenser("42", "B21 Ambang Asuhan Jepun", "AAJ", "1", "Beside ABT3", 3.1224648, 101.6598298, false));
        d.add(new Dispenser("43", "Kompleks Perdanasiswa (KPS) Block D", "KPS D", "3", "Pantry", 3.1205765, 101.6555146, false));
        return d;
    }
}
