package com.mango.domain

import com.mango.data.Discipline
import com.mango.data.Equipment
import com.mango.data.Exercise
import com.mango.data.ExerciseCategory
import com.mango.data.UserProfile
import com.mango.data.WeakPoint

/** Where a block sits in a session; the session screen groups blocks under these headings. */
enum class Section(val label: String) {
    WARM_UP("Warm-up"),
    TECHNIQUE("Technique"),
    MAIN("Main set"),
    STRENGTH("Strength"),
    TEST("Tests"),
    MOBILITY("Mobility"),
    COOL_DOWN("Cool-down"),
}

/**
 * Session types. Climbing sessions last 1 h 30 – 2 h 30 (most of it on the wall); the other days get strength,
 * recovery or mobility sessions of up to an hour.
 */
enum class SessionKind(val climbing: Boolean, val hard: Boolean = false) {
    /** Max strength: hangboard, limit bouldering, weighted pulls. */
    STRENGTH(true, hard = true),
    /** Technique drill on the main weak point, then volume. */
    SKILL(true),
    /** Board (or steep limit bouldering), campus in the power block; on routes a route pyramid. */
    POWER(true, hard = true),
    /** Projects and 4×4 (ARC and flash volume in the base block); on routes intervals and redpoint burns. */
    CAPACITY(true),
    /** Deload-week climbing: easy volume. */
    EASY(true),
    GYM(false),
    RECOVERY(false),
    FLEXIBILITY(false),
    TEST(false),
    REST(false),
}

/** A block before it is matched to the equipment and prescribed. */
internal data class Block(val id: String, val section: Section, val sets: Int? = null)

/**
 * Builds the week. Sources: Climb Strong (three-step warm-up, 8-minute hangboard ladder, bouldering ladder,
 * brick sessions, one skill for ~10 sessions, a hard session followed by a moderate one of another type);
 * Hörst / Hanes 2025 (limit bouldering: 3-5 moves 1-2 grades above max, never two days in a row, ≤ 2 a week);
 * Lattice / BMC (hangboard → strength bouldering → antagonists; 3-4 problems × 4-6 attempts);
 * Lattice data on 2,250 climbers (3-4 training days, one clear aim per session); TrainingBeta (1-2.5 h sessions);
 * Gilmore et al. 2024 (low-intensity hangs); Petzl / Charlotte Durif (route pyramid, cool-down).
 */
object Sessions {
    private enum class Slot { HARD, CLIMB, GYM, RECOVERY, FLEX, REST }

    /** Day slots for [climbingDays] climbing sessions: max-effort days (HARD) are at least 72 h apart. */
    private fun layout(climbingDays: Int): List<Slot> = when (climbingDays.coerceIn(MIN_DAYS, MAX_DAYS)) {
        2 -> listOf(Slot.HARD, Slot.GYM, Slot.FLEX, Slot.HARD, Slot.RECOVERY, Slot.GYM, Slot.REST)
        3 -> listOf(Slot.HARD, Slot.GYM, Slot.CLIMB, Slot.RECOVERY, Slot.HARD, Slot.FLEX, Slot.REST)
        4 -> listOf(Slot.HARD, Slot.GYM, Slot.CLIMB, Slot.RECOVERY, Slot.HARD, Slot.CLIMB, Slot.REST)
        else -> listOf(Slot.HARD, Slot.CLIMB, Slot.GYM, Slot.HARD, Slot.CLIMB, Slot.CLIMB, Slot.REST)
    }

    const val MIN_DAYS = 2
    const val MAX_DAYS = 5

    /** Climbing sessions of each block, most important first (the first N are used). */
    private fun priorities(phase: Phase): List<SessionKind> = when (phase) {
        Phase.BASE -> listOf(SessionKind.STRENGTH, SessionKind.SKILL, SessionKind.CAPACITY, SessionKind.SKILL, SessionKind.CAPACITY)
        Phase.MAX_STRENGTH -> listOf(SessionKind.STRENGTH, SessionKind.SKILL, SessionKind.POWER, SessionKind.CAPACITY, SessionKind.SKILL)
        Phase.POWER_ENDURANCE -> listOf(SessionKind.STRENGTH, SessionKind.CAPACITY, SessionKind.POWER, SessionKind.SKILL, SessionKind.SKILL)
        Phase.PEAK -> listOf(SessionKind.STRENGTH, SessionKind.POWER, SessionKind.SKILL, SessionKind.CAPACITY, SessionKind.SKILL)
    }

