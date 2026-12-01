package pro.sketchware.activities.about.models;

import java.util.ArrayList;

public class ReleaseChangelog {
    public ArrayList<Release> releases = new ArrayList<>();

    public static class Release {
        public String version;
        public int versionCode;
        public long releaseDate;
        public boolean isBeta;
        public ArrayList<String> highlights = new ArrayList<>();
    }
}
