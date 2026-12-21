package com.example.um_aquamate;

import android.content.res.ColorStateList;
import android.graphics.PointF;
import android.location.Location;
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
import java.util.ArrayList;
import java.util.List;
import org.maplibre.android.MapLibre;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;
import org.maplibre.android.style.expressions.Expression;
import org.maplibre.android.style.layers.CircleLayer;
import org.maplibre.android.style.layers.FillExtrusionLayer;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.layers.SymbolLayer;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.Point;

/**
 * Campus map: a tilted 3D OpenStreetMap view (MapLibre + OpenFreeMap tiles, no API key)
 * with a coloured dot for each dispenser. Tap a dot to open that dispenser.
 */
public class MapFragment extends Fragment {

    /** Free OpenStreetMap vector style with 3D buildings. Attribution is shown by MapLibre. */
    private static final String STYLE_URL = "https://tiles.openfreemap.org/styles/liberty";
    /** Roughly the middle of the UM campus. */
    private static final LatLng UM_CENTRE = new LatLng(3.1235, 101.6525);

    private static final String DISPENSER_SOURCE = "dispensers-src";
    private static final String DISPENSER_LAYER = "dispensers-layer";
    private static final String LABEL_LAYER = "dispensers-label";
    private static final String USER_SOURCE = "user-src";
    private static final String USER_LAYER = "user-layer";

    private AquaMateViewModel viewModel;
    private String currentTempFilter = "ALL";
    private String currentSearchQuery = "";
    private Dispenser highlightedDispenser;
    private final List<Dispenser> visibleDispensers = new ArrayList<>();

