package com.sharerent.util;

import android.content.Context;
import android.net.Uri;
import android.webkit.MimeTypeMap;

import androidx.annotation.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Locale;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

public final class MultipartUploadUtil {

    private MultipartUploadUtil() {
    }

    @Nullable
    public static MultipartBody.Part buildFilePart(
            Context context,
            String partName,
            Uri uri,
            String fallbackFileName,
            String fallbackMimeType) {
        if (context == null || uri == null) {
            return null;
        }

        try (InputStream inputStream = context.getContentResolver().openInputStream(uri)) {
            if (inputStream == null) {
                return null;
            }

            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8 * 1024];
            int read;
            while ((read = inputStream.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }

            String fileName = guessFileName(uri, fallbackFileName, fallbackMimeType);
            String contentType = resolveContentType(context, uri, fileName, fallbackMimeType);

            RequestBody requestBody = RequestBody.create(
                    buffer.toByteArray(),
                    MediaType.parse(contentType));
            return MultipartBody.Part.createFormData(partName, fileName, requestBody);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String resolveContentType(
            Context context,
            Uri uri,
            String fileName,
            String fallbackMimeType) {
        String contentType = context.getContentResolver().getType(uri);
        if (contentType != null && !contentType.trim().isEmpty() && !"*/*".equals(contentType.trim())) {
            return contentType.trim().toLowerCase(Locale.US);
        }

        String extension = MimeTypeMap.getFileExtensionFromUrl(fileName);
        if (extension != null && !extension.isEmpty()) {
            String fromExtension = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.toLowerCase(Locale.US));
            if (fromExtension != null && !fromExtension.isEmpty()) {
                return fromExtension;
            }
        }

        return fallbackMimeType;
    }

    private static String guessFileName(Uri uri, String fallbackFileName, String fallbackMimeType) {
        String path = uri.getLastPathSegment();
        if (path != null) {
            int slash = path.lastIndexOf('/');
            String candidate = slash >= 0 ? path.substring(slash + 1) : path;
            if (!candidate.trim().isEmpty() && candidate.contains(".")) {
                return candidate;
            }
        }

        String extension = extensionFromMimeType(fallbackMimeType);
        if (fallbackFileName.contains(".")) {
            return fallbackFileName;
        }
        if (extension.isEmpty()) {
            return fallbackFileName;
        }
        return fallbackFileName + "." + extension;
    }

    private static String extensionFromMimeType(String mimeType) {
        if (mimeType == null || mimeType.trim().isEmpty()) {
            return "";
        }

        String extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType.toLowerCase(Locale.US));
        return extension != null ? extension : "";
    }
}
