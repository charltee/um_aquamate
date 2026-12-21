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

    /** Distance from the user in metres, worked out from GPS at runtime (not stored). -1 = unknown. */
    @Ignore
    public int distanceMeters = -1;

    public Dispenser() { }

    @Ignore
    public Dispenser(@NonNull String id, String name, String facultyCode, String status,
                     boolean hasCold, boolean hasHot, double rating, int reviewCount,
                     double latitude, double longitude) {
        this.id = id;
        this.name = name;
        this.facultyCode = facultyCode;
        this.status = status;
        this.cold = hasCold;
        this.hot = hasHot;
        this.rating = rating;
        this.reviewCount = reviewCount;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    @NonNull public String getId() { return id; }
    public String getName() { return name; }
    public String getFacultyCode() { return facultyCode; }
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
        return "Available: Room Temp Only";
    }
}
