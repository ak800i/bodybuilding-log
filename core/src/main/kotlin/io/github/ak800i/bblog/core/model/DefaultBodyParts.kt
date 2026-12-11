package io.github.ak800i.bblog.core.model

/** Body parts shipped with the original app (ids 1..8, same colours). */
object DefaultBodyParts {
    const val OTHER_ID = 8L

    val all: List<BodyPart> = listOf(
        BodyPart(1, "Chest", 0xFF8D2B16, 0),
        BodyPart(2, "Back", 0xFF8D8816, 1),
        BodyPart(3, "Biceps", 0xFF558D16, 2),
        BodyPart(4, "Triceps", 0xFF168D8A, 3),
        BodyPart(5, "Shoulders", 0xFF16468D, 4),
        BodyPart(6, "Legs", 0xFF59168D, 5),
        BodyPart(7, "Abs", 0xFF8D1653, 6),
        BodyPart(8, "Other", 0xFFB4C71F, 7),
    )
}
