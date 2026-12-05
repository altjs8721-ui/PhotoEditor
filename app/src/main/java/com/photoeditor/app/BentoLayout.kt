package com.photoeditor.app

import androidx.compose.foundation.lazy.LazyListState

/**
 * 에디토리얼 벤토 그리드 계산.
 *
 * 4열을 기본 단위로 하고 큰 사진은 2열을 차지한다. 그리드는 "밴드"(가로 한 줄 묶음)로 쌓이는데,
 * 밴드 안의 칸들이 4열 × 1~2행을 빈틈없이 나눠 가지므로 구멍이 생기지 않는다.
 *
 * 밴드 구성:
 * - BIG_LEAD   : 왼쪽에 2열×2행 큰 컷, 오른쪽 두 열에 작은 컷 네 장(2×2)
 * - BIG_TRAIL  : 왼쪽 두 열에 작은 컷 네 장, 오른쪽에 2열×2행 큰 컷
 * - QUAD       : 작은 컷 네 장을 한 줄로
 * - TWO_BIG    : 2열 큰 컷 두 장
 * - TRIO       : 1+1+2열 세 장
 * - BANNER     : 남은 한 장을 가로로 길게
 *
 * 밴드 높이는 그 밴드의 큰 컷(없으면 사진들의 평균) 실제 가로/세로 비율로 정하고, 아주 긴
 * 파노라마·세로 사진이 줄을 지나치게 키우지 않도록 폭 대비 배율을 제한한다.
 *
 * 사진 순서는 바꾸지 않는다(갤러리는 촬영·추가 순서를 지킨다). 비율은 "어느 밴드가 얼마나
 * 높은가"와 "큰 컷이 앞/뒤 어디에 오는가"를 정하는 데 쓴다.
 */

/** 벤토 그리드의 기본 열 수. */
internal const val BENTO_COLUMNS = 4

/** 사진 칸 사이(가로·세로) 간격(dp). */
internal const val BENTO_GAP_DP = 1.5f

/** 사진 칸 모서리 라운드 반경(dp). 사진 크기와 관계없이 같다. */
internal const val BENTO_CORNER_RADIUS_DP = 3f

/**
 * 밴드 안에서 사진 한 장이 차지하는 자리.
 *
 * @param column 0부터 시작하는 열
 * @param span 차지하는 열 수(1, 2, 4)
 * @param row 밴드 안 세로 칸(0부터, 2행 밴드에서만 1이 나온다)
 * @param rowSpan 차지하는 세로 칸 수(1 또는 2)
 */
internal data class BentoSlot(val column: Int, val span: Int, val row: Int, val rowSpan: Int)

/** 밴드 구성. 나열 순서가 그대로 사진 순서(index)가 된다. */
internal enum class BentoBandKind(val slots: List<BentoSlot>) {
    BIG_LEAD(
        listOf(
            BentoSlot(0, 2, 0, 2),
            BentoSlot(2, 1, 0, 1),
            BentoSlot(3, 1, 0, 1),
            BentoSlot(2, 1, 1, 1),
            BentoSlot(3, 1, 1, 1)
        )
    ),
    BIG_TRAIL(
        listOf(
            BentoSlot(0, 1, 0, 1),
            BentoSlot(1, 1, 0, 1),
            BentoSlot(0, 1, 1, 1),
            BentoSlot(1, 1, 1, 1),
            BentoSlot(2, 2, 0, 2)
        )
    ),
    QUAD(
        listOf(
            BentoSlot(0, 1, 0, 1),
            BentoSlot(1, 1, 0, 1),
            BentoSlot(2, 1, 0, 1),
            BentoSlot(3, 1, 0, 1)
        )
    ),
    TWO_BIG(
        listOf(
            BentoSlot(0, 2, 0, 1),
            BentoSlot(2, 2, 0, 1)
        )
    ),
    TRIO(
        listOf(
            BentoSlot(0, 1, 0, 1),
            BentoSlot(1, 1, 0, 1),
            BentoSlot(2, 2, 0, 1)
        )
    ),
    BANNER(
        listOf(BentoSlot(0, 4, 0, 1))
    );

    /** 밴드 안 세로 칸 수(1~2). */
    val rows: Int get() = slots.maxOf { it.row + it.rowSpan }

    /** 이 밴드가 쓰는 사진 수. */
    val photoCount: Int get() = slots.size
}

