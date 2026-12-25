package com.happypuppy.gizmoworks.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deterministically simulates EVERY single one of the 30 campaign puzzles
 * on the 60 Hz ContraptionEngine to prove 100% solvability, non-triviality,
 * and valid par/star scoring.
 */
class PuzzleSolvabilityTest {

    @Test
    fun catalogContainsExactly30PuzzlesAcross5Chapters() {
        assertEquals(30, PuzzleCatalog.allPuzzles.size)
        for (ch in 1..5) {
            assertEquals("Chapter $ch must have 6 puzzles", 6, PuzzleCatalog.puzzlesForChapter(ch).size)
        }
    }

    @Test
    fun noPuzzleSelfSolvesWithZeroPlayerPartsPlaced() {
        for (puzzle in PuzzleCatalog.allPuzzles) {
            val engine = ContraptionEngine()
            engine.loadCampaignPuzzle(puzzle)
            engine.startSimulation()
            for (t in 0 until 8 * 60) {
                engine.stepSingleTick()
                if (engine.phase == GamePhase.PUZZLE_SOLVED) break
            }
            assertNotEquals(
                "Puzzle ${puzzle.id} (${puzzle.title}) trivially self-solved with 0 player parts!",
                GamePhase.PUZZLE_SOLVED,
                engine.phase,
            )
        }
    }

    @Test
    fun starScoringAwards3StarsWithinParAnd1StarWithStage2Hint() {
        val puzzle = PuzzleCatalog.findById("1-1")!!
        val engine = ContraptionEngine()
        engine.loadCampaignPuzzle(puzzle)
        engine.applyReferenceSolutionForTest()
        engine.startSimulation()
        for (t in 0 until 15 * 60) {
            engine.stepSingleTick()
            if (engine.phase == GamePhase.PUZZLE_SOLVED) break
        }
        assertEquals(GamePhase.PUZZLE_SOLVED, engine.phase)
        assertEquals(3, engine.lastSolvedStars)

        // Now verify Stage 2 hint caps score at 1 star
        engine.loadCampaignPuzzle(puzzle)
        engine.advanceHint() // Stage 1
        engine.advanceHint() // Stage 2
        engine.applyReferenceSolutionForTest()
        engine.startSimulation()
        for (t in 0 until 15 * 60) {
            engine.stepSingleTick()
            if (engine.phase == GamePhase.PUZZLE_SOLVED) break
        }
        assertEquals(1, engine.lastSolvedStars)

        // Dismissing Stage 1 hint must NOT set usedStage2HintThisRun or cap stars at 1
        engine.loadCampaignPuzzle(puzzle)
        assertEquals(1, engine.advanceHint())
        engine.dismissHint()
        assertEquals(0, engine.hintStage)
        assertEquals(false, engine.usedStage2HintThisRun)
        engine.applyReferenceSolutionForTest()
        engine.startSimulation()
        for (t in 0 until 15 * 60) {
            engine.stepSingleTick()
            if (engine.phase == GamePhase.PUZZLE_SOLVED) break
        }
        assertEquals(GamePhase.PUZZLE_SOLVED, engine.phase)
        assertEquals(false, engine.usedStage2HintThisRun)
        assertEquals(3, engine.lastSolvedStars)
    }

    private fun assertPuzzleSolves(id: String) {
        val puzzle = PuzzleCatalog.findById(id)!!
        val engine = ContraptionEngine()
        engine.loadCampaignPuzzle(puzzle)
        engine.applyReferenceSolutionForTest()

        val placedCount = engine.editor.editablePartsPlacedCount()
        assertTrue(
            "Puzzle $id reference solution used $placedCount parts > par ${puzzle.parParts}",
            placedCount in 1..puzzle.parParts,
        )

        engine.startSimulation()
        for (t in 0 until 18 * 60) {
            engine.stepSingleTick()
            if (engine.phase == GamePhase.PUZZLE_SOLVED) break
        }
        val stateSummary = engine.simParts.joinToString { p ->
            "${p.type.shortCode}@(${p.x.toInt()},${p.y.toInt()},inB=${p.inBasket},lit=${p.lit},sw=${p.switchOn},pop=${p.popped},shat=${p.shattered},top=${p.toppled},ign=${p.ignited})"
        }
        assertEquals(
            "Puzzle $id (${puzzle.title}) failed to solve within 18s: $stateSummary",
            GamePhase.PUZZLE_SOLVED,
            engine.phase,
        )
    }

    @Test fun solve_1_1() = assertPuzzleSolves("1-1")
    @Test fun solve_1_2() = assertPuzzleSolves("1-2")
    @Test fun solve_1_3() = assertPuzzleSolves("1-3")
    @Test fun solve_1_4() = assertPuzzleSolves("1-4")
    @Test fun solve_1_5() = assertPuzzleSolves("1-5")
    @Test fun solve_1_6() = assertPuzzleSolves("1-6")

    @Test fun solve_2_1() = assertPuzzleSolves("2-1")
    @Test fun solve_2_2() = assertPuzzleSolves("2-2")
    @Test fun solve_2_3() = assertPuzzleSolves("2-3")
    @Test fun solve_2_4() = assertPuzzleSolves("2-4")
    @Test fun solve_2_5() = assertPuzzleSolves("2-5")
    @Test fun solve_2_6() = assertPuzzleSolves("2-6")

    @Test fun solve_3_1() = assertPuzzleSolves("3-1")
    @Test fun solve_3_2() = assertPuzzleSolves("3-2")
    @Test fun solve_3_3() = assertPuzzleSolves("3-3")
    @Test fun solve_3_4() = assertPuzzleSolves("3-4")
    @Test fun solve_3_5() = assertPuzzleSolves("3-5")
    @Test fun solve_3_6() = assertPuzzleSolves("3-6")

    @Test fun solve_4_1() = assertPuzzleSolves("4-1")
    @Test fun solve_4_2() = assertPuzzleSolves("4-2")
    @Test fun solve_4_3() = assertPuzzleSolves("4-3")
    @Test fun solve_4_4() = assertPuzzleSolves("4-4")
    @Test fun solve_4_5() = assertPuzzleSolves("4-5")
    @Test fun solve_4_6() = assertPuzzleSolves("4-6")

    @Test fun solve_5_1() = assertPuzzleSolves("5-1")
    @Test fun solve_5_2() = assertPuzzleSolves("5-2")
    @Test fun solve_5_3() = assertPuzzleSolves("5-3")
    @Test fun solve_5_4() = assertPuzzleSolves("5-4")
    @Test fun solve_5_5() = assertPuzzleSolves("5-5")
    @Test fun solve_5_6() = assertPuzzleSolves("5-6")
}
