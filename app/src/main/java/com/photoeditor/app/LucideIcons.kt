package com.photoeditor.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Lucide 공식 SVG 원문을 그대로 ImageVector로 옮긴 아이콘 모음.
 *
 * - 규격: 24x24 viewport, stroke 2, round cap/join (Lucide 기본값과 동일)
 * - 색은 [SolidColor] 검정으로 두고, 그릴 때 `Icon(tint = ...)`로 틴트한다.
 *   (ImageVector의 실제 색은 ColorFilter.tint로 대체되므로 tint만 바꾸면 된다.)
 * - `<circle>`, `<rect>`는 동일한 도형을 그리는 path로 변환해 넣었다.
 *   circle: `M cx cy-r a r r 0 1 0 0 2r a r r 0 1 0 0 -2r Z`
 *   rect(rx): 모서리 라운드를 arc로 편 path
 * - 애니메이션으로 도형 좌표를 직접 흔들어야 하는 crop(모서리 수축)과 tilt(사각형만 기울기)는
 *   여기 두지 않고 MainActivity의 Canvas 구현을 사용한다. rotate/flip은 ImageVector를 그대로 쓰고
 *   아이콘 전체를 회전·Y축 반전시켜 애니메이션한다.
 */
internal val LUCIDE_SVG_PATHS: Map<String, List<String>> = mapOf(
    // calendar-days: rect x=3 y=3 w=18 h=18 rx=2 + 6 dots (h.01 = 지름 2의 점)
    "calendar-days" to listOf(
        "M8 2v3",
        "M16 2v3",
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2Z",
        "M3 9h18",
        "M8 13h.01",
        "M12 13h.01",
        "M16 13h.01",
        "M8 17h.01",
        "M12 17h.01",
        "M16 17h.01"
    ),
    // calendar-x: 달력 + 오른쪽 아래 X. 공식 Lucide 원문
    // <path d="M8 2v3"/><path d="M16 2v3"/><rect x="3" y="3" width="18" height="18" rx="2"/>
    // <path d="M3 9h18"/><path d="m14 13-4 4"/><path d="m10 13 4 4"/>
    // rect는 calendar-days와 같은 사각형이라 모서리 라운드를 arc로 편 path를 그대로 쓴다.
    "calendar-x" to listOf(
        "M8 2v3",
        "M16 2v3",
        "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2Z",
        "M3 9h18",
        "m14 13-4 4",
        "m10 13 4 4"
    ),
    // map-pinned: 핀 + circle cx=12 cy=8 r=2 + 받침대
    "map-pinned" to listOf(
        "M18 8c0 3.613-3.869 7.429-5.393 8.795a1 1 0 0 1-1.214 0C9.87 15.429 6 11.613 6 8a6 6 0 0 1 12 0",
        "M4.474 15h-.197a1 1 0 0 0-.969.753l-1.097 4.35a1.5 1.5 0 0 0 1.444 1.898L20.344 22a1.5 1.5 0 0 0 1.446-1.897l-1.098-4.35a1 1 0 0 0-.969-.753h-.197",
        "M12 6a2 2 0 1 0 0 4a2 2 0 1 0 0-4Z"
    ),
    // settings: 톱니 + circle cx=12 cy=12 r=3
    "settings" to listOf(
        "M9.671 4.136a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915",
        "M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6Z"
    ),
    // camera: 본체 + circle cx=12 cy=13 r=3
    "camera" to listOf(
        "M13.997 4a2 2 0 0 1 1.76 1.05l.486.9A2 2 0 0 0 18.003 7H20a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2h1.997a2 2 0 0 0 1.759-1.048l.489-.904A2 2 0 0 1 10.004 4z",
        "M12 10a3 3 0 1 0 0 6a3 3 0 1 0 0-6Z"
    ),
    // crop: 정적 아이콘. (편집 화면의 수축 애니메이션은 MainActivity의 Canvas crop이 담당)
    "crop" to listOf(
        "M6 2v14a2 2 0 0 0 2 2h14",
        "M18 22V8a2 2 0 0 0-2-2H2"
    ),
    "trash" to listOf(
        "M10 11v6",
        "M14 11v6",
        "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6",
        "M3 6h18",
        "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"
    ),
    "eye-closed" to listOf(
        "m15 18-.722-3.25",
        "M2 8a10.645 10.645 0 0 0 20 0",
        "m20 15-1.726-2.05",
        "m4 15 1.726-2.05",
        "m9 18 .722-3.25"
    ),
    "folder" to listOf(
        "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z"
    ),
    "plus" to listOf(
        "M5 12h14",
        "M12 5v14"
    ),
    // merge: 위아래로 갈라졌다 합쳐지는 세 갈래 화살표(앨범 병합 버튼).
    "merge" to listOf(
        "m8 6 4-4 4 4",
        "M12 2v10.3a4 4 0 0 1-1.172 2.872L4 22",
        "m20 22-5-5"
    ),
    "pencil-line" to listOf(
        "M13 21h8",
        "m15 5 4 4",
        "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z"
    ),
    "scaling" to listOf(
        "M12 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7",
        "M14 15H9v-5",
        "M16 3h5v5",
        "M21 3 9 15"
    ),
    "rotate-ccw" to listOf(
        "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8",
        "M3 3v5h5"
    ),
    // flip: 공식 Lucide carets-to-axis-dashed-vertical.
    // 가운데 점선 축 + 좌우로 마주 보는 두 삼각형(반전 도구). 정적 형태는 애니메이션 없이 그대로 쓴다.
    "flip" to listOf(
        "M12 14v2",
        "M12 20v2",
        "M12 2v2",
        "M12 8v2",
        "M20.288 16.703A1 1 0 0 0 22 16V8a1 1 0 0 0-1.712-.703l-3.99 3.991a1 1 0 0 0-.001 1.424z",
        "M3.712 16.703A1 1 0 0 1 2 16V8a1 1 0 0 1 1.712-.703l3.99 3.991a1 1 0 0 1 .001 1.424z"
    ),
    // restore: 공식 Lucide rotate-ccw-clock (되돌리기 + 시계바늘). 상단 원본 복원 버튼용 정적 아이콘.
    "restore" to listOf(
        "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8",
        "M3 3v5h5",
        "M12 7v5l4 2"
    ),
    "shredder" to listOf(
        "M4 13V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.706.706l3.588 3.588A2.4 2.4 0 0 1 20 8v5",
        "M14 2v5a1 1 0 0 0 1 1h5",
        "M10 22v-5",
        "M14 19v-2",
        "M18 20v-3",
        "M2 13h20",
        "M6 20v-3"
    ),
    "check-check" to listOf(
        "M18 6 7 17l-5-5",
        "m22 10-7.5 7.5L13 16"
    ),
    "check" to listOf(
        "M20 6 9 17l-5-5"
    ),
    // expand: 네 모서리에서 바깥으로 벌어지는 화살표 (구 minimize-2 자리)
    "expand" to listOf(
        "m15 15 6 6",
        "m15 9 6-6",
        "M21 16v5h-5",
        "M21 8V3h-5",
        "M3 16v5h5",
        "m3 21 6-6",
        "M3 8V3h5",
        "M9 9 3 3"
    ),
    "chevron-right" to listOf(
        "m9 18 6-6-6-6"
    ),
    "chevron-left" to listOf(
        "m15 18-6-6 6-6"
    ),
    "chevron-last" to listOf(
        "m7 18 6-6-6-6",
        "M17 6v12"
    ),
    "x" to listOf(
        "M18 6 6 18",
        "m6 6 12 12"
    ),
    "save" to listOf(
        "M15.2 3a2 2 0 0 1 1.4.6l3.8 3.8a2 2 0 0 1 .6 1.4V19a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z",
        "M17 21v-7a1 1 0 0 0-1-1H8a1 1 0 0 0-1 1v7",
        "M7 3v4a1 1 0 0 0 1 1h7"
    ),
    "undo" to listOf(
        "M3 7v6h6",
        "M21 17a9 9 0 0 0-9-9 9 9 0 0 0-6 2.3L3 13"
    ),
    "redo" to listOf(
        "M21 7v6h-6",
        "M3 17a9 9 0 0 1 9-9 9 9 0 0 1 6 2.3l3 2.7"
    ),
    "undo-2" to listOf(
        "M9 14 4 9l5-5",
        "M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5 5.5 5.5 0 0 1-5.5 5.5H11"
    ),
    // ellipsis-vertical: 편집 앨범 상단 더보기(⋮). 사용자가 준 공식 원문
    // <circle cx="12" cy="12" r="1"/><circle cx="12" cy="5" r="1"/><circle cx="12" cy="19" r="1"/>
    // 세 원을 위 변환 규칙(circle → path)대로 옮겼다.
    "ellipsis-vertical" to listOf(
        "M12 11a1 1 0 1 0 0 2a1 1 0 1 0 0-2Z",
        "M12 4a1 1 0 1 0 0 2a1 1 0 1 0 0-2Z",
        "M12 18a1 1 0 1 0 0 2a1 1 0 1 0 0-2Z"
    ),
    // archive: 앨범 백업 메뉴. 사용자가 준 공식 원문
    // <rect width="20" height="5" x="2" y="3" rx="1"/> + <path d="M4 8v11a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8"/> + <path d="M10 12h4"/>
    // rect는 위 변환 규칙(모서리 라운드를 arc로 편 path)대로 옮겼다.
    "archive" to listOf(
        "M3 3h18a1 1 0 0 1 1 1v3a1 1 0 0 1-1 1H3a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1Z",
        "M4 8v11a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8",
        "M10 12h4"
    ),
    // folder-symlink: 백업 폴더 바로가기. 장미선 님이 준 공식 Lucide SVG 원문
    // <path d="M2 9.35V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H20a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2h7"/>
    // <path d="m8 16 3-3-3-3"/>
    "folder-symlink" to listOf(
        "M2 9.35V5a2 2 0 0 1 2-2h3.9a2 2 0 0 1 1.69.9l.81 1.2a2 2 0 0 0 1.67.9H20a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2h7",
        "m8 16 3-3-3-3"
    ),
    // folder-archive: 백업 만들기 탭의 .zip 부제 아이콘. 장미선 님이 준 공식 Lucide SVG 원문
    // <circle cx="15" cy="19" r="2"/>
    // <path d="M20.9 19.8A2 2 0 0 0 22 18V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2h5.1"/>
    // <path d="M15 11v-1"/><path d="M15 17v-2"/>
    // circle은 위 변환 규칙(circle → path)대로 옮겼다.
    "folder-archive" to listOf(
        "M15 17a2 2 0 1 0 0 4a2 2 0 1 0 0-4Z",
        "M20.9 19.8A2 2 0 0 0 22 18V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2h5.1",
        "M15 11v-1",
        "M15 17v-2"
    ),
    // archive-x: 백업 이력에서 ZIP 파일이 사라진 항목. 장미선 님이 준 공식 Lucide SVG 원문
    // <rect width="20" height="5" x="2" y="3" rx="1"/>
    // <path d="M4 8v11a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8"/>
    // <path d="m9.5 17 5-5"/><path d="m9.5 12 5 5"/>
    // rect는 위 변환 규칙(모서리 라운드를 arc로 편 path — archive와 같은 뚜껑)대로 옮겼다.
    "archive-x" to listOf(
        "M3 3h18a1 1 0 0 1 1 1v3a1 1 0 0 1-1 1H3a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1Z",
        "M4 8v11a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8",
        "m9.5 17 5-5",
        "m9.5 12 5 5"
    ),
    // share-2: 선택한 사진 공유. 공식 Lucide 원문
    // <circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/>
    // <line x1="8.59" x2="15.42" y1="13.51" y2="17.49"/><line x1="15.41" x2="8.59" y1="6.51" y2="10.49"/>
    // circle은 위 변환 규칙(circle → path), line은 path로 옮겼다.
    "share-2" to listOf(
        "M18 2a3 3 0 1 0 0 6a3 3 0 1 0 0-6Z",
        "M6 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6Z",
        "M18 16a3 3 0 1 0 0 6a3 3 0 1 0 0-6Z",
        "m8.59 13.51 6.83 3.98",
        "m15.41 6.51-6.82 3.98"
    ),
    // heart-badge: 썸네일 오른쪽 아래 즐겨찾기 배지용 하트. 장미선 님이 보내준 Lucide heart path 원문 그대로
    // (24x24 viewport). filledIcons라 면을 채워 그리고, 배지에서는 같은 색 얇은 stroke로 끝을 부드럽게 한다.
    "heart-badge" to listOf(
        "M2 9.5a5.5 5.5 0 0 1 9.591-3.676.56.56 0 0 0 .818 0A5.49 5.49 0 0 1 22 9.5c0 2.29-1.5 4-3 5.5l-5.492 5.313a2 2 0 0 1-3 .019L5 15c-1.5-1.5-3-3.2-3-5.5"
    ),
    // heart: 즐겨찾기 빈 하트. 공식 Lucide 원문 그대로(하단 선택 바 전용 — 모양 유지)
    "heart" to listOf(
        "M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z"
    ),
    // heart-filled: 즐겨찾기 채워진 하트. heart와 같은 도형을 채워 그린다(filledIcons).
    "heart-filled" to listOf(
        "M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z"
    ),
    // tag-cog: 앨범 이름 변경 메뉴 아이콘. 사용자가 준 공식 Lucide SVG 원문 그대로
    // <circle cx="17.998" cy="12.996" r="3"/><circle cx="7.5" cy="7.5" r=".5" fill="currentColor"/>
    // circle 두 개는 위 변환 규칙(circle → path)대로 옮겼다.
    "tag-cog" to listOf(
        "m15.226 11.848-.923-.383",
        "m15.226 14.144-.923.383",
        "m15.5 5.5-2.914-2.914A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l.79-.79",
        "m16.468 9.301.382.923",
        "m16.85 15.768-.383.924",
        "m19.146 10.224.383-.923",
        "m19.528 16.692-.382-.924",
        "m20.771 11.848.924-.383",
        "m20.771 14.144.924.383",
        "M17.998 9.996a3 3 0 1 0 0 6a3 3 0 1 0 0-6Z",
        "M7.5 7a.5 .5 0 1 0 0 1a.5 .5 0 1 0 0-1Z"
    ),
    // image-off: 원본이 사라진 재편집을 알리는 상단 아이콘. 장미선 님이 준 공식 Lucide SVG 원문
    // <line x1="2" x2="22" y1="2" y2="22"/><path d="M10.41 10.41a2 2 0 1 1-2.83-2.83"/>
    // <line x1="13.5" x2="6" y1="13.5" y2="21"/><line x1="18" x2="21" y1="12" y2="15"/>
    // <path d="M3.59 3.59A2 2 0 0 0 3 5v14a2 2 0 0 0 2 2h14c.55 0 1.052-.22 1.41-.59"/>
    // <path d="M21 15V5a2 2 0 0 0-2-2H9"/>
    // <line>은 같은 도형의 path(M x1 y1 L x2 y2)로 옮겼다.
    "image-off" to listOf(
        "M2 2L22 22",
        "M10.41 10.41a2 2 0 1 1-2.83-2.83",
        "M13.5 13.5L6 21",
        "M18 12L21 15",
        "M3.59 3.59A2 2 0 0 0 3 5v14a2 2 0 0 0 2 2h14c.55 0 1.052-.22 1.41-.59",
        "M21 15V5a2 2 0 0 0-2-2H9"
    )
)

