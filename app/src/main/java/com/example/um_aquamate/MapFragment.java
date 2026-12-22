package com.example.um_aquamate;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.PointF;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.Filter;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;
import org.maplibre.android.MapLibre;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.geometry.LatLngBounds;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.Style;
import org.maplibre.android.style.expressions.Expression;
import org.maplibre.android.style.layers.CircleLayer;
import org.maplibre.android.style.layers.FillExtrusionLayer;
import org.maplibre.android.style.layers.FillLayer;
import org.maplibre.android.style.layers.LineLayer;
import org.maplibre.android.style.layers.Property;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.layers.SymbolLayer;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.FeatureCollection;
import org.maplibre.geojson.Geometry;
import org.maplibre.geojson.LineString;
import org.maplibre.geojson.MultiPolygon;
import org.maplibre.geojson.Point;
import org.maplibre.geojson.Polygon;

/**
 * Campus map: a tilted 3D OpenStreetMap view (MapLibre + OpenFreeMap tiles, no API key),
 * locked to the UM campus. Everything outside campus is covered, the user is shown as a
 * "You are here" dot, and the app can walk the user to the closest dispenser.
 */
public class MapFragment extends Fragment {

    /** Free OpenStreetMap vector style with 3D buildings. Attribution is shown by MapLibre. */
    private static final String STYLE_URL = "https://tiles.openfreemap.org/styles/liberty";
    /** Free OpenStreetMap walking router (FOSSGIS OSRM, foot profile). */
    private static final String ROUTE_URL =
            "https://routing.openstreetmap.de/routed-foot/route/v1/foot/%f,%f;%f,%f?overview=full&geometries=geojson";
    /** Roughly the middle of the UM campus. */
    private static final LatLng UM_CENTRE = new LatLng(3.1235, 101.6525);
    /** The camera can't be moved outside this box. */
    private static final LatLngBounds UM_BOUNDS = LatLngBounds.from(3.1350, 101.6645, 3.1135, 101.6380);
    /** Approximate UM campus outline (lng, lat). Everything outside it is hidden. */
    private static final double[][] UM_OUTLINE = {
            {101.6440, 3.1345}, {101.6560, 3.1345}, {101.6625, 3.1340}, {101.6640, 3.1290},
            {101.6640, 3.1240}, {101.6625, 3.1185}, {101.6600, 3.1150}, {101.6560, 3.1140},
            {101.6500, 3.1145}, {101.6450, 3.1165}, {101.6395, 3.1180}, {101.6385, 3.1220},
            {101.6415, 3.1255}, {101.6450, 3.1290}, {101.6440, 3.1345}};
    /** Average walking speed, used when the router can't be reached. */
    private static final double WALK_SPEED_MPS = 1.3;

    private static final String MASK_SOURCE = "um-mask-src";
    private static final String MASK_LAYER = "um-mask";
    private static final String OUTLINE_LAYER = "um-outline";
    private static final String ROUTE_SOURCE = "route-src";
    private static final String ROUTE_CASING = "route-casing";
    private static final String ROUTE_LAYER = "route-line";
    private static final String DISPENSER_SOURCE = "dispensers-src";
    private static final String DISPENSER_LAYER = "dispensers-layer";
    private static final String LABEL_LAYER = "dispensers-label";
    private static final String USER_SOURCE = "user-src";
    private static final String USER_HALO = "user-halo";
    private static final String USER_LAYER = "user-layer";
    private static final String USER_LABEL = "user-label";
    private static final String FLOOR_SOURCE = "floor-src";
    private static final String FLOOR_LAYER = "floor-layer";
    /** Typical height of one storey, used to place the coloured floor bands. */
    private static final float FLOOR_HEIGHT_M = 3.5f;
    /** 3D building layers to look in when finding the building a dispenser sits in. */
    private static final String[] BUILDING_LAYERS = {"building-3d", "um-buildings-3d", "building"};

    /** Floor-band features already worked out, by dispenser id. */
    private final java.util.Map<String, List<Feature>> floorBands = new java.util.HashMap<>();
    /** True when the bands on the map are out of date (avoids redrawing on every idle frame). */
    private boolean bandsDirty = true;

