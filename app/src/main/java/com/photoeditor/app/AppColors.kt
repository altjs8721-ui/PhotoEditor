package com.photoeditor.app

import androidx.compose.ui.graphics.Color

/**
 * 에디토리얼 팔레트.
 *
 * 따뜻한 오프화이트 배경 위에 짙은 올리브 차콜 글자, 채도 낮은 올리브 그레이 보조 글자,
 * 딥 올리브 포인트를 쓴다. 앱 전체(홈·갤러리·앨범·휴지통·백업·편집 화면)가 같은 색을 공유한다.
 *
 * - [Ink]        제목·본문 (짙은 올리브 차콜)
 * - [Muted]      날짜·보조 텍스트·아이콘 (올리브 그레이)
 * - [Accent]     선택 체크·활성 탭·주 버튼 (딥 올리브/세이지)
 * - [CanvasColor] 화면 배경 (따뜻한 오프화이트)
 * - [SurfaceWarm] 카드·바·팝업 표면 (배경보다 살짝 밝은 오프화이트)
 * - [SurfaceMuted] 사진이 아직 로드되지 않은 자리, 비활성 칩
 * - [AccentSoft] 선택된 항목의 옅은 올리브 배경
 * - [LineWarm] 구분선·테두리
 * - [Brass] 종류를 구분하는 두 번째 포인트(딥 올리브와 어울리는 따뜻한 황동색)
 */
internal val Ink = Color(0xFF262A24)
internal val Muted = Color(0xFF6E7368)
internal val Accent = Color(0xFF4A5D3F)
internal val CanvasColor = Color(0xFFF7F5F0)
internal val SurfaceWarm = Color(0xFFFCFAF5)
internal val SurfaceMuted = Color(0xFFF0EDE3)
internal val AccentSoft = Color(0xFFEBEFE2)
internal val LineWarm = Color(0xFFE5E0D4)
internal val Brass = Color(0xFF8C7A52)

/** 삭제처럼 되돌리기 어려운 동작의 글자·아이콘(차분한 벽돌색). */
internal val Danger = Color(0xFFC65C5C)

/** 썸네일 오른쪽 아래 즐겨찾기 하트 배지의 코랄 면채움색. */
internal val FavoriteCoral = Color(0xFFF28B7E)