/** 큰 컷이 앞/뒤/양쪽으로 번갈아 오도록 도는 밴드 리듬. */
internal val BENTO_RHYTHM = listOf(
    BentoBandKind.BIG_LEAD,
    BentoBandKind.QUAD,
    BentoBandKind.BIG_TRAIL,
    BentoBandKind.TWO_BIG
)

/**
 * 사진 한 장이 놓이는 칸(모두 dp).
 *
 * @param index 사진 목록에서의 순서(= 선택 단위 번호)
 */
internal data class BentoTile(
    val index: Int,
    val column: Int,
    val span: Int,
    val row: Int,
    val rowSpan: Int,
    val xDp: Float,
    val yDp: Float,
    val widthDp: Float,
    val heightDp: Float
)

/** 가로 한 줄 묶음. */
internal data class BentoBand(
    val index: Int,
    val topDp: Float,
    val heightDp: Float,
    val rows: Int,
    val tiles: List<BentoTile>
)

/** 사진의 가로/세로 비율. 값이 없으면(0 이하) 정사각형으로 본다. */
internal fun bentoAspect(width: Int, height: Int): Float {
    if (width <= 0 || height <= 0) return 1f
    return (width.toFloat() / height.toFloat()).coerceIn(0.4f, 2.5f)
}

/** 한 열의 폭(dp). */
internal fun bentoColumnWidthDp(
    widthDp: Float,
    columns: Int = BENTO_COLUMNS,
    gapDp: Float = BENTO_GAP_DP
): Float {
    if (columns <= 0) return 0f
    return ((widthDp - gapDp * (columns - 1)) / columns).coerceAtLeast(1f)
}

/** span개 열을 차지하는 칸의 폭(dp). */
internal fun bentoSpanWidthDp(
    span: Int,
    columnWidthDp: Float,
    gapDp: Float = BENTO_GAP_DP
): Float {
    val safeSpan = span.coerceAtLeast(1)
    return columnWidthDp * safeSpan + gapDp * (safeSpan - 1)
}

/**
 * 밴드 높이(dp).
 *
 * 큰 컷이 있는 밴드는 그 사진의 비율로, 큰 컷이 없는 밴드는 사진들의 평균 비율로 높이를 정한다.
 * 아주 긴 파노라마나 세로 사진이 줄을 지나치게 키우지 않도록 폭 대비 배율을 제한한다.
 */
internal fun bentoBandHeightDp(
    kind: BentoBandKind,
    aspects: List<Float>,
    columnWidthDp: Float,
    gapDp: Float = BENTO_GAP_DP
): Float {
    val c = columnWidthDp.coerceAtLeast(1f)
    val widest = kind.slots.maxOf { it.span }
    val reference = bentoSpanWidthDp(widest, c, gapDp)
    val aspect = when (kind) {
        // 큰 컷이 든 밴드는 그 사진의 비율을 따른다(BIG_LEAD는 첫 장, BIG_TRAIL은 마지막 장이 큰 컷).
        BentoBandKind.BIG_LEAD -> aspects.firstOrNull() ?: 1f
        BentoBandKind.BIG_TRAIL -> aspects.lastOrNull() ?: 1f
        else -> if (aspects.isEmpty()) 1f else aspects.average().toFloat()
    }.coerceIn(0.45f, 2.6f)
    val twoRows = kind.rows == 2
    val minHeight = when {
        twoRows -> c * 1.5f
        widest >= 4 -> c * 1.2f
        widest == 2 -> c * 1.1f
        else -> c * 0.8f
    }
    val maxHeight = when {
        twoRows -> c * 2.6f
        widest >= 4 -> c * 2.4f
        widest == 2 -> c * 2.2f
        else -> c * 1.55f
    }
    return (reference / aspect).coerceIn(minHeight, maxHeight)
}

/**
 * 사진 비율 목록으로 벤토 그리드 배치를 만든다.
 *
 * - 첫 장은 항상 2열×2행 큰 컷(BIG_LEAD)으로 시작한다.
 * - 이후 [BENTO_RHYTHM]을 돌며 큰 컷이 왼쪽·오른쪽·양쪽으로 번갈아 온다.
 * - 끝에 남는 1~4장은 열을 정확히 채우는 밴드로 마무리한다.
 *
 * 모든 밴드는 4열을 빈틈없이 덮고, 모든 사진이 정확히 한 번씩 들어간다.
 *
 * @param aspects 사진 순서대로의 가로/세로 비율([bentoAspect])
 * @param widthDp 그리드가 쓸 수 있는 폭
 */
