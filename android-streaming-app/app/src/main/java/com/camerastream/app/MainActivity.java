package com.camerastream.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

public class MainActivity extends AppCompatActivity {
    private static final int PERMISSION_REQUEST_CODE = 100;
    private TextView statusText;
    private Button startButton;
    private Button stopButton;
    private boolean isStreaming = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        statusText = findViewById(R.id.statusText);
        startButton = findViewById(R.id.startButton);
        stopButton = findViewById(R.id.stopButton);

        startButton.setOnClickListener(v -> checkPermissionsAndStart());
        stopButton.setOnClickListener(v -> stopStreaming());

        updateUI();
    }

    private void checkPermissionsAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) 
                != PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.INTERNET) 
                != PackageManager.PERMISSION_GRANTED) {
            
            ActivityCompat.requestPermissions(this,
                    new String[]{
                            Manifest.permission.CAMERA,
                            Manifest.permission.INTERNET,
                            Manifest.permission.ACCESS_NETWORK_STATE
                    },
                    PERMISSION_REQUEST_CODE);
        } else {
            startStreaming();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, 
                                         @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        
        if (requestCode == PERMISSION_REQUEST_CODE) {
            boolean allGranted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }
            
            if (allGranted) {
                startStreaming();
            } else {
                Toast.makeText(this, "Необходимы права доступа для работы приложения", 
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void startStreaming() {
        if (!isStreaming) {
            Intent serviceIntent = new Intent(this, CameraStreamingService.class);
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent);
            } else {
                startService(serviceIntent);
            }
            
            isStreaming = true;
            updateUI();
            Toast.makeText(this, "Трансляция началась", Toast.LENGTH_SHORT).show();
        }
    }

    private void stopStreaming() {
        if (isStreaming) {
            Intent serviceIntent = new Intent(this, CameraStreamingService.class);
            stopService(serviceIntent);
            
            isStreaming = false;
            updateUI();
            Toast.makeText(this, "Трансляция остановлена", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateUI() {
        if (isStreaming) {
            statusText.setText("Статус: Трансляция активна");
            startButton.setEnabled(false);
            stopButton.setEnabled(true);
        } else {
            statusText.setText("Статус: Трансляция остановлена");
            startButton.setEnabled(true);
            stopButton.setEnabled(false);
        }
    }
}
