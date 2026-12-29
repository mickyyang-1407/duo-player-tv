package app.utuvo.duoplayer.core

/**
 * Curated German news & public TV HLS streams verified reachable from Taiwan (HTTP 200 #EXTM3U).
 * Also provides official iptv-org M3U subscription URLs for 280+ German and 1000+ global news channels.
 */
object BuiltInIptvCatalog {
    val germanNewsChannels: List<IptvChannel> = listOf(
        // 德國新聞（Tagesschau24 已於 ARD 停播，改以 DW Deutsch 與 n-tv 為主）
        IptvChannel(
            id = "de_dw_deutsch",
            name = "DW Deutsch (德國之聲德語)",
            group = "德國新聞",
            url = "https://dwamdstream102.akamaized.net/hls/live/2015525/dwstream102/index.m3u8",
        ),
        IptvChannel(
            id = "de_dw_plus",
            name = "DW Deutsch+ (德國之聲+)",
            group = "德國新聞",
            url = "https://dwamdstream103.akamaized.net/hls/live/2015526/dwstream103/index.m3u8",
        ),
        IptvChannel(
            id = "de_ntv",
            name = "n-tv (德國商業新聞台)",
            group = "德國新聞",
            url = "https://dash4.antik.sk/live/test_ntv_tizen/playlist.m3u8",
        ),
        IptvChannel(
            id = "de_zdfinfo",
            name = "ZDFinfo (新聞紀實 720p)",
            group = "德國新聞",
            url = "https://r.eu.cdn-redge.media/livehls/oeu/mt/live/zdfinfo/live.livx/playlist.m3u8",
        ),
        // 國際新聞
        IptvChannel(
            id = "de_dw_en",
            name = "DW English (德國之聲英語)",
            group = "國際新聞",
            url = "https://dwamdstream104.akamaized.net/hls/live/2015530/dwstream104/index.m3u8",
        ),
        // 德國公視
        IptvChannel(
            id = "de_daserste",
            name = "Das Erste HD (ARD 第一台)",
            group = "德國公視",
            url = "https://daserste-live.ard-mcdn.de/daserste/live/hls/int/master.m3u8",
        ),
        IptvChannel(
            id = "de_zdf",
            name = "ZDF (德國第二台)",
            group = "德國公視",
            url = "https://dash4.antik.sk/live/test_zdf_avc_25p/playlist.m3u8",
        ),
        IptvChannel(
            id = "de_zdfneo",
            name = "ZDFneo (1080p)",
            group = "德國公視",
            url = "https://r.eu.cdn-redge.media/livehls/oeu/mt/live/zdfneo/live.livx/playlist.m3u8",
        ),
        IptvChannel(
            id = "de_3sat",
            name = "3sat (德奧瑞聯播)",
            group = "德國公視",
            url = "https://dash4.antik.sk/live/test_drei_sat_tizen/playlist.m3u8",
        ),
        IptvChannel(
            id = "de_arte",
            name = "arte HD (德法文化台)",
            group = "德國公視",
            url = "https://dash4.antik.sk/live/test_arte_avc_25p/playlist.m3u8",
        ),
        IptvChannel(
            id = "de_ard_alpha",
            name = "ARD-alpha (科教 720p)",
            group = "德國公視",
            url = "https://mcdn.br.de/br/fs/ard_alpha/hls/de/master.m3u8",
        ),
        // 德國地方台
        IptvChannel(
            id = "de_br_sued",
            name = "BR Fernsehen Süd (巴伐利亞 1080p)",
            group = "德國地方台",
            url = "https://mcdn.br.de/br/fs/bfs_sued/hls/de/master.m3u8",
        ),
        IptvChannel(
            id = "de_wdr",
            name = "WDR Fernsehen (西德廣播 720p)",
            group = "德國地方台",
            url = "https://wdr-live.ard-mcdn.de/wdr/live/hls/de/master.m3u8",
        ),
        IptvChannel(
            id = "de_ndr",
            name = "NDR Fernsehen (北德廣播 720p)",
            group = "德國地方台",
            url = "https://mcdn.ndr.de/ndr/hls/ndr_fs/ndr_hh/master.m3u8",
        ),
        IptvChannel(
            id = "de_swr",
            name = "SWR Fernsehen HD (西南廣播)",
            group = "德國地方台",
            url = "https://dash4.antik.sk/live/test_swr_tizen/playlist.m3u8",
        ),
        IptvChannel(
            id = "de_rbb",
            name = "rbb Fernsehen (柏林布蘭登堡)",
            group = "德國地方台",
            url = "https://dash2.antik.sk/live/test_rbb_tizen/playlist.m3u8",
        ),
        IptvChannel(
            id = "de_mdr",
            name = "MDR Fernsehen (中德廣播)",
            group = "德國地方台",
            url = "https://dash4.antik.sk/live/test_mdr_tizen/playlist.m3u8",
        ),
    )

    val defaultSubscriptions: List<IptvSubscription> = listOf(
        IptvSubscription(
            id = "builtin_freetv_global",
            name = "Free-TV 全球精選免費台",
            url = "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8",
            channelCount = 2202,
        ),
        IptvSubscription(
            id = "builtin_iptv_org_global_country",
            name = "iptv-org 全球依國家分類",
            url = "https://iptv-org.github.io/iptv/index.country.m3u",
            channelCount = 12719,
        ),
        IptvSubscription(
            id = "builtin_iptv_org_news",
            name = "iptv-org 全球新聞台",
            url = "https://iptv-org.github.io/iptv/categories/news.m3u",
            channelCount = 1065,
        ),
        IptvSubscription(
            id = "builtin_iptv_org_de",
            name = "iptv-org 德國全部頻道",
            url = "https://iptv-org.github.io/iptv/countries/de.m3u",
            channelCount = 280,
        ),
        IptvSubscription(
            id = "builtin_iptv_org_tw",
            name = "iptv-org 台灣頻道",
            url = "https://iptv-org.github.io/iptv/countries/tw.m3u",
            channelCount = 36,
        ),
        IptvSubscription(
            id = "builtin_iptv_org_jp",
            name = "iptv-org 日本頻道",
            url = "https://iptv-org.github.io/iptv/countries/jp.m3u",
            channelCount = 16,
        ),
        IptvSubscription(
            id = "builtin_iptv_org_us",
            name = "iptv-org 美國頻道",
            url = "https://iptv-org.github.io/iptv/countries/us.m3u",
            channelCount = 1535,
        ),
    )

    private val priorityOrder: List<String> = listOf(
        "德國新聞",
        "Germany",
        "Austria",
        "Switzerland",
        "Taiwan",
        "Japan",
        "United States",
        "United Kingdom",
        "News",
        "France",
        "South Korea",
        "Hong Kong",
        "Singapore",
        "德國公視",
        "德國地方台",
        "國際新聞",
    )

    fun prioritizeGroups(groups: Collection<String>): List<String> {
        val unique = groups.filter { it.isNotBlank() }.toSet()
        val prioritized = priorityOrder.filter { it in unique }
        val rest = unique.filterNot { it in prioritized }.sortedBy { it.lowercase() }
        return listOf("全部") + prioritized + rest
    }
}