    private final ExecutorService routeExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private AquaMateViewModel viewModel;
    private final List<Dispenser> visibleDispensers = new ArrayList<>();
    /** Dispenser shown in the card (from search, a tap, or navigation). */
    private Dispenser selected;
    private boolean navigating;
    private boolean centredOnUser;
    private boolean warnedOffCampus;
    private boolean pendingClosest;

    private AutoCompleteTextView actvSearch;
    private View card;
    private TextView tvCardTitle, tvCardInfo;
    private Button btnCardNavigate;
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

        actvSearch = view.findViewById(R.id.actvCampusSearch);
        card = view.findViewById(R.id.cardDispenser);
        tvCardTitle = view.findViewById(R.id.tvCardTitle);
        tvCardInfo = view.findViewById(R.id.tvCardInfo);
        btnCardNavigate = view.findViewById(R.id.btnCardNavigate);
        Button btnCardDetails = view.findViewById(R.id.btnCardDetails);
        Button btnCardClose = view.findViewById(R.id.btnCardClose);
        Button btnClosest = view.findViewById(R.id.btnNavigateClosest);
        Button btnReport = view.findViewById(R.id.btnOpenPinDetail);
        FloatingActionButton fabMyLocation = view.findViewById(R.id.fabMyLocation);

        setUpSearch();

        btnClosest.setOnClickListener(v -> navigateToClosest());
        fabMyLocation.setOnClickListener(v -> centreOnUser(true));
        btnCardNavigate.setOnClickListener(v -> {
            if (selected == null) return;
            if (navigating) openInGoogleMaps(selected);
            else startNavigation(selected);
        });
        btnCardDetails.setOnClickListener(v -> { if (selected != null) openDetail(selected); });
        btnCardClose.setOnClickListener(v -> closeCard());
        btnReport.setOnClickListener(v -> openReport());

        mapView = view.findViewById(R.id.mapView);
        mapView.onCreate(savedInstanceState);
        mapView.getMapAsync(m -> {
            map = m;
            // Keep the camera on campus, close enough that the 3D buildings show
            map.setLatLngBoundsForCameraTarget(UM_BOUNDS);
            map.setMinZoomPreference(15.0);
            map.setMaxZoomPreference(19.5);
            map.setCameraPosition(new CameraPosition.Builder()
                    .target(UM_CENTRE).zoom(16.0).tilt(55.0).bearing(-20.0).build());
            map.setStyle(new Style.Builder().fromUri(STYLE_URL), this::onStyleLoaded);
            map.addOnMapClickListener(this::onMapClick);
            // Buildings can only be found once they are on screen, so retry after each pan/zoom.
            map.addOnCameraIdleListener(this::updateFloorHighlights);
        });
        // Also retry whenever the map finishes drawing (e.g. after the 3D tiles first load).
        mapView.addOnDidBecomeIdleListener(this::updateFloorHighlights);

