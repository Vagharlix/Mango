package com.mango.domain

import com.mango.data.Benchmark
import com.mango.data.Discipline
import com.mango.data.Equipment
import com.mango.data.Exercise
import com.mango.data.GymLevel
import com.mango.data.ProgramMode
import com.mango.data.UserProfile
import com.mango.data.WeakPoint
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class SessionsTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val assets = listOf("src/main/assets", "app/src/main/assets").map(::File).first { it.exists() }
    private val exercises: Map<String, Exercise> =
        json.decodeFromString<List<Exercise>>(File(assets, "exercises.json").readText()).associateBy { it.id }
    private val start = LocalDate.of(2026, 11, 30).toEpochDay()
    private val tested = Benchmark(epochDay = start - 3, bodyWeightKg = 70.0, results = MaxTest.entries.associate { it.key to 10.0 })
    private val profile = UserProfile(
        programStartEpochDay = start, programMode = ProgramMode.EVERGREEN, boulderMax = "7A", boulderFlash = "6B+",
        routeMax = "7a", routeOnsight = "6c",
    )

    private fun weeks(p: UserProfile = profile) = Periodization.build(p, exercises, listOf(tested), start).take(16)
    private fun minutes(d: TrainingDay) = Periodization.estimateMinutes(d.items)

    // ---------- Grades ----------

    @Test fun frenchGradesConvert() {
        assertEquals(6, Grades.v("7A"))
        assertEquals(3, Grades.v("6A+"))
        assertEquals("7A+ to 7B+", Grades.fontRange(7, 8))
        assertEquals("6A–6A+", Grades.fontRange(3, 3))
        assertEquals("7A", Grades.fontRange(6, 6))
        assertEquals("6b", Grades.route("6c", -2))
        assertEquals("4a", Grades.route("5a", -10))
        assertEquals("6c to 6c+", Grades.routeRange("6c", 0, 1))
        assertTrue(Grades.isFont("6B+") && !Grades.isFont("6b+") && Grades.isFrench("6b+"))
    }

    @Test fun warmUpLadderAddsUpToTheLimitGrade() {
        // Climb Strong: easy problems, then 3 quick ones, then 2 steady ones, each group adding up to the max (V6 = 7A).
        val l = Grades.ladder("7A")
        assertTrue(l.easy.sumOf { Grades.v(it) } >= 6)
        assertEquals(listOf("5", "5+", "6A"), l.quick)
        assertEquals(listOf("6A", "6A+"), l.steady)
        assertEquals(6, l.quick.sumOf { Grades.v(it) })
        // Beginners still get a sensible ladder.
        assertEquals(3, Grades.ladder("5").easy.size)
    }

    // ---------- Gym scale ----------

    /** A colour circuit like the user's gym: red, then dark blue, then white at the top. */
    private val colours = listOf("Yellow" to "4", "Green" to "5", "Blue" to "6A", "Red" to "6B+", "Dark blue" to "7A", "White" to "7B+")
        .map { (n, f) -> GymLevel(n, 0xFF000000, f) }

    @Test fun gymLevelsCoverFontRanges() {
        val scale = GymScale(colours.shuffled(java.util.Random(1)))
        assertEquals(listOf("Yellow", "Green", "Blue", "Red", "Dark blue", "White"), scale.levels.map { it.name })
        assertEquals("Red", scale.levels[scale.levelOf("6C+")].name)
        assertEquals("Yellow", scale.levelOf("4").let { scale.levels[it].name })
        assertEquals("White", scale.levels[scale.levelOf("8B")].name)
        // "My max is red" means the middle of red: 6B+ to 6C+ → 6C.
        assertEquals("6C", scale.font(scale.indexOf("red")))
        assertEquals("6B+–6C+", scale.fontRange(3))
        assertFalse(GymScale(colours.take(1)).isUsable)
    }

    @Test fun sessionsSpeakTheGymsLevels() {
        val p = profile.copy(gymScale = colours, gymMax = "Red", gymFlash = "Blue")
        val day = weeks(p)[5].days[0]
        fun steps(id: String) = day.items.first { it.exercise.id == id }.steps
        // Max red → the limit problems are the next one or two levels up.
        assertTrue(steps("climb_limit_bouldering").first(), steps("climb_limit_bouldering").first().startsWith("3 problems in Dark blue or White"))
        assertTrue(steps("climb_limit_bouldering").first().contains("your max (Red)"))
        assertTrue(steps("climb_easy_ladder").first(), steps("climb_easy_ladder").first().contains(" in Green"))
        assertTrue(steps("climb_ramp_up").first(), steps("climb_ramp_up").first().contains("Green"))
        // The board keeps its own Font grades.
        val board = weeks(p)[5].days[4].items.first { it.exercise.id == "climb_board_session" }.steps.first()
        assertTrue(board, board.contains("on the board's own grades") && board.contains("6"))
        // No Font grade anywhere in the gym's boulder blocks.
        day.items.filter { it.exercise.id in setOf("climb_easy_ladder", "climb_slab_feet", "climb_ramp_up") }.flatMap { it.steps }
            .forEach { assertFalse(it, Grades.FONT.any { g -> Regex("(^|[ :,(])" + Regex.escape(g) + "($|[ ,)])").containsMatchIn(it) }) }
        // At the top of the scale there is nowhere higher to go.
        val top = weeks(profile.copy(gymScale = colours, gymMax = "White", gymFlash = "Dark blue"))[5].days[0]
        assertTrue(top.items.first { it.exercise.id == "climb_limit_bouldering" }.steps.first().contains("White (the hardest you have)"))
        // A single level is not a scale: Font grades stay.
        val one = weeks(profile.copy(gymScale = colours.take(1), gymMax = "Yellow"))[5].days[0]
        assertTrue(one.items.first { it.exercise.id == "climb_limit_bouldering" }.steps.first().contains("7A+ to 7B+"))
    }

    // ---------- Week structure ----------

    @Test fun climbingDaysFollowTheSettingWithHardDaysSpacedOut() {
        for (n in Sessions.MIN_DAYS..Sessions.MAX_DAYS) {
            for (phase in Phase.entries) {
                val kinds = Sessions.weekKinds(phase, n)
                assertEquals("$phase $n", n, kinds.count { it.climbing })
                assertEquals(1, kinds.count { it == SessionKind.REST })
                val hard = kinds.indices.filter { kinds[it].hard }
                assertTrue("$phase $n: $kinds", hard.size <= 2)
                // Limit bouldering, board and campus never on back-to-back days: at least 72 h apart.
                hard.zipWithNext().forEach { (a, b) -> assertTrue("$phase $n: $kinds", b - a >= 3) }
            }
        }
    }

    @Test fun climbingSessionsLastOneAndAHalfToTwoAndAHalfHours() {
        for (n in Sessions.MIN_DAYS..Sessions.MAX_DAYS) {
            for (disciplines in listOf(listOf(Discipline.BOULDER), listOf(Discipline.ROUTES), Discipline.entries)) {
                weeks(profile.copy(climbingDays = n, disciplines = disciplines)).filter { it.phase != Phase.PEAK }.forEach { w ->
                    w.days.filter { !it.isRest && !it.isBenchmark }.forEach { d ->
                        val m = minutes(d)
                        if (d.isClimbing) {
                            assertTrue("${w.index} ${d.title} $m min", m in 90..150)
                        } else {
                            assertTrue("${w.index} ${d.title} $m min", m in 20..60)
                        }
                    }
                }
            }
        }
    }

    @Test fun climbingSessionsAreMostlyClimbing() {
        val strength = weeks()[5].days[0]
        val sections = strength.items.map { it.section }
        assertEquals(Section.WARM_UP, sections.first())
        assertEquals(Section.COOL_DOWN, sections.last())
        // The user's warm-up: hangboard, then easy climbing, then slab, then the ramp before the hard work.
        val order = strength.items.map { it.exercise.id }
        assertTrue(order.indexOf("warm_hangboard_ladder") < order.indexOf("climb_easy_ladder"))
        assertTrue(order.indexOf("climb_easy_ladder") < order.indexOf("climb_slab_feet"))
        assertTrue(order.indexOf("climb_slab_feet") < order.indexOf("climb_ramp_up"))
        assertTrue(order.indexOf("climb_ramp_up") < order.indexOf("climb_limit_bouldering"))
        val onTheWall = strength.items.filter { it.exercise.id.startsWith("climb_") }
        assertTrue(Periodization.estimateMinutes(onTheWall) >= 75)
    }

    @Test fun stepsCarryTheAthletesGrades() {
        val day = weeks()[5].days[0]
        val limit = day.items.first { it.exercise.id == "climb_limit_bouldering" }
        assertTrue(limit.steps.first(), limit.steps.first().contains("7A+ to 7B+"))
        assertEquals(3, limit.sets)
        assertEquals(4, limit.reps)
        val easy = day.items.first { it.exercise.id == "climb_easy_ladder" }
        assertTrue(easy.steps.first(), easy.steps.first().contains("5+"))
        val routes = weeks(profile.copy(disciplines = listOf(Discipline.ROUTES)))[5].days[4]
        assertEquals("Route pyramid", routes.title)
        assertTrue(routes.items.first { it.exercise.id == "climb_route_pyramid" }.steps.any { it.contains("6c to 6c+") })
    }

    @Test fun bothDisciplinesSplitStrengthOnBouldersAndEnduranceOnRoutes() {
        val w = weeks(profile.copy(climbingDays = 4, disciplines = Discipline.entries))[5]
        val byKind = w.days.filter { it.kind != null }.associateBy { it.kind!! }
        assertTrue(byKind.getValue(SessionKind.STRENGTH).items.any { it.exercise.id == "climb_limit_bouldering" })
        assertTrue(byKind.getValue(SessionKind.POWER).items.any { it.exercise.id == "climb_board_session" })
        assertTrue(byKind.getValue(SessionKind.SKILL).items.any { it.exercise.id == "climb_route_volume" })
        assertTrue(byKind.getValue(SessionKind.CAPACITY).items.any { it.exercise.id == "climb_route_intervals" })
        // Routes only: strength days stay on boulders (limit bouldering helps route climbers too).
        val routesOnly = weeks(profile.copy(disciplines = listOf(Discipline.ROUTES)))[5].days[0]
        assertTrue(routesOnly.items.any { it.exercise.id == "climb_limit_bouldering" })
    }

    @Test fun deloadWeeksAreEasyAndStillLongEnough() {
        weeks().filter { it.isDeload }.forEach { w ->
            val climbs = w.days.filter { it.kind == SessionKind.EASY }
            assertTrue(climbs.isNotEmpty())
            climbs.forEach { assertTrue("${w.index} ${minutes(it)}", minutes(it) >= 90) }
            assertFalse(w.days.any { d -> d.kind?.hard == true })
        }
    }

    @Test fun noBoardMeansSteepLimitBouldering() {
        val noBoard = weeks(profile.copy(equipment = Equipment.DEFAULT - Equipment.TRAINING_BOARD))[5].days[4]
        assertEquals(SessionKind.POWER, noBoard.kind)
        assertTrue(noBoard.items.any { it.exercise.id == "climb_limit_bouldering" && it.substitutedFor == "Board Session" })
    }

    // ---------- Weak points ----------

    @Test fun weakPointsDriveTheTechniqueBlocks() {
        val p = profile.copy(climbingDays = 4, weakPoints = listOf(WeakPoint.SLAB, WeakPoint.DYNAMIC, WeakPoint.HEEL_TOE))
        val ws = weeks(p)
        // The main weak point is the focus of every technique block until the next check-in.
        ws.take(3).forEach { w ->
            val skill = w.days.flatMap { it.items }.filter { it.exercise.id == "climb_skill_block" }
            assertTrue(skill.isNotEmpty())
            skill.forEach { assertEquals("Technique · Slab", it.exercise.name) }
        }
        // The others rotate through the warm-up drills, one per week.
        val drills = ws.filter { it.phase != Phase.BASE && !it.isDeload }.take(2)
            .map { w -> w.days.flatMap { it.items }.first { it.exercise.id == "climb_drill_block" }.exercise.name }
        assertEquals(setOf("Drill · Dynamic moves", "Drill · Heel and toe hooks"), drills.toSet())
        // Volume blocks suggest problems of the weak style.
        assertTrue(ws[1].days.flatMap { it.items }.first { it.exercise.id == "climb_volume_bricks" }.steps.last().contains("slabs"))
        // Hips get extra mobility work when high steps are a weak point.
        val hips = weeks(profile.copy(weakPoints = listOf(WeakPoint.HIGH_STEPS)))[1].days.first { it.kind == SessionKind.RECOVERY }
        assertTrue(hips.items.any { it.exercise.id == "mob_frog_stretch" })
    }

    @Test fun withoutWeakPointsTheBasicsRotate() {
        assertEquals(WeakPoint.FOOTWORK, Skills.focus(emptyList(), 0).first)
        assertEquals(WeakPoint.BODY_POSITION, Skills.focus(emptyList(), 1).first)
        assertEquals(WeakPoint.SLAB to WeakPoint.SLAB, Skills.focus(listOf(WeakPoint.SLAB), 3))
        WeakPoint.entries.forEach { assertTrue(it.name, Skills.drill(it).steps.size >= 2) }
    }

    @Test fun weakPointCheckInComesBackEveryFewWeeks() {
        assertTrue(Skills.isCheckInDue(0, 4, 20_000))
        assertFalse(Skills.isCheckInDue(20_000, 4, 20_027))
        assertTrue(Skills.isCheckInDue(20_000, 4, 20_028))
        assertTrue(Skills.isCheckInDue(20_000, 6, 20_042))
    }

    // ---------- Timers ----------

    @Test fun hangboardLadderRunsMinuteByMinute() {
        val ladder = weeks()[5].days[0].items.first { it.exercise.id == "warm_hangboard_ladder" }
        val intervals = Periodization.intervals(ladder).drop(1)
        assertTrue(intervals.sumOf { it.seconds } in 7 * 60..8 * 60)
        assertEquals("PULL-UP", intervals.first().label)
        assertTrue(intervals.last().detail.startsWith("Minute 8"))
        val light = weeks()[5].days[2].items.first { it.exercise.id == "warm_hangboard_light" }
        assertTrue(Periodization.intervals(light).drop(1).sumOf { it.seconds } <= 4 * 60)
    }

    @Test fun limitBoulderingTimesAttemptsAndProblems() {
        val limit = weeks()[5].days[0].items.first { it.exercise.id == "climb_limit_bouldering" }
        val iv = Periodization.intervals(limit)
        assertEquals(limit.sets * limit.reps, iv.count { it.isWork })
        assertEquals("Problem 1/3 · attempt 1/4", iv[1].detail)
        assertEquals(listOf(180, 300), iv.filter { !it.isWork && it.label == "REST" }.map { it.seconds }.distinct().sorted())
        assertEquals("3 problems × 4 attempts · rest 3:00 / 5:00", limit.summary)
        // Untimed blocks count down their planned length.
        val easy = weeks()[5].days[0].items.first { it.exercise.id == "climb_easy_ladder" }
        assertEquals(easy.minutes * 60, Periodization.intervals(easy).drop(1).single().seconds)
    }
}
