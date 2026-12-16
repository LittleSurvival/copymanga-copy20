package eu.kanade.tachiyomi.extension.zh.copymanga.special

object RuntimePlatform {
    val isTachiDesk by lazy {
        runCatching { Class.forName("io.javalin.Javalin") }.isSuccess
    }
}
