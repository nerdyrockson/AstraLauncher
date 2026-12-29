# Privacy and optional access

Astra stores preferences and weather cache data on the TV. The public source has no preset personal name or city.

- Astra contacts GitHub when you check manually or opt into daily checks on Home. Failed checks retry after an hour. Selecting Download fetches the APK into private cache. Android may require permission to install apps from Astra and asks you to confirm installation. No launcher preferences are sent to GitHub.
- The Bluetooth panel requests Nearby devices access for paired devices and on-demand accessory discovery. Older Android versions use location permission for discovery. Device names stay on your TV. Close the panel or select Stop searching to end discovery.
- City searches send the search term to Open-Meteo. Weather requests send the selected coordinates. The Wi-Fi feature uses Android location permission to identify nearby networks and the connected network. Request auto-join passes the selected network and any password you enter to Android as a Wi-Fi suggestion. Android may retain it for future connections. Astra does not save passwords in its preferences.
- Continue Watching reads TV listings from installed publishers. Artwork may be fetched from TMDB. Opening a title passes its playback link to the publishing app.
- Android notification access is broad. Now Playing uses media sessions to show track details and control playback. Missing artwork may be fetched from media URLs or searched through Apple iTunes. Lyrics lookups may send song metadata to LRCLIB and Better Lyrics.
- Optional accessibility services can observe app changes or remote keys and help navigate system settings. Enable only the helpers you need. Android handles confirmation for sensitive operations.
- Android grants network access at installation. The manifest also requests privileged secure-settings access for optional service recovery. Normal installation does not grant that privilege.

Review access in Launcher settings or Android settings. External providers receive network information such as the requesting IP address and operate under their own privacy policies.
