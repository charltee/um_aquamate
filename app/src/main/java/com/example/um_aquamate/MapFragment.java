package com.example.um_aquamate;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.GoogleMapOptions;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.CameraPosition;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;

public class MapFragment extends Fragment implements OnMapReadyCallback {

    private static final String MAP_TAG = "um_campus_map";
    // Chancellery coordinates published by UM: https://tec.um.edu.my/contact-us
    private static final LatLng UM_CAMPUS = new LatLng(3.120694, 101.657833);
    private static final float CAMPUS_ZOOM = 15f;
    private static final String CAMPUS_MAP_URL =
            "https://www.google.com/maps/search/?api=1&query=3.120694,101.657833";

    @Nullable
    private GoogleMap googleMap;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_map, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        view.findViewById(R.id.btnOpenPinDetail).setOnClickListener(v ->
                Navigation.findNavController(v)
                        .navigate(R.id.action_mapFragment_to_dispenserDetailFragment));
        view.findViewById(R.id.btnRecenterCampus).setOnClickListener(v -> {
            if (googleMap != null) {
                googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(UM_CAMPUS, CAMPUS_ZOOM));
            }
        });
        view.findViewById(R.id.btnOpenCampusMap).setOnClickListener(v -> openCampusMap());

        // Do not initialize the SDK with a missing key: keep the other screens usable.
        if (!getResources().getBoolean(R.bool.maps_api_key_configured)) {
            showMapMessage(view, R.string.map_setup_message);
            return;
        }
        if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(requireContext())
                != ConnectionResult.SUCCESS) {
            showMapMessage(view, R.string.map_services_message);
            return;
        }

        SupportMapFragment mapFragment =
                (SupportMapFragment) getChildFragmentManager().findFragmentByTag(MAP_TAG);
        if (mapFragment == null) {
            GoogleMapOptions options = new GoogleMapOptions()
                    .camera(CameraPosition.fromLatLngZoom(UM_CAMPUS, CAMPUS_ZOOM));
            mapFragment = SupportMapFragment.newInstance(options);
            getChildFragmentManager().beginTransaction()
                    .replace(R.id.mapContainer, mapFragment, MAP_TAG)
                    .commitNow();
        }
        mapFragment.getMapAsync(this);
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        View view = getView();
        if (view == null) {
            return;
        }

        googleMap = map;
        map.getUiSettings().setZoomControlsEnabled(true);
        map.getUiSettings().setCompassEnabled(true);
        map.getUiSettings().setMapToolbarEnabled(false);
        // The child fragment restores the camera after rotation or returning from details.
        map.clear();
        map.addMarker(new MarkerOptions()
                .position(UM_CAMPUS)
                .title(getString(R.string.map_campus_title))
                .snippet(getString(R.string.map_campus_description)));
        view.findViewById(R.id.btnRecenterCampus).setVisibility(View.VISIBLE);
    }

    private void showMapMessage(@NonNull View view, int messageResource) {
        view.findViewById(R.id.mapStatusContainer).setVisibility(View.VISIBLE);
        TextView message = view.findViewById(R.id.mapSetupMessage);
        message.setText(messageResource);
    }

    private void openCampusMap() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(CAMPUS_MAP_URL)));
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(requireContext(), R.string.map_no_browser, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onDestroyView() {
        googleMap = null;
        super.onDestroyView();
    }
}
