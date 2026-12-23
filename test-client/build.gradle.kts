plugins {
    application
}

application {
    mainClass = "org.geysermc.hydraulic.testclient.MenuCheck"
}

dependencies {
    // Brings the Bedrock protocol in the exact version Geyser speaks
    implementation(libs.geyser.core)
    implementation(libs.raknet)
}
