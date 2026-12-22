package tr.olgun.guvenlierisim

import java.net.IDN
import java.net.URI

internal object Domains {
    private val map = mapOf(
        "com.google.android.youtube" to setOf("youtube.com","youtu.be","youtube-nocookie.com","googlevideo.com","ytimg.com","youtubei.googleapis.com","youtube.googleapis.com"),
        "com.google.android.apps.youtube.kids" to setOf("youtubekids.com","youtube.com","googlevideo.com","ytimg.com"),
        "com.google.android.apps.youtube.music" to setOf("music.youtube.com","youtube.com","googlevideo.com"),
        "com.instagram.android" to setOf("instagram.com","cdninstagram.com","instagr.am"),
        "com.facebook.katana" to setOf("facebook.com","fb.com","fbcdn.net","fb.watch","facebook.net"),
        "com.facebook.lite" to setOf("facebook.com","fb.com","fbcdn.net","fb.watch","facebook.net"),
        "com.facebook.orca" to setOf("messenger.com","m.me"),
        "com.zhiliaoapp.musically" to setOf("tiktok.com","tiktokcdn.com","tiktokv.com","musical.ly"),
        "com.ss.android.ugc.trill" to setOf("tiktok.com","tiktokcdn.com","tiktokv.com","musical.ly"),
        "com.twitter.android" to setOf("x.com","twitter.com","t.co","twimg.com"),
        "com.snapchat.android" to setOf("snapchat.com","sc-cdn.net"),
        "com.reddit.frontpage" to setOf("reddit.com","redd.it","redditmedia.com","redditstatic.com"),
        "org.telegram.messenger" to setOf("telegram.org","t.me","telegram.me"),
        "com.whatsapp" to setOf("whatsapp.com","whatsapp.net","wa.me"),
        "com.discord" to setOf("discord.com","discord.gg","discordapp.com","discordapp.net"),
        "com.linkedin.android" to setOf("linkedin.com","licdn.com"),
        "com.pinterest" to setOf("pinterest.com","pinimg.com","pin.it"),
        "com.netflix.mediaclient" to setOf("netflix.com","nflxvideo.net","nflximg.net"),
        "tv.twitch.android.app" to setOf("twitch.tv","ttvnw.net","jtvnw.net"),
        "com.roblox.client" to setOf("roblox.com","rbxcdn.com"),
        "com.instagram.barcelona" to setOf("threads.net","threads.com")
    )
    fun automatic(pkg:String): Set<String> = map[pkg] ?: emptySet()
    fun forPackage(store:Store,pkg:String):Set<String> = automatic(pkg)+store.customDomains(pkg)
    fun roots(store:Store):Set<String> = if(store.ready && store.enabled) store.locked.flatMap { forPackage(store,it) }.toSet() else emptySet()
    fun blocked(roots:Set<String>,name:String):Boolean {
        val host=name.trimEnd('.').lowercase(java.util.Locale.ROOT)
        return roots.any { host==it || host.endsWith(".$it") }
    }
    fun normalize(raw:String):String? = runCatching {
        val value=raw.trim()
        val host=URI(if(value.contains("://")) value else "https://$value").host ?: return null
        val result=IDN.toASCII(host.trimEnd('.').lowercase(),IDN.USE_STD3_ASCII_RULES)
        result.takeIf { it.length in 3..253 && it.contains('.') && it.split('.').all { l -> l.length in 1..63 } && !it.matches(Regex("[0-9.]+")) }
    }.getOrNull()
}
