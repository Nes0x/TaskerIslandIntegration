# Third-party notices / Licencje zależności

This inventory is preliminary, not a complete license clearance for APK distribution. / Ten wykaz jest wstępny i nie stanowi pełnej weryfikacji licencji APK.

| Component | Source / Źródło | License status / Status |
|---|---|---|
| Essentials island-sdk and island-sdk-compose | [Pinned source revision](https://github.com/Nes0x/essentials/tree/96c3ede281758291ae8643021f9a0df7106b1e42) | Repository MIT license verified; notice below |
| TaskerPluginLibrary 0.4.10 | [Artifact metadata](https://mvnrepository.com/artifact/com.joaomgcd/taskerpluginlibrary/0.4.10), [upstream license](https://github.com/joaomgcd/TaskerPluginSample/blob/master/LICENSE) | Artifact metadata links to upstream GPLv3; confirm exact release terms and any exception with maintainer |
| AndroidX / Compose, Gson | Gradle runtime dependencies | Exact resolved dependency graph and bundled notices not fully verified |

## Distribution blocker / Blokada dystrybucji

TaskerPluginLibrary is linked into the APK. The upstream GPLv3 terms may require distributing the combined application under GPL-compatible terms with corresponding source and notices. Do not distribute the APK publicly until the owner confirms the licensing route (GPLv3 compliance, explicit alternative permission, or replacement of the dependency) and verifies transitive dependency notices. The project's current MIT license for its own code has not been changed by this review. / Biblioteka jest częścią APK; przed publiczną dystrybucją należy ustalić warunki GPLv3, ewentualną odrębną zgodę lub zastąpienie zależności oraz zweryfikować licencje przechodnie.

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

