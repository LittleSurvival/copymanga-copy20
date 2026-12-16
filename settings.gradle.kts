rootProject.name = "copymanga-copy20"

include(":core")

rootDir.resolve("lib").listFiles().orEmpty().forEach { library ->
    if (library.resolve("build.gradle.kts").isFile) include(":lib:${library.name}")
}

fun includeExtensions(directory: String) {
    rootDir.resolve(directory).listFiles().orEmpty().forEach { lang ->
        lang.listFiles().orEmpty().forEach { module ->
            if (module.resolve("build.gradle").isFile) {
                include(":$directory:${lang.name}:${module.name}")
            }
        }
    }
}

includeExtensions("src")
includeExtensions("example")
