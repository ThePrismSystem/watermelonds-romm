object AppConfig {
    const val compileSdkVersion = 36
    const val targetSdkVersion = compileSdkVersion
    const val minSdkVersion = 26 // RomM: streamed games need StorageManager.openProxyFileDescriptor
    const val ndkVersion = "30.0.16248370"

    const val versionCode = 45
    const val versionName = "0.8.1"
}
