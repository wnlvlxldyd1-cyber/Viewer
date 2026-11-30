# 청환 문서 뷰어 / Cheonghwan Viewer v1.1.0

Android 8+ offline read-only viewer. No advertising, login or Internet permission.

- PDF: vertical continuous scrolling (lazy list), horizontal one-page swipes at normal zoom, page jump slider, width/page fit, zoom buttons, pinch and double tap, fullscreen, inverted night PDF, screen-on preference and resume last PDF page.
- Markdown: CommonMark + GFM tables, headings, lists, emphasis and code. Raw HTML is escaped and external links/images are blocked for privacy. TXT: UTF-8, UTF-16 BOM and MS949 fallback.
- DOCX/HWPX: basic character size, emphasis, color, paragraph alignment, tables, explicit page breaks/recorded page markers; not exact Word/Hancom pagination. DOC/HWP binary: basic text runs/tables via existing libraries, with HWP fallback. Images, fonts, complex layouts and automatic pagination may differ. Text zoom, line spacing, search and selection.
- Android debug APK from Actions. Debug signing may change across runners; a prior installation may need uninstalling. No device tests yet.
- Third-party: Apache POI 5.2.5, hwplib 1.1.9 (Apache-2.0), commonmark-java 0.22.0 (BSD-2-Clause), Android PdfRenderer/WebView.
