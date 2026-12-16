package eu.kanade.tachiyomi.source.model;

// JVM-only host factory: extensions-lib factories throw outside Mihon.
public interface SChapter {
    String getUrl();
    void setUrl(String value);
    String getName();
    void setName(String value);
    long getDate_upload();
    void setDate_upload(long value);
    float getChapter_number();
    void setChapter_number(float value);
    String getScanlator();
    void setScanlator(String value);

    Companion Companion = new Companion();

    final class Companion {
        public SChapter create() { return new Model(); }
    }

    final class Model implements SChapter {
        private String url = "";
        @Override public String getUrl() { return url; }
        @Override public void setUrl(String value) { url = value; }
        private String name = "";
        @Override public String getName() { return name; }
        @Override public void setName(String value) { name = value; }
        private long date_upload = 0L;
        @Override public long getDate_upload() { return date_upload; }
        @Override public void setDate_upload(long value) { date_upload = value; }
        private float chapter_number = -1f;
        @Override public float getChapter_number() { return chapter_number; }
        @Override public void setChapter_number(float value) { chapter_number = value; }
        private String scanlator = null;
        @Override public String getScanlator() { return scanlator; }
        @Override public void setScanlator(String value) { scanlator = value; }
    }
}
