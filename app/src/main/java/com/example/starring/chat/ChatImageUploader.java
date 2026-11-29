package com.example.starring.chat;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;

import androidx.annotation.WorkerThread;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.resource.bitmap.DownsampleStrategy;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * 채팅 사진 업로드.
 * PlanetCreateActivity의 Cloudinary unsigned 업로드(같은 cloud / preset, multipart POST)를 그대로 따르고,
 * 보내기 전에 긴 변 1080px 이하 JPEG로 줄인다 (사진 방향(EXIF)은 Glide가 맞춰 줌).
 */
final class ChatImageUploader {

    // PlanetCreateActivity의 CLOUD_NAME / UPLOAD_PRESET과 같은 값
    private static final String CLOUD_NAME = "ldwhbckg";
    private static final String UPLOAD_PRESET = "starring_upload";
    private static final int JPEG_QUALITY = 85;

    private ChatImageUploader() {
    }

    /** 리사이즈 → 업로드 → secure_url. 실패하면 예외 */
    @WorkerThread
    static String upload(Context context, Uri uri) throws Exception {
        byte[] jpeg = resize(context, uri);
        String url = post(jpeg).optString("secure_url", null);
        if (!ChatPolicy.isValidImageUrl(url)) {
            throw new Exception("unexpected upload url: " + url);
        }
        return url;
    }

    @WorkerThread
    private static byte[] resize(Context context, Uri uri) throws Exception {
        int edge = ChatPolicy.IMAGE_MAX_EDGE;
        Bitmap decoded = Glide.with(context.getApplicationContext())
                .asBitmap()
                .load(uri)
                .downsample(DownsampleStrategy.CENTER_INSIDE) // 줄이기만, 키우지 않음
                .override(edge, edge)
                .diskCacheStrategy(DiskCacheStrategy.NONE)
                .skipMemoryCache(true)
                .submit()
                .get();
        Bitmap bitmap = decoded;
        float scale = ChatPolicy.resizeScale(decoded.getWidth(), decoded.getHeight());
        if (scale < 1f) {
            bitmap = Bitmap.createScaledBitmap(decoded,
                    Math.round(decoded.getWidth() * scale), Math.round(decoded.getHeight() * scale), true);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out);
        if (bitmap != decoded) {
            bitmap.recycle();
        }
        return out.toByteArray();
    }

    @WorkerThread
    private static JSONObject post(byte[] jpeg) throws Exception {
        String boundary = "StarRingBoundary" + System.nanoTime();
        HttpURLConnection connection = (HttpURLConnection)
                new URL("https://api.cloudinary.com/v1_1/" + CLOUD_NAME + "/image/upload").openConnection();
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setConnectTimeout(20000);
        connection.setReadTimeout(60000);
        connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
        try {
            try (DataOutputStream out = new DataOutputStream(connection.getOutputStream())) {
                out.write(("--" + boundary + "\r\n"
                        + "Content-Disposition: form-data; name=\"upload_preset\"\r\n\r\n"
                        + UPLOAD_PRESET + "\r\n").getBytes(StandardCharsets.UTF_8));
                out.write(("--" + boundary + "\r\n"
                        + "Content-Disposition: form-data; name=\"file\"; filename=\"chat.jpg\"\r\n"
                        + "Content-Type: image/jpeg\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                out.write(jpeg);
                out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
            }
            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            if (stream == null) {
                throw new Exception("Cloudinary HTTP " + status);
            }
            ByteArrayOutputStream response = new ByteArrayOutputStream();
            try (InputStream in = stream) {
                byte[] buffer = new byte[4096];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    response.write(buffer, 0, n);
                }
            }
            String body = response.toString("UTF-8");
            if (status < 200 || status >= 300) {
                throw new Exception("Cloudinary HTTP " + status + ": " + body);
            }
            return new JSONObject(body);
        } finally {
            connection.disconnect();
        }
    }
}
