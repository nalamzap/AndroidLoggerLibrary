# Android Logger Library

A reusable, lightweight Android logging library with built-in crash detection, ZIP archiving, and customizable Compose UI components.

## Features
- ✅ **Automatic Crash Detection**: Logs uncaught exceptions automatically.
- ✅ **ZIP Rotation**: Automatically archives logs into a ZIP file when the limit (5MB) is reached.
- ✅ **Scoped Storage Ready**: Save logs to the device's Downloads folder on Android 10+.
- ✅ **Customizable UI**: Ready-to-use Jetpack Compose buttons for downloading and uploading logs.
- ✅ **Pluggable Uploads**: Provide your own implementation (Firebase, REST, etc.) for log uploading.

## Setup

### 1. Initialize in Application class
```kotlin
LoggerFacade.init(this)
```

### 2. Log messages
```kotlin
LoggerFacade.d("Tag", "This is a debug message")
LoggerFacade.e("Tag", "Something went wrong", throwable)
```

### 3. Use UI Components (Compose)
```kotlin
// Download Button
LoggerUI.LogDownloadButton()

// Upload Button
LoggerUI.LogUploadButton(
    uploader = MyCustomUploader()
)
```

## Installation (JitPack)
Add it to your root `build.gradle`:
```kotlin
allprojects {
    repositories {
        maven { url 'https://jitpack.io' }
    }
}
```
Add the dependency:
```kotlin
dependencies {
    implementation 'com.github.YOUR_USERNAME:AndroidLoggerLibrary:1.0.0'
}
```
