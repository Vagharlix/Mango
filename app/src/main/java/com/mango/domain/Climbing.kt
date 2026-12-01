package com.mango.domain

import com.mango.data.GymLevel
import com.mango.data.UserProfile
import com.mango.data.WeakPoint
import kotlin.math.roundToInt

/**
 * French grades. Boulders use the Fontainebleau scale, routes the French sport scale. Coaching sources give
 * boulder offsets in V grades ("2-4 grades below your max"), so boulder arithmetic is done on the V scale and
 * shown back in Font; route offsets are counted in French steps (6a → 6a+ → 6b…).
 */
object Grades {
    val FONT = listOf(
        "4", "4+", "5", "5+", "6A", "6A+", "6B", "6B+", "6C", "6C+", "7A", "7A+", "7B", "7B+",
        "7C", "7C+", "8A", "8A+", "8B", "8B+", "8C", "8C+", "9A",
    )
    val FRENCH = listOf(
        "4a", "4b", "4c", "5a", "5b", "5c", "6a", "6a+", "6b", "6b+", "6c", "6c+", "7a", "7a+", "7b", "7b+",
        "7c", "7c+", "8a", "8a+", "8b", "8b+", "8c", "8c+", "9a", "9a+", "9b", "9b+", "9c",
    )

    /** V grade of each Font grade (usual gym conversion). */
    private val FONT_TO_V = listOf(0, 0, 1, 2, 3, 3, 4, 4, 5, 5, 6, 7, 8, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17)
    private val MAX_V = FONT_TO_V.last()

    fun isFont(g: String) = g in FONT
    fun isFrench(g: String) = g in FRENCH

    fun v(font: String): Int = FONT_TO_V[FONT.indexOf(font).coerceAtLeast(0)]

    /** Easiest (or hardest) Font grade with V grade [v]. */
    fun font(v: Int, hardest: Boolean = false): String {
        val target = v.coerceIn(0, MAX_V)
        val indices = FONT_TO_V.indices.filter { FONT_TO_V[it] == target }
        return FONT[if (hardest) indices.last() else indices.first()]
    }

    /** "5+ to 6B+" for V2-V4, "6A–6A+" for a single V grade, "7A" when it maps to one Font grade. */
    fun fontRange(vLow: Int, vHigh: Int): String {
        val lo = vLow.coerceIn(0, MAX_V)
        val hi = vHigh.coerceIn(lo, MAX_V)
        val from = font(lo)
        val to = font(hi, hardest = true)
        return when {
            from == to -> from
            lo == hi -> "$from–$to"
            else -> "$from to $to"
        }
    }

    fun route(grade: String, steps: Int): String {
        val i = FRENCH.indexOf(grade).coerceAtLeast(0)
        return FRENCH[(i + steps).coerceIn(0, FRENCH.lastIndex)]
    }

    fun routeRange(grade: String, from: Int, to: Int): String {
        val a = route(grade, from)
        val b = route(grade, to)
        return if (a == b) a else "$a to $b"
    }

    /**
     * Climb Strong's bouldering warm-up ladder for a limit grade of V[max]: easy problems whose grades add up to
     * the limit grade, then three quick problems that add up to it, then two at normal pace that add up to it.
     */
    data class Ladder(val easy: List<String>, val quick: List<String>, val steady: List<String>)

    fun ladder(maxFont: String): Ladder {
        val m = v(maxFont)
        val easyGrades = when {
            m >= 5 -> listOf(2, 1)
            m >= 3 -> listOf(1, 0)
            else -> listOf(0, 0)
        }
        val easy = mutableListOf<Int>()
        var sum = 0.0
        while ((sum < m || easy.size < 3) && easy.size < 8) {
            val g = easyGrades[easy.size % 2]
            easy += g
            sum += g.coerceAtLeast(1)
        }
        val a = ((m - 3) / 3.0).roundToInt().coerceAtLeast(0)
        val b1 = (m / 2).coerceAtLeast(0)
        val b2 = (m - b1).coerceAtLeast(b1)
        return Ladder(
            easy = easy.map { font(it) },
            quick = listOf(a, a + 1, a + 2).map { font(it) },
            steady = listOf(font(b1), font(b2, hardest = b1 == b2)),
        )
    }
}

