package com.camerastream.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.YuvImage;
import android.hardware.Camera;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;
import androidx.core.app.NotificationCompat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.atomic.AtomicBoolean;

public class CameraStreamingService extends Service {
    private static final String TAG = "CameraStreamingService";
    private static final int NOTIFICATION_ID = 1;
    private static final String CHANNEL_ID = "CameraStreamChannel";
    private static final int SERVER_PORT = 8080;
    
    private Camera camera;
    private ServerSocket serverSocket;
    private Socket clientSocket;
    private OutputStream outputStream;
    private AtomicBoolean isStreaming = new AtomicBoolean(false);
    private Thread streamingThread;
    private Thread serverThread;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        startForeground(NOTIFICATION_ID, createNotification());
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startCameraStreaming();
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        stopCameraStreaming();
        super.onDestroy();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Camera Streaming Service",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Трансляция камеры");
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
    }

    private Notification createNotification() {
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Camera Stream")
                .setContentText("Трансляция камеры активна")
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    private void startCameraStreaming() {
        if (isStreaming.get()) return;

        try {
            camera = Camera.open(Camera.CameraInfo.CAMERA_FACING_FRONT);
            Camera.Parameters parameters = camera.getParameters();
            parameters.setPreviewSize(640, 480);
            parameters.setPreviewFormat(ImageFormat.NV21);
            camera.setParameters(parameters);

            camera.setPreviewCallback(new Camera.PreviewCallback() {
                @Override
                public void onPreviewFrame(byte[] data, Camera camera) {
                    if (outputStream != null && isStreaming.get()) {
                        try {
                            Camera.Parameters parameters = camera.getParameters();
                            Camera.Size size = parameters.getPreviewSize();
                            
                            YuvImage yuvImage = new YuvImage(data, ImageFormat.NV21, 
                                    size.width, size.height, null);
                            ByteArrayOutputStream out = new ByteArrayOutputStream();
                            yuvImage.compressToJpeg(new Rect(0, 0, size.width, size.height), 
                                    50, out);
                            
                            byte[] jpegData = out.toByteArray();
                            
                            outputStream.write(jpegData.length >> 24);
                            outputStream.write(jpegData.length >> 16);
                            outputStream.write(jpegData.length >> 8);
                            outputStream.write(jpegData.length);
                            outputStream.write(jpegData);
                            outputStream.flush();
                            
                        } catch (IOException e) {
                            Log.e(TAG, "Error sending frame", e);
                        }
                    }
                }
            });

            camera.startPreview();

            serverThread = new Thread(new ServerRunnable());
            serverThread.start();

        } catch (Exception e) {
            Log.e(TAG, "Error starting camera", e);
        }
    }

    private void stopCameraStreaming() {
        isStreaming.set(false);

        if (camera != null) {
            camera.stopPreview();
            camera.release();
            camera = null;
        }

        try {
            if (outputStream != null) {
                outputStream.close();
                outputStream = null;
            }
            if (clientSocket != null) {
                clientSocket.close();
                clientSocket = null;
            }
            if (serverSocket != null) {
                serverSocket.close();
                serverSocket = null;
            }
        } catch (IOException e) {
            Log.e(TAG, "Error closing sockets", e);
        }

        if (serverThread != null) {
            serverThread.interrupt();
            serverThread = null;
        }
    }

    private class ServerRunnable implements Runnable {
        @Override
        public void run() {
            try {
                serverSocket = new ServerSocket(SERVER_PORT);
                Log.d(TAG, "Server started on port " + SERVER_PORT);

                while (!Thread.currentThread().isInterrupted()) {
                    Socket client = serverSocket.accept();
                    Log.d(TAG, "Client connected: " + client.getInetAddress());
                    
                    if (outputStream != null) {
                        outputStream.close();
                    }
                    if (clientSocket != null) {
                        clientSocket.close();
                    }
                    
                    clientSocket = client;
                    outputStream = clientSocket.getOutputStream();
                    isStreaming.set(true);
                }

            } catch (IOException e) {
                Log.e(TAG, "Server error", e);
            }
        }
    }
}
