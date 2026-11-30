# 청환 문서 뷰어 v1.2.0

Offline, no advertising/account/Internet permission. Android 8+.
- Home: all readable shared-storage documents after optional all-files access; alternatively select a folder via Android SAF. Search, format filters, modified/opened/name/type/size sorting. App-private folders, hidden folders and Android storage are excluded. Scan limited to 100,000 entries.
- Recent documents: retain URI, original name and limited private copies of successfully read content URIs (250 MiB total, 50 history entries); if source permission expires the saved copy opens with a notice. Clear history to remove copies. Previous lost permissions require reselecting the source once. Long names and extension suffixes handled; signatures inspected for PDF/ZIP/OLE.
- Office default: approximate A4 pages calculated from rendered content, page numbers and jump. Font scaling applies to inline sizes as well as default text; paragraph and table width proportions, merged cells and wrapping. Setting changes repaginate. Tables split at row groups when possible; oversized groups may be scaled. 500-page limit falls back to flow. This is not a Word/Hancom rendering engine: original pagination, images, shapes, complex merges and layouts may differ. HWP binary table extraction is best effort.
- PDF export: Android print UI → Save as PDF, uses current HTML, fonts and layout; A4 and no margins requested. Print service may repaginate or add margins. No source mutation. PDF reading features from v1.1.0 retained.
- MD and TXT supported. No external HTML, URLs or network requests. Generated WebView pagination script has no native bridge.
- Debug APK via GitHub Actions. Device behavior not yet tested. Debug signing may differ across builds; uninstall previous version if Android rejects update.