/**
 * A gym's own boulder scale (colours, numbers…), easiest first. Each level covers the Font grades from its
 * [GymLevel.fromFont] up to where the next level starts; the last one covers its start grade and the two above.
 */
class GymScale(levels: List<GymLevel>) {
    val levels: List<GymLevel> = levels.filter { Grades.isFont(it.fromFont) }.sortedBy { Grades.FONT.indexOf(it.fromFont) }

    /** Two levels at least, or there is nothing to translate into. */
    val isUsable: Boolean get() = levels.size >= 2

    private fun lo(i: Int) = Grades.FONT.indexOf(levels[i].fromFont)
    private fun hi(i: Int) = if (i < levels.lastIndex) maxOf(lo(i), lo(i + 1) - 1) else minOf(Grades.FONT.lastIndex, lo(i) + 2)

    fun indexOf(name: String): Int = levels.indexOfFirst { it.name.equals(name, ignoreCase = true) }

    /** Level holding a Font grade; easier than the first level → first, harder than the last → last. */
    fun levelOf(font: String): Int {
        val f = Grades.FONT.indexOf(font).coerceAtLeast(0)
        return levels.indices.lastOrNull { lo(it) <= f } ?: 0
    }

    /** The middle Font grade of a level: what "my max is red" means for the grade arithmetic. */
    fun font(level: Int): String = Grades.FONT[(lo(level) + hi(level)) / 2]

    fun fontRange(level: Int): String = Grades.FONT[lo(level)].let { a -> Grades.FONT[hi(level)].let { b -> if (a == b) a else "$a–$b" } }

    companion object {
        /** Colours offered when adding a level (name, ARGB). */
        val COLOURS: List<Pair<String, Long>> = listOf(
            "Yellow" to 0xFFFFD43B, "Orange" to 0xFFFF922B, "Green" to 0xFF51CF66, "Light blue" to 0xFF74C0FC,
            "Blue" to 0xFF339AF0, "Dark blue" to 0xFF1C3FAA, "Purple" to 0xFF9775FA, "Pink" to 0xFFF783AC,
            "Red" to 0xFFFA5252, "Brown" to 0xFF8D6E63, "Grey" to 0xFFADB5BD, "Black" to 0xFF212529, "White" to 0xFFF8F9FA,
        )

        /** A typical colour circuit to start from; every gym differs, so the user edits it. */
        val EXAMPLE: List<GymLevel> = listOf(
            "Yellow" to "4", "Green" to "5", "Blue" to "6A", "Red" to "6B+", "Black" to "7A", "White" to "7B",
        ).map { (name, from) -> GymLevel(name, COLOURS.first { it.first == name }.second, from) }
    }
}

/**
 * Boulder grades as the athlete reads them at their gym: Font, or the gym's own levels when it has a scale.
 * Offsets from the sources ("2-4 grades below your max") are worked out on the V scale, then shown as Font
 * grades or as the levels they fall in. Above the max, the gym scale counts in levels: the next one or two.
 */
class BoulderGrades private constructor(val maxFont: String, val flashFont: String, private val scale: GymScale?, private val maxLevel: Int) {
    val m: Int = Grades.v(maxFont)
    val f: Int = Grades.v(flashFont).coerceAtMost(m)
    val usesGymScale: Boolean get() = scale != null

    /** The athlete's max as they know it: "7A" or "Red". */
    val maxLabel: String get() = scale?.levels?.get(maxLevel)?.name ?: maxFont

    fun range(vLow: Int, vHigh: Int): String {
        val s = scale ?: return Grades.fontRange(vLow, vHigh)
        val a = s.levelOf(Grades.font(vLow))
        val b = s.levelOf(Grades.font(vHigh.coerceAtLeast(vLow), hardest = true))
        return names(s, a..b)
    }

    /** "at 5+ to 6B+" or "in Green or Blue". */
    fun at(vLow: Int, vHigh: Int): String = (if (scale == null) "at " else "in ") + range(vLow, vHigh)

    /** One grade per problem: ": 5+, 5, 5+" – or " in Green" when they're all the same level. */
    fun list(fonts: List<String>): String {
        val s = scale ?: return ": " + fonts.joinToString(", ")
        val levels = fonts.map { s.levels[s.levelOf(it)].name }
        return if (levels.distinct().size == 1) " in ${levels.first()}" else ": " + levels.joinToString(", ")
    }