    /** The kind of session on each day of an ordinary week. */
    fun weekKinds(phase: Phase, climbingDays: Int): List<SessionKind> {
        val slots = layout(climbingDays)
        val climbs = slots.indices.filter { slots[it] == Slot.HARD || slots[it] == Slot.CLIMB }
        val kinds = priorities(phase).take(climbs.size)
        val hard = kinds.filter { it.hard }.toMutableList()
        val others = kinds.filterNot { it.hard }.toMutableList()
        val out = arrayOfNulls<SessionKind>(7)
        climbs.filter { slots[it] == Slot.HARD }.forEach { if (hard.isNotEmpty()) out[it] = hard.removeAt(0) }
        climbs.filter { out[it] == null }.forEach { out[it] = others.removeFirstOrNull() ?: hard.removeFirstOrNull() }
        return slots.mapIndexed { i, s ->
            when (s) {
                Slot.GYM -> SessionKind.GYM
                Slot.RECOVERY -> SessionKind.RECOVERY
                Slot.FLEX -> SessionKind.FLEXIBILITY
                Slot.REST -> SessionKind.REST
                else -> out[i]!!
            }
        }
    }

    /** Whether a session is climbed on routes: both ticked → strength and power on boulders, the rest on routes. */
    fun onRoutes(kind: SessionKind, disciplines: List<Discipline>): Boolean = when {
        Discipline.ROUTES !in disciplines -> false
        Discipline.BOULDER !in disciplines -> kind != SessionKind.STRENGTH
        else -> kind == SessionKind.SKILL || kind == SessionKind.CAPACITY
    }

    internal class PhasePlan(
        val hang: String, val pull: String, val coreA: String, val coreB: String, val pushA: String, val pushB: String,
    )

    internal fun phasePlan(phase: Phase): PhasePlan = when (phase) {
        Phase.BASE -> PhasePlan("fb_repeaters_73", "pull_weighted_volume", "core_front_lever_tuck", "core_hanging_leg_raise", "push_deficit_pushups", "push_dips")
        Phase.MAX_STRENGTH -> PhasePlan("fb_max_hangs_10s", "pull_weighted_strength", "core_front_lever_adv", "core_dragonflag", "push_ohp", "push_dips")
        Phase.POWER_ENDURANCE -> PhasePlan("fb_max_hangs_10s", "pull_explosive", "core_front_lever_raises", "core_pike_compression", "push_ohp", "push_deficit_pushups")
        Phase.PEAK -> PhasePlan("fb_max_hangs_10s", "pull_explosive", "core_hollow_body", "core_hanging_leg_raise", "push_deficit_pushups", "push_reverse_wrist_curl")
    }

    /** Everything a week needs to know about the athlete. */
    internal class Week(
        val profile: UserProfile,
        val phase: Phase,
        val weekIndex: Int,
        val weekInBlock: Int,
        val start: Long,
        val baselineOn: (Long) -> StrengthBaseline,
        val exercises: Map<String, Exercise>,
        val equipment: Set<Equipment>,
        val calibrate: Set<MaxTest>,
    ) {
        val deload = weekInBlock == Periodization.BLOCK_WEEKS
        val volume = when {
            phase == Phase.PEAK -> minOf(if (deload) Periodization.DELOAD_VOLUME else 1.0, Periodization.TAPER_VOLUME)
            deload -> Periodization.DELOAD_VOLUME
            else -> 1.0
        }
        /** Linear intensity wave across the block; deload holds week-3 intensity. */
        val intensityOffset = (minOf(weekInBlock, 3) - 2) * Periodization.WEEKLY_INTENSITY_STEP
        val focus = Skills.focus(profile.weakPoints, weekIndex)
        val plan = phasePlan(phase)
        val hasWall = Equipment.BOULDER_WALL in equipment || Equipment.ROPE_WALL in equipment
    }

