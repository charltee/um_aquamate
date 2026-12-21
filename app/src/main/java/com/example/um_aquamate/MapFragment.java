package com.example.um_aquamate;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import java.util.ArrayList;
import java.util.List;

public class MapFragment extends Fragment {

    /** Roughly the middle of the UM campus. */
    private static final LatLng UM_CENTRE = new LatLng(3.1235, 101.6525);

    private AquaMateViewModel viewModel;
    private String currentTempFilter = "ALL";
    private String currentSearchQuery = "";
    private Dispenser highlightedDispenser;
    private final List<Dispenser> visibleDispensers = new ArrayList<>();

    private Button btnAll, btnCold, btnHot, btnOpenPin;
    private GoogleMap map;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_map, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(AquaMateViewModel.class);

        AutoCompleteTextView actvSearch = view.findViewById(R.id.actvCampusSearch);
        btnAll = view.findViewById(R.id.btnFilterAll);
        btnCold = view.findViewById(R.id.btnFilterCold);
        btnHot = view.findViewById(R.id.btnFilterHot);
        btnOpenPin = view.findViewById(R.id.btnOpenPinDetail);

        // Search box with UM location suggestions
        String[] locations = getResources().getStringArray(R.array.um_locations);
        actvSearch.setAdapter(new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_dropdown_item_1line, locations));
        actvSearch.setOnItemClickListener((parent, v, position, id) -> {
            currentSearchQuery = (String) parent.getItemAtPosition(position);
            applyMapFilters();
        });
        actvSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentSearchQuery = s.toString().trim();
                applyMapFilters();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        btnAll.setOnClickListener(v -> setFilter("ALL"));
        btnCold.setOnClickListener(v -> setFilter("COLD"));
        btnHot.setOnClickListener(v -> setFilter("HOT"));

        btnOpenPin.setOnClickListener(v -> {
            if (highlightedDispenser != null) {
                openDetail(highlightedDispenser);
            } else {
                Toast.makeText(requireContext(), "No matching dispenser found.", Toast.LENGTH_SHORT).show();
            }
        });

        // Attach the Google Map inside the map container
        SupportMapFragment mapFragment = (SupportMapFragment)
                getChildFragmentManager().findFragmentById(R.id.mapContainer);
        if (mapFragment == null) {
            mapFragment = SupportMapFragment.newInstance();
            getChildFragmentManager().beginTransaction()
                    .replace(R.id.mapContainer, mapFragment).commit();
        }
        mapFragment.getMapAsync(this::onMapReady);

        viewModel.getDispenserList().observe(getViewLifecycleOwner(), dispensers -> applyMapFilters());
    }

    @SuppressLint("MissingPermission")
    private void onMapReady(GoogleMap googleMap) {
        map = googleMap;
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(UM_CENTRE, 15.5f));
        map.getUiSettings().setZoomControlsEnabled(true);

        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            map.setMyLocationEnabled(true); // blue dot + "my location" button
        }

        // Tap a pin to see its name; tap the info window to open the dispenser details.
        map.setOnInfoWindowClickListener(marker -> {
            Object tag = marker.getTag();
            if (tag instanceof Dispenser) openDetail((Dispenser) tag);
        });

        drawMarkers();
    }

    private void openDetail(Dispenser dispenser) {
        viewModel.selectDispenser(dispenser);
        NavHostFragment.findNavController(this)
                .navigate(R.id.action_mapFragment_to_dispenserDetailFragment);
    }

    private void setFilter(String filter) {
        currentTempFilter = filter;
        int primary = ContextCompat.getColor(requireContext(), R.color.um_blue_primary);
        int accent = ContextCompat.getColor(requireContext(), R.color.um_teal_accent);
        btnAll.setBackgroundTintList(ColorStateList.valueOf(filter.equals("ALL") ? primary : accent));
        btnCold.setBackgroundTintList(ColorStateList.valueOf(filter.equals("COLD") ? primary : accent));
        btnHot.setBackgroundTintList(ColorStateList.valueOf(filter.equals("HOT") ? primary : accent));
        applyMapFilters();
    }

    private void applyMapFilters() {
        List<Dispenser> all = viewModel.getDispenserList().getValue();
        if (all == null) return;

        visibleDispensers.clear();
        String q = currentSearchQuery.toLowerCase();
        for (Dispenser d : all) {
            boolean matchesTemp = currentTempFilter.equals("ALL")
                    || (currentTempFilter.equals("COLD") && d.hasCold())
                    || (currentTempFilter.equals("HOT") && d.hasHot());
            boolean matchesQuery = q.isEmpty()
                    || d.getName().toLowerCase().contains(q)
                    || d.getFacultyCode().toLowerCase().contains(q);
            if (matchesTemp && matchesQuery) visibleDispensers.add(d);
        }

        // The list is sorted nearest first once a location is known, so index 0 is the nearest match.
        if (!visibleDispensers.isEmpty()) {
            highlightedDispenser = visibleDispensers.get(0);
            btnOpenPin.setEnabled(true);
            String prefix = highlightedDispenser.getDistanceMeters() >= 0 ? "Nearest: " : "Open: ";
            btnOpenPin.setText(prefix + highlightedDispenser.getName()
                    + " (" + visibleDispensers.size() + " found)");
        } else {
            highlightedDispenser = null;
            btnOpenPin.setEnabled(false);
            btnOpenPin.setText("No Dispensers Match Filter");
        }
        drawMarkers();
    }

    private void drawMarkers() {
        if (map == null) return;
        map.clear();
        for (Dispenser d : visibleDispensers) {
            float hue;
            if ("Working".equalsIgnoreCase(d.getStatus())) hue = BitmapDescriptorFactory.HUE_GREEN;
            else if ("Warning".equalsIgnoreCase(d.getStatus())) hue = BitmapDescriptorFactory.HUE_ORANGE;
            else hue = BitmapDescriptorFactory.HUE_RED;

            Marker marker = map.addMarker(new MarkerOptions()
                    .position(new LatLng(d.getLatitude(), d.getLongitude()))
                    .title(d.getName())
                    .snippet(statusLabel(d) + " • " + d.getDistanceText() + " • tap for details")
                    .icon(BitmapDescriptorFactory.defaultMarker(hue)));
            if (marker != null) marker.setTag(d);
        }
    }

    private static String statusLabel(Dispenser d) {
        if ("Working".equalsIgnoreCase(d.getStatus())) return "Working";
        if ("Warning".equalsIgnoreCase(d.getStatus())) return "Needs Attention";
        return "Out of Service";
    }
}
