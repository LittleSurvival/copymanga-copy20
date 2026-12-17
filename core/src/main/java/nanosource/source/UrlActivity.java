package nanosource.source;

import android.app.Activity;
import android.app.SearchManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;

/**
 * Forwards a public HTTPS manga link to the reader without its query or fragment.
 * This runs in the extension process, where the reader's Kotlin and OkHttp are unavailable.
 */
public final class UrlActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            if (!Intent.ACTION_VIEW.equals(getIntent().getAction())) return;
            Uri url = getIntent().getData();
            if (url == null || !"https".equals(url.getScheme()) || url.getHost() == null) return;

            String host = url.getHost();
            String authority = url.getEncodedAuthority();
            if (!host.equals(authority) && !(host + ":443").equals(authority)) return;
            Uri link = url.buildUpon().authority(host).clearQuery().fragment(null).build();

            // Explicit intents can bypass the manifest, so check the declared site and path again.
            Intent view = new Intent(Intent.ACTION_VIEW, link).setPackage(getPackageName());
            PackageManager manager = getPackageManager();
            if (!getComponentName().equals(view.resolveActivity(manager))) return;
            ActivityInfo info = manager.getActivityInfo(getComponentName(), PackageManager.GET_META_DATA);
            if (info.metaData == null) return;
            String pattern = info.metaData.getString("nanosource.mangaPath");
            String path = link.getEncodedPath();
            if (pattern == null || path == null || !path.matches(pattern)) return;

            startActivity(new Intent("eu.kanade.tachiyomi.SEARCH")
                    .putExtra(SearchManager.QUERY, link.toString())
                    .putExtra("filter", getPackageName()));
        } catch (ActivityNotFoundException | PackageManager.NameNotFoundException ignored) {
            // The reader or extension may have been removed.
        } finally {
            finish();
        }
    }
}
