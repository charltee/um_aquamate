package com.example.um_aquamate;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.label.ImageLabeler;
import com.google.mlkit.vision.label.ImageLabeling;
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ReportIssueFragment extends Fragment {

    private AquaMateViewModel viewModel;
    private ImageView ivPreview;
    private RadioGroup rgIssueType;
    private TextView tvAiResult;
    private ImageLabeler labeler;

    private Bitmap capturedPhoto;   // last photo taken, saved to storage on submit
    private String aiLabels;        // what ML Kit saw, saved with the report

    private final ActivityResultLauncher<Void> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicturePreview(), bitmap -> {
                if (bitmap != null) onPhotoCaptured(bitmap);
            });

    private final ActivityResultLauncher<String> requestCameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    takePictureLauncher.launch(null);
                } else {
                    Toast.makeText(requireContext(),
                            "Camera permission is required to capture dispenser photos.",
                            Toast.LENGTH_SHORT).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_report_issue, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(AquaMateViewModel.class);
        // On-device model: works offline, and photos never leave the phone.
        labeler = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS);

        ivPreview = view.findViewById(R.id.ivReportPreview);
        tvAiResult = view.findViewById(R.id.tvAiResult);
        Button btnCapture = view.findViewById(R.id.btnCapturePhoto);
        Spinner spinnerLocation = view.findViewById(R.id.spinnerUmLocation);
        rgIssueType = view.findViewById(R.id.rgIssueType);
        EditText etNotes = view.findViewById(R.id.etReportNotes);
        Button btnSubmit = view.findViewById(R.id.btnSubmitReport);

        // Location dropdown lists every dispenser in the database, A to Z
        ArrayAdapter<String> locationAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, new ArrayList<>());
        locationAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerLocation.setAdapter(locationAdapter);
        viewModel.getDispenserList().observe(getViewLifecycleOwner(), list -> {
            if (list == null) return;
            Object current = spinnerLocation.getSelectedItem();
            List<String> names = new ArrayList<>();
            for (Dispenser d : list) names.add(d.getName());
            Collections.sort(names);
            locationAdapter.clear();
            locationAdapter.addAll(names);
            if (current != null) selectLocation(spinnerLocation, current.toString());
            String target = viewModel.getPreselectedReportLocation().getValue();
            if (target != null) selectLocation(spinnerLocation, target);
        });

        // Pre-select the location when coming from a dispenser's detail screen
        viewModel.getPreselectedReportLocation().observe(getViewLifecycleOwner(), target -> {
            if (target != null) selectLocation(spinnerLocation, target);
        });

        btnCapture.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                takePictureLauncher.launch(null);
            } else {
                requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA);
            }
        });

        btnSubmit.setOnClickListener(v -> {
            int selectedRadioId = rgIssueType.getCheckedRadioButtonId();
            if (selectedRadioId == -1) {
                Toast.makeText(requireContext(),
                        "Please select an issue category before submitting.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (spinnerLocation.getSelectedItem() == null) {
                Toast.makeText(requireContext(), "Locations are still loading, try again.", Toast.LENGTH_SHORT).show();
                return;
            }
            String location = spinnerLocation.getSelectedItem().toString();
            String category = ((RadioButton) view.findViewById(selectedRadioId)).getText().toString();
            String notes = etNotes.getText().toString().trim();
            String photoPath = capturedPhoto != null ? savePhoto(capturedPhoto) : null;

            viewModel.submitIssueReport(location, category, notes, photoPath, aiLabels);
            viewModel.setPreselectedReportLocation(null);

            Toast.makeText(requireContext(), "Report saved for " + location + ".",
                    Toast.LENGTH_LONG).show();

            NavOptions navOptions = new NavOptions.Builder().setPopUpTo(R.id.mapFragment, true).build();
            NavHostFragment.findNavController(this).navigate(R.id.mapFragment, null, navOptions);
        });
    }

    private void onPhotoCaptured(Bitmap bitmap) {
        capturedPhoto = bitmap;
        ivPreview.clearColorFilter();
        ivPreview.setPadding(0, 0, 0, 0);
        ivPreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        ivPreview.setImageBitmap(bitmap);

        tvAiResult.setText("Analysing photo…");
        labeler.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener(labels -> {
                    if (!isAdded()) return;
                    if (labels.isEmpty()) {
                        aiLabels = "";
                        tvAiResult.setText("AI couldn't recognise anything. Please choose the issue type.");
                        return;
                    }
                    aiLabels = IssueClassifier.describe(labels, 5);
                    int suggestion = IssueClassifier.classify(labels);
                    String prefix = "AI sees: " + aiLabels + "\n";
                    if (suggestion == IssueClassifier.LEAK) {
                        rgIssueType.check(R.id.rbLeak);
                        tvAiResult.setText(prefix + "Suggested: Water Leak. Change it if that's wrong.");
                    } else if (suggestion == IssueClassifier.DIRTY) {
                        rgIssueType.check(R.id.rbDirty);
                        tvAiResult.setText(prefix + "Suggested: Dirty / Unhygienic. Change it if that's wrong.");
                    } else {
                        tvAiResult.setText(prefix + "No clear issue found. Please choose the issue type.");
                    }
                })
                .addOnFailureListener(e -> {
                    if (!isAdded()) return;
                    aiLabels = null;
                    tvAiResult.setText("AI analysis failed: " + e.getMessage());
                });
    }

    private static void selectLocation(Spinner spinner, String name) {
        for (int i = 0; i < spinner.getCount(); i++) {
            if (name.equalsIgnoreCase(String.valueOf(spinner.getItemAtPosition(i)))) {
                spinner.setSelection(i);
                return;
            }
        }
    }

    /** Saves the photo as a JPEG in the app's private storage and returns its path. */
    @Nullable
    private String savePhoto(Bitmap bitmap) {
        File dir = new File(requireContext().getFilesDir(), "report_photos");
        if (!dir.exists() && !dir.mkdirs()) return null;
        File file = new File(dir, "report_" + System.currentTimeMillis() + ".jpg");
        try (FileOutputStream out = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out);
            return file.getAbsolutePath();
        } catch (IOException e) {
            return null;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (labeler != null) labeler.close();
    }
}
