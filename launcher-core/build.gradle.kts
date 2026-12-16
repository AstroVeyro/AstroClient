plugins { kotlin("jvm") }
kotlin { jvmToolchain(21) }

dependencies {
    implementation(project(":shared:models"))
    implementation("com.google.code.gson:gson:2.15.0")
}
