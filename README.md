# 청환 문서 뷰어 v1.6.0

## v1.6.0 — 한글 쪽 나눔 맞추기, 문서별 보기 설정, 영어, 파일 찾기

- **한글(HWP·HWPX) 줄·쪽 나눔을 PC 한글과 맞춤**: 한글이 파일에 저장해 둔 줄 배치 정보를 읽어 같은 자리에서 줄을 바꾸고 쪽을 나눔. 대체 글꼴 때문에 넓어진 줄은 살짝 좁혀서 맞춤
- HWPX 표 셀 안쪽 여백 기본값을 잘못 읽어 표가 끝없이 길어지던 문제 수정
- **보기 설정**: 홈 ⋯ → '기본 보기 설정'에서 기본값을 정하고, 문서 안에서 바꾼 글자 크기·줄 간격·배경 등은 그 문서에만 기억. '기본값으로 되돌리기', '지금 설정을 기본값으로 저장' 추가
- **영어 지원**: 홈 ⋯ → '언어 · Language'에서 시스템 설정 / 한국어 / English
- **파일 찾기**: 기간(오늘·이번 주·이번 달·올해)·위치(다운로드·카카오톡·문서 폴더·선택한 폴더) 칩, 폴더별로 묶어 보기, 띄어쓰기 무시·초성(ㅎㅇㄹ) 검색
- PDF 연속 보기: 쪽 번호를 각 쪽 아래에 반투명으로 겹쳐 표시하고 쪽 사이 간격을 줄임
- '고치기' 이름을 '편집'으로 변경

## v1.5.1 — 사용성 다듬기
- 아래 도구 모음 버튼에 이름 표시(모아보기·보기 방식·검색·고치기·목차 등), 길게 누르면 설명.
- PDF 도구 모음에 ‘보기 방식’(스크롤/한 쪽씩)과 ‘쪽 이동’을 바로 노출. 보기 방식 버튼은 지금 방식을 보여 줌.
- 한 쪽씩 보기에서 쪽을 화면 가운데에 배치. PDF 한 쪽씩 보기는 쪽 전체가 한 화면에 들어오게 맞춤.
- 쪽 번호 표시가 잠깐 보였다가 사라져 문서를 가리지 않음(검색 중에는 계속 표시).
- 보기 설정 버튼을 ‘Aa’로 변경, 제목에서 확장자 생략, 이어 보기 안내.

## v1.5.0

## v1.5.0 — 1.4.0 오류 수정, 목차·책갈피, PDF 검색
- 수정: 1.4.0에서 한글·워드·텍스트 문서를 열면 앱이 멈추던 문제. 인터넷 권한이 없는 앱에서 WebView 네트워크 차단을 풀려다 SecurityException이 났음. 글꼴을 앱 안(assets)에서 바로 읽고 네트워크는 계속 막음.
- 목차·책갈피: 한글 개요·워드 제목 스타일로 목차를 만들고 해당 쪽으로 이동. 쪽마다 이름 붙인 책갈피(길게 눌러 삭제).
- PDF 본문 검색(안드로이드 15 이상): 찾은 쪽 사이 이동, 찾은 글자 강조.
- 한 쪽씩 보기에서 화면 양쪽 끝을 눌러 넘기기, 가운데를 눌러 도구 모음 숨기기/보이기.
- 문서 배경: 기본·세피아·회색·야간. 보기 설정 초기화.
- ‘원본 쪽 모양’ 표기를 ‘쪽 보기’로 변경(한글·워드와 줄·쪽 나눔이 다를 수 있음을 안내).
- 홈: 형식별 개수, 정렬 오름/내림차순, 검색어 강조·폴더 이름 검색, 같은 파일 중복 표시 제거, 보관한 복사본 용량 표시·삭제, 버튼 터치 영역 48dp.
- PDF 세로 스크롤에서 쪽 안 위치까지 기억.
- 선택: 저장소 비밀값 VIEWER_KEYSTORE_B64·VIEWER_KEYSTORE_PASSWORD를 넣으면 항상 같은 키로 서명해, 다음 버전부터 지우지 않고 업데이트 가능.

## v1.4.0

## v1.4.0 — 원본 쪽 모양, 쪽 넘겨 보기, 글자 고치기
- 한글(HWP·HWPX)·워드(DOCX)를 문서 서식에 가깝게 쪽으로 그림: 문서의 용지 크기·여백, 머리말·꼬리말, 쪽 번호, 문단 여백·들여쓰기·줄 간격, 문단 번호·글머리표, 글꼴(바탕·명조 계열은 내장 나눔명조, OFL)·자간·색·밑줄, 표 테두리·칸 배경, 그림, 글상자. 다른 앱 없이 동작.
- ‘원본 쪽 모양’과 ‘읽기 보기’(글자 크기·줄 간격 조절) 중 고를 수 있음.
- 쪽 보기: 세로 스크롤 / 한 쪽씩(옆으로 밀어 넘김) / 모아보기(쪽 미리보기에서 바로 이동). PDF도 모아보기 지원. 아래 쪽 번호를 누르면 쪽 이동.
- 글자 고치기: HWP·HWPX·DOCX는 문단을 눌러 바로 고치고 저장(표 안 글자 포함, 표·그림이 든 문단과 배포용 문서는 제외). TXT·MD는 전체 편집기. 원래 인코딩 유지.
- 저장: 원본에 덮어쓰기(쓰기 권한이 있을 때, 저장 전 원본을 앱 안에 보관) 또는 새 파일로 저장. PDF·DOC는 편집하지 않음.
- 한계: 한글 엔진이 아니므로 줄·쪽 나눔이 한글과 조금 다를 수 있고, 도형·차트·수식·각주·다단은 간단히만 표시. HWP 저장은 hwplib로 하며 고친 문단의 줄 배치 정보를 지워 한글이 열 때 다시 계산하게 함.

## v1.3.1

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