    /** Limit problems: 1-2 grades above the max, or the next one or two levels of the gym's scale. */
    fun aboveMax(): String {
        val s = scale ?: return Grades.fontRange(m + 1, m + 2)
        val from = (maxLevel + 1).coerceAtMost(s.levels.lastIndex)
        return names(s, from..(maxLevel + 2).coerceIn(from, s.levels.lastIndex)) + if (maxLevel == s.levels.lastIndex) " (the hardest you have)" else ""
    }

    private fun names(s: GymScale, r: IntRange): String {
        val n = r.map { s.levels[it].name }
        return when (n.size) {
            1 -> n[0]
            2 -> "${n[0]} or ${n[1]}"
            else -> "${n.first()} to ${n.last()}"
        }
    }

    companion object {
        fun of(p: UserProfile): BoulderGrades {
            val scale = GymScale(p.gymScale).takeIf { it.isUsable } ?: return BoulderGrades(p.boulderMax, p.boulderFlash, null, -1)
            val max = scale.indexOf(p.gymMax).takeIf { it >= 0 } ?: scale.levelOf(p.boulderMax)
            val flash = scale.indexOf(p.gymFlash).takeIf { it >= 0 } ?: scale.levelOf(p.boulderFlash)
            return BoulderGrades(scale.font(max), scale.font(minOf(flash, max)), scale, max)
        }
    }
}

/**
 * Technique drills for each weak point (Gripped footwork drills; Climb Strong: one skill for about ten sessions,
 * picked from what you avoid; Power Company Climbing drills for boards and steep walls).
 */
object Skills {
    data class Drill(val title: String, val steps: List<String>, val pick: String)

