package eu.kanade.tachiyomi.source.model;

// JVM-only host factory: extensions-lib factories throw outside Mihon.
public interface SManga {
    int UNKNOWN = 0;
    int ONGOING = 1;
    int COMPLETED = 2;
    String getUrl();
    void setUrl(String value);
    String getTitle();
    void setTitle(String value);
    String getArtist();
    void setArtist(String value);
    String getAuthor();
    void setAuthor(String value);
    String getDescription();
    void setDescription(String value);
    String getGenre();
    void setGenre(String value);
    int getStatus();
    void setStatus(int value);
    String getThumbnail_url();
    void setThumbnail_url(String value);
    boolean getInitialized();
    void setInitialized(boolean value);

    Companion Companion = new Companion();

    final class Companion {
        public SManga create() { return new Model(); }
    }

    final class Model implements SManga {
        private String url = "";
        @Override public String getUrl() { return url; }
        @Override public void setUrl(String value) { url = value; }
        private String title = "";
        @Override public String getTitle() { return title; }
        @Override public void setTitle(String value) { title = value; }
        private String artist = null;
        @Override public String getArtist() { return artist; }
        @Override public void setArtist(String value) { artist = value; }
        private String author = null;
        @Override public String getAuthor() { return author; }
        @Override public void setAuthor(String value) { author = value; }
        private String description = null;
        @Override public String getDescription() { return description; }
        @Override public void setDescription(String value) { description = value; }
        private String genre = null;
        @Override public String getGenre() { return genre; }
        @Override public void setGenre(String value) { genre = value; }
        private int status = 0;
        @Override public int getStatus() { return status; }
        @Override public void setStatus(int value) { status = value; }
        private String thumbnail_url = null;
        @Override public String getThumbnail_url() { return thumbnail_url; }
        @Override public void setThumbnail_url(String value) { thumbnail_url = value; }
        private boolean initialized = false;
        @Override public boolean getInitialized() { return initialized; }
        @Override public void setInitialized(boolean value) { initialized = value; }
    }
}