        viewModel.getDispenserList().observe(getViewLifecycleOwner(), list -> {
            visibleDispensers.clear();
            if (list != null) visibleDispensers.addAll(list);
            drawDispensers();
            floorBands.clear(); // statuses changed: rebuild the bands
            bandsDirty = true;
            updateFloorHighlights();
            if (selected != null && !navigating) showCard(selected);
        });
        viewModel.getUserLocation().observe(getViewLifecycleOwner(), loc -> {
            drawUserLocation();
            if (!centredOnUser) centreOnUser(false); // start where the user is, like Google Maps
            if (pendingClosest && loc != null) { pendingClosest = false; navigateToClosest(); }
        });
        viewModel.refreshLocation();
    }

    // ---------------------------------------------------------------- search

    private void setUpSearch() {
        DispenserSearchAdapter adapter = new DispenserSearchAdapter(requireContext());
        actvSearch.setAdapter(adapter);
        viewModel.getDispenserList().observe(getViewLifecycleOwner(), adapter::setDispensers);

        // Picking a suggestion flies the camera there and offers to navigate
        actvSearch.setOnItemClickListener((parent, v, position, id) -> {
            Dispenser d = findByName((String) parent.getItemAtPosition(position));
            if (d != null) focusDispenser(d);
        });
        // Pressing search on the keyboard picks the best match
        actvSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId != EditorInfo.IME_ACTION_SEARCH && actionId != EditorInfo.IME_ACTION_DONE) return false;
            Dispenser d = adapter.bestMatch(actvSearch.getText().toString());
            if (d != null) focusDispenser(d);
            else Toast.makeText(requireContext(), "No dispenser found on campus for that search.", Toast.LENGTH_SHORT).show();
            return true;
        });
    }

    @Nullable
    private Dispenser findByName(String name) {
        for (Dispenser d : visibleDispensers) if (d.getName().equals(name)) return d;
        return null;
    }

    private void hideKeyboard() {
        actvSearch.clearFocus();
        actvSearch.dismissDropDown();
        InputMethodManager imm = (InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(actvSearch.getWindowToken(), 0);
    }

    /** Suggests dispensers whose name or short code contains the text, e.g. "kk8" -> KK8 Block D, KK8 Surau. */
    private static class DispenserSearchAdapter extends ArrayAdapter<String> {
        private final List<Dispenser> all = new ArrayList<>();
        private final List<String> shown = new ArrayList<>();

        DispenserSearchAdapter(Context context) {
            super(context, android.R.layout.simple_dropdown_item_1line);
        }

        void setDispensers(@Nullable List<Dispenser> list) {
            all.clear();
            if (list != null) all.addAll(list);
        }

        private static String norm(String s) {
            return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        }

        @Nullable
        Dispenser bestMatch(String text) {
            String q = norm(text);
            if (q.isEmpty()) return null;
            Dispenser contains = null;
            for (Dispenser d : all) {
                String name = norm(d.getName()), code = norm(d.getFacultyCode());
                if (name.startsWith(q) || code.startsWith(q)) return d;
                if (contains == null && (name.contains(q) || code.contains(q))) contains = d;
            }
            return contains;
        }

        @Override public int getCount() { return shown.size(); }
        @Override public String getItem(int position) { return shown.get(position); }

        @NonNull
        @Override
        public Filter getFilter() {
            return new Filter() {
                @Override
                protected FilterResults performFiltering(CharSequence constraint) {
                    List<String> out = new ArrayList<>();
                    String q = constraint == null ? "" : norm(constraint.toString());
                    if (!q.isEmpty()) {
                        for (Dispenser d : new ArrayList<>(all)) {
                            if (norm(d.getName()).contains(q) || norm(d.getFacultyCode()).contains(q)) out.add(d.getName());
                        }
                    }
                    FilterResults r = new FilterResults();
                    r.values = out;
                    r.count = out.size();
                    return r;
                }

                @Override
                @SuppressWarnings("unchecked")
                protected void publishResults(CharSequence constraint, FilterResults results) {
                    shown.clear();
                    if (results.values != null) shown.addAll((List<String>) results.values);
                    if (shown.isEmpty()) notifyDataSetInvalidated(); else notifyDataSetChanged();
                }
            };
        }
    }

    // ---------------------------------------------------------------- card, camera, navigation

    /** Flies the camera to a dispenser and shows its card with a Navigate option. */
    private void focusDispenser(Dispenser d) {
        hideKeyboard();
        clearRoute();
        navigating = false;
        selected = d;
        showCard(d);
        if (map != null) {
            map.animateCamera(CameraUpdateFactory.newCameraPosition(new CameraPosition.Builder()
                    .target(new LatLng(d.getLatitude(), d.getLongitude()))
                    .zoom(18.0).tilt(55.0).build()), 1200);
        }
    }

    private void showCard(Dispenser d) {
        tvCardTitle.setText(d.getName());
        StringBuilder info = new StringBuilder();
        if (d.getDistanceMeters() >= 0) info.append(d.getDistanceText()).append(" away");
        String where = d.getWhereText();
        if (!where.isEmpty()) info.append(info.length() > 0 ? " • " : "").append(where);
        if (!"Working".equalsIgnoreCase(d.getStatus())) info.append(info.length() > 0 ? " • " : "").append("Status: ").append(d.getStatus());
        tvCardInfo.setText(info.length() > 0 ? info : "On campus");
        btnCardNavigate.setText("Navigate");
        card.setVisibility(View.VISIBLE);
    }

    private void closeCard() {
        selected = null;
        navigating = false;
        clearRoute();
        card.setVisibility(View.GONE);
    }

    @Nullable
    private Location userLocation() {
        return viewModel.getUserLocation().getValue();
    }

    private static boolean onCampus(@Nullable Location loc) {
        return loc != null && UM_BOUNDS.contains(new LatLng(loc.getLatitude(), loc.getLongitude()));
    }

    /** Moves the camera to the user ("You are here"). Off campus, stays on UM and says why. */
    private void centreOnUser(boolean userAsked) {
        Location loc = userLocation();
        if (map == null) return;
        if (loc == null) {
            if (userAsked) {
                Toast.makeText(requireContext(), "Finding your location…", Toast.LENGTH_SHORT).show();
                viewModel.refreshLocation();
            }
            return;
        }
        centredOnUser = true;
        if (!onCampus(loc)) {
            if (userAsked || !warnedOffCampus) {
                warnedOffCampus = true;
                Toast.makeText(requireContext(), "You're not on the UM campus, so the map stays on UM.", Toast.LENGTH_LONG).show();
            }
            return;
        }
        map.animateCamera(CameraUpdateFactory.newCameraPosition(new CameraPosition.Builder()
                .target(new LatLng(loc.getLatitude(), loc.getLongitude()))
                .zoom(17.5).tilt(55.0).build()), 1000);
    }

    private void navigateToClosest() {
        Location loc = userLocation();
        if (loc == null) {
            pendingClosest = true;
            Toast.makeText(requireContext(), "Finding your location…", Toast.LENGTH_SHORT).show();
            viewModel.refreshLocation();
            return;
        }
        if (!onCampus(loc)) {
            Toast.makeText(requireContext(), "Navigation works on the UM campus only. You seem to be off campus.", Toast.LENGTH_LONG).show();
            return;
        }
        // The list is sorted nearest first; prefer one that is working
        Dispenser best = null;
        for (Dispenser d : visibleDispensers) {
            if ("Working".equalsIgnoreCase(d.getStatus())) { best = d; break; }
        }
        if (best == null && !visibleDispensers.isEmpty()) best = visibleDispensers.get(0);
        if (best == null) return;
        hideKeyboard();
        startNavigation(best);
    }

    /** Draws a walking route from the user to the dispenser and frames it. */
    private void startNavigation(Dispenser d) {
        Location loc = userLocation();
        if (!onCampus(loc)) {
            Toast.makeText(requireContext(), loc == null ? "Finding your location…"
                    : "Navigation works on the UM campus only. You seem to be off campus.", Toast.LENGTH_LONG).show();
            if (loc == null) viewModel.refreshLocation();
            return;
        }
        selected = d;
        navigating = true;
        tvCardTitle.setText("Walking to " + d.getName());
        tvCardInfo.setText("Finding a walking route…");
        btnCardNavigate.setText("Google Maps");
        card.setVisibility(View.VISIBLE);

        final double fromLat = loc.getLatitude(), fromLng = loc.getLongitude();
        final double toLat = d.getLatitude(), toLng = d.getLongitude();
        routeExecutor.execute(() -> {
            List<Point> path = new ArrayList<>();
            double meters = -1, seconds = -1;
            try {
                URL url = new URL(String.format(Locale.US, ROUTE_URL, fromLng, fromLat, toLng, toLat));
                HttpURLConnection c = (HttpURLConnection) url.openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setRequestProperty("User-Agent", "UMAquaMate/1.0 (UM student project)");
                StringBuilder sb = new StringBuilder();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()))) {
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line);
                }
                JSONObject route = new JSONObject(sb.toString()).getJSONArray("routes").getJSONObject(0);
                JSONArray coords = route.getJSONObject("geometry").getJSONArray("coordinates");
                for (int i = 0; i < coords.length(); i++) {
                    JSONArray p = coords.getJSONArray(i);
                    path.add(Point.fromLngLat(p.getDouble(0), p.getDouble(1)));
                }
                meters = route.getDouble("distance");
                seconds = route.getDouble("duration");
            } catch (Exception e) {
                path.clear(); // no internet or router down: fall back to a straight line
            }
            boolean straight = path.size() < 2;
            if (straight) {
                path.clear();
                path.add(Point.fromLngLat(fromLng, fromLat));
                path.add(Point.fromLngLat(toLng, toLat));
                float[] res = new float[1];
                Location.distanceBetween(fromLat, fromLng, toLat, toLng, res);
                meters = res[0];
                seconds = meters / WALK_SPEED_MPS;
            } else {
                // Join the route's ends to the exact dot positions
                path.add(0, Point.fromLngLat(fromLng, fromLat));
                path.add(Point.fromLngLat(toLng, toLat));
            }
            final double m = meters, s = seconds;
            mainHandler.post(() -> showRoute(d, path, m, s, straight));
        });
    }

    private void showRoute(Dispenser d, List<Point> path, double meters, double seconds, boolean straight) {
        if (!isAdded() || map == null || mapStyle == null || !navigating || selected != d) return;
        GeoJsonSource src = mapStyle.getSourceAs(ROUTE_SOURCE);
        if (src != null) src.setGeoJson(Feature.fromGeometry(LineString.fromLngLats(path)));

        String dist = meters < 1000 ? Math.round(meters) + " m"
                : String.format(Locale.US, "%.1f km", meters / 1000.0);
        long mins = Math.max(1, Math.round(seconds / 60.0));
        String info = mins + " min walk (" + dist + ")";
        if (!d.getWhereText().isEmpty()) info += " • " + d.getWhereText();
        if (straight) info += "\nStraight-line guide (walking route unavailable offline)";
        tvCardInfo.setText(info);

        LatLngBounds.Builder b = new LatLngBounds.Builder();
        for (Point p : path) b.include(new LatLng(p.latitude(), p.longitude()));
        CameraPosition fit = map.getCameraForLatLngBounds(b.build(), new int[]{120, 320, 120, 520});
        if (fit != null) {
            double zoom = Math.min(fit.zoom, 18.5);
            map.animateCamera(CameraUpdateFactory.newCameraPosition(new CameraPosition.Builder()
                    .target(fit.target).zoom(zoom).tilt(45.0).bearing(0).build()), 1200);
        }
    }

    private void clearRoute() {
        if (mapStyle == null) return;
        GeoJsonSource src = mapStyle.getSourceAs(ROUTE_SOURCE);
        if (src != null) src.setGeoJson(FeatureCollection.fromFeatures(new Feature[0]));
    }

    /** Hands turn-by-turn walking directions to Google Maps if it's installed. */
    private void openInGoogleMaps(Dispenser d) {
        Uri nav = Uri.parse(String.format(Locale.US, "google.navigation:q=%f,%f&mode=w", d.getLatitude(), d.getLongitude()));
        Intent i = new Intent(Intent.ACTION_VIEW, nav).setPackage("com.google.android.apps.maps");
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            Uri web = Uri.parse(String.format(Locale.US,
                    "https://www.google.com/maps/dir/?api=1&destination=%f,%f&travelmode=walking", d.getLatitude(), d.getLongitude()));
            startActivity(new Intent(Intent.ACTION_VIEW, web));
        }
    }

    private void openReport() {
        if (selected != null) viewModel.setPreselectedReportLocation(selected.getName());
        BottomNavigationView nav = requireActivity().findViewById(R.id.bottomNavView);
        if (nav != null) nav.setSelectedItemId(R.id.reportIssueFragment);
        else NavHostFragment.findNavController(this).navigate(R.id.reportIssueFragment);
    }

    // ---------------------------------------------------------------- map layers

    private void onStyleLoaded(Style style) {
        mapStyle = style;
        add3dBuildingsIfMissing(style);
        hideOffCampus(style);

        // Coloured bands showing which floors of a building have a dispenser
        style.addSource(new GeoJsonSource(FLOOR_SOURCE, FeatureCollection.fromFeatures(new Feature[0])));
        FillExtrusionLayer floorLayer = new FillExtrusionLayer(FLOOR_LAYER, FLOOR_SOURCE);
        floorLayer.setProperties(
                PropertyFactory.fillExtrusionColor(Expression.toColor(Expression.get("color"))),
                PropertyFactory.fillExtrusionBase(Expression.get("base")),
                PropertyFactory.fillExtrusionHeight(Expression.get("top")),
                PropertyFactory.fillExtrusionOpacity(0.9f));
        style.addLayer(floorLayer);

        // Walking route, Google-Maps style: blue line with a white edge
        style.addSource(new GeoJsonSource(ROUTE_SOURCE, FeatureCollection.fromFeatures(new Feature[0])));
        style.addLayer(new LineLayer(ROUTE_CASING, ROUTE_SOURCE).withProperties(
                PropertyFactory.lineColor("#FFFFFF"),
                PropertyFactory.lineWidth(10f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)));
        style.addLayer(new LineLayer(ROUTE_LAYER, ROUTE_SOURCE).withProperties(
                PropertyFactory.lineColor("#1A73E8"),
                PropertyFactory.lineWidth(6f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)));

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

        // "You are here": soft halo, blue dot, label (like Google Maps)
        style.addSource(new GeoJsonSource(USER_SOURCE, FeatureCollection.fromFeatures(new Feature[0])));
        style.addLayer(new CircleLayer(USER_HALO, USER_SOURCE).withProperties(
                PropertyFactory.circleRadius(22f),
                PropertyFactory.circleColor("#1A73E8"),
                PropertyFactory.circleOpacity(0.18f),
                PropertyFactory.circleStrokeColor("#1A73E8"),
                PropertyFactory.circleStrokeWidth(1f),
                PropertyFactory.circleStrokeOpacity(0.35f)));
        style.addLayer(new CircleLayer(USER_LAYER, USER_SOURCE).withProperties(
                PropertyFactory.circleRadius(8f),
                PropertyFactory.circleColor("#1A73E8"),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(3f)));
        style.addLayer(new SymbolLayer(USER_LABEL, USER_SOURCE).withProperties(
                PropertyFactory.textField("You are here"),
                PropertyFactory.textFont(new String[]{"Noto Sans Bold"}),
                PropertyFactory.textSize(13f),
                PropertyFactory.textOffset(new Float[]{0f, -2.2f}),
                PropertyFactory.textColor("#1A73E8"),
                PropertyFactory.textHaloColor("#FFFFFF"),
                PropertyFactory.textHaloWidth(2f),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true)));

        drawDispensers();
        drawUserLocation();
        updateFloorHighlights();
    }

    /**
     * Covers everything outside the UM outline so off-campus roads, shops and labels disappear,
     * hides the base map's own shop/transport icons, and draws the campus edge.
     */
    private void hideOffCampus(Style style) {
        for (org.maplibre.android.style.layers.Layer layer : style.getLayers()) {
            String id = layer.getId();
            if (id.startsWith("poi") || id.startsWith("airport") || id.contains("shield")
                    || id.startsWith("aerialway") || id.contains("transit")) {
                layer.setProperties(PropertyFactory.visibility(Property.NONE));
            }
        }

        List<Point> hole = new ArrayList<>();
        for (double[] p : UM_OUTLINE) hole.add(Point.fromLngLat(p[0], p[1]));
        List<Point> outer = new ArrayList<>();
        outer.add(Point.fromLngLat(101.40, 2.90));
        outer.add(Point.fromLngLat(101.90, 2.90));
        outer.add(Point.fromLngLat(101.90, 3.35));
        outer.add(Point.fromLngLat(101.40, 3.35));
        outer.add(Point.fromLngLat(101.40, 2.90));
        List<List<Point>> rings = new ArrayList<>();
        rings.add(outer);
        rings.add(hole);

        style.addSource(new GeoJsonSource(MASK_SOURCE, Feature.fromGeometry(Polygon.fromLngLats(rings))));
        style.addLayer(new FillLayer(MASK_LAYER, MASK_SOURCE).withProperties(
                PropertyFactory.fillColor("#EEF2F6"),
                PropertyFactory.fillOpacity(1f)));
        style.addLayer(new LineLayer(OUTLINE_LAYER, MASK_SOURCE).withProperties(
                PropertyFactory.lineColor("#005A8D"),
                PropertyFactory.lineWidth(2.5f),
                PropertyFactory.lineDasharray(new Float[]{2f, 1.5f})));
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
                focusDispenser(d);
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
        Location loc = userLocation();
        if (source == null || loc == null) return;
        source.setGeoJson(Feature.fromGeometry(Point.fromLngLat(loc.getLongitude(), loc.getLatitude())));
    }

    /**
     * For each visible dispenser with known floors, finds the 3D building under it and adds a
     * coloured band (slightly wider than the building) at each of those floors.
     */
    private void updateFloorHighlights() {
        if (map == null || mapStyle == null) return;
        GeoJsonSource source = mapStyle.getSourceAs(FLOOR_SOURCE);
        if (source == null) return;

        List<String> layers = new ArrayList<>();
        for (String id : BUILDING_LAYERS) if (mapStyle.getLayer(id) != null) layers.add(id);
        if (layers.isEmpty()) return;
        String[] layerIds = layers.toArray(new String[0]);

        for (Dispenser d : visibleDispensers) {
            if (floorBands.containsKey(d.getId())) continue;
            if (d.isApproximate() || (!d.isAllFloors() && d.getFloorList().isEmpty())) continue;

            PointF screen = map.getProjection().toScreenLocation(new LatLng(d.getLatitude(), d.getLongitude()));
            if (screen.x < 0 || screen.y < 0 || screen.x > mapView.getWidth() || screen.y > mapView.getHeight()) continue;
            List<Feature> hits = map.queryRenderedFeatures(screen, layerIds);
            Polygon footprint = null;
            double buildingHeight = 0;
            for (Feature f : hits) {
                footprint = firstPolygon(f.geometry());
                if (footprint != null) {
                    if (f.hasProperty("render_height")) buildingHeight = f.getNumberProperty("render_height").doubleValue();
                    break;
                }
            }
            if (footprint == null) continue; // building not drawn yet; try again after the next pan

            int levels = Math.max(1, (int) Math.round(buildingHeight / FLOOR_HEIGHT_M));
            List<Integer> floors = d.isAllFloors() ? range(levels) : d.getFloorList();
            // OpenStreetMap heights are sometimes too low (e.g. a 7th-floor dispenser on a "4-storey"
            // block), so squeeze the storeys to fit inside the building's drawn height.
            int maxFloor = 0;
            for (int f : floors) maxFloor = Math.max(maxFloor, f);
            float storey = buildingHeight > 0
                    ? (float) (buildingHeight / Math.max(levels, maxFloor + 1))
                    : FLOOR_HEIGHT_M;
            Polygon band = scale(footprint, 1.06);
            List<Feature> bands = new ArrayList<>();
            for (int floor : floors) {
                Feature f = Feature.fromGeometry(band);
                f.addNumberProperty("base", floor * storey + storey * 0.1f);
                f.addNumberProperty("top", (floor + 1) * storey - storey * 0.1f);
                f.addStringProperty("color", "Working".equalsIgnoreCase(d.getStatus()) ? "#1E88E5" : statusColor(d));
                bands.add(f);
            }
            floorBands.put(d.getId(), bands);
            bandsDirty = true;
        }
        if (!bandsDirty) return;
        bandsDirty = false;

        List<Feature> all = new ArrayList<>();
        for (Dispenser d : visibleDispensers) {
            List<Feature> b = floorBands.get(d.getId());
            if (b != null) all.addAll(b);
        }
        source.setGeoJson(FeatureCollection.fromFeatures(all));
    }

    private static List<Integer> range(int n) {
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < n; i++) l.add(i);
        return l;
    }

    @Nullable
    private static Polygon firstPolygon(@Nullable Geometry g) {
        if (g instanceof Polygon) return (Polygon) g;
        if (g instanceof MultiPolygon) {
            List<Polygon> polys = ((MultiPolygon) g).polygons();
            return polys.isEmpty() ? null : polys.get(0);
        }
        return null;
    }

    /** Enlarges the outer ring around its centre so the band shows outside the building's walls. */
    private static Polygon scale(Polygon p, double factor) {
        List<Point> ring = p.coordinates().get(0);
        double cx = 0, cy = 0;
        for (Point pt : ring) { cx += pt.longitude(); cy += pt.latitude(); }
        cx /= ring.size();
        cy /= ring.size();
        List<Point> out = new ArrayList<>();
        for (Point pt : ring) {
            out.add(Point.fromLngLat(cx + (pt.longitude() - cx) * factor, cy + (pt.latitude() - cy) * factor));
        }
        List<List<Point>> rings = new ArrayList<>();
        rings.add(out);
        return Polygon.fromLngLats(rings);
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
    public void onDestroy() {
        routeExecutor.shutdownNow();
        super.onDestroy();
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