object LucideIcons {
    // 경로를 선 대신 채워 그리는 아이콘(둘레선도 같은 색으로 둔다).
    private val filledIcons = setOf("heart-filled", "heart-badge")

    // 화면에서 부르는 이름 → 공식 Lucide 이름.
    // 편집도구의 "rotate"(회전)는 공식 rotate-ccw 원문을 그대로 쓴다.
    private val aliases = mapOf("rotate" to "rotate-ccw")

    // (이름, 선 굵기) 조합별로 ImageVector를 한 번만 만들고 재사용한다.
    private val cache = HashMap<String, ImageVector>()

    /** 공식 SVG 원문이 등록된 아이콘이면 ImageVector를, 아니면 null을 돌려준다. */
    fun get(name: String, strokeWidth: Float = 2f): ImageVector? {
        val resolved = aliases[name] ?: name
        val paths = LUCIDE_SVG_PATHS[resolved] ?: return null
        val key = "$resolved@$strokeWidth"
        synchronized(cache) {
            cache[key]?.let { return it }
            val built = build(resolved, paths, strokeWidth)
            cache[key] = built
            return built
        }
    }

    fun has(name: String): Boolean = LUCIDE_SVG_PATHS.containsKey(aliases[name] ?: name)

    val names: Set<String> = LUCIDE_SVG_PATHS.keys

    private fun build(name: String, paths: List<String>, strokeWidth: Float): ImageVector {
        val builder = ImageVector.Builder(
            name = "Lucide.$name",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        )
        val fill = if (name in filledIcons) SolidColor(Color.Black) else SolidColor(Color.Transparent)
        paths.forEach { data ->
            builder.addPath(
                pathData = PathParser().parsePathString(data).toNodes(),
                fill = fill,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
        return builder.build()
    }
}
