package com.photoeditor.app.data

import com.photoeditor.app.CropRect
import com.photoeditor.app.EditState

/**
 * 편집 설정([EditState])을 DB의 `editRecipeJson` 컬럼에 넣을 JSON으로 바꾸고 되돌린다.
 *
 * 이 앱은 편집 설정을 파일이 아니라 이 문자열로 남겨 두었다가,
 * 나중에 같은 원본을 다시 열어 그대로 재편집할 수 있게 한다(재편집 UI는 다음 단계).
 *
 * - 키 순서는 항상 같다: rotation, flipX, flipY, tiltDegrees, cropRatio, cropCircle,
 *   cropX, cropY, cropScale, cropContentScale, cropRectLeft, cropRectTop, cropRectRight, cropRectBottom,
 *   photoScale, photoX, photoY
 * - 자르기 박스(cropRect*)는 갤럭시식 핸들 자르기의 정규화 박스다. 네 값이 모두 있을 때만 복원하고,
 *   예전 기록처럼 없으면 null로 두어 기존 중앙 프레임 식(cropX/cropY/cropScale)으로 읽는다.
 * - 사진 확대·이동(photoScale/photoX/photoY)은 통합 편집 화면의 핀치 줌·두 손가락 드래그다.
 *   예전 기록에는 없으므로 없으면 배율 1·이동 0으로 읽는다.
 * - 값이 없거나 깨진 JSON이면 `null`을 돌려주고, 부르는 쪽이 기본 [EditState]로 처리한다.
 * - Android 프레임워크(org.json)에 기대지 않고 순수 Kotlin으로 읽고 써서
 *   JVM 단위 테스트에서 그대로 검증할 수 있게 했다.
 */
internal object EditRecipeJson {

    const val KEY_ROTATION = "rotation"
    const val KEY_FLIP_X = "flipX"
    const val KEY_FLIP_Y = "flipY"
    const val KEY_TILT_DEGREES = "tiltDegrees"
    const val KEY_CROP_RATIO = "cropRatio"
    const val KEY_CROP_CIRCLE = "cropCircle"
    const val KEY_CROP_X = "cropX"
    const val KEY_CROP_Y = "cropY"
    const val KEY_CROP_SCALE = "cropScale"
    const val KEY_CROP_CONTENT_SCALE = "cropContentScale"
    const val KEY_CROP_RECT_LEFT = "cropRectLeft"
    const val KEY_CROP_RECT_TOP = "cropRectTop"
    const val KEY_CROP_RECT_RIGHT = "cropRectRight"
    const val KEY_CROP_RECT_BOTTOM = "cropRectBottom"
    const val KEY_PHOTO_SCALE = "photoScale"
    const val KEY_PHOTO_X = "photoX"
    const val KEY_PHOTO_Y = "photoY"

    fun encode(state: EditState): String = buildString {
        append('{')
        appendField(KEY_ROTATION, state.rotation.toString())
        append(',')
        appendField(KEY_FLIP_X, state.flipX.toString())
        append(',')
        appendField(KEY_FLIP_Y, state.flipY.toString())
        append(',')
        appendField(KEY_TILT_DEGREES, number(state.tiltDegrees))
        append(',')
        appendField(KEY_CROP_RATIO, state.cropRatio?.let { quote(it) } ?: "null")
        append(',')
        appendField(KEY_CROP_CIRCLE, state.cropCircle.toString())
        append(',')
        appendField(KEY_CROP_X, number(state.cropX))
        append(',')
        appendField(KEY_CROP_Y, number(state.cropY))
        append(',')
        appendField(KEY_CROP_SCALE, number(state.cropScale))
        append(',')
        appendField(KEY_CROP_CONTENT_SCALE, number(state.cropContentScale))
        append(',')
        val rect = state.cropRect
        appendField(KEY_CROP_RECT_LEFT, rect?.let { number(it.left) } ?: "null")
        append(',')
        appendField(KEY_CROP_RECT_TOP, rect?.let { number(it.top) } ?: "null")
        append(',')
        appendField(KEY_CROP_RECT_RIGHT, rect?.let { number(it.right) } ?: "null")
        append(',')
        appendField(KEY_CROP_RECT_BOTTOM, rect?.let { number(it.bottom) } ?: "null")
        append(',')
        appendField(KEY_PHOTO_SCALE, number(state.photoScale))
        append(',')
        appendField(KEY_PHOTO_X, number(state.photoX))
        append(',')
        appendField(KEY_PHOTO_Y, number(state.photoY))
        append('}')
    }

