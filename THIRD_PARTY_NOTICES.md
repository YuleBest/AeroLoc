# Third-Party Notices

AeroLoc itself is licensed under the GNU General Public License v3.0 (see [LICENSE](LICENSE)), Copyright (C) 2026 Tomorisuki2333.

AeroLoc uses the following third-party components. Each keeps its own license and copyright; the full texts are available in the linked upstream repositories and, for the components listed in the APK, under `META-INF/` inside the APK.

| Component | Use | License | Upstream |
|---|---|---|---|
| libxposed API 102 | Modern Xposed module API (compileOnly) | Apache-2.0 | https://github.com/libxposed/api |
| libxposed service 102 | Module <-> framework service, RemotePreferences (bundled) | Apache-2.0 | https://github.com/libxposed/service |
| Miuix 0.9.5-rc06 (miuix-ui, miuix-preference, miuix-glass, miuix-blur, miuix-material, miuix-icons-symbol, miuix-nav) | HyperOS-style Compose UI and glass/blur effects (bundled) | Apache-2.0 | https://github.com/compose-miuix-ui/miuix |
| Leaflet 1.9.4 | In-app map picker (bundled in `app/src/main/assets/leaflet`) | BSD-2-Clause, Copyright (c) 2010-2026 Volodymyr Agafonkin, (c) 2010-2011 CloudMade | https://leafletjs.com/ |
| leaflet.ChineseCRS | Reference for Baidu BD-09 Mercator CRS projection math (not bundled) | MIT | https://github.com/gumblex/leaflet.ChineseCRS |
| AndroidX (Compose UI/Foundation/Material3/Animation, Core KTX, Activity, Lifecycle, WebKit, DynamicAnimation) | App framework (bundled) | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| Kotlin standard library, kotlinx.coroutines, kotlinx.serialization | Language runtime (bundled) | Apache-2.0 | https://github.com/JetBrains/kotlin, https://github.com/Kotlin/kotlinx.coroutines, https://github.com/Kotlin/kotlinx.serialization |
| JUnit 4 / org.json / kotlinx-coroutines-test | Unit tests only, not shipped | JUnit: EPL-1.0; org.json: see https://github.com/stleary/JSON-java; coroutines-test: Apache-2.0 | - |

## Notes

- **License compatibility.** Apache-2.0 (version 2.0) and BSD-2-Clause are compatible with distribution as part of a work licensed under GPL-3.0. Miuix is distributed under the Apache License 2.0.
- **Map data.** OpenStreetMap (ODbL), AMap (Gaode), Tencent Map and Baidu Map tiles, plus the Nominatim / AMap / Tencent WebService search APIs, are fetched over the network at runtime and are not distributed with AeroLoc; follow their respective usage policies. User-supplied API keys are stored only in the app's local preferences and are never committed to the repository.
- Test-only dependencies are not part of the distributed APK.
