package com.darkseries.browser;

import android.net.Uri;
import android.webkit.WebResourceResponse;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public final class AdBlocker {
    private static final Set<String> BLOCKED_HOSTS = new HashSet<String>(Arrays.asList(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "adnxs.com",
        "criteo.com",
        "taboola.com",
        "outbrain.com",
        "zedo.com",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "casalemedia.com",
        "scorecardresearch.com",
        "quantserve.com",
        "adroll.com",
        "moatads.com",
        "serving-sys.com",
        "yieldmo.com",
        "smaato.net",
        "appnexus.com",
        "smartadserver.com",
        "lijit.com",
        "advertising.com",
        "revcontent.com",
        "mgid.com",
        "adcolony.com",
        "unityads.unity3d.com"
    ));

    // Heavy invert/dark filter removed for smooth scrolling on older Galaxy Tab A
    private static final String HIDE_ADS_CSS =
        "(function(){" +
        "var id='__lite_ad_hide__';" +
        "if(document.getElementById(id))return;" +
        "var s=document.createElement('style');s.id=id;" +
        "s.textContent='.ad,.ads,.adsbygoogle,.ad-banner,.ad_box,.sponsored,iframe[src*=ads],iframe[src*=doubleclick],[id^=google_ads]{display:none!important;}';" +
        "(document.head||document.documentElement).appendChild(s);" +
        "})();";

    private AdBlocker() {}

    public static boolean isAdUrl(String url) {
        if (url == null || url.length() == 0) return false;
        try {
            Uri uri = Uri.parse(url);
            String host = uri.getHost();
            if (host == null) return false;
            host = host.toLowerCase();
            if (BLOCKED_HOSTS.contains(host)) return true;
            for (String blocked : BLOCKED_HOSTS) {
                if (host.endsWith("." + blocked)) return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    public static WebResourceResponse emptyResponse() {
        InputStream empty = new ByteArrayInputStream(new byte[0]);
        return new WebResourceResponse("text/plain", "utf-8", empty);
    }

    public static String getInjectScript() {
        return HIDE_ADS_CSS;
    }
}