    internal fun days(w: Week): List<TrainingDay> {
        val kinds = weekKinds(w.phase, w.profile.climbingDays)
        val calibration = w.calibrate.isNotEmpty()
        val upperTests = MaxTest.UPPER_BODY.filter { !calibration || it in w.calibrate }
        val fingerTests = MaxTest.FINGERS_AND_PULL.filter { !calibration || it in w.calibrate }
        var gymDays = 0
        return kinds.mapIndexed { offset, kind ->
            fun normal(): TrainingDay {
                val k = if (w.deload && kind.climbing) SessionKind.EASY else kind
                return session(w, offset, k, gymRound = if (k == SessionKind.GYM) gymDays++ else 0)
            }
            when {
                // Calibration week: anything never tested is measured first, and the loads follow from the next day.
                calibration && offset == 0 && fingerTests.isNotEmpty() -> testDay(w, offset, fingerTests, ::normal)
                calibration && offset == 3 && upperTests.isNotEmpty() -> testDay(w, offset, upperTests, ::normal)
                // Deload week: low volume, so the maxes are tested fresh at its end for the next block.
                w.deload && offset == 4 -> testDay(w, offset, MaxTest.UPPER_BODY, ::normal)
                w.deload && offset == 6 -> testDay(w, offset, MaxTest.FINGERS_AND_PULL, ::normal)
                else -> normal()
            }
        }
    }

    private fun session(w: Week, offset: Int, kind: SessionKind, gymRound: Int): TrainingDay {
        val epochDay = w.start + offset
        if (kind == SessionKind.REST) return TrainingDay(epochDay, offset + 1, "Rest", emptyList(), isRest = true, kind = kind)
        val routes = onRoutes(kind, w.profile.disciplines)
        val blocks = when {
            kind.climbing && !w.hasWall -> noWall(w)
            kind == SessionKind.STRENGTH -> strength(w)
            kind == SessionKind.SKILL -> skill(w, routes)
            kind == SessionKind.POWER -> power(w, routes)
            kind == SessionKind.CAPACITY -> capacity(w, routes)
            kind == SessionKind.EASY -> easy(w, routes)
            kind == SessionKind.GYM -> gym(w, gymRound)
            kind == SessionKind.RECOVERY -> recovery(w)
            else -> flexibility(w)
        }
        val items = prescribe(w, offset, blocks, routes)
        return TrainingDay(epochDay, offset + 1, title(kind, items, routes, w), items, kind = kind)
    }

    /** A test day with the [tests] the equipment allows, or [otherwise] when none is possible. */
    private fun testDay(w: Week, offset: Int, tests: List<MaxTest>, otherwise: () -> TrainingDay): TrainingDay {
        val fingers = tests.any { !it.upperBody }
        val testBlocks = tests.map { Block(it.testId, Section.TEST) }
        val items = prescribe(w, offset, testBlocks, routes = false)
        if (items.isEmpty()) return otherwise()
        val warmUp = buildList {
            add(Block("warm_general", Section.WARM_UP))
            add(Block("warm_shoulders", Section.WARM_UP))
            if (fingers) {
                add(Block("warm_hangboard_ladder", Section.WARM_UP))
                if (w.hasWall) add(Block("climb_easy_ladder", Section.WARM_UP))
            }
        }
        val after = if (fingers) listOf(Block("cool_down", Section.COOL_DOWN)) else listOf(Block("mob_doorway_pec", Section.COOL_DOWN))
        val all = prescribe(w, offset, warmUp, false) + items + prescribe(w, offset, after, false)
        val title = if (fingers) "Test Day – Fingers & Pull-up" else "Test Day – Upper Body"
        return TrainingDay(w.start + offset, offset + 1, title, all, isBenchmark = true, kind = SessionKind.TEST)
    }

    // ---------------- Session templates ----------------

