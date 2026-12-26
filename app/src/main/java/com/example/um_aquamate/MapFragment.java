package com.example.um_aquamate;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import java.nio.charset.StandardCharsets;

public class MapFragment extends Fragment {

    // The official OSM embed provides interactive tiles, a marker, and licence attribution.
    // UM Chancellery coordinates: https://tec.um.edu.my/contact-us
    private static final String CAMPUS_MAP_URL = "https://www.openstreetmap.org/export/embed.html"
            + "?bbox=101.645%2C3.106%2C101.666%2C3.134&layer=mapnik"
            + "&marker=3.120694%2C101.657833";
    private static final String EXTERNAL_MAP_URL = "https://www.openstreetmap.org/"
            + "?mlat=3.120694&mlon=101.657833#map=15/3.120694/101.657833";

    @Nullable
    private WebView campusMap;
    private boolean mapLoadFailed;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_map, container, false);
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        view.findViewById(R.id.btnOpenPinDetail).setOnClickListener(v ->
                Navigation.findNavController(v)
                        .navigate(R.id.action_mapFragment_to_dispenserDetailFragment));
        view.findViewById(R.id.btnRecenterCampus).setOnClickListener(v -> loadCampusMap());
        view.findViewById(R.id.btnRetryMap).setOnClickListener(v -> loadCampusMap());
        view.findViewById(R.id.btnOpenCampusMap).setOnClickListener(v ->
                openExternalLink(Uri.parse(EXTERNAL_MAP_URL)));

        campusMap = view.findViewById(R.id.campusMapWebView);
        WebSettings settings = campusMap.getSettings();
        // JavaScript is needed by OSM's interactive map. No native JavaScript bridge is exposed.
        settings.setJavaScriptEnabled(true);
        settings.setUseWideViewPort(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setGeolocationEnabled(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setUserAgentString(settings.getUserAgentString()
                + " UMAquaMate/1.0 (+https://github.com/charltee/um_aquamate)");
        campusMap.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView webView, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (isCampusEmbed(uri)) {
                    return false;
                }
                // Map attribution and larger-map links open in the user's browser.
                if (request.hasGesture()) {
                    openExternalLink(uri);
                }
                return true;
            }

            @Override
            public void onPageStarted(WebView webView, String url, Bitmap favicon) {
                if (webView != campusMap || getView() == null) {
                    return;
                }
                mapLoadFailed = false;
                getView().findViewById(R.id.mapLoadingSpinner).setVisibility(View.VISIBLE);
                getView().findViewById(R.id.mapStatusContainer).setVisibility(View.GONE);
                webView.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView webView, String url) {
                if (webView == campusMap && getView() != null) {
                    getView().findViewById(R.id.mapLoadingSpinner).setVisibility(View.GONE);
                    if (!mapLoadFailed) {
                        webView.setVisibility(View.VISIBLE);
                    }
                }
            }

            @Override
            public void onReceivedError(WebView webView, WebResourceRequest request,
                                        WebResourceError error) {
                if (request.isForMainFrame() || isCampusEmbed(request.getUrl())) {
                    showMapError(webView);
                }
            }

            @Override
            public void onReceivedHttpError(WebView webView, WebResourceRequest request,
                                            WebResourceResponse response) {
                if (request.isForMainFrame() || isCampusEmbed(request.getUrl())) {
                    showMapError(webView);
                }
            }
        });
        loadCampusMap();
    }

    private void loadCampusMap() {
        View view = getView();
        if (campusMap != null && view != null) {
            mapLoadFailed = false;
            campusMap.setVisibility(View.VISIBLE);
            view.findViewById(R.id.mapStatusContainer).setVisibility(View.GONE);
            view.findViewById(R.id.mapLoadingSpinner).setVisibility(View.VISIBLE);
            // A responsive iframe gives the official embed the actual phone viewport.
            // Recreating it also restores the original campus bounds after panning/zooming.
            String html = "<!doctype html><html><head>"
                    + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                    + "<style>html,body{height:100%;margin:0}"
                    + "iframe{width:100%;height:100%;border:0;display:block}</style>"
                    + "</head><body><iframe title=\"Universiti Malaya campus map\" src=\""
                    + CAMPUS_MAP_URL.replace("&", "&amp;") + "\"></iframe></body></html>";
            campusMap.loadData(Base64.encodeToString(html.getBytes(StandardCharsets.UTF_8),
                    Base64.NO_WRAP), "text/html", "base64");
        }
    }

    private static boolean isCampusEmbed(@NonNull Uri uri) {
        boolean isOsmHost = "www.openstreetmap.org".equals(uri.getHost())
                || "openstreetmap.org".equals(uri.getHost());
        return "https".equals(uri.getScheme()) && isOsmHost
                && "/export/embed.html".equals(uri.getPath());
    }

    private void showMapError(@NonNull WebView webView) {
        View view = getView();
        if (webView != campusMap || view == null) {
            return;
        }
        mapLoadFailed = true;
        webView.setVisibility(View.INVISIBLE);
        view.findViewById(R.id.mapLoadingSpinner).setVisibility(View.GONE);
        view.findViewById(R.id.mapStatusContainer).setVisibility(View.VISIBLE);
    }

    private void openExternalLink(@NonNull Uri uri) {
        if (!"https".equals(uri.getScheme())) {
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(requireContext(), R.string.map_no_browser, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (campusMap != null) {
            campusMap.onResume();
        }
    }

    @Override
    public void onPause() {
        if (campusMap != null) {
            campusMap.onPause();
        }
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        if (campusMap != null) {
            campusMap.stopLoading();
            campusMap.setWebViewClient(new WebViewClient());
            ViewGroup parent = (ViewGroup) campusMap.getParent();
            if (parent != null) {
                parent.removeView(campusMap);
            }
            campusMap.destroy();
            campusMap = null;
        }
        super.onDestroyView();
    }
}
