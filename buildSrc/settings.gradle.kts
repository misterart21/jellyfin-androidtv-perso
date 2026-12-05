plugins {
	// Automatically download the JDK required by the build (version set in the root settings)
	id("org.gradle.toolchains.foojay-resolver-convention")
}

dependencyResolutionManagement {
	versionCatalogs {
		create("libs") {
			from(files("../gradle/libs.versions.toml"))
		}
	}
}