    /** Full warm-up before max efforts: general, shoulders, hangboard ladder, easy climbing, slab & feet, ramp. */
    private fun fullWarmUp(routes: Boolean) = listOf(
        Block("warm_general", Section.WARM_UP),
        Block("warm_shoulders", Section.WARM_UP),
        Block("warm_hangboard_ladder", Section.WARM_UP),
        Block(if (routes) "climb_easy_routes" else "climb_easy_ladder", Section.WARM_UP),
        Block("climb_slab_feet", Section.WARM_UP),
        Block(if (routes) "climb_ramp_routes" else "climb_ramp_up", Section.WARM_UP),
    )

    /** Shorter warm-up for moderate sessions: general, light hangboard, easy climbing. */
    private fun lightWarmUp(routes: Boolean) = listOf(
        Block("warm_general", Section.WARM_UP),
        Block("warm_hangboard_light", Section.WARM_UP),
        Block(if (routes) "climb_easy_routes" else "climb_easy_ladder", Section.WARM_UP),
    )

    private val coolDown = Block("cool_down", Section.COOL_DOWN)

    /** A: hangboard (3-4 max hangs, or repeaters in the base block), limit bouldering, weighted pull-ups. */
    private fun strength(w: Week) = fullWarmUp(routes = false) + listOf(
        Block(w.plan.hang, Section.MAIN, sets = if (w.plan.hang == "fb_max_hangs_10s") 4 else null),
        Block("climb_limit_bouldering", Section.MAIN),
        Block(w.plan.pull, Section.STRENGTH, sets = 4),
        coolDown,
    )

    /** B: technique drill on the main weak point, then volume (bricks on boulders, mileage on routes). */
    private fun skill(w: Week, routes: Boolean) = lightWarmUp(routes) + listOf(
        Block("climb_skill_block", Section.TECHNIQUE),
        Block(if (routes) "climb_route_volume" else "climb_volume_bricks", Section.MAIN),
        coolDown,
    )

    /** C: board session (campus ladders in the power block), short antagonist set; on routes a pyramid. */
    private fun power(w: Week, routes: Boolean) = fullWarmUp(routes) + buildList {
        if (routes) {
            add(Block("climb_route_pyramid", Section.MAIN))
        } else {
            add(Block("climb_board_session", Section.MAIN))
            if (w.phase == Phase.POWER_ENDURANCE) add(Block("climb_campus_ladders", Section.MAIN))
        }
        if (w.phase != Phase.POWER_ENDURANCE || routes) add(Block(w.plan.pushB, Section.STRENGTH, sets = 3))
        add(coolDown)
    }

    /** D: base block → flash volume + ARC; later → projects + 4×4 (routes: redpoint burns + intervals). */
    private fun capacity(w: Week, routes: Boolean) = lightWarmUp(routes) + buildList {
        add(Block("climb_drill_block", Section.TECHNIQUE))
        if (w.phase == Phase.BASE) {
            add(Block(if (routes) "climb_route_volume" else "climb_flash_volume", Section.MAIN))
            add(Block("climb_arc", Section.MAIN))
        } else {
            add(Block("climb_projecting", Section.MAIN))
            add(Block(if (routes) "climb_route_intervals" else "climb_4x4", Section.MAIN))
        }
        add(coolDown)
    }

    /** Deload-week climbing: technique and easy volume, nothing near the limit. */
    private fun easy(w: Week, routes: Boolean) = lightWarmUp(routes) + listOf(
        Block("climb_slab_feet", Section.TECHNIQUE),
        Block("climb_skill_block", Section.TECHNIQUE),
        Block("climb_easy_volume", Section.MAIN),
        coolDown,
    )

    /** No wall available: fingers, pulling and core instead of climbing. */
    private fun noWall(w: Week) = listOf(
        Block("warm_general", Section.WARM_UP),
        Block("warm_shoulders", Section.WARM_UP),
        Block("warm_hangboard_light", Section.WARM_UP),
        Block(w.plan.hang, Section.MAIN),
        Block(w.plan.pull, Section.STRENGTH),
        Block(w.plan.coreA, Section.STRENGTH),
        Block("mob_scap_pullups", Section.MOBILITY),
        coolDown,
    )

