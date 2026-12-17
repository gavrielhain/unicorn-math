package com.unicornmath.app.screenshots

import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.unicornmath.app.art.UnicornLook
import com.unicornmath.app.game.GameState
import com.unicornmath.app.learn.Ans
import com.unicornmath.app.learn.Game
import com.unicornmath.app.learn.Generators
import com.unicornmath.app.learn.Input
import com.unicornmath.app.learn.Question
import com.unicornmath.app.learn.Skill
import com.unicornmath.app.ui.GamesScreen
import com.unicornmath.app.ui.MapScreen
import com.unicornmath.app.ui.play.PlayScreen
import com.unicornmath.app.ui.play.RaceScreen
import com.unicornmath.app.ui.play.Session
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class PlayShots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private var st = GameState()
    private fun session(game: Game, q: Question) = Session(game, null, { st }, { f -> st = f(st) }, rnd = Random(3)).also { it.start(q) }

    private fun find(skill: Skill, level: Int, seed: Int = 1, pred: (Question) -> Boolean = { true }): Question {
        val r = Random(seed)
        repeat(400) { val q = Generators.generate(skill, level, r); if (pred(q)) return q }
        error("no question")
    }

    private fun play(name: String, game: Game, q: Question, after: (Session) -> Unit = {}) = rule.shot(name, 1500) {
        val s = remember { session(game, q).also(after) }
        if (game == Game.RACE) RaceScreen(s, UnicornLook(), false, {}, {}) else PlayScreen(s, UnicornLook(), {}, {})
    }

    @Test fun bakeryCake() = play("p_bakery_cake", Game.BAKERY, find(Skill.FRAC_PART, 1) { it.input == Input.CAKE })
    @Test fun bakeryCompare() = play("p_bakery_compare", Game.BAKERY, find(Skill.FRAC_COMPARE_DEN, 2) { it.input == Input.CHOICE })
    @Test fun bakeryEquiv() = play("p_bakery_equiv", Game.BAKERY, find(Skill.FRAC_EQUIV, 3) { it.input == Input.NUMBER })
    @Test fun bakeryMixed() = play("p_bakery_mixed", Game.BAKERY, find(Skill.FRAC_MIXED, 2) { it.visual != null })
    @Test fun bakeryGroupTap() = play("p_bakery_group", Game.BAKERY, find(Skill.FRAC_OF_GROUP, 1) { it.input == Input.TAP_GROUP })
    @Test fun zooArray() = play("p_zoo_array", Game.ZOO, find(Skill.MUL_GROUPS, 2))
    @Test fun zooBlocks() = play("p_zoo_blocks", Game.ZOO, find(Skill.MUL_2DIGIT, 2))
    @Test fun candyWord() = play("p_candy_word", Game.CANDY, find(Skill.MUL_WORD, 2))
    @Test fun candyFrac() = play("p_candy_frac", Game.CANDY, find(Skill.FRAC_WORD, 3))
    @Test fun race() = play("p_race", Game.RACE, find(Skill.MUL_TABLE_HARD, 3))
    @Test fun hint() = play("p_hint", Game.ZOO, find(Skill.MUL_10_100, 2)) { it.showHint() }
    @Test fun wrong() = play("p_wrong", Game.BAKERY, find(Skill.FRAC_ADD_SUB, 2)) { it.submit(Ans.Num(99)) }
    @Test fun explain() = play("p_explain", Game.BAKERY, find(Skill.FRAC_EQUIV, 2)) { it.submit(Ans.Num(99)); it.explain() }
    @Test fun explainMul() = play("p_explain_mul", Game.RACE, find(Skill.MUL_TABLE_HARD, 2)) { it.submit(Ans.Num(-1)); it.explain(); it.explainStep = 1 }
    @Test fun right() = play("p_right", Game.ZOO, find(Skill.MUL_COMMUTE, 1)) { it.submit(it.question!!.answer) }

    @Test fun map() = rule.shot("p_map", 800) {
        MapScreen(GameState(islands = mapOf(0 to 25, 1 to 13, 2 to 6)), {}, {})
    }
    @Test fun games() = rule.shot("p_games", 800) { GamesScreen(UnicornLook(), {}, {}) }
}
