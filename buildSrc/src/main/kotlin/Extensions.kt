import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency

fun Project.getDependents(): Set<Project> {
    val dependentProjects = mutableSetOf<Project>()

    rootProject.allprojects.forEach { project ->
        project.configurations.forEach { configuration ->
            configuration.dependencies.forEach { dependency ->
                if (dependency is ProjectDependency && dependency.path == path) {
                    dependentProjects.add(project)
                }
            }
        }
    }

    return dependentProjects
}

fun Project.dependentExtensions(): List<Project> {
    // Android test configurations depend on their own project. Visit each module only once.
    val visited = mutableSetOf(this)
    val extensions = mutableListOf<Project>()
    fun visit(library: Project) {
        for (consumer in library.getDependents()) {
            if (!visited.add(consumer)) continue
            val path = consumer.path
            when {
                path.startsWith(":src:") || path.startsWith(":example:") -> extensions.add(consumer)
                path == ":core" || path.startsWith(":lib:") -> visit(consumer)
            }
        }
    }
    visit(this)
    return extensions.sortedBy { it.path }
}

fun Project.printDependentExtensions() {
    dependentExtensions().forEach { println(it.path) }
}