    /** E: antagonists, core and tendon care – nothing that tires the fingers for the next climbing day. */
    private fun gym(w: Week, round: Int) = listOf(
        Block("warm_general", Section.WARM_UP),
        Block(if (round == 0) w.plan.pushA else w.plan.pushB, Section.STRENGTH),
        Block(if (round == 0) w.plan.pushB else w.plan.pushA, Section.STRENGTH),
        Block(if (round == 0) w.plan.coreA else w.plan.coreB, Section.STRENGTH),
        Block("push_reverse_wrist_curl", Section.STRENGTH),
        Block("push_finger_extensions", Section.STRENGTH),
        Block("mob_band_external_rotation", Section.MOBILITY),
    )

    /** F: easy cardio, low-intensity hangs, mobility; weak points add hip or core work. */
    private fun recovery(w: Week) = buildList {
        add(Block("rec_easy_cardio", Section.WARM_UP))
        add(Block("fb_low_intensity", Section.MAIN))
        add(Block("mob_thoracic_rotation", Section.MOBILITY))
        add(Block("mob_90_90", Section.MOBILITY))
        val weak = w.profile.weakPoints
        if (WeakPoint.HIGH_STEPS in weak || WeakPoint.BODY_POSITION in weak) add(Block("mob_frog_stretch", Section.MOBILITY))
        add(Block("mob_wall_slides", Section.MOBILITY))
        if (WeakPoint.STEEP in weak || WeakPoint.COMPRESSION in weak) add(Block("core_hollow_body", Section.STRENGTH))
        add(Block("mob_doorway_pec", Section.MOBILITY))
    }

    /** G: long holds for hips, hamstrings and shoulders, plus compression. */
    private fun flexibility(w: Week) = listOf(
        Block("warm_general", Section.WARM_UP),
        Block("mob_jefferson_curl", Section.MOBILITY),
        Block("mob_frog_stretch", Section.MOBILITY),
        Block("mob_middle_split", Section.MOBILITY),
        Block("mob_couch_stretch", Section.MOBILITY),
        Block("mob_pancake", Section.MOBILITY),
        Block("mob_cossack_squat", Section.MOBILITY),
        Block("mob_german_hang", Section.MOBILITY),
        Block("mob_thoracic_rotation", Section.MOBILITY),
        Block("core_pike_compression", Section.STRENGTH),
    )

    // ---------------- Prescription & personalisation ----------------

    private fun prescribe(w: Week, offset: Int, blocks: List<Block>, routes: Boolean): List<Prescription> {
        val baseline = w.baselineOn(w.start + offset)
        return blocks
            .mapNotNull { b -> Periodization.resolve(b.id, w.exercises, w.equipment)?.let { ex -> Triple(b, ex, w.exercises[b.id]?.takeIf { it.id != ex.id }) } }
            .distinctBy { it.second.id }
            .map { (b, ex, planned) ->
                val p = Periodization.prescribe(ex, planned, w.volume, w.intensityOffset, baseline, w.equipment, setsOverride = b.sets.takeIf { planned == null })
                personalise(p.copy(section = b.section), w, routes)
            }
    }

    private fun title(kind: SessionKind, items: List<Prescription>, routes: Boolean, w: Week): String {
        val ids = items.map { it.exercise.id }.toSet()
        return when (kind) {
            SessionKind.STRENGTH -> if ("climb_limit_bouldering" in ids) "Max strength · limit bouldering" else "Max strength · fingers & pull"
            SessionKind.SKILL -> if (routes) "Technique & mileage · routes" else "Technique & volume"
            SessionKind.POWER -> when {
                "climb_route_pyramid" in ids -> "Route pyramid"
                "climb_board_session" in ids -> "Power · board"
                else -> "Power · steep bouldering"
            }
            SessionKind.CAPACITY -> when {
                w.phase == Phase.BASE -> if (routes) "Endurance · routes" else "Endurance · volume & ARC"
                routes -> "Redpoints & intervals · routes"
                else -> "Projects & 4×4"
            }
            SessionKind.EASY -> if (routes) "Easy routes (deload)" else "Easy climbing (deload)"
            SessionKind.GYM -> "Antagonists & core"
            SessionKind.RECOVERY -> "Active recovery"
            SessionKind.FLEXIBILITY -> "Flexibility & mobility"
            else -> Periodization.titleFor(items)
        }.let { if (kind.climbing && !w.hasWall) Periodization.titleFor(items) else it }
    }

