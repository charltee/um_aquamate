package com.example.um_aquamate;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Application;
import android.content.pm.PackageManager;
import android.location.Location;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Shared state for all screens. Dispensers and reports come from the Room database,
 * and each dispenser's distance is worked out from the phone's GPS location
 * (or defaults to UM FSKTM Block A if the user is outside the UM campus).
 */
public class AquaMateViewModel extends AndroidViewModel {

    // Matches UM_BOUNDS in MapFragment.java
    private static final double UM_MIN_LAT = 3.1135;
    private static final double UM_MAX_LAT = 3.1350;
    private static final double UM_MIN_LNG = 101.6380;
    private static final double UM_MAX_LNG = 101.6645;

    // Fallback demo location: UM FSKTM Block A
    private static final double FSKTM_LAT = 3.1282419;
    private static final double FSKTM_LNG = 101.6506831;

    private final AquaMateDao dao;
    private final FusedLocationProviderClient locationClient;

    private final LiveData<List<Dispenser>> storedDispensers;
    private final MutableLiveData<Location> userLocation = new MutableLiveData<>();
    private final MediatorLiveData<List<Dispenser>> dispenserList = new MediatorLiveData<>();

    private final MutableLiveData<String> selectedId = new MutableLiveData<>("1");
    private final MediatorLiveData<Dispenser> selectedDispenser = new MediatorLiveData<>();

    private final MutableLiveData<String> preselectedReportLocation = new MutableLiveData<>();
    private final MutableLiveData<Boolean> highContrastMode = new MutableLiveData<>(false);
    private final LiveData<Integer> reportCount;

    public AquaMateViewModel(@NonNull Application app) {
        super(app);
        dao = AppDatabase.get(app).dao();
        locationClient = LocationServices.getFusedLocationProviderClient(app);

        storedDispensers = dao.observeDispensers();
        reportCount = dao.observeReportCount();

        dispenserList.addSource(storedDispensers, list -> rebuildList());
        dispenserList.addSource(userLocation, loc -> rebuildList());

        selectedDispenser.addSource(dispenserList, list -> updateSelected());
        selectedDispenser.addSource(selectedId, id -> updateSelected());
    }

    /** Copies the stored dispensers, adds distance from the user, and sorts nearest first. */
    private void rebuildList() {
        List<Dispenser> stored = storedDispensers.getValue();
        if (stored == null) return;
        List<Dispenser> result = new ArrayList<>(stored);
        Location here = userLocation.getValue();
        if (here != null) {
            float[] out = new float[1];
            for (Dispenser d : result) {
                Location.distanceBetween(here.getLatitude(), here.getLongitude(),
                        d.getLatitude(), d.getLongitude(), out);
                d.distanceMeters = Math.round(out[0]);
            }
            Collections.sort(result, Comparator.comparingInt(Dispenser::getDistanceMeters));
        }
        dispenserList.setValue(result);
    }

    private void updateSelected() {
        List<Dispenser> list = dispenserList.getValue();
        String id = selectedId.getValue();
        if (list == null || id == null) return;
        for (Dispenser d : list) {
            if (d.getId().equals(id)) {
                selectedDispenser.setValue(d);
                return;
            }
        }
    }

    private boolean isOnUmCampus(Location loc) {
        if (loc == null) return false;
        double lat = loc.getLatitude();
        double lng = loc.getLongitude();
        return lat >= UM_MIN_LAT && lat <= UM_MAX_LAT
                && lng >= UM_MIN_LNG && lng <= UM_MAX_LNG;
    }

    private Location getFsktmLocation() {
        Location fsktm = new Location("demo_fsktm");
        fsktm.setLatitude(FSKTM_LAT);
        fsktm.setLongitude(FSKTM_LNG);
        return fsktm;
    }

    /**
     * Asks the fused location provider for the current position.
     * If permission is missing, GPS is unavailable, or the user is outside the UM campus,
     * falls back to UM FSKTM Block A.
     */
    @SuppressLint("MissingPermission")
    public void refreshLocation() {
        boolean fine = ContextCompat.checkSelfPermission(getApplication(),
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean coarse = ContextCompat.checkSelfPermission(getApplication(),
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        if (!fine && !coarse) {
            userLocation.setValue(getFsktmLocation());
            return;
        }
        locationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                .addOnSuccessListener(location -> {
                    if (isOnUmCampus(location)) {
                        userLocation.setValue(location);
                    } else {
                        userLocation.setValue(getFsktmLocation());
                    }
                })
                .addOnFailureListener(e -> userLocation.setValue(getFsktmLocation()));
    }

    public LiveData<Location> getUserLocation() { return userLocation; }

    public LiveData<List<Dispenser>> getDispenserList() { return dispenserList; }
    public LiveData<Dispenser> getSelectedDispenser() { return selectedDispenser; }
    public void selectDispenser(Dispenser dispenser) { selectedId.setValue(dispenser.getId()); }

    public LiveData<String> getPreselectedReportLocation() { return preselectedReportLocation; }
    public void setPreselectedReportLocation(String location) { preselectedReportLocation.setValue(location); }

    public LiveData<Integer> getReportCount() { return reportCount; }
    public LiveData<Boolean> getHighContrastMode() { return highContrastMode; }
    public void setHighContrastMode(boolean enabled) { highContrastMode.setValue(enabled); }

    /** Saves the report and marks the dispenser as Broken or Needs Attention. Runs off the main thread. */
    public void submitIssueReport(String locationName, String issueCategory, String notes,
                                  String photoPath, String aiLabels) {
        IssueReport report = new IssueReport();
        report.locationName = locationName;
        report.category = issueCategory;
        report.notes = notes;
        report.photoPath = photoPath;
        report.aiLabels = aiLabels;
        report.createdAt = System.currentTimeMillis();

        String newStatus = (issueCategory.contains("No Water") || issueCategory.contains("Leak"))
                ? "Broken" : "Warning";

        AppDatabase.IO.execute(() -> {
            dao.insertReport(report);
            dao.updateStatusByName(locationName, newStatus);
        });
    }
}