package com.example.um_aquamate;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import java.util.List;

@Dao
public interface AquaMateDao {

    @Query("SELECT * FROM dispensers ORDER BY name")
    LiveData<List<Dispenser>> observeDispensers();

    @Query("SELECT COUNT(*) FROM dispensers")
    int countDispensers();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertDispensers(List<Dispenser> dispensers);

    @Query("UPDATE dispensers SET status = :status WHERE name = :name")
    void updateStatusByName(String name, String status);

    @Insert
    long insertReport(IssueReport report);

    @Query("SELECT COUNT(*) FROM issue_reports")
    LiveData<Integer> observeReportCount();

    @Query("SELECT * FROM issue_reports ORDER BY created_at DESC")
    LiveData<List<IssueReport>> observeReports();
}
