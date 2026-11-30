# 청환 문서 뷰어 v1.3.1

## v1.3.1 — 디자인·사용성 개편
- 새 앱 아이콘(겹친 문서, 하늘색→파랑 그라데이션). Android 13+ 테마 아이콘 지원.
- iOS 스타일 화면: 큰 제목, 둥근 검색창, 전체/최근/즐겨찾기 탭, 형식 칩 필터, 정렬 버튼, 둥근 카드 목록(형식 색 아이콘·날짜·폴더).
- 홈 ‘이어서 보기’: 최근 문서를 가로 카드로 보여 주고, 마지막으로 본 쪽과 진행률을 표시.
- 즐겨찾기: 문서를 길게 누르거나 문서 안 더보기(⋯)에서 추가/해제.
- 문서 화면: 위쪽 ‹ 문서 / 제목 / 보기 설정 / 더보기, 아래쪽 아이콘 도구 모음, 가운데 아래 쪽 번호 표시.
  - PDF: 이전 쪽 · 쪽 이동 · 축소 · 확대 · 다음 쪽
  - 한글·워드·텍스트: 쪽 이동 · 본문 검색(도구 모음이 검색창으로 바뀜) · 글자 작게/크게 · PDF로 저장
- 보기 설정을 아래에서 올라오는 시트로 정리(세그먼트 버튼, 스위치, 글자 크기 단계 버튼).
- 다크 모드 색을 iOS 기준으로 맞춤. 상태 표시줄·내비게이션 바 색도 화면에 맞춤.
- 기존 v1.2.0의 문서 읽기·쪽 나눔·최근 문서 복구·PDF 저장 기능은 그대로 유지.

## 기능 요약 (v1.2.0부터)

Offline, no advertising/account/Internet permission. Android 8+.
- Home: all readable shared-storage documents after optional all-files access; alternatively select a folder via Android SAF. Search, format filters, modified/opened/name/type/size sorting. App-private folders, hidden folders and Android storage are excluded. Scan limited to 100,000 entries.
- Recent documents: retain URI, original name and limited private copies of successfully read content URIs (250 MiB total, 50 history entries); if source permission expires the saved copy opens with a notice. Clear history to remove copies. Previous lost permissions require reselecting the source once. Long names and extension suffixes handled; signatures inspected for PDF/ZIP/OLE.
- Office default: approximate A4 pages calculated from rendered content, page numbers and jump. Font scaling applies to inline sizes as well as default text; paragraph and table width proportions, merged cells and wrapping. Setting changes repaginate. Tables split at row groups when possible; oversized groups may be scaled. 500-page limit falls back to flow. This is not a Word/Hancom rendering engine: original pagination, images, shapes, complex merges and layouts may differ. HWP binary table extraction is best effort.
- PDF export: Android print UI → Save as PDF, uses current HTML, fonts and layout; A4 and no margins requested. Print service may repaginate or add margins. No source mutation. PDF reading features from v1.1.0 retained.
- MD and TXT supported. No external HTML, URLs or network requests. Generated WebView pagination script has no native bridge.
- Debug APK via GitHub Actions. Device behavior not yet tested. Debug signing may differ across builds; uninstall previous version if Android rejects update.
