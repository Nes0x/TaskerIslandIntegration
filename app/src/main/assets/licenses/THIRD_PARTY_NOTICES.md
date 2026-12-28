# Third-party notices

This inventory is preliminary, not a complete license clearance for APK distribution.

| Component | Source | License status |
|---|---|---|
| Essentials island-sdk and island-sdk-compose | [Pinned source revision](https://github.com/Nes0x/essentials/tree/f154a29d31687c3494b7b66953778461342878b4) | Repository MIT license verified; notice below |
| Nesland Island Kit 1.0.0 | [Release source pin](https://github.com/Nes0x/TaskerIslandIntegration/blob/main/config/island-kit.toml) | SDK and SDK Compose MIT. Cards core, UI and plugin GPL-3.0-only. Preserve both source trees with the APK. |
| TaskerPluginLibrary 0.4.10 | [Artifact metadata](https://mvnrepository.com/artifact/com.joaomgcd/taskerpluginlibrary/0.4.10), [upstream license](https://github.com/joaomgcd/TaskerPluginSample/blob/master/LICENSE) | Artifact metadata links to upstream GPLv3; confirm exact release terms and any exception with maintainer |
| AndroidX / Compose | [AndroidX source and license](https://github.com/androidx/androidx/blob/androidx-main/LICENSE.txt) | Apache-2.0 upstream; resolved transitive notices require review |
| Material Icons Round (font and code points) | [Google Material Icons, pinned source](https://github.com/google/material-design-icons/tree/10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7/font) | Copyright 2019 Google LLC; [Apache-2.0](MATERIAL-ICONS-APACHE-2.0.txt) |
| Gson | [Gson license](https://github.com/google/gson/blob/main/LICENSE) | Apache-2.0 upstream |
| Kotlin standard library | [Kotlin license](https://github.com/JetBrains/kotlin/blob/master/license/LICENSE.txt) | Apache-2.0 upstream; see exact resolved graph |

## Distribution and corresponding source

The owner has selected GPL-3.0-only for TaskerIslandIntegration. Copyright (c) 2026 Nes0x; see [LICENSE](GPL-3.0.txt). TaskerPluginLibrary is linked into the APK; upstream license terms are preserved. For a public release, provide equivalent access to the matching complete corresponding source, including build scripts and the exact linked library sources, alongside the APK. The application's source is the commit identified in release notes. The Essentials SDK is pinned to the revision above. The TaskerPluginLibrary [upstream repository](https://github.com/joaomgcd/TaskerPluginSample) and [Maven source artifact location](https://repo.maven.apache.org/maven2/com/joaomgcd/taskerpluginlibrary/0.4.10/) are starting points; the exact published source artifact and completeness must be confirmed before distribution. The release workflow stages the matching application and Essentials Git archives, the Maven versioned TaskerPluginLibrary source JAR and POM, and the Gradle release runtime dependency report. This bundle provides source evidence but does not by itself prove the completeness of library build scripts or all transitive notices. Review those before public distribution. Apache-2.0 license text is bundled in the app assets.

## Essentials MIT notice (upstream)

MIT License

Copyright (c) 2025 Sameera Sandakelum

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