    private Button btnAll, btnCold, btnHot, btnOpenPin;
    private MapView mapView;
    private MapLibreMap map;
    private Style mapStyle;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        MapLibre.getInstance(requireContext()); // must run before the MapView is inflated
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
            if (highlightedDispenser != null) openDetail(highlightedDispenser);
            else Toast.makeText(requireContext(), "No matching dispenser found.", Toast.LENGTH_SHORT).show();
        });

        mapView = view.findViewById(R.id.mapView);
        mapView.onCreate(savedInstanceState);
        mapView.getMapAsync(m -> {
            map = m;
            // Tilted, slightly rotated camera so buildings show in 3D
            map.setCameraPosition(new CameraPosition.Builder()
                    .target(UM_CENTRE).zoom(16.0).tilt(55.0).bearing(-20.0).build());
            map.setStyle(new Style.Builder().fromUri(STYLE_URL), this::onStyleLoaded);
            map.addOnMapClickListener(this::onMapClick);
        });

        viewModel.getDispenserList().observe(getViewLifecycleOwner(), list -> applyMapFilters());
        viewModel.getUserLocation().observe(getViewLifecycleOwner(), loc -> drawUserLocation());
    }

    private void onStyleLoaded(Style style) {
        mapStyle = style;
        add3dBuildingsIfMissing(style);

        style.addSource(new GeoJsonSource(DISPENSER_SOURCE, FeatureCollection.fromFeatures(new Feature[0])));
        style.addLayer(new CircleLayer(DISPENSER_LAYER, DISPENSER_SOURCE).withProperties(
                PropertyFactory.circleRadius(9f),
                PropertyFactory.circleColor(Expression.toColor(Expression.get("color"))),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(2f),
                PropertyFactory.circlePitchAlignment("map")));
        style.addLayer(new SymbolLayer(LABEL_LAYER, DISPENSER_SOURCE).withProperties(
                PropertyFactory.textField(Expression.get("short")),
                PropertyFactory.textFont(new String[]{"Noto Sans Regular"}),
                PropertyFactory.textSize(12f),
                PropertyFactory.textOffset(new Float[]{0f, 1.4f}),
                PropertyFactory.textColor("#003B5C"),
                PropertyFactory.textHaloColor("#FFFFFF"),
                PropertyFactory.textHaloWidth(1.5f),
                PropertyFactory.textAllowOverlap(true)));

        style.addSource(new GeoJsonSource(USER_SOURCE, FeatureCollection.fromFeatures(new Feature[0])));
        style.addLayer(new CircleLayer(USER_LAYER, USER_SOURCE).withProperties(
                PropertyFactory.circleRadius(7f),
                PropertyFactory.circleColor("#1A73E8"),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(3f)));

        drawDispensers();
        drawUserLocation();
    }

    /** The Liberty style normally has 3D buildings; add our own extrusion layer if it doesn't. */
    private void add3dBuildingsIfMissing(Style style) {
        if (style.getLayer("building-3d") != null || style.getSource("openmaptiles") == null) return;
        try {
            FillExtrusionLayer buildings = new FillExtrusionLayer("um-buildings-3d", "openmaptiles");
            buildings.setSourceLayer("building");
            buildings.setMinZoom(14f);
            buildings.setProperties(
                    PropertyFactory.fillExtrusionColor("#D9D3C7"),
                    PropertyFactory.fillExtrusionHeight(Expression.get("render_height")),
                    PropertyFactory.fillExtrusionBase(Expression.get("render_min_height")),
                    PropertyFactory.fillExtrusionOpacity(0.85f));
            style.addLayer(buildings);
        } catch (RuntimeException ignored) {
            // Map still works in 2D if the style's building data is different.
        }
    }

    private boolean onMapClick(@NonNull LatLng point) {
        if (map == null) return false;
        PointF screen = map.getProjection().toScreenLocation(point);
        List<Feature> hits = map.queryRenderedFeatures(screen, DISPENSER_LAYER, LABEL_LAYER);
        if (hits.isEmpty()) return false;
        String id = hits.get(0).getStringProperty("id");
        for (Dispenser d : visibleDispensers) {
            if (d.getId().equals(id)) {
                openDetail(d);
                return true;
            }
        }
        return false;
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
        drawDispensers();
    }

    private void drawDispensers() {
        if (mapStyle == null) return;
        GeoJsonSource source = mapStyle.getSourceAs(DISPENSER_SOURCE);
        if (source == null) return;
        List<Feature> features = new ArrayList<>();
        for (Dispenser d : visibleDispensers) {
            Feature f = Feature.fromGeometry(Point.fromLngLat(d.getLongitude(), d.getLatitude()));
            f.addStringProperty("id", d.getId());
            f.addStringProperty("short", d.getFacultyCode());
            f.addStringProperty("color", statusColor(d));
            features.add(f);
        }
        source.setGeoJson(FeatureCollection.fromFeatures(features));
    }

    private void drawUserLocation() {
        if (mapStyle == null) return;
        GeoJsonSource source = mapStyle.getSourceAs(USER_SOURCE);
        Location loc = viewModel.getUserLocation().getValue();
        if (source == null || loc == null) return;
        source.setGeoJson(Feature.fromGeometry(Point.fromLngLat(loc.getLongitude(), loc.getLatitude())));
    }

    private static String statusColor(Dispenser d) {
        if ("Working".equalsIgnoreCase(d.getStatus())) return "#1B7F37";
        if ("Warning".equalsIgnoreCase(d.getStatus())) return "#B45309";
        return "#B91C1C";
    }

    // MapView needs the fragment's lifecycle forwarded to it.
    @Override public void onStart() { super.onStart(); if (mapView != null) mapView.onStart(); }
    @Override public void onResume() { super.onResume(); if (mapView != null) mapView.onResume(); }
    @Override public void onPause() { if (mapView != null) mapView.onPause(); super.onPause(); }
    @Override public void onStop() { if (mapView != null) mapView.onStop(); super.onStop(); }
    @Override public void onLowMemory() { super.onLowMemory(); if (mapView != null) mapView.onLowMemory(); }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (mapView != null) mapView.onSaveInstanceState(outState);
    }

    @Override
    public void onDestroyView() {
        if (mapView != null) mapView.onDestroy();
        mapView = null;
        map = null;
        mapStyle = null;
        super.onDestroyView();
    }
}