    fun drill(w: WeakPoint): Drill = when (w) {
        WeakPoint.FOOTWORK -> Drill(
            "Silent, precise feet",
            listOf(
                "Silent feet: 4-6 easy problems placing every foot without a sound – redo any move that thuds",
                "Eyes on footholds: look at the exact spot, place the foot, keep looking 2 s before you move",
                "Foot switches: traverse with 20 switches per set, 3 sets, on smaller and smaller holds",
            ),
            "problems with small footholds",
        )
        WeakPoint.SLAB -> Drill(
            "Slab",
            listOf(
                "Slab ladder: 4-6 slabs from easy up to your flash grade, weight over the feet, heels low",
                "Smear only: one easy slab using no footholds – smear the wall and the volumes",
                "Hands for balance: an easy slab touching handholds as little as possible",
            ),
            "slabs and vertical walls",
        )
        WeakPoint.STEEP -> Drill(
            "Body tension on steep walls",
            listOf(
                "Feet on: on the overhang, keep both feet on every move – if a foot cuts, redo the move",
                "Fixed hands: hold two handholds and make 10 foot moves, 3-5 sets (inside and outside edges)",
                "Toe pull: on steep footholds, pull in with the toes before each reach",
            ),
            "steep problems (30-45°)",
        )
        WeakPoint.BODY_POSITION -> Drill(
            "Body positioning",
            listOf(
                "Flag every move on 3-4 easy problems – back flag, inside flag, switch",
                "Drop knees: on a 30-45° wall, turn a hip in for each long reach",
                "Straight arms: let the hips move you between holds, arms stay long",
            ),
            "problems with long reaches and side-pulls",
        )
        WeakPoint.HEEL_TOE -> Drill(
            "Heel and toe hooks",
            listOf(
                "Heel circuit: 4-6 problems placing a heel wherever one fits – pull with the hamstring",
                "Toe hooks: on a roof or steep arête, hold a toe hook while you move a hand, 5 per side",
                "Hook to cut: on one steep problem, catch every foot cut with a toe hook",
            ),
            "steep problems with heel and toe placements",
        )
        WeakPoint.DYNAMIC -> Drill(
            "Dynamic moves",
            listOf(
                "Deadpoints: on easy terrain, make each move a controlled deadpoint – latch at the dead point",
                "Dyno practice: 3-4 easy dynos, 3 tries each, generate from the legs",
                "Coordination: 2-3 comp-style problems (run and jump, double clutch)",
            ),
            "dynamic and comp-style problems",
        )
        WeakPoint.CRIMPS -> Drill(
            "Crimps",
            listOf(
                "Crimp circuit: 4-6 crimpy problems two grades below your max",
                "Alternate grips: open hand on one lap, half crimp on the next",
                "Feet stay on: keep tension and push with the feet so the fingers do less",
            ),
            "crimpy problems on vertical and slightly steep walls",
        )
        WeakPoint.SLOPERS -> Drill(
            "Slopers",
            listOf(
                "Sloper circuit: 4-6 sloper problems – hips low and under the holds, arms straight",
                "Find the friction: test hand positions before committing to the move",
                "Feet high and pushing: keep the body tight so the sloper stays loaded",
            ),
            "sloper and volume problems",
        )
        WeakPoint.COMPRESSION -> Drill(
            "Pinches and compression",
            listOf(
                "Compression circuit: 3-5 arêtes, pinches or double volumes – squeeze with chest and core",
                "Opposition: on each move, push one hand against the other before you let go",
                "Heels and toes to hold the swing",
            ),
            "arêtes, pinches and compression problems",
        )
        WeakPoint.HIGH_STEPS -> Drill(
            "High steps and rock-overs",
            listOf(
                "High-step ladder: on 4-6 easy problems put a foot at hip height or higher on each move",
                "Rock over: shift the hips over the high foot before you stand up",
                "Hands low: stand up on the high foot without pulling hard",
            ),
            "vertical problems with big steps",
        )
        WeakPoint.MANTLES -> Drill(
            "Mantles and top-outs",
            listOf(
                "Mantle practice: 4-6 mantles on volumes or top-outs – palm press, heel up, rock over",
                "Slow press: turn the fingers out and lock the elbow before bringing the foot up",
                "Top out every easy problem you can",
            ),
            "problems that finish on a mantle or top-out",
        )
        WeakPoint.READING -> Drill(
            "Reading and flashing",
            listOf(
                "Read first: on 4-6 new problems at your flash grade, plan every hand and foot from the ground",
                "One flash go each, then compare what you did with your plan",
                "Mime the crux from the ground before your attempt",
            ),
            "new problems you haven't tried",
        )
        WeakPoint.RESTING -> Drill(
            "Resting on routes",
            listOf(
                "On 2-3 routes 2 grades below your onsight, find three rests per route",
                "At each rest: shake each arm 3 times, slow breathing, chalk, then go",
                "Recover longer than you think on a good hold before a hard section",
            ),
            "long routes with rests",
        )
        WeakPoint.CLIPPING -> Drill(
            "Clipping and pacing",
            listOf(
                "Clip from straight arms, rope at waist height – never over-reach to clip",
                "On 2-3 easy routes, climb at a steady pace without stopping between clips",
                "Up-down-up: lead an easy route, downclimb it unclipping, climb back up",
            ),
            "easy routes on lead",
        )
        WeakPoint.COMMITMENT -> Drill(
            "Commitment and falls",
            listOf(
                "Practice falls with a good belayer on an overhang: 3-5 falls, from below the bolt to above it",
                "Then lead 2 routes at your onsight without stopping before the hard moves",
                "Breathe out and commit on each move – no hesitating at the clip",
            ),
            "overhanging routes on lead",
        )
    }

    /** Main focus of this check-in period, and the weak point used in the warm-up drills of week [weekIndex]. */
    fun focus(weakPoints: List<WeakPoint>, weekIndex: Int): Pair<WeakPoint, WeakPoint> {
        val list = weakPoints.ifEmpty { DEFAULT_ROTATION }
        val main = if (weakPoints.isEmpty()) list[Math.floorMod(weekIndex, list.size)] else list.first()
        val others = (list - main).ifEmpty { listOf(main) }
        return main to others[Math.floorMod(weekIndex, others.size)]
    }

    /** Used until weak points are entered: all-round skills every climber benefits from. */
    val DEFAULT_ROTATION = listOf(WeakPoint.FOOTWORK, WeakPoint.BODY_POSITION, WeakPoint.SLAB, WeakPoint.DYNAMIC)

    fun isCheckInDue(weakPointsCheckedOn: Long, everyWeeks: Int, today: Long): Boolean =
        weakPointsCheckedOn == 0L || today - weakPointsCheckedOn >= everyWeeks * 7L
}
