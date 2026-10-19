package com.uv.lumiqo.pdfreader;

public class PdfModel {
    private String id;
    private String uriString;
    private String displayName;
    private long fileSize;
    private long dateModified;
    private String relativePath;
    private String mimeType;
    private boolean isFavorite;
    private long lastReadTime;
    private int pageCount;

    public PdfModel() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUriString() { return uriString; }
    public void setUriString(String uriString) { this.uriString = uriString; }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }

    public long getFileSize() { return fileSize; }
    public void setFileSize(long fileSize) { this.fileSize = fileSize; }

    public long getDateModified() { return dateModified; }
    public void setDateModified(long dateModified) { this.dateModified = dateModified; }

    public String getRelativePath() { return relativePath; }
    public void setRelativePath(String relativePath) { this.relativePath = relativePath; }

    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }

    public boolean isFavorite() { return isFavorite; }
    public void setFavorite(boolean favorite) { isFavorite = favorite; }

    public long getLastReadTime() { return lastReadTime; }
    public void setLastReadTime(long lastReadTime) { this.lastReadTime = lastReadTime; }

    public int getPageCount() { return pageCount; }
    public void setPageCount(int pageCount) { this.pageCount = pageCount; }
}
