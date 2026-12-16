import com.android.build.gradle.BaseExtension

// Keep the existing rules, but isolate ktlint's compiler from the Kotlin Gradle plugin.
val ktlintClasspath = configurations.create("ktlint")
dependencies {
    add(ktlintClasspath.name, versionCatalogs.named("libs").findLibrary("ktlint").get())
}

val kotlinSources = provider {
    extensions.getByType<BaseExtension>().sourceSets.flatMap { it.java.srcDirs }.distinct()
        .map { directory -> fileTree(directory) { include("**/*.kt"); exclude("json/**", "html/**") } }
}

fun registerLintTask(taskName: String, format: Boolean) = tasks.register<JavaExec>(taskName) {
    group = if (format) "formatting" else "verification"
    description = if (format) "Format Kotlin with the repository's ktlint rules" else "Check Kotlin with the repository's ktlint rules"
    classpath = ktlintClasspath
    mainClass.set("com.pinterest.ktlint.Main")
    jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED")
    inputs.files(kotlinSources)
    inputs.file(rootProject.file(".editorconfig"))
    val selectedSources = provider {
        val selected = if (format) providers.gradleProperty("formatFiles").orNull?.split(',') else null
        files(kotlinSources).files.filter { selected == null || it.name in selected }
    }
    doFirst {
        setArgs(
            listOf("--experimental", "--disabled_rules=experimental:argument-list-wrapping,experimental:comment-wrapping") +
                (if (format) listOf("--format") else emptyList()) +
                selectedSources.get().sortedBy { it.path }.map { it.absolutePath },
        )
    }
    onlyIf { selectedSources.get().isNotEmpty() }
}

val formatKotlin = registerLintTask("formatKotlin", true)
val lintKotlin = registerLintTask("lintKotlin", false)
tasks.named("check") { dependsOn(lintKotlin) }
