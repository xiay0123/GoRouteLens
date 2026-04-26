plugins {
    id("java")
    kotlin("jvm") version "2.2.0"
    id("org.jetbrains.intellij.platform") version "2.5.0"
}

group = "com.xiay"
version = "1.0.0"

repositories {
    maven { url = uri("https://maven.aliyun.com/repository/public") }
    maven { url = uri("https://mirrors.huaweicloud.com/repository/maven/") }
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        // ✅ 改成本地安装的 GoLand
        local("E:\\JetBrains\\GoLand")
        bundledPlugin("org.jetbrains.plugins.go")
        pluginVerifier()
    }
}

intellijPlatform {
    pluginConfiguration {
        name = "Go HTTP Endpoints"
        version = "1.0.0"

        ideaVersion {
            sinceBuild = "261"
            untilBuild = "262.*"
        }
    }

    pluginVerification {
        ides {
            ide("GO", "2026.1")
        }
    }
}

kotlin {
    jvmToolchain(21)
}

tasks {
    buildPlugin {
        archiveBaseName.set("go-http-endpoints")
    }
}
