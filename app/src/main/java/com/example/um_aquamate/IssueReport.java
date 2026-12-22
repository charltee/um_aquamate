package com.example.um_aquamate;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** One issue report submitted by a student. Stored in the Room "issue_reports" table. */
@Entity(tableName = "issue_reports")
public class IssueReport {

    @PrimaryKey(autoGenerate = true)
    public long id;
    @ColumnInfo(name = "location_name")
    public String locationName;
    public String category;
    public String notes;
    /** Absolute path of the saved photo, or null if no photo was taken. */
    @ColumnInfo(name = "photo_path")
    public String photoPath;
    /** What ML Kit saw in the photo, e.g. "Water 0.82, Tap 0.64". Null if no photo. */
    @ColumnInfo(name = "ai_labels")
    public String aiLabels;
    @ColumnInfo(name = "created_at")
    public long createdAt;
}
