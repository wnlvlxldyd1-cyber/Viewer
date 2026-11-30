# 청환 문서 뷰어 / Cheonghwan Viewer v1.0.0

Android 8.0+ (API 26), read-only, no advertising, no account or Internet permission. Documents are copied to private app cache for processing and deleted on closing normally. Recent document URI/name is stored locally; clear recent records on the home screen. Android may leave temporary cache after a crash. No all-files permission required.

## Features and limitations
- PDF: Android PdfRenderer, original page rasterization, previous/next page, jump, zoom buttons. No PDF search, annotation or password handling in this version.
- DOCX/HWPX: reflowed local HTML text and basic tables. DOCX basic bold/italic. Not pixel-perfect: images, fonts, layout, numbering and merged tables may not reproduce. Only document body / sections are read.
- DOC (Word 97–2003) and HWP (5.x): text extraction via Apache POI HWPF and hwplib. Android compatibility requires device verification. Legacy formats, password-protected and DRM files are not supported.
- Office text is selectable, searchable, and zoomable. Android file picker, compatible open-with/share MIME intents, recent files, home dark mode. Recent entries may need to be reselected if the originating app grants only temporary access.
- Maximum input size 150 MiB, XML body limits 24 MiB. Untrusted files and very complex Office files are not yet fully hardened; avoid unknown sources.

## GitHub Actions build
Open Actions → Build Android APK → Run workflow. The workflow also starts on pushes to main. Download the artifact ZIP and extract its APK. GitHub's debug signature may change across runners; uninstalling the prior build may be necessary. Stable release signing is not configured.

Local: JDK 17, Gradle 8.9, Android SDK 35; gradle :app:assembleDebug. Device compatibility is not yet verified.

## Third-party components
- Android PdfRenderer (Android platform)
- hwplib 1.1.9: https://github.com/neolord0/hwplib (Apache-2.0)
- Apache POI scratchpad 5.2.5: https://poi.apache.org/ (Apache-2.0)
- Android XML parser and WebView (platform)
Review third-party notices/licenses and dependency security before distributing a production release.