    /** JSON을 [EditState]로 되돌린다. 형식이 맞지 않으면 null. */
    fun decode(json: String?): EditState? {
        if (json.isNullOrBlank()) return null
        val values = runCatching { FlatJsonParser(json).parseObject() }.getOrNull() ?: return null
        val defaults = EditState()
        return EditState(
            rotation = (values[KEY_ROTATION] as? Double)?.toInt() ?: defaults.rotation,
            flipX = values[KEY_FLIP_X] as? Boolean ?: defaults.flipX,
            flipY = values[KEY_FLIP_Y] as? Boolean ?: defaults.flipY,
            tiltDegrees = (values[KEY_TILT_DEGREES] as? Double)?.toFloat() ?: defaults.tiltDegrees,
            cropRatio = if (values.containsKey(KEY_CROP_RATIO)) {
                values[KEY_CROP_RATIO] as? String
            } else defaults.cropRatio,
            cropCircle = values[KEY_CROP_CIRCLE] as? Boolean ?: defaults.cropCircle,
            cropX = (values[KEY_CROP_X] as? Double)?.toFloat() ?: defaults.cropX,
            cropY = (values[KEY_CROP_Y] as? Double)?.toFloat() ?: defaults.cropY,
            cropScale = (values[KEY_CROP_SCALE] as? Double)?.toFloat() ?: defaults.cropScale,
            cropContentScale = (values[KEY_CROP_CONTENT_SCALE] as? Double)?.toFloat()
                ?: defaults.cropContentScale,
            cropRect = run {
                val left = values[KEY_CROP_RECT_LEFT] as? Double
                val top = values[KEY_CROP_RECT_TOP] as? Double
                val right = values[KEY_CROP_RECT_RIGHT] as? Double
                val bottom = values[KEY_CROP_RECT_BOTTOM] as? Double
                if (left != null && top != null && right != null && bottom != null) {
                    val rect = CropRect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
                    if (rect.isValid) rect else null
                } else null
            },
            photoScale = (values[KEY_PHOTO_SCALE] as? Double)?.toFloat() ?: defaults.photoScale,
            photoX = (values[KEY_PHOTO_X] as? Double)?.toFloat() ?: defaults.photoX,
            photoY = (values[KEY_PHOTO_Y] as? Double)?.toFloat() ?: defaults.photoY
        )
    }

    private fun StringBuilder.appendField(key: String, rawValue: String) {
        append(quote(key)).append(':').append(rawValue)
    }

    private fun number(value: Float): String {
        // NaN/Infinity는 JSON 숫자가 될 수 없다. 자르기 배율이 깨졌더라도 DB에는 0으로 남긴다.
        if (!value.isFinite()) return "0.0"
        return value.toString()
    }

    private fun quote(text: String): String {
        val builder = StringBuilder(text.length + 2)
        builder.append('"')
        text.forEach { c ->
            when (c) {
                '"' -> builder.append("\\\"")
                '\\' -> builder.append("\\\\")
                '\n' -> builder.append("\\n")
                '\r' -> builder.append("\\r")
                '\t' -> builder.append("\\t")
                else -> if (c < ' ') {
                    builder.append("\\u").append(c.code.toString(16).padStart(4, '0'))
                } else builder.append(c)
            }
        }
        builder.append('"')
        return builder.toString()
    }

    /**
     * 값이 모두 단순한(문자열/숫자/참·거짓/null) 한 겹짜리 JSON 객체만 읽는 최소 파서.
     * 편집 설정은 항상 그런 모양이라 이 정도로 충분하고, 모양이 다르면 예외로 알린다.
     */
    private class FlatJsonParser(private val source: String) {
        private var index = 0

        fun parseObject(): Map<String, Any?> {
            skipWhitespace()
            expect('{')
            val result = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                index++
                return result
            }
            while (true) {
                skipWhitespace()
                val key = readString()
                skipWhitespace()
                expect(':')
                skipWhitespace()
                result[key] = readValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> index++
                    '}' -> {
                        index++
                        return result
                    }
                    else -> throw IllegalArgumentException("JSON 객체 구분자가 잘못되었습니다 (index=$index)")
                }
            }
        }

        private fun readValue(): Any? = when (val c = peek()) {
            '"' -> readString()
            't' -> {
                expectLiteral("true")
                true
            }
            'f' -> {
                expectLiteral("false")
                false
            }
            'n' -> {
                expectLiteral("null")
                null
            }
            else -> if (c == '-' || c == '+' || c == '.' || c.isDigit()) readNumber()
            else throw IllegalArgumentException("알 수 없는 JSON 값입니다 (index=$index)")
        }

        private fun readNumber(): Double {
            val start = index
            while (index < source.length) {
                val c = source[index]
                if (c.isDigit() || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') index++ else break
            }
            val token = source.substring(start, index)
            return token.toDoubleOrNull()
                ?: throw IllegalArgumentException("숫자가 아닙니다: $token")
        }

        private fun readString(): String {
            expect('"')
            val builder = StringBuilder()
            while (index < source.length) {
                val c = source[index++]
                when (c) {
                    '"' -> return builder.toString()
                    '\\' -> {
                        if (index >= source.length) break
                        when (val escape = source[index++]) {
                            '"' -> builder.append('"')
                            '\\' -> builder.append('\\')
                            '/' -> builder.append('/')
                            'b' -> builder.append('\b')
                            'f' -> builder.append('\u000C')
                            'n' -> builder.append('\n')
                            'r' -> builder.append('\r')
                            't' -> builder.append('\t')
                            'u' -> {
                                if (index + 4 > source.length) throw IllegalArgumentException("\\u 이스케이프가 짧습니다")
                                val hex = source.substring(index, index + 4)
                                index += 4
                                builder.append(hex.toInt(16).toChar())
                            }
                            else -> throw IllegalArgumentException("알 수 없는 이스케이프: \\$escape")
                        }
                    }
                    else -> builder.append(c)
                }
            }
            throw IllegalArgumentException("문자열이 닫히지 않았습니다")
        }

        private fun expectLiteral(literal: String) {
            if (!source.startsWith(literal, index)) {
                throw IllegalArgumentException("$literal 이(가) 필요합니다 (index=$index)")
            }
            index += literal.length
        }

        private fun expect(c: Char) {
            if (peek() != c) throw IllegalArgumentException("'$c' 이(가) 필요합니다 (index=$index)")
            index++
        }

        private fun peek(): Char {
            if (index >= source.length) throw IllegalArgumentException("JSON이 중간에 끝났습니다")
            return source[index]
        }

        private fun skipWhitespace() {
            while (index < source.length && source[index].isWhitespace()) index++
        }
    }
}
