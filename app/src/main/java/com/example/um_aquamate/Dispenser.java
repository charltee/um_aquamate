package com.example.um_aquamate;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

/** A water dispenser on the UM campus. Stored in the Room "dispensers" table. */
@Entity(tableName = "dispensers")
public class Dispenser {

    @PrimaryKey
    @NonNull
    public String id = "";
    public String name;
    @ColumnInfo(name = "faculty_code")
    public String facultyCode;
    public String status; // "Working", "Warning", "Broken"
    @ColumnInfo(name = "has_cold")
    public boolean cold;
    @ColumnInfo(name = "has_hot")
    public boolean hot;
    public double rating;
    @ColumnInfo(name = "review_count")
    public int reviewCount;
    public double latitude;
    public double longitude;
    /** "0" = ground floor, "1,3" = 1st and 3rd floor, "all" = every floor, "" = not on a building floor. */
    public String floors;
    /** Where exactly in the building, e.g. "L1 near MM6". */
    @ColumnInfo(name = "location_note")
    public String locationNote;
    /** True when the map position is a best guess that still needs checking on site. */
    public boolean approximate;
    /** Resource name of the photo in res/drawable (without extension), e.g. "dispenser_1". */
    @ColumnInfo(name = "photo_name")
    public String photoName;

    /** Distance from the user in metres, worked out from GPS at runtime (not stored). -1 = unknown. */
    @Ignore
    public int distanceMeters = -1;

    public Dispenser() { }

    /** A dispenser reported in the student survey: status assumed Working, no ratings or temperature data yet. */
    @Ignore
    public Dispenser(@NonNull String id, String name, String facultyCode, String floors,
                     String locationNote, double latitude, double longitude, boolean approximate) {
        this.id = id;
        this.name = name;
        this.facultyCode = facultyCode;
        this.status = "Working";
        this.floors = floors;
        this.locationNote = locationNote;
        this.latitude = latitude;
        this.longitude = longitude;
        this.approximate = approximate;
    }

    @NonNull public String getId() { return id; }
    public String getName() { return name; }
    public String getFacultyCode() { return facultyCode; }
    public String getPhotoName() { return photoName; }
    public void setPhotoName(String photoName) { this.photoName = photoName; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean hasCold() { return cold; }
    public boolean hasHot() { return hot; }
    public double getRating() { return rating; }
    public int getReviewCount() { return reviewCount; }
    public int getDistanceMeters() { return distanceMeters; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }

    /** "120 m", "1.4 km", or "distance unknown" when there is no location fix yet. */
    public String getDistanceText() {
        if (distanceMeters < 0) return "distance unknown";
        if (distanceMeters < 1000) return distanceMeters + " m";
        return String.format(java.util.Locale.US, "%.1f km", distanceMeters / 1000.0);
    }

    public String getTempSummary() {
        if (cold && hot) return "Available: Cold, Hot & Room Temp";
        if (cold) return "Available: Cold & Room Temp";
        if (hot) return "Available: Hot & Room Temp";
        return "Water temperature not recorded yet";
    }

    public String getFloors() { return floors == null ? "" : floors; }
    public String getLocationNote() { return locationNote == null ? "" : locationNote; }
    public boolean isApproximate() { return approximate; }

    /** Floor numbers to highlight on the 3D map; empty for "all" (handled separately) or no floor. */
    public java.util.List<Integer> getFloorList() {
        java.util.List<Integer> list = new java.util.ArrayList<>();
        if (floors == null || floors.isEmpty() || "all".equals(floors)) return list;
        for (String f : floors.split(",")) {
            try { list.add(Integer.parseInt(f.trim())); } catch (NumberFormatException ignored) { }
        }
        return list;
    }

    public boolean isAllFloors() { return "all".equals(floors); }

    /** "Ground floor", "Floors 1 & 3", "Every floor", or "" when not inside a building. */
    public String getFloorsText() {
        if (isAllFloors()) return "Every floor";
        java.util.List<Integer> list = getFloorList();
        if (list.isEmpty()) return "";
        java.util.List<String> names = new java.util.ArrayList<>();
        for (int f : list) names.add(f == 0 ? "Ground" : String.valueOf(f));
        String joined;
        if (names.size() == 1) joined = names.get(0);
        else joined = String.join(", ", names.subList(0, names.size() - 1)) + " & " + names.get(names.size() - 1);
        if (list.size() == 1 && list.get(0) == 0) return "Ground floor";
        return (list.size() == 1 ? "Floor " : "Floors ") + joined;
    }

    /** Floors plus the location note, e.g. "Floors 1 & 3 • L1 near MM6". */
    public String getWhereText() {
        String a = getFloorsText(), b = getLocationNote();
        if (a.isEmpty()) return b;
        if (b.isEmpty()) return a;
        return a + " • " + b;
    }
}