internal fun planBentoBands(
    aspects: List<Float>,
    widthDp: Float,
    gapDp: Float = BENTO_GAP_DP
): List<BentoBand> {
    if (aspects.isEmpty() || widthDp <= 0f) return emptyList()
    val c = bentoColumnWidthDp(widthDp, BENTO_COLUMNS, gapDp)
    val bands = mutableListOf<BentoBand>()
    var top = 0f
    var index = 0
    var rhythm = 0
    while (index < aspects.size) {
        val remaining = aspects.size - index
        val kind = chooseBentoKind(first = bands.isEmpty(), remaining = remaining, rhythm = rhythm)
        val slots = kind.slots
        val bandAspects = aspects
            .subList(index, index + slots.size)
            .map { it.coerceIn(0.45f, 2.6f) }
        val height = bentoBandHeightDp(kind, bandAspects, c, gapDp)
        val rows = slots.maxOf { it.row + it.rowSpan }
        val cellHeight = if (rows == 1) height else (height - gapDp * (rows - 1)) / rows
        val tiles = slots.mapIndexed { i, slot ->
            BentoTile(
                index = index + i,
                column = slot.column,
                span = slot.span,
                row = slot.row,
                rowSpan = slot.rowSpan,
                xDp = slot.column * (c + gapDp),
                yDp = slot.row * (cellHeight + gapDp),
                widthDp = bentoSpanWidthDp(slot.span, c, gapDp),
                heightDp = cellHeight * slot.rowSpan + gapDp * (slot.rowSpan - 1)
            )
        }
        bands += BentoBand(bands.size, top, height, rows, tiles)
        top += height + gapDp
        index += slots.size
        rhythm++
    }
    return bands
}

/** 남은 장수와 리듬 위치로 밴드 구성을 고른다. */
internal fun chooseBentoKind(first: Boolean, remaining: Int, rhythm: Int): BentoBandKind {
    if (first && remaining >= BentoBandKind.BIG_LEAD.photoCount) return BentoBandKind.BIG_LEAD
    if (remaining >= BentoBandKind.BIG_TRAIL.photoCount) {
        val kind = BENTO_RHYTHM[rhythm % BENTO_RHYTHM.size]
        if (kind.photoCount <= remaining) return kind
        return BentoBandKind.QUAD
    }
    return when {
        remaining >= 4 -> BentoBandKind.QUAD
        remaining == 3 -> BentoBandKind.TRIO
        remaining == 2 -> BentoBandKind.TWO_BIG
        else -> BentoBandKind.BANNER
    }
}

/**
 * 화면에 보이는 밴드의 위치(px). LazyColumn 항목 정보에서 그대로 옮겨 담는다.
 */
internal data class BentoVisibleBand(val index: Int, val topPx: Float, val heightPx: Float)

/** LazyColumn에 그린 밴드들의 현재 화면 위치. */
internal fun LazyListState.visibleBentoBands(): List<BentoVisibleBand> =
    layoutInfo.visibleItemsInfo.map { item ->
        BentoVisibleBand(
            index = item.index,
            // LazyListItemInfo의 offset/size는 진행축(세로) 방향 위치·크기(px)다.
            topPx = item.offset.toFloat(),
            heightPx = item.size.toFloat()
        )
    }

/**
 * 벤토 그리드에서 손가락 좌표를 사진 번호로 바꾸기 위한 칸 경계(px).
 *
 * 고정 열 수식(4열 인덱스 계산)을 쓰지 않고, 밴드의 실제 화면 위치와 칸의 x/y/폭/높이로
 * 사각형을 만든다. 밴드마다 높이가 달라도, 큰 컷이 섞여 있어도 정확히 hit-test 된다.
 */
internal fun bentoItemBounds(
    bands: List<BentoBand>,
    visibleBands: List<BentoVisibleBand>,
    density: Float
): List<DragItemBounds> {
    if (bands.isEmpty() || visibleBands.isEmpty() || density <= 0f) return emptyList()
    return visibleBands.flatMap { visible ->
        val band = bands.getOrNull(visible.index) ?: return@flatMap emptyList()
        band.tiles.map { tile ->
            DragItemBounds(
                index = tile.index,
                left = tile.xDp * density,
                top = visible.topPx + tile.yDp * density,
                width = tile.widthDp * density,
                height = tile.heightDp * density
            )
        }
    }
}
