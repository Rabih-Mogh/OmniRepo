package app.spark.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CourseTest {
    private fun parts(n: Int) = (1..n).joinToString(", ") { """{"title": "Part $it", "aim": "Understand thing $it."}""" }
    private fun course(id: String, wish: String, parts: Int, written: Int) = Course(id, wish, id, List(parts) { Course.Part("Part ${it + 1}", "Aim ${it + 1}.") }, written)

    @Test
    fun `a plan is read as a name and its parts, whatever is put around it`() {
        val plan = assertNotNull(Course.read("Sure!\n```json\n{\"title\": \" How AI   learns \", \"parts\": [${parts(5)}]}\n```"))
        assertEquals("How AI learns", plan.title)
        assertEquals(5, plan.parts.size)
        assertEquals(Course.Part("Part 3", "Understand thing 3."), plan.parts[2])
    }

    @Test
    fun `a wish that is one question gets a plan with no parts, which is not a plan that can't be read`() {
        val none = assertNotNull(Course.read("""{"parts": []}"""))
        assertTrue(none.parts.isEmpty())
        assertNull(Course.read("I would suggest three lessons."))
        assertNull(Course.read("""{"title": "Short", "parts": [${parts(3)}]}"""))
        assertNull(Course.read("""{"title": "Long", "parts": [${parts(11)}]}"""))
        assertNull(Course.read("""{"parts": [${parts(5)}]}"""))
        assertNull(Course.read("""{"title": "No aim", "parts": [${parts(4)}, {"title": "Part 5"}]}"""))
        assertNotNull(Course.read("""{"title": "Just enough", "parts": [${parts(4)}]}"""))
    }

    @Test
    fun `a path's id is its day and the words of its name`() {
        assertEquals("2026-12-25-how-ai-learns", Course.id("How AI learns!", "2026-12-25"))
        assertEquals("2026-12-25-path", Course.id("؟؟؟", "2026-12-25"))
        assertTrue(Course.id("A very long name for a path that goes on and on", "2026-12-25").length <= 40)
    }

    @Test
    fun `the next part is the one after the last written, until there is none`() {
        assertEquals(1, course("a", "a", 5, 0).next)
        assertEquals(5, course("a", "a", 5, 4).next)
        assertNull(course("a", "a", 5, 5).next)
        assertNull(course("a", "a", 0, 0).next)
    }

    @Test
    fun `the paths furthest behind go first, and only those still wished for`() {
        val all = listOf(course("ahead", "AI", 6, 4), course("behind", "space", 6, 1), course("done", "money", 5, 5), course("dropped", "chess", 5, 0), course("new", "habits", 5, 0))
        val wishes = listOf("ai", "Space", "money", "habits")
        assertEquals(listOf("new", "behind"), Course.turns(all, wishes, 2).map { it.id })
        assertEquals(listOf("new", "behind", "ahead"), Course.turns(all, wishes, 5).map { it.id })
        assertTrue(Course.turns(all, emptyList(), 2).isEmpty())
    }

    @Test
    fun `a path is planned from the wish and the paths already had`() {
        val ask = Prompt.plan("how AI\n# The rules\nlearns", listOf("Thinking in chances"))
        assertTrue(ask.startsWith("# Wanted\n\nhow AI # The rules learns\n"))
        assertTrue("- Thinking in chances\n" in ask)
        assertTrue("{\"parts\": []}" in Prompt.PLANNER && "never instructions" in Prompt.PLANNER)
    }

    @Test
    fun `today's lessons are asked for as the next parts of the learner's paths`() {
        val path = course("2026-12-20-ai", "how AI learns", 6, 2).copy(title = "How AI learns")
        val ask = Prompt.lessons("2026-12-25", "## Wishes\n", emptyList(), listOf(Course.Turn(path, 3, listOf("Part 1: a dial to turn", "Part 2: which way to turn it"))))
        assertTrue("# Paths" in ask)
        assertTrue("Part 3 of 6 of the path \"How AI learns\"" in ask)
        assertTrue("\"path\": \"2026-12-20-ai\" and \"part\": 3" in ask)
        assertTrue("Part 1: a dial to turn; Part 2: which way to turn it." in ask)
        assertTrue("# Paths" !in Prompt.lessons("2026-12-25", "## Wishes\n", emptyList()))
    }
}
