# Astra Launcher

![Astra Launcher](docs/banner.png)

A remote-first Home screen for Android TV and Google TV, written in Java and built on [CleanYourTV](https://github.com/Gathin23/cleanyourtv). This repository contains the standalone launcher module. TV Hub and the upstream device management scripts are separate projects.

## Screenshots

### Home screen

![Astra Home with the connected Wi-Fi icon beside the weather pill, Now Playing, Continue Watching and the glass dock](docs/home-screen.png)

### Clock screensaver

Press **Back** on Home to start the screensaver, or let it start after your selected idle timeout.

![Astra’s dimmed screensaver with a morning greeting for Alex, a large clock, the date and London weather](docs/screensaver.png)

### Control Center

The Control Center panel takes inspiration from [GlassLauncher](https://github.com/lwrnccena-ctrl/GlassLauncher). Open the gear for Launcher settings. The weather card switches to playback controls when a media session is available.

Select a vertical slider with OK, adjust it with Up or Down, then press OK again. Brightness dims Astra Home for this session. Volume adjusts Android media volume on supported TVs.

![Astra Control Center with London weather, Wi-Fi, Bluetooth, brightness and volume controls over Home with Continue Watching](docs/control-center.png)

### Launcher settings

![Astra Launcher Appearance settings with White waves wallpaper, Clear Reflective glass and the Aurora icon pack selected](docs/launcher-settings.png)

Press **OK** on a row with a downward arrow to open its menu. Use **Up** and **Down** to browse. The checkmark identifies the saved choice. Press **OK** to save or **Back** to cancel.

![Icon pack dropdown with the saved pack marked](docs/settings-dropdown.png)

### Setup wizard

Use the sidebar to jump to any of the seven steps. The progress strip shows where you are. Press **Right** to edit the selected setting or **Left** to return to the sidebar. These examples use Alex and London, England, UK.

![Step 1. Set the greeting name to Alex](docs/setup/step-1.png)

| 2. Weather | 3. Wallpaper |
| :---: | :---: |
| ![Weather location set to London, England, UK](docs/setup/step-2.png) | ![White waves wallpaper preview](docs/setup/step-3.png) |
| **4. Glass style** | **5. Icon pack** |
| ![Clear Reflective glass selected](docs/setup/step-4.png) | ![Aurora icon pack preview](docs/setup/step-5.png) |
| **6. Permissions** | **7. Default Home** |
| ![Review permissions and access](docs/setup/step-6.png) | ![Astra set as the default Home app](docs/setup/step-7.png) |

## Installation

Download the APK from **Releases** if available, transfer it to your TV and open it with an installer you trust. Astra supports Android 8.0 (API 26) and later. It targets Android 14 (API 34).

On first launch, set a greeting, choose a weather city, preview wallpapers, glass styles and icon packs, review optional permissions and choose a Home app. Some TVs restrict default Home selection. Keep the existing launcher available as a fallback.

In the setup wizard, press Left from the current setting to browse all seven steps. Use Up and Down to select a step, then Right or OK to edit it. Press Down from the setting to reach Continue.

In **Launcher settings → Appearance**, choose **Clear Reflective** for translucent surfaces with bright edges or **Clear Liquid Glass** for pearl app icons on transparent tiles. You can select them independently.

To repeat setup, open **Control Center → Launcher settings → System → Setup wizard**.

## Updating Astra

Install the signed GitHub APK for v3.9.13 or later once. Open **Launcher settings → System → Check for updates** to review the latest stable GitHub release. The **What’s new** panel shows the changelog even when you’re up to date. Use Up and Down to scroll. When an update is available, select **Download**, allow installs from Astra if prompted, then confirm the update in Android. If your TV blocks installation, use the ADB instructions on the release page.

![Astra Launcher v3.9.28 updater showing the scrollable changelog and Up to date status](docs/updater.png)

Starting with v3.9.14, enable **Launcher settings → System → Daily update checks** to check GitHub while Home is active. A new release shows a one-time notice and a red badge on Control Center. Open Control Center and choose **Update to v…** to review it. Downloads and installation still require confirmation.

Updates require the same package and signing key. Debug builds cannot switch to the GitHub key in place. Uninstalling clears launcher data. Keep a working fallback Home app.

For maintainers, publish a stable vMAJOR.MINOR.PATCH tag with a higher Android version code and a signed AstraLauncher-MAJOR.MINOR.PATCH.apk asset. The updater checks the GitHub SHA-256 digest and the original Astra signing certificate.

## Using Astra

Select the two sliders at the top right of Home to open **Control Center**. Use the remote to reach Launcher settings, System settings, Wi-Fi, media playback, screensaver and app shortcuts. Press Back to close the panel. Power controls depend on the TV.

Continue Watching’s **Spotlight** layout puts the selected title beside wide artwork and previews the next items. Use Left and Right to browse and OK to resume. Choose **Split** in Launcher settings for the previous two-column layout.

The Wi-Fi icon beside the weather pill shows whether Wi-Fi is connected. A slash means it is disconnected. Open **Control Center → Wi-Fi** to manage connections. Select the tile to see nearby networks and connection options. Hold OK for Android network settings. The tile shows your network name when Android allows it.

For a previously joined network, choose **Saved networks** or **Use saved network**, then select the saved Wi-Fi name in Android settings. Android manages the password. For a new network, enter the password if needed and select **Request auto-join**. Approve the request if prompted. Android decides when to switch and may keep the existing connection. For an immediate manual switch, open Android Wi-Fi settings.

**Control Center → Audio output** lists enabled audio routes when Android exposes more than one. Otherwise it opens system sound settings where available. Devices with neither option hide the tile.

On supported TVs, **Control Center → Inputs** opens the source picker for HDMI, AV or Live TV. The tile stays hidden when no sources are available.

Open **Control Center → Bluetooth** to view paired devices. Allow Nearby devices when prompted, put the accessory in pairing mode and select **Search for accessories**. Select a result to request pairing. Select **Use for audio** for a paired device with an available audio route. Other accessories may require reconnection in Android settings. Android handles confirmation. If the device does not appear, use the Android TV pairing option where available.

Christmas pine is the default wallpaper. Select **Launcher settings → Appearance → Wallpaper** to choose another background.

Use Up and Down to browse the six settings sections. Press Right or OK to enter a section and Back to return to the sidebar. In **Launcher settings → Effects**, toggle **Fireworks** to launch colorful rockets behind the Home screen. The effect pauses when Home loses focus and stays off when animations are disabled or reduced motion is active.

- Press Down from the dock to reach more apps. Hold OK on an app for its menu.
- Choose Original, Spotlight or Studio independently for Now Playing and Continue Watching.
- Automatic source selection looks for Nuvio apps with Android TV listings. Select a publisher manually for renamed forks.
- Select the weather pill for a forecast summary. Press Back on Home for the clock screensaver.
- Review optional access under **Launcher settings → System → Permissions and access**.

## Building from source

The launcher and its JVM tests are written in Java. Gradle uses the standard Android source directories [app/src/main/java](app/src/main/java/com/gathin/tvhome) and [app/src/test/java](app/src/test/java/com/gathin/tvhome) with Java 17.

[MainActivity.java](app/src/main/java/com/gathin/tvhome/MainActivity.java) handles startup, setup detection, Home intents, widgets and remote navigation.

Use JDK 17, Android SDK Platform 34 and Build Tools 34.0.0. Set ANDROID_HOME to the SDK directory or open the repository root in Android Studio. Gradle 8.9 is included through the wrapper. The first build needs internet access to resolve dependencies.

On Windows, run

    .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug

On macOS or Linux, run

    bash ./gradlew :app:testDebugUnitTest :app:assembleDebug

The debug APK is written to app/build/outputs/apk/debug/app-debug.apk. To install on a paired test TV, run

    adb -s DEVICE_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk

For a release, use Android Studio's signed APK wizard or set ASTRA_KEYSTORE (absolute path), ASTRA_ALIAS, ASTRA_STORE_PASSWORD and ASTRA_KEY_PASSWORD in your local environment. Run the wrapper with :app:assembleRelease. Without signing credentials the release is unsigned. Keep a private backup of your signing key outside the repository.

The application ID remains com.gathin.tvhome. Android requires the same signing certificate for in-place updates. Builds signed with another key cannot update an existing installation. Choose a unique application ID before distributing an independent fork and review references to the original package.

## Credits and privacy

See [notices](NOTICE.md), the [MIT license](LICENSE) and [privacy notes](PRIVACY.md). Astra is an independent customization of CleanYourTV.
