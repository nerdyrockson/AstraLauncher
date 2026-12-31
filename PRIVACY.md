# Privacy and optional access

Astra stores preferences and weather cache data on the TV. The public source has no preset personal name or city.

- Astra contacts GitHub when you check manually or opt into daily checks on Home. Failed checks retry after an hour. Selecting Download fetches the APK into private cache. Android may require permission to install apps from Astra and asks you to confirm installation. No launcher preferences are sent to GitHub.
- The Bluetooth panel requests Nearby devices access for paired devices and on-demand accessory discovery. Older Android versions use location permission for discovery. Device names stay on your TV. Close the panel or select Stop searching to end discovery.
- City searches send the search term to Open-Meteo. Weather requests send the selected coordinates. The Wi-Fi feature uses Android location permission to identify nearby networks and the connected network. Request auto-join passes the selected network and any password you enter to Android as a Wi-Fi suggestion. Android may retain it for future connections. Astra does not save passwords in its preferences.
- Continue Watching reads Android TV listings and, with notification access, active video sessions. Astra may fetch artwork from URLs the apps provide. Selecting a video opens its publisher using the available link or session.
- Astra Launcher accessibility is one optional Android service with permission to filter remote keys, observe window changes and read screen content. Home and remote shortcuts use this service. In Astra’s permissions menu you can separately choose Input switching, app controls and Euthopiar access. App controls only look for a requested action in Android TV Settings. You confirm it yourself.
- The Euthopiar option reads visible Continue Watching titles and remaining time. It keeps the latest row in memory for up to 10 minutes and clears it when disabled. It can focus a matching card without starting playback. Astra does not save these titles to disk or take screenshots.
- Android notification access is broad. Now Playing uses media sessions to show track details and control playback. Missing artwork may be fetched from media URLs or searched through Apple iTunes. Lyrics lookups may send song metadata to LRCLIB and Better Lyrics.
- Android grants network access at installation. The manifest also requests privileged secure-settings access for optional service recovery. Normal installation does not grant that privilege.

Review access in Launcher settings or Android settings. External providers receive network information such as the requesting IP address and operate under their own privacy policies.