    /** Grades, weak points and session context written into the steps of each block. */
    private fun personalise(p: Prescription, w: Week, routes: Boolean): Prescription {
        val pr = w.profile
        val m = Grades.v(pr.boulderMax)
        val f = Grades.v(pr.boulderFlash).coerceAtMost(m)
        val ro = pr.routeOnsight
        val rm = pr.routeMax
        val (main, second) = w.focus
        val mainDrill = Skills.drill(main)
        val secondDrill = Skills.drill(second)
        val ladder = Grades.ladder(pr.boulderMax)
        val id = p.exercise.id
        var name = p.exercise.name
        val steps: List<String>? = when (id) {
            "climb_easy_ladder" -> listOf(
                "${ladder.easy.size} easy problems: ${ladder.easy.joinToString(", ")} – slow and controlled",
                "Downclimb every problem",
                "Silent feet: no noise when a foot lands",
            )
            "climb_easy_routes" -> listOf(
                "1 easy route at ${Grades.route(ro, -6)}",
                "Then a route at ${Grades.routeRange(ro, -5, -4)} twice in a row: first slow and precise, then smooth and quick",
                "A light pump at most",
            )
            "climb_slab_feet" -> buildList {
                add("3-4 slabs or vertical problems from ${Grades.font(f - 3)} up to ${Grades.font(f - 1, hardest = true)}")
                add("Look at each foothold for 2 s before you place the foot")
                add("Smear and trust the feet, heels low")
                if (second in FEET) add("Focus · ${secondDrill.title}: ${secondDrill.steps.first()}")
            }
            "climb_ramp_up" -> listOf(
                "3 problems back to back, quick and explosive: ${ladder.quick.joinToString(", ")}",
                "Rest 3 min",
                "2 problems at normal pace on the wall you'll use next: ${ladder.steady.joinToString(" and ")}",
            )
            "climb_ramp_routes" -> listOf(
                "2 routes stepping up: ${Grades.route(ro, -3)}, then ${Grades.route(ro, -1)}",
                "Rest 5 min after each",
                "Move smoothly – no pump yet",
            )
            "climb_limit_bouldering" -> listOf(
                "${p.sets} problems at ${Grades.fontRange(m + 1, m + 2)} – 1 to 2 grades above your max (${pr.boulderMax})",
                "Work sections of 3-5 moves at your absolute max – sending isn't the goal",
                "${p.reps} attempts per problem: 3 min between attempts, 5 min between problems",
                "Stop as soon as your power drops",
            )
            "climb_board_session" -> listOf(
                "${p.sets} short problems around ${Grades.fontRange(m - 1, m)} – board grades run harder than the gym's",
                "${p.reps} attempts each, 8 moves at most per problem",
                "3 min between attempts, 5 min between problems",
                "Stop when a move feels worse than on the previous attempt",
            )
            "climb_projecting" -> if (routes) {
                listOf(
                    "Redpoint burns on a route at ${Grades.routeRange(rm, 0, 1)}",
                    "Work the crux sections, then link – full rest between burns",
                    "Stop before fatigue spoils the moves",
                )
            } else {
                listOf(
                    "Projects between ${Grades.font(f + 1)} and ${pr.boulderMax}: ${p.sets} rounds of ~5 min",
                    "Full rest between goes",
                    "Stop before fatigue spoils the moves",
                )
            }
            "climb_4x4" -> listOf(
                "4 problems at ${Grades.fontRange(m - 4, m - 2)} – 2 to 4 grades below your max",
                "Climb each problem ${p.reps} times back to back",
                "Rest 4 min between problems; stop if your technique falls apart",
            )
            "climb_arc" -> listOf(
                if (routes) "Laps on routes at ${Grades.routeRange(ro, -6, -4)}, ${p.workSec / 60} min without stopping" else
                    "Traverses or up-and-down laps on ${Grades.fontRange(f - 4, f - 3)}, ${p.workSec / 60} min without stopping",
                "Pump 3-4/10: you can still talk",
                "Rest 5 min between rounds",
            )
            "climb_route_intervals" -> listOf(
                "Routes at ${Grades.routeRange(ro, -3, -2)}",
                "Climb ~3 min, rest the same time, ${p.sets} times",
                "Steady pace, efficient clips",
            )
            "climb_route_pyramid" -> listOf(
                "Step up: ${Grades.route(ro, -2)}, ${Grades.route(ro, -1)}, then $ro",
                "Then 3 routes at ${Grades.routeRange(ro, 0, 1)} – your onsight level",
                "Rest 5-10 min between routes, longer before the hardest",
            )
            "climb_route_volume" -> listOf(
                "6-8 routes at ${Grades.routeRange(ro, -2, 0)}",
                "Rest while your partner climbs",
                "Pick ${mainDrill.pick}",
            )
            "climb_volume_bricks" -> listOf(
                "Round 1: 6-8 problems at ${Grades.fontRange(f - 1, f + 1)}, then 4 × 6 hanging knee raises",
                "Round 2: 6-8 problems, then 4 × 8 push-ups",
                "Round 3: 6-8 problems, then 4 × 8 inverted rows",
            ).take(p.sets) + "Pick ${mainDrill.pick}"
            "climb_flash_volume" -> listOf(
                "10-15 problems at ${Grades.fontRange(f - 1, f)}: one or two goes each",
                "1-2 min between problems; move on if one doesn't go",
                "Mix angles and hold types – include ${mainDrill.pick}",
            )
            "climb_easy_volume" -> listOf(
                if (routes) "Routes at ${Grades.routeRange(ro, -4, -2)}" else "Problems at ${Grades.fontRange(f - 3, f - 1)}",
                "Move well and finish fresh – this is a deload week",
                "Pick ${mainDrill.pick}",
            )
            "climb_skill_block" -> {
                name = "Technique · ${mainDrill.title}"
                mainDrill.steps + "Easy terrain (${if (routes) Grades.routeRange(ro, -4, -2) else Grades.fontRange(f - 3, f - 1)}) so all your attention goes to the movement"
            }
            "climb_drill_block" -> {
                name = "Drill · ${secondDrill.title}"
                secondDrill.steps.take(2)
            }
            "warm_hangboard_ladder", "warm_hangboard_light" -> if (WeakPoint.CRIMPS in pr.weakPoints) {
                p.exercise.steps + "Half crimp on the ${if (id == "warm_hangboard_light") "medium edge" else "medium and small edges"} – crimps are a weak point"
            } else {
                null
            }
            "fb_low_intensity" ->
                if (WeakPoint.CRIMPS in pr.weakPoints) p.steps.ifEmpty { p.exercise.steps } + "Alternate half crimp and open hand" else null
            else -> null
        }
        return p.copy(
            exercise = if (name != p.exercise.name) p.exercise.copy(name = name) else p.exercise,
            steps = steps ?: p.steps.ifEmpty { p.exercise.steps },
        )
    }

    /** Weak points trained on easy slabs and verticals during the warm-up. */
    private val FEET = setOf(WeakPoint.FOOTWORK, WeakPoint.SLAB, WeakPoint.HIGH_STEPS, WeakPoint.BODY_POSITION, WeakPoint.MANTLES)

    /** Categories that are never scaled by deload or taper volume. */
    internal val UNSCALED = setOf(
        ExerciseCategory.WARM_UP, ExerciseCategory.TECHNIQUE, ExerciseCategory.COOL_DOWN, ExerciseCategory.RECOVERY,
        ExerciseCategory.MOBILITY_LOWER, ExerciseCategory.MOBILITY_UPPER, ExerciseCategory.BENCHMARK,
    )
}
