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
        // Global ad networks & trackers
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "googletagmanager.com",
        "google-analytics.com",
        "adnxs.com",
        "criteo.com",
        "criteo.net",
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
        "unityads.unity3d.com",
        "exoclick.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "adsterra.com",
        "juicyads.com",
        "trafficjunky.net",
        "clickadu.com",
        "hilltopads.net",
        // Korean ad networks
        "adfit.kakao.com",
        "t1.daumcdn.net",
        "ad.daum.net",
        "ad.naver.com",
        "siape.veta.naver.com",
        "mobon.net",
        "mediacategory.com",
        "realclick.co.kr",
        "widerplanet.com",
        "cauly.co.kr",
        "igaworks.com",
        "adpick.co.kr",
        "tenping.kr",
        "ilikeclick.com",
        "keywordsconnect.com",
        "clickmon.co.kr",
        "adinc.co.kr",
        "dable.io",
        "admaru.com",
        "nasmedia.co.kr"
    ));

    private static final String[] BLOCKED_KEYWORDS = new String[] {
        "/ads/", "/ad/", "adservice", "banner", "popunder", "popup", "doubleclick", "adsbygoogle"
    };

    private static final String HIDE_ADS_CSS =
        "(function(){" +
        "var id='__lite_ad_hide__';" +
        "if(document.getElementById(id))return;" +
        "var s=document.createElement('style');s.id=id;" +
        "s.textContent='" +
        ".ad,.ads,.adsbygoogle,.ad-banner,.ad_box,.ad-wrap,.ad-area,.ad_banner,.banner_ad,.sponsor,.sponsored," +
        ".popup-ad,.floating-ad,.fixed-ad,#ad,#ads,#ad-banner,[id^=google_ads],[id*=kakao_ad],[id*=mobon],[id*=realclick]," +
        "[class*=ad-box],[class*=ad_box],[class*=adsbygoogle],[class*=dable],ins.adsbygoogle," +
        "iframe[src*=ads],iframe[src*=doubleclick],iframe[src*=adfit],iframe[src*=mobon],iframe[src*=pop]{display:none!important;}" +
        "';" +
        "(document.head||document.documentElement).appendChild(s);" +
        "})();";

    private AdBlocker() {}

    public static boolean isAdUrl(String url) {
        if (url == null || url.length() == 0) return false;
        String lower = url.toLowerCase();
        try {
            Uri uri = Uri.parse(lower);
            String host = uri.getHost();
            if (host != null) {
                if (BLOCKED_HOSTS.contains(host)) return true;
                for (String blocked : BLOCKED_HOSTS) {
                    if (host.endsWith("." + blocked)) return true;
                }
            }
            for (String kw : BLOCKED_KEYWORDS) {
                if (lower.contains(kw)) return true;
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
