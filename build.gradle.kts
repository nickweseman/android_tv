plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
}

val externalBuildRoot = System.getenv("TV_QUEST_BUILD_DIR")
if (!externalBuildRoot.isNullOrBlank()) {
    allprojects {
        layout.buildDirectory.set(file("$externalBuildRoot/${project.name}"))
    }
}

