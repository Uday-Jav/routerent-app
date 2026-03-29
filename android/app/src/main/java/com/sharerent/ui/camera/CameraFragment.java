package com.sharerent.ui.camera;

import android.Manifest;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.video.FileOutputOptions;
import androidx.camera.video.Recorder;
import androidx.camera.video.Recording;
import androidx.camera.video.VideoCapture;
import androidx.camera.video.VideoRecordEvent;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.button.MaterialButton;
import com.google.common.util.concurrent.ListenableFuture;
import com.sharerent.R;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CameraFragment extends Fragment {

    public static final String KEY_MODE = "camera_mode"; // "photo" or "video"
    public static final String KEY_RESULT_URI = "camera_result_uri";

    private PreviewView viewFinder;
    private ImageButton btnSwitchCamera;
    private MaterialButton btnCapture;

    private ProcessCameraProvider cameraProvider;
    private ImageCapture imageCapture;
    private VideoCapture<Recorder> videoCapture;
    private Recording recording;
    private ExecutorService cameraExecutor;

    private int lensFacing = CameraSelector.LENS_FACING_BACK;
    private String mode = "photo";

    private final ActivityResultLauncher<String[]> requestPermissionsLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), permissions -> {
                boolean allGranted = true;
                for (Boolean granted : permissions.values()) {
                    if (!granted) {
                        allGranted = false;
                        break;
                    }
                }
                if (allGranted) {
                    startCamera();
                } else {
                    Toast.makeText(requireContext(), "Camera permissions required.", Toast.LENGTH_LONG).show();
                    NavHostFragment.findNavController(this).popBackStack();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_camera, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewFinder = view.findViewById(R.id.viewFinder);
        btnSwitchCamera = view.findViewById(R.id.btnSwitchCamera);
        btnCapture = view.findViewById(R.id.btnCapture);

        if (getArguments() != null) {
            String m = getArguments().getString(KEY_MODE);
            if (m != null) mode = m;
        }

        cameraExecutor = Executors.newSingleThreadExecutor();

        if (allPermissionsGranted()) {
            startCamera();
        } else {
            requestPermissionsWithRationale();
        }

        btnCapture.setOnClickListener(v -> {
            if ("photo".equals(mode)) {
                takePhoto();
            } else {
                captureVideo();
            }
        });

        btnSwitchCamera.setOnClickListener(v -> {
            lensFacing = (lensFacing == CameraSelector.LENS_FACING_FRONT)
                    ? CameraSelector.LENS_FACING_BACK : CameraSelector.LENS_FACING_FRONT;
            bindCameraUseCases();
        });
    }

    private boolean allPermissionsGranted() {
        return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestPermissionsWithRationale() {
        if (shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) ||
            shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            new AlertDialog.Builder(requireContext())
                    .setTitle("Permissions required")
                    .setMessage("Camera and Microphone access are needed to capture photos and selfie videos for verification and items.")
                    .setPositiveButton("OK", (dialog, which) -> {
                        requestPermissionsLauncher.launch(new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO});
                    })
                    .setNegativeButton("Cancel", (dialog, which) -> {
                        Toast.makeText(requireContext(), "Camera permissions denied.", Toast.LENGTH_LONG).show();
                        NavHostFragment.findNavController(CameraFragment.this).popBackStack();
                    })
                    .show();
        } else {
            requestPermissionsLauncher.launch(new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO});
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(requireContext());
        cameraProviderFuture.addListener(() -> {
            try {
                cameraProvider = cameraProviderFuture.get();
                bindCameraUseCases();
            } catch (Exception e) {
                Toast.makeText(requireContext(), "Error starting camera", Toast.LENGTH_SHORT).show();
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    private void bindCameraUseCases() {
        if (cameraProvider == null) return;
        cameraProvider.unbindAll();

        CameraSelector cameraSelector = new CameraSelector.Builder().requireLensFacing(lensFacing).build();

        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(viewFinder.getSurfaceProvider());

        try {
            if ("photo".equals(mode)) {
                imageCapture = new ImageCapture.Builder().build();
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageCapture);
            } else {
                Recorder recorder = new Recorder.Builder().build();
                videoCapture = VideoCapture.withOutput(recorder);
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, videoCapture);
            }
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Camera binding failed", Toast.LENGTH_SHORT).show();
        }
    }

    private void takePhoto() {
        if (imageCapture == null) return;

        File photoFile = new File(requireContext().getCacheDir(),
                new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(System.currentTimeMillis()) + ".jpg");

        ImageCapture.OutputFileOptions outputOptions = new ImageCapture.OutputFileOptions.Builder(photoFile).build();

        btnCapture.setEnabled(false);
        imageCapture.takePicture(outputOptions, ContextCompat.getMainExecutor(requireContext()),
                new ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onImageSaved(@NonNull ImageCapture.OutputFileResults outputFileResults) {
                        Uri savedUri = Uri.fromFile(photoFile);
                        returnResultAndClose(savedUri);
                    }

                    @Override
                    public void onError(@NonNull ImageCaptureException exception) {
                        btnCapture.setEnabled(true);
                        Toast.makeText(requireContext(), "Photo capture failed", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void captureVideo() {
        if (videoCapture == null) return;

        if (recording != null) {
            recording.stop();
            recording = null;
            btnCapture.setBackgroundTintList(ContextCompat.getColorStateList(requireContext(), android.R.color.white));
            return;
        }

        File videoFile = new File(requireContext().getCacheDir(),
                new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(System.currentTimeMillis()) + ".mp4");

        FileOutputOptions outputOptions = new FileOutputOptions.Builder(videoFile).build();

        btnCapture.setBackgroundTintList(ContextCompat.getColorStateList(requireContext(), android.R.color.holo_red_dark));

        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            recording = videoCapture.getOutput()
                    .prepareRecording(requireContext(), outputOptions)
                    .withAudioEnabled()
                    .start(ContextCompat.getMainExecutor(requireContext()), videoRecordEvent -> {
                        if (videoRecordEvent instanceof VideoRecordEvent.Start) {
                            Toast.makeText(requireContext(), "Recording started. 3 seconds left...", Toast.LENGTH_SHORT).show();
                            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                                if (recording != null) {
                                    recording.stop();
                                    recording = null;
                                    btnCapture.setBackgroundTintList(ContextCompat.getColorStateList(requireContext(), android.R.color.white));
                                }
                            }, 3000);
                        } else if (videoRecordEvent instanceof VideoRecordEvent.Finalize) {
                            VideoRecordEvent.Finalize finalizeEvent = (VideoRecordEvent.Finalize) videoRecordEvent;
                            if (!finalizeEvent.hasError()) {
                                Uri savedUri = Uri.fromFile(videoFile);
                                returnResultAndClose(savedUri);
                            } else {
                                if (recording != null) {
                                    recording.close();
                                    recording = null;
                                }
                                btnCapture.setBackgroundTintList(ContextCompat.getColorStateList(requireContext(), android.R.color.white));
                                Toast.makeText(requireContext(), "Video capture failed", Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
        }
    }

    private void returnResultAndClose(Uri uri) {
        NavHostFragment.findNavController(this).getPreviousBackStackEntry().getSavedStateHandle().set(KEY_RESULT_URI, uri.toString());
        NavHostFragment.findNavController(this).popBackStack();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
        }
    }
}
