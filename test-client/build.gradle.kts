plugins {
    application
}

application {
    mainClass = "org.geysermc.hydraulic.testclient.MenuCheck"
    // The block definitions of many mods are larger than the 10 MB the protocol library accepts
    applicationDefaultJvmArgs = listOf("-Dbedrock.maxDecompressedBytes=268435456")
}

dependencies {
    // Brings the Bedrock protocol in the exact version Geyser speaks
    implementation(libs.geyser.core)
    implementation(libs.raknet)
}
