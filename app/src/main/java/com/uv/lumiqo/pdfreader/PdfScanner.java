package com.uv.lumiqo.pdfreader;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class PdfScanner {

    public static List<PdfModel> scanPdfs(Context context) {
        List<PdfModel> pdfList = new ArrayList<>();
        ContentResolver contentResolver = context.getContentResolver();
        
        Uri collection;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL);
        } else {
            collection = MediaStore.Files.getContentUri("external");
        }

        String[] projection = {
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE,
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? MediaStore.Files.FileColumns.RELATIVE_PATH : MediaStore.Files.FileColumns.DATA
        };

        String selection = MediaStore.Files.FileColumns.MIME_TYPE + " = ?";
        String[] selectionArgs = new String[]{"application/pdf"};
        String sortOrder = MediaStore.Files.FileColumns.DATE_MODIFIED + " DESC";

        try (Cursor cursor = contentResolver.query(collection, projection, selection, selectionArgs, sortOrder)) {
            if (cursor != null) {
                int idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID);
                int nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME);
                int sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE);
                int dateCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED);
                int mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE);
                int pathCol;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    pathCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.RELATIVE_PATH);
                } else {
                    pathCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA);
                }

                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idCol);
                    String name = cursor.getString(nameCol);
                    long size = cursor.getLong(sizeCol);
                    long dateModified = cursor.getLong(dateCol);
                    String mimeType = cursor.getString(mimeCol);
                    String path = cursor.getString(pathCol);

                    Uri fileUri = ContentUris.withAppendedId(collection, id);

                    PdfModel pdf = new PdfModel();
                    pdf.setId(String.valueOf(id));
                    pdf.setUriString(fileUri.toString());
                    pdf.setDisplayName(name != null ? name : "Unnamed.pdf");
                    pdf.setFileSize(size);
                    pdf.setDateModified(dateModified);
                    pdf.setRelativePath(path != null ? path : "");
                    pdf.setMimeType(mimeType != null ? mimeType : "application/pdf");
                    
                    pdf.setPageCount(0); // Set to default 0, will load from cache or dynamically

                    pdfList.add(pdf);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        // Sort by Date Modified Descending (in case query sort order was ignored)
        Collections.sort(pdfList, new Comparator<PdfModel>() {
            @Override
            public int compare(PdfModel o1, PdfModel o2) {
                return Long.compare(o2.getDateModified(), o1.getDateModified());
            }
        });

        return pdfList;
    }
}
