plugins {
    alias(libs.plugins.springBoot)
    alias(libs.plugins.springDependencyManagement)
    java
}

description = "flexboot4 - Bootstrap (Internal Assembly: Admin + Media + SMS4J + CMS)"

val supportedModules = setOf("admin", "cms", "media", "sms4j")
val rawModules = providers.gradleProperty("flexboot4.modules")
    .orElse(providers.environmentVariable("FLEXBOOT4_MODULES"))
    .orElse("admin,cms,media,sms4j")
    .get()

val requestedModules = rawModules
    .split(',')
    .map { it.trim().lowercase() }
    .filter { it.isNotEmpty() }

val unknownModules = requestedModules.filterNot { it in supportedModules }
if (unknownModules.isNotEmpty()) {
    throw GradleException(
        "Unknown FlexBoot4 module(s): ${unknownModules.joinToString(", ")}. " +
            "Supported modules: ${supportedModules.joinToString(", ")}."
    )
}

val enabledModules = linkedSetOf("admin").apply {
    addAll(requestedModules)
}

logger.lifecycle("[flexboot4-bootstrap] Enabled starter modules: ${enabledModules.joinToString(", ")}")

dependencies {
    // admin-starter 为必选底座（提供 RBAC 与 Flyway 多模块自动发现）
    implementation(project(":flexboot4-admin-starter"))

    // 按需装配业务 Starter（同时自动联动对应 Flyway SQL 迁移与菜单脚本）
    if ("media" in enabledModules) {
        implementation(project(":flexboot4-media-starter"))
    }
    if ("sms4j" in enabledModules) {
        implementation(project(":flexboot4-sms4j-starter"))
    }
    if ("cms" in enabledModules) {
        implementation(project(":flexboot4-cms-starter"))
    }

    runtimeOnly(libs.minio)

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation(project(":flexboot4-sms4j-starter"))
    testImplementation(libs.sms4jCore)
}

tasks.named<org.springframework.boot.gradle.tasks.run.BootRun>("bootRun") {
    jvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}

tasks.named<Jar>("jar") {
    enabled = false
}

tasks.bootJar {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}
